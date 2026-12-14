package com.personal.camtwin.capture

import org.junit.Assert.assertEquals
import org.junit.Test

class CountdownStateMachineTest {
    private var now = 0L
    private val sm = CountdownStateMachine(3) { now }

    private fun frame(vararg scores: Double, dtMs: Long = 100) {
        now += dtMs
        sm.onFrame(scores.withIndex().associate { it.index to it.value })
    }

    private val phase get() = sm.state.value.phase

    private fun startCounting() {
        frame(0.9)
        frame(0.9)
        assertEquals(CountdownPhase.COUNTING, phase)
    }

    @Test
    fun unCuadroNoArrancaDosSi() {
        frame(0.9)
        assertEquals(CountdownPhase.IDLE, phase)
        assertEquals(RoiColor.YELLOW, sm.state.value.rois[0].color)
        frame(0.9)
        assertEquals(CountdownPhase.COUNTING, phase)
        assertEquals(RoiColor.GREEN, sm.state.value.rois[0].color)
        assertEquals(3, sm.state.value.secondsLeft)
    }

    @Test
    fun cuadroBajoRompeLaRachaInicial() {
        frame(0.9)
        frame(0.5)
        frame(0.9)
        assertEquals(CountdownPhase.IDLE, phase)
    }

    @Test
    fun graciaQueSalva() {
        startCounting()
        frame(0.9, dtMs = 1000)
        // Promedio (0.9+0.9+0.6)/3 = 0.80 -> sigue; con 0.57 baja a 0.79 -> gracia
        frame(0.57)
        assertEquals(CountdownPhase.GRACE, phase)
        assertEquals(RoiColor.RED, sm.state.value.rois[0].color)
        frame(0.95, dtMs = 150)
        assertEquals(CountdownPhase.COUNTING, phase)
        assertEquals(2, sm.state.value.secondsLeft)
    }

    @Test
    fun graciaQueVence() {
        startCounting()
        frame(0.57)
        assertEquals(CountdownPhase.GRACE, phase)
        frame(0.95, dtMs = 251)
        assertEquals(CountdownPhase.IDLE, phase)
        assertEquals(3, sm.state.value.secondsLeft)
    }

    @Test
    fun caidaBajoPisoReiniciaAlInstante() {
        startCounting()
        frame(0.9, dtMs = 1500)
        frame(0.3, dtMs = 10)
        assertEquals(CountdownPhase.IDLE, phase)
        assertEquals(3, sm.state.value.secondsLeft)
        // Búfer limpio: hacen falta otros 2 cuadros
        frame(0.9)
        assertEquals(CountdownPhase.IDLE, phase)
        frame(0.9)
        assertEquals(CountdownPhase.COUNTING, phase)
    }

    @Test
    fun multiRoiUnoFallaNoArranca() {
        frame(0.9, 0.7)
        frame(0.9, 0.7)
        assertEquals(CountdownPhase.IDLE, phase)
        val rois = sm.state.value.rois
        assertEquals(RoiColor.YELLOW, rois[0].color)
        assertEquals(RoiColor.RED, rois[1].color)
        assertEquals(70, rois[1].percent)
    }

    @Test
    fun multiRoiUnoCaeDuranteConteo() {
        frame(0.9, 0.9)
        frame(0.9, 0.9)
        assertEquals(CountdownPhase.COUNTING, phase)
        frame(0.9, 0.1)
        assertEquals(CountdownPhase.IDLE, phase)
    }

    @Test
    fun disparaAlLlegarACeroYEsperaReset() {
        startCounting()
        frame(0.9, dtMs = 1000)
        frame(0.9, dtMs = 1000)
        assertEquals(1, sm.state.value.secondsLeft)
        frame(0.9, dtMs = 1000)
        assertEquals(CountdownPhase.FIRED, phase)
        assertEquals(0, sm.state.value.secondsLeft)
        frame(0.1)
        assertEquals(CountdownPhase.FIRED, phase)
        sm.reset()
        assertEquals(CountdownPhase.IDLE, phase)
        assertEquals(3, sm.state.value.secondsLeft)
    }

    @Test(expected = IllegalArgumentException::class)
    fun duracionInvalida() {
        CountdownStateMachine(4)
    }
}
