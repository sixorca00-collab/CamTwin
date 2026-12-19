package com.personal.camtwin.vision

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SilhouettePolarityTest {
    private val on = 255.toByte()

    // 4x4: perímetro de 12 px
    private fun grid(vararg onIndices: Int) = ByteArray(16).also { g -> onIndices.forEach { g[it] = on } }

    @Test
    fun sujetoCentradoNoInvierte() = assertFalse(SilhouetteExtractor.borderIsForeground(grid(5, 6, 9, 10), 4, 4))

    @Test
    fun fondoBlancoInvierte() =
        assertTrue(SilhouetteExtractor.borderIsForeground(ByteArray(16) { on }.also { it[5] = 0 }, 4, 4))

    @Test
    fun exactamenteMitadNoInvierte() = assertFalse(SilhouetteExtractor.borderIsForeground(grid(0, 1, 2, 3, 4, 8), 4, 4))

    @Test
    fun masDeMitadInvierte() = assertTrue(SilhouetteExtractor.borderIsForeground(grid(0, 1, 2, 3, 4, 8, 12), 4, 4))

    @Test
    fun interiorNoCuenta() = assertFalse(SilhouetteExtractor.borderIsForeground(grid(5, 6, 9, 10, 0, 1, 2), 4, 4))

    @Test
    fun slidersCentradosSonOtsuYKernel5() {
        val p = SilhouetteParams.fromSliders(0.5f, 0.5f)
        assertNull(p.threshold)
        assertEquals(5, p.closeKernel)
    }

    @Test
    fun slidersExtremos() {
        assertEquals(SilhouetteParams(0.0, 1), SilhouetteParams.fromSliders(0f, 0f))
        assertEquals(SilhouetteParams(255.0, 9), SilhouetteParams.fromSliders(1f, 1f))
    }
}
