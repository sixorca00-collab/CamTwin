package com.personal.camtwin.capture

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.util.Size
import android.view.View
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.ViewPort
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.view.PreviewView
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

// Una instancia por pantalla de cámara; bind/close desde el hilo principal
class CameraEngine(private val context: Context) {
    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private var provider: ProcessCameraProvider? = null
    private var front = false

    private val preview = Preview.Builder().build()

    private val analysis = ImageAnalysis.Builder()
        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
        .setResolutionSelector(
            ResolutionSelector.Builder()
                .setResolutionStrategy(
                    ResolutionStrategy(Size(480, 360), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER),
                )
                .build(),
        )
        .build()

    private val capture = ImageCapture.Builder()
        .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
        .setResolutionSelector(
            ResolutionSelector.Builder().setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY).build(),
        )
        .setJpegQuality(JPEG_QUALITY)
        .build()

    // Vuelve a llamar para cambiar de cámara; comparte el ViewPort del PreviewView para que análisis, preview y foto recorten igual
    suspend fun bind(owner: LifecycleOwner, previewView: PreviewView, front: Boolean, analyzer: PoseAnalyzer?) {
        val viewPort = previewView.awaitViewPort()
        val provider = provider ?: ProcessCameraProvider.awaitInstance(context).also { provider = it }
        this.front = front
        analyzer?.mirror = front
        if (analyzer == null) analysis.clearAnalyzer() else analysis.setAnalyzer(analysisExecutor, analyzer)
        preview.setSurfaceProvider(previewView.surfaceProvider)
        val group = UseCaseGroup.Builder()
            .setViewPort(viewPort)
            .addUseCase(preview)
            .addUseCase(analysis)
            .addUseCase(capture)
            .build()
        val selector = if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        provider.unbind(preview, analysis, capture)
        provider.bindToLifecycle(owner, selector, group)
    }

    // Comprueba memoria antes de disparar; lanza NotEnoughMemoryException o ImageCaptureException
    suspend fun takeJpeg(): ByteArray {
        if (!hasMemoryForCapture()) throw NotEnoughMemoryException()
        val mirror = front
        val image = suspendCancellableCoroutine { cont ->
            capture.takePicture(analysisExecutor, object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    if (cont.isActive) cont.resume(image) else image.close()
                }

                override fun onError(exception: ImageCaptureException) {
                    if (cont.isActive) cont.resumeWithException(exception)
                }
            })
        }
        return withContext(Dispatchers.Default) { image.use { it.toOrientedJpeg(mirror) } }
    }

    fun hasMemoryForCapture(): Boolean {
        val size = capture.resolutionInfo?.resolution
        // shortcut: sin resolución conocida se asume 12 MP, se corrige en cuanto CameraX la reporta
        val pixels = if (size != null) size.width.toLong() * size.height else 12_000_000L
        val rt = Runtime.getRuntime()
        val info = ActivityManager.MemoryInfo()
        context.getSystemService(ActivityManager::class.java).getMemoryInfo(info)
        val native = if (info.lowMemory) 0L else info.availMem - info.threshold
        return hasRoomForCapture(pixels, rt.maxMemory() - (rt.totalMemory() - rt.freeMemory()), native)
    }

    fun close() {
        provider?.unbind(preview, analysis, capture)
        analysis.clearAnalyzer()
        analysisExecutor.shutdown()
    }
}

private const val JPEG_QUALITY = 95

private suspend fun PreviewView.awaitViewPort(): ViewPort {
    viewPort?.let { return it }
    suspendCancellableCoroutine { cont ->
        val listener = object : View.OnLayoutChangeListener {
            override fun onLayoutChange(v: View, l: Int, t: Int, r: Int, b: Int, oldL: Int, oldT: Int, oldR: Int, oldB: Int) {
                if (viewPort == null) return
                removeOnLayoutChangeListener(this)
                if (cont.isActive) cont.resume(Unit)
            }
        }
        addOnLayoutChangeListener(listener)
        cont.invokeOnCancellation { removeOnLayoutChangeListener(listener) }
    }
    return checkNotNull(viewPort)
}

// Aplica recorte del ViewPort, rotación del sensor y espejo frontal; sin transformación devuelve el JPEG tal cual
private fun ImageProxy.toOrientedJpeg(mirror: Boolean): ByteArray {
    val buffer = planes[0].buffer.apply { rewind() }
    val bytes = ByteArray(buffer.remaining()).also { buffer.get(it) }
    val rotation = imageInfo.rotationDegrees
    val crop = cropRect
    val fullFrame = crop.left == 0 && crop.top == 0 && crop.width() == width && crop.height() == height
    if (rotation == 0 && !mirror && fullFrame) return bytes

    val src = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: error("JPEG ilegible")
    try {
        val matrix = Matrix().apply {
            postRotate(rotation.toFloat())
            if (mirror) postScale(-1f, 1f)
        }
        val out = Bitmap.createBitmap(src, crop.left, crop.top, crop.width(), crop.height(), matrix, true)
        try {
            return ByteArrayOutputStream(bytes.size).also { out.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }.toByteArray()
        } finally {
            if (out !== src) out.recycle()
        }
    } finally {
        src.recycle()
    }
}
