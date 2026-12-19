package com.personal.camtwin.vision

import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.abs

// threshold null = Otsu; closeKernel = lado del kernel de cierre en px
data class SilhouetteParams(val threshold: Double? = null, val closeKernel: Int = 5) {
    companion object {
        // Sliders [0,1]: sensibilidad 0.5 = Otsu, resto umbral manual lineal; suavizado 0.5 = kernel 5
        fun fromSliders(sensitivity: Float, smoothing: Float): SilhouetteParams {
            val s = sensitivity.coerceIn(0f, 1f)
            val k = 1 + 2 * Math.round(smoothing.coerceIn(0f, 1f) * 4)
            return SilhouetteParams(if (abs(s - 0.5f) < 0.05f) null else s * 255.0, k)
        }
    }
}

// mask: 64x64 (0/255); centroide normalizado al ROI; outline: x,y intercalados normalizados al frame
class Silhouette(
    val mask: ByteArray,
    val aspect: Double,
    val centroidX: Double,
    val centroidY: Double,
    val roiWidth: Int,
    val roiHeight: Int,
    val outline: FloatArray,
)

object SilhouetteExtractor {
    const val BASE_WIDTH = 320
    const val MASK_SIZE = 64
    private const val MIN_AREA_FRACTION = 0.10

    // Devuelve un Mat nuevo (rotado, espejado y a 320 px de ancho) que el llamador debe liberar
    fun prepare(rgba: Mat, rotationDegrees: Int, mirror: Boolean): Mat {
        val out = Mat()
        try {
            transform(rgba, out, rotationDegrees, mirror)
        } catch (e: Throwable) {
            out.release()
            throw e
        }
        return out
    }

    private fun transform(rgba: Mat, out: Mat, rotationDegrees: Int, mirror: Boolean) {
        when (rotationDegrees) {
            90 -> Core.rotate(rgba, out, Core.ROTATE_90_CLOCKWISE)
            180 -> Core.rotate(rgba, out, Core.ROTATE_180)
            270 -> Core.rotate(rgba, out, Core.ROTATE_90_COUNTERCLOCKWISE)
            else -> rgba.copyTo(out)
        }
        if (mirror) Core.flip(out, out, 1)
        if (out.cols() != BASE_WIDTH) {
            val h = Math.round(out.rows().toDouble() * BASE_WIDTH / out.cols()).toDouble()
            Imgproc.resize(out, out, Size(BASE_WIDTH.toDouble(), h), 0.0, 0.0, Imgproc.INTER_AREA)
        }
    }

    // Polaridad automática: si más de la mitad del marco de 1 px es primer plano, el sujeto es el claro
    fun borderIsForeground(binary: ByteArray, width: Int, height: Int): Boolean {
        require(binary.size == width * height)
        if (width < 2 || height < 2) return false
        var on = 0
        fun at(x: Int, y: Int) { if (binary[y * width + x] != 0.toByte()) on++ }
        for (x in 0 until width) { at(x, 0); at(x, height - 1) }
        for (y in 1 until height - 1) { at(0, y); at(width - 1, y) }
        return on * 2 > 2 * (width + height) - 4
    }

    // frame y background deben venir de prepare(); null si no hay contorno > 10 % del ROI
    fun extract(frame: Mat, roi: Roi, params: SilhouetteParams, background: Mat? = null): Silhouette? {
        val rect = roi.toRect(frame.cols(), frame.rows())
        if (rect.width < 2 || rect.height < 2) return null
        require(background == null || background.size() == frame.size()) { "fondo con tamaño distinto al frame" }

        val mats = mutableListOf<Mat>()
        fun <T : Mat> track(m: T): T = m.also { mats += it }
        try {
            val gray = track(Mat())
            val blurred = track(Mat())
            Imgproc.cvtColor(track(frame.submat(rect)), gray, Imgproc.COLOR_RGBA2GRAY)
            Imgproc.GaussianBlur(gray, blurred, Size(5.0, 5.0), 0.0)

            val binary = track(Mat())
            val otsu = if (params.threshold == null) Imgproc.THRESH_OTSU else 0
            val thresh = params.threshold ?: 0.0
            if (background != null) {
                val bgGray = track(Mat())
                val bgBlurred = track(Mat())
                val diff = track(Mat())
                Imgproc.cvtColor(track(background.submat(rect)), bgGray, Imgproc.COLOR_RGBA2GRAY)
                Imgproc.GaussianBlur(bgGray, bgBlurred, Size(5.0, 5.0), 0.0)
                // Sustracción de fondo
                Core.absdiff(blurred, bgBlurred, diff)
                Imgproc.threshold(diff, binary, thresh, 255.0, Imgproc.THRESH_BINARY or otsu)
            } else {
                // Umbral de Otsu o manual, sujeto oscuro sobre fondo claro
                Imgproc.threshold(blurred, binary, thresh, 255.0, Imgproc.THRESH_BINARY_INV or otsu)
                val pixels = ByteArray(rect.width * rect.height)
                binary.get(0, 0, pixels)
                if (borderIsForeground(pixels, rect.width, rect.height)) Core.bitwise_not(binary, binary)
            }

            // Cierre morfológico para rellenar huecos
            val k = params.closeKernel.coerceAtLeast(1).toDouble()
            val kernel = track(Imgproc.getStructuringElement(Imgproc.MORPH_ELLIPSE, Size(k, k)))
            val clean = track(Mat())
            Imgproc.morphologyEx(binary, clean, Imgproc.MORPH_CLOSE, kernel)

            val contours = mutableListOf<MatOfPoint>()
            Imgproc.findContours(clean, contours, track(Mat()), Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)
            contours.forEach { track(it) }
            val best = contours.maxByOrNull { Imgproc.contourArea(it) } ?: return null
            if (Imgproc.contourArea(best) < MIN_AREA_FRACTION * rect.area()) return null

            // Máscara rellena del contorno dominante, recortada a su bounding box y escalada a 64x64
            val filled = track(Mat.zeros(rect.height, rect.width, CvType.CV_8UC1))
            Imgproc.drawContours(filled, listOf(best), 0, Scalar(255.0), Imgproc.FILLED)
            val box = Imgproc.boundingRect(best)
            val mask64 = track(Mat())
            Imgproc.resize(
                track(filled.submat(box)), mask64,
                Size(MASK_SIZE.toDouble(), MASK_SIZE.toDouble()), 0.0, 0.0, Imgproc.INTER_NEAREST,
            )
            val bytes = ByteArray(MASK_SIZE * MASK_SIZE)
            mask64.get(0, 0, bytes)

            // Centroide por momentos de imagen
            val m = Imgproc.moments(best)
            val cx = if (m.m00 > 0) m.m10 / m.m00 else box.x + box.width / 2.0
            val cy = if (m.m00 > 0) m.m01 / m.m00 else box.y + box.height / 2.0

            val points = best.toArray()
            val outline = FloatArray(points.size * 2)
            points.forEachIndexed { i, p ->
                outline[2 * i] = ((p.x + rect.x) / frame.cols()).toFloat()
                outline[2 * i + 1] = ((p.y + rect.y) / frame.rows()).toFloat()
            }

            return Silhouette(
                mask = bytes,
                aspect = box.width.toDouble() / box.height,
                centroidX = cx / rect.width,
                centroidY = cy / rect.height,
                roiWidth = rect.width,
                roiHeight = rect.height,
                outline = outline,
            )
        } finally {
            mats.forEach { it.release() }
        }
    }
}
