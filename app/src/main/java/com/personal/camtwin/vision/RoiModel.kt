package com.personal.camtwin.vision

import org.opencv.core.Rect
import kotlin.math.roundToInt

data class Roi(val id: Int, val left: Float, val top: Float, val right: Float, val bottom: Float) {
    fun toRect(width: Int, height: Int): Rect {
        val x0 = (minOf(left, right).coerceIn(0f, 1f) * width).roundToInt()
        val y0 = (minOf(top, bottom).coerceIn(0f, 1f) * height).roundToInt()
        val x1 = (maxOf(left, right).coerceIn(0f, 1f) * width).roundToInt()
        val y1 = (maxOf(top, bottom).coerceIn(0f, 1f) * height).roundToInt()
        return Rect(x0, y0, x1 - x0, y1 - y0)
    }
}
