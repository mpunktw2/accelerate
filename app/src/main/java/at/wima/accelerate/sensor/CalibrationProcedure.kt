package at.wima.accelerate.sensor

import at.wima.accelerate.sensor.CalibrationCalculator.ACCEL_WINDOW_S
import at.wima.accelerate.sensor.CalibrationCalculator.MOVEMENT_TIMEOUT_S
import at.wima.accelerate.sensor.CalibrationCalculator.PREPARE_S
import at.wima.accelerate.sensor.CalibrationCalculator.STILL_DURATION_S
import kotlin.math.ceil

/**
 * Guided calibration as a state machine: prepare (samples dropped) → still → movement → finished.
 * Pure Kotlin; time comes from outside (sample timestamps and [onTime]), both on the same clock
 * (elapsedRealtimeNanos in the app). Raw samples of both phases lie on one time axis, one after the other.
 */
class CalibrationProcedure(startNanos: Long) {

    sealed class Step {
        data class Prepare(val secondsLeft: Int) : Step()
        data class Still(val secondsLeft: Int) : Step()
        data class Move(val secondsLeft: Int) : Step()
        data class Finished(val outcome: Outcome) : Step()
    }

    sealed class Outcome {
        class Success(val still: StillEvaluation, val movement: MovementEvaluation) : Outcome() {
            fun calibration(atMillis: Long) = AxisCalibration(
                movement.xAxis!!, movement.yAxis!!, still.gravity!! / still.gravityG, still.gravityG, atMillis,
            )
        }

        class Rejected(val rejection: Rejection) : Outcome()
    }

    private enum class State { PREPARE, STILL, MOVE, FINISHED }

    private val prepareEnd = startNanos + seconds(PREPARE_S)
    private val stillEnd = prepareEnd + seconds(STILL_DURATION_S)
    private val moveTimeout = stillEnd + seconds(MOVEMENT_TIMEOUT_S)

    private var state = State.PREPARE
    private var now = startNanos
    private var droppedPrepare = 0
    private val stillSamples = ArrayList<Sample>()
    private var still: StillEvaluation? = null
    private var moveSampleCount = 0
    private var onsetNanos: Long? = null
    private val windowCandidates = ArrayList<Sample>()
    private var outcome: Outcome? = null
    private val logLines = ArrayList<String>()

    /** Log lines produced since the last call (prefix "CALIB"). */
    fun drainLog(): List<String> {
        val lines = ArrayList(logLines)
        logLines.clear()
        return lines
    }

    fun onTime(nowNanos: Long): Step {
        advance(nowNanos)
        return step()
    }

    fun onSample(s: Sample): Step {
        advance(s.timestampNanos)
        when (state) {
            State.PREPARE -> droppedPrepare++
            State.STILL -> stillSamples += s
            State.MOVE -> {
                moveSampleCount++
                if (onsetNanos == null && CalibrationCalculator.isMovement(still!!.gravity!!, s)) {
                    onsetNanos = s.timestampNanos
                }
                if (onsetNanos != null) windowCandidates += s
            }
            State.FINISHED -> Unit
        }
        return step()
    }

    fun step(): Step = when (state) {
        State.PREPARE -> Step.Prepare(secondsLeft(prepareEnd))
        State.STILL -> Step.Still(secondsLeft(stillEnd))
        State.MOVE -> Step.Move(secondsLeft(moveTimeout))
        State.FINISHED -> Step.Finished(outcome!!)
    }

    private fun advance(t: Long) {
        if (t > now) now = t
        while (true) {
            when (state) {
                State.PREPARE -> {
                    if (now < prepareEnd) return
                    logLines += "CALIB prepare done dropped_samples=$droppedPrepare"
                    state = State.STILL
                }
                State.STILL -> {
                    if (now < stillEnd) return
                    val ev = CalibrationCalculator.evaluateStill(stillSamples)
                    still = ev
                    logLines += "CALIB still ${ev.format()}"
                    val rejection = ev.rejection
                    if (rejection != null) {
                        finish(Outcome.Rejected(rejection))
                        return
                    }
                    state = State.MOVE
                }
                State.MOVE -> {
                    val onset = onsetNanos
                    if (onset == null) {
                        if (now < moveTimeout) return
                        val rejection = CalibrationCalculator.noMovement()
                        logLines += "CALIB move samples=$moveSampleCount onset_s=none result=reject reason=${rejection.key}"
                        finish(Outcome.Rejected(rejection))
                        return
                    }
                    val windowEnd = onset + seconds(ACCEL_WINDOW_S)
                    if (now <= windowEnd) return
                    val window = windowCandidates.filter { it.timestampNanos <= windowEnd }
                    val ev = CalibrationCalculator.evaluateMovement(
                        still!!.gravity!!, (onset - stillEnd) / 1e9, window,
                    )
                    logLines += "CALIB move samples=$moveSampleCount ${ev.format()}"
                    val rejection = ev.rejection
                    finish(if (rejection != null) Outcome.Rejected(rejection) else Outcome.Success(still!!, ev))
                    return
                }
                State.FINISHED -> return
            }
        }
    }

    private fun finish(o: Outcome) {
        outcome = o
        state = State.FINISHED
    }

    private fun secondsLeft(end: Long): Int = maxOf(1, ceil((end - now) / 1e9).toInt())

    private fun seconds(s: Double): Long = (s * 1e9).toLong()
}
