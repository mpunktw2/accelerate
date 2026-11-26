package at.wima.accelerate.sensor

import at.wima.accelerate.measurement.View

/**
 * Sensor settings written by the app: output rate (register 0x03) and bandwidth (register 0x1F). Never saved in the
 * sensor; the sensor keeps them until they are overwritten (Story 53, measurement of 26.11.2026). Pure Kotlin.
 */
data class SensorSettings(val rate: SampleRate, val bandwidth: Int) {

    override fun toString(): String = "${rate.hz} Hz, 0x1F=${RateSetup.hex(bandwidth)}"

    companion object {
        /** Reaktivsprung: fixed rate, independent of the choice in "Rohwerte". */
        val JUMP_RATE = SampleRate.HZ_200

        /** Reaktivsprung: widest bandwidth (≈ 256 Hz), landings are not smoothed. */
        const val JUMP_BANDWIDTH = 0x00

        /** All other profiles: the value the sensor had from the factory (≈ 20 Hz), tested with Hanteltraining. */
        const val DEFAULT_BANDWIDTH = 0x04

        /** Settings of [view]; [selectedRate] is the rate chosen in "Rohwerte" (used by all views but Reaktivsprung). */
        fun of(view: View, selectedRate: SampleRate): SensorSettings = when (view) {
            View.JUMP -> SensorSettings(JUMP_RATE, JUMP_BANDWIDTH)
            View.DEFAULT, View.BARBELL, View.RAW -> SensorSettings(selectedRate, DEFAULT_BANDWIDTH)
        }
    }
}
