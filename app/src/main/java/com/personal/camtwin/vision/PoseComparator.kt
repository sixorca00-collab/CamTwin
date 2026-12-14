package com.personal.camtwin.vision

import kotlin.math.abs
import kotlin.math.hypot

object PoseComparator {
    const val W_IOU = 0.65
    const val W_ASPECT = 0.20
    const val W_POSITION = 0.15

    // IoU sobre máscaras normalizadas 64x64
    fun iou(a: ByteArray, b: ByteArray): Double {
        require(a.size == b.size)
        var inter = 0
        var union = 0
        for (i in a.indices) {
            val inA = a[i] != 0.toByte()
            val inB = b[i] != 0.toByte()
            if (inA && inB) inter++
            if (inA || inB) union++
        }
        return if (union == 0) 0.0 else inter.toDouble() / union
    }

    fun aspectScore(rRef: Double, rCam: Double): Double =
        if (rRef <= 0.0) 0.0 else 1.0 - minOf(1.0, abs(rRef - rCam) / rRef)

    // d_norm = distancia entre centroides / diagonal del ROI
    fun positionScore(dx: Double, dy: Double, roiWidth: Double, roiHeight: Double): Double {
        val diagonal = hypot(roiWidth, roiHeight)
        if (diagonal <= 0.0) return 0.0
        return maxOf(0.0, 1.0 - 2.0 * hypot(dx, dy) / diagonal)
    }

    fun combine(iou: Double, aspect: Double, position: Double): Double =
        W_IOU * iou + W_ASPECT * aspect + W_POSITION * position

    // Sin silueta en cualquiera de los dos lados la puntuación es 0
    fun score(ref: Silhouette?, cam: Silhouette?): Double {
        if (ref == null || cam == null) return 0.0
        val w = cam.roiWidth.toDouble()
        val h = cam.roiHeight.toDouble()
        return combine(
            iou(ref.mask, cam.mask),
            aspectScore(ref.aspect, cam.aspect),
            positionScore((cam.centroidX - ref.centroidX) * w, (cam.centroidY - ref.centroidY) * h, w, h),
        )
    }
}
