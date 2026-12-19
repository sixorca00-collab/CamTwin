package com.personal.camtwin.capture

import android.util.Log
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.personal.camtwin.vision.PoseComparator
import com.personal.camtwin.vision.Roi
import com.personal.camtwin.vision.Silhouette
import com.personal.camtwin.vision.SilhouetteExtractor
import com.personal.camtwin.vision.SilhouetteParams
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Rect
import java.util.concurrent.atomic.AtomicReference

// reference[i] corresponde a rois[i]; espera frames RGBA_8888
class PoseAnalyzer(
    private val rois: List<Roi>,
    private val reference: List<Silhouette?>,
    private val params: SilhouetteParams,
    private val machine: CountdownStateMachine,
) : ImageAnalysis.Analyzer {
    init {
        require(rois.size == reference.size) { "rois y referencia con tamaños distintos" }
    }

    // true con cámara frontal: espeja el frame analizado; cambiarlo descarta el fondo
    @Volatile var mirror = false
        set(value) {
            if (field != value) clearBackground()
            field = value
        }

    val countdown: StateFlow<CountdownState> get() = machine.state

    // Contorno actual de cámara por ROI (mismo orden que rois), normalizado al frame; null si no hay silueta
    private val _outlines = MutableStateFlow<List<FloatArray?>>(rois.map { null })
    val outlines: StateFlow<List<FloatArray?>> = _outlines.asStateFlow()

    private val _hasBackground = MutableStateFlow(false)
    val hasBackground: StateFlow<Boolean> = _hasBackground.asStateFlow()

    private enum class BgCommand { CAPTURE, CLEAR }

    // Las órdenes de fondo se aplican en el hilo de análisis para no liberar un Mat en uso
    private val bgCommand = AtomicReference<BgCommand?>(null)
    private var background: Mat? = null
    private var released = false

    // Toma el siguiente frame preparado como fondo vacío
    fun captureBackground() = bgCommand.set(BgCommand.CAPTURE)

    fun clearBackground() = bgCommand.set(BgCommand.CLEAR)

    @Synchronized
    override fun analyze(image: ImageProxy) {
        try {
            if (released) return
            val scores = try {
                scoreFrame(image)
            } catch (e: Exception) {
                // Una excepción aquí cerraría la app y borraría las fotos en RAM; el frame cuenta como pose perdida
                Log.w("CamTwin", "frame descartado", e)
                rois.associate { it.id to 0.0 }
            }
            machine.onFrame(scores)
        } finally {
            image.close()
        }
    }

    private fun scoreFrame(image: ImageProxy): Map<Int, Double> {
        val frame = image.toPreparedMat(mirror)
        try {
            applyBackgroundCommand(frame)
            val bg = background
            val cams = rois.map { SilhouetteExtractor.extract(frame, it, params, bg) }
            _outlines.value = cams.map { it?.outline }
            return rois.indices.associate { rois[it].id to PoseComparator.score(reference[it], cams[it]) }
        } finally {
            frame.release()
        }
    }

    // Libera el fondo; llamar al desmontar la pantalla (bloquea como mucho un frame)
    @Synchronized
    fun release() {
        released = true
        setBackground(null)
    }

    private fun applyBackgroundCommand(frame: Mat) {
        // Un cambio de resolución (p. ej. al cambiar de cámara) invalida el fondo
        background?.let { if (it.size() != frame.size()) setBackground(null) }
        when (bgCommand.getAndSet(null)) {
            BgCommand.CAPTURE -> setBackground(frame.clone())
            BgCommand.CLEAR -> setBackground(null)
            null -> Unit
        }
    }

    private fun setBackground(mat: Mat?) {
        background?.release()
        background = mat
        _hasBackground.value = mat != null
    }
}

// Envuelve el búfer RGBA sin copiarlo, recorta al cropRect y devuelve un Mat preparado que el llamador libera
private fun ImageProxy.toPreparedMat(mirror: Boolean): Mat {
    val plane = planes[0]
    val wrapped = Mat(height, width, CvType.CV_8UC4, plane.buffer, plane.rowStride.toLong())
    val crop = cropRect
    val view = if (crop.width() == width && crop.height() == height) wrapped
        else wrapped.submat(Rect(crop.left, crop.top, crop.width(), crop.height()))
    try {
        return SilhouetteExtractor.prepare(view, imageInfo.rotationDegrees, mirror)
    } finally {
        if (view !== wrapped) view.release()
        wrapped.release()
    }
}
