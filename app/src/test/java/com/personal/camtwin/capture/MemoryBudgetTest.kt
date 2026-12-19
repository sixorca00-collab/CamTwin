package com.personal.camtwin.capture

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryBudgetTest {
    private val px = 12_000_000L

    @Test
    fun conMemoriaSobradaPermite() = assertTrue(hasRoomForCapture(px, javaHeapFree = 200_000_000, nativeHeadroom = 500_000_000))

    @Test
    fun nativaJustaNoAlcanza() = assertFalse(hasRoomForCapture(px, 200_000_000, px * 8 - 1))

    @Test
    fun heapJavaJustoNoAlcanza() = assertFalse(hasRoomForCapture(px, px * 2 - 1, 500_000_000))

    @Test
    fun enElLimitePermite() = assertTrue(hasRoomForCapture(px, px * 2, px * 8))
}
