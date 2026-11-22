package at.wima.accelerate.sensor

/** 200 Hz: 0x0B in the WitMotion SDK, 0x0A on the BLE 5.0 protocol page; set by the experiment (Story 47). */
const val REGISTER_200_HZ = 0x0B

/**
 * Output rates of the sensor that the app offers (Story 47). [key] is used in logs and preferences, [register] is
 * the value of register RRATE (0x03). Only rates confirmed by the experiment on the S20 are listed (R2).
 */
enum class SampleRate(val key: String, val hz: Int, val register: Int) {
    HZ_10("10", 10, 0x06),
    HZ_20("20", 20, 0x07),
    HZ_50("50", 50, 0x08),
    HZ_100("100", 100, 0x09),
    HZ_200("200", 200, REGISTER_200_HZ),
    ;

    companion object {
        val FIRST_START = HZ_10

        /** Rate with this [key]; null for an unknown key (the caller logs it). */
        fun fromKey(key: String): SampleRate? = entries.firstOrNull { it.key == key }

        /** Rate with this register value; null when no listed rate has it. */
        fun fromRegister(register: Int): SampleRate? = entries.firstOrNull { it.register == register }
    }
}
