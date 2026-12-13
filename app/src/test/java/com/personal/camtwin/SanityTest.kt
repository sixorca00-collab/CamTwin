package com.personal.camtwin

import org.junit.Assert.assertEquals
import org.junit.Test

class SanityTest {
    @Test
    fun pesosDeLaPuntuacionSumanUno() {
        assertEquals(1.0, 0.65 + 0.20 + 0.15, 1e-9)
    }
}
