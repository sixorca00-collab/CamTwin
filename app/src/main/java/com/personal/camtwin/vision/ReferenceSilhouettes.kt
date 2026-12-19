package com.personal.camtwin.vision

import android.graphics.Bitmap
import org.opencv.android.Utils
import org.opencv.core.Mat

object ReferenceSilhouettes {
    // Bloqueante: llamar fuera del hilo principal; bitmap ya orientado por EXIF y no se recicla aquí
    fun extract(bitmap: Bitmap, rois: List<Roi>, params: SilhouetteParams): List<Silhouette?> {
        val argb = if (bitmap.config == Bitmap.Config.ARGB_8888) bitmap else bitmap.copy(Bitmap.Config.ARGB_8888, false)
        val rgba = Mat()
        try {
            Utils.bitmapToMat(argb, rgba)
            val frame = SilhouetteExtractor.prepare(rgba, 0, false)
            try {
                return rois.map { SilhouetteExtractor.extract(frame, it, params) }
            } finally {
                frame.release()
            }
        } finally {
            rgba.release()
            if (argb !== bitmap) argb.recycle()
        }
    }
}
