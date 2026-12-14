package com.personal.camtwin.vision

import org.junit.Assert.assertEquals
import org.junit.Test

class PoseComparatorTest {
    private fun silhouette(mask: ByteArray, aspect: Double = 0.5, cx: Double = 0.5, cy: Double = 0.5) =
        Silhouette(mask, aspect, cx, cy, roiWidth = 100, roiHeight = 200, outline = FloatArray(0))

    private val full = ByteArray(64 * 64) { 255.toByte() }
    private val leftHalf = ByteArray(64 * 64) { i -> if (i % 64 < 32) 255.toByte() else 0 }

    @Test
    fun pesosSumanUno() = assertEquals(1.0, PoseComparator.combine(1.0, 1.0, 1.0), 1e-9)

    @Test
    fun siluetasIdenticasPuntuanUno() {
        val s = silhouette(full)
        assertEquals(1.0, PoseComparator.score(s, s), 1e-9)
    }

    @Test
    fun iouMitad() = assertEquals(0.5, PoseComparator.iou(full, leftHalf), 1e-9)

    @Test
    fun iouMascarasVaciasEsCero() = assertEquals(0.0, PoseComparator.iou(ByteArray(4), ByteArray(4)), 0.0)

    @Test
    fun aspecto() {
        assertEquals(1.0, PoseComparator.aspectScore(0.5, 0.5), 1e-9)
        assertEquals(0.8, PoseComparator.aspectScore(0.5, 0.6), 1e-9)
        assertEquals(0.0, PoseComparator.aspectScore(0.5, 1.0), 1e-9)
        assertEquals(0.0, PoseComparator.aspectScore(0.5, 2.0), 1e-9)
    }

    @Test
    fun posicion() {
        assertEquals(1.0, PoseComparator.positionScore(0.0, 0.0, 30.0, 40.0), 1e-9)
        assertEquals(0.6, PoseComparator.positionScore(10.0, 0.0, 30.0, 40.0), 1e-9)
        assertEquals(0.0, PoseComparator.positionScore(15.0, 20.0, 30.0, 40.0), 1e-9)
        assertEquals(0.0, PoseComparator.positionScore(30.0, 40.0, 30.0, 40.0), 1e-9)
    }

    @Test
    fun scoreCompuesto() {
        // dx = 0.5 * 100 px, diagonal ~223.6 -> d_norm ~0.2236
        val ref = silhouette(full)
        val cam = silhouette(leftHalf, aspect = 0.6, cx = 1.0)
        val pos = 1 - 2 * 50.0 / Math.hypot(100.0, 200.0)
        assertEquals(0.65 * 0.5 + 0.20 * 0.8 + 0.15 * pos, PoseComparator.score(ref, cam), 1e-9)
    }

    @Test
    fun sinSiluetaPuntuaCero() = assertEquals(0.0, PoseComparator.score(silhouette(full), null), 0.0)
}
