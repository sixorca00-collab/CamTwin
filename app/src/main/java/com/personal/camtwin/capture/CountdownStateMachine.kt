package com.personal.camtwin.capture

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class RoiColor { RED, YELLOW, GREEN }

enum class CountdownPhase { IDLE, COUNTING, GRACE, FIRED }

data class RoiStatus(val id: Int, val percent: Int, val color: RoiColor)

data class CountdownState(
    val phase: CountdownPhase,
    val secondsLeft: Int,
    val rois: List<RoiStatus>,
)

// Al llegar a FIRED se queda ahí hasta reset(): la UI dispara la captura y rearma
class CountdownStateMachine(
    durationSeconds: Int,
    private val clock: () -> Long = { System.nanoTime() / 1_000_000 },
) {
    private var durationMs = validMs(durationSeconds)
    private val buffers = LinkedHashMap<Int, ArrayDeque<Double>>()
    private var consecutive = 0
    private var phase = CountdownPhase.IDLE
    private var elapsedMs = 0L
    private var lastTickMs = 0L
    private var graceStartMs = 0L

    private val _state = MutableStateFlow(CountdownState(CountdownPhase.IDLE, durationSeconds, emptyList()))
    val state: StateFlow<CountdownState> = _state.asStateFlow()

    @Synchronized
    fun setDuration(seconds: Int) {
        durationMs = validMs(seconds)
        reset()
    }

    @Synchronized
    fun reset() {
        buffers.clear()
        restart()
        _state.value = CountdownState(phase, secondsLeft(), emptyList())
    }

    // scores: puntuación cruda del frame por id de ROI
    @Synchronized
    fun onFrame(scores: Map<Int, Double>) {
        if (phase == CountdownPhase.FIRED || scores.isEmpty()) return
        val now = clock()
        buffers.keys.retainAll(scores.keys)
        // Promedio móvil de 3 frames en búfer circular por ROI
        val averages = scores.mapValues { (id, s) ->
            val buf = buffers.getOrPut(id) { ArrayDeque(WINDOW) }
            if (buf.size == WINDOW) buf.removeFirst()
            buf.addLast(s)
            buf.average()
        }
        val allPass = averages.values.all { it >= THRESHOLD }
        val belowFloor = averages.values.any { it < HYSTERESIS_FLOOR }

        when (phase) {
            CountdownPhase.IDLE -> {
                consecutive = if (allPass) consecutive + 1 else 0
                if (consecutive >= MIN_CONSECUTIVE) {
                    phase = CountdownPhase.COUNTING
                    elapsedMs = 0
                }
            }
            CountdownPhase.COUNTING -> when {
                belowFloor -> resetCountdown()
                allPass -> elapsedMs += now - lastTickMs
                else -> {
                    phase = CountdownPhase.GRACE
                    graceStartMs = now
                }
            }
            // Histéresis: gracia de 250 ms con piso 0.75; el tiempo en gracia no cuenta
            CountdownPhase.GRACE -> when {
                belowFloor || now - graceStartMs > GRACE_MS -> resetCountdown()
                allPass -> phase = CountdownPhase.COUNTING
            }
            CountdownPhase.FIRED -> Unit
        }
        lastTickMs = now
        if (phase == CountdownPhase.COUNTING && elapsedMs >= durationMs) phase = CountdownPhase.FIRED

        val active = phase == CountdownPhase.COUNTING || phase == CountdownPhase.GRACE || phase == CountdownPhase.FIRED
        val rois = averages.map { (id, avg) ->
            val color = when {
                avg < THRESHOLD -> RoiColor.RED
                active -> RoiColor.GREEN
                else -> RoiColor.YELLOW
            }
            RoiStatus(id, (avg * 100).toInt().coerceIn(0, 100), color)
        }
        _state.value = CountdownState(phase, secondsLeft(), rois)
    }

    // Reinicio por pérdida de pose: también vacía los búferes para exigir 2 cuadros nuevos
    private fun resetCountdown() {
        buffers.clear()
        restart()
    }

    private fun restart() {
        consecutive = 0
        phase = CountdownPhase.IDLE
        elapsedMs = 0
    }

    private fun secondsLeft(): Int = ((durationMs - elapsedMs + 999) / 1000).toInt().coerceAtLeast(0)

    companion object {
        const val THRESHOLD = 0.80
        const val HYSTERESIS_FLOOR = 0.75
        const val GRACE_MS = 250L
        const val WINDOW = 3
        const val MIN_CONSECUTIVE = 2
        val DURATIONS = setOf(3, 5, 10)

        private fun validMs(seconds: Int): Long {
            require(seconds in DURATIONS) { "duración no soportada: $seconds" }
            return seconds * 1000L
        }
    }
}
