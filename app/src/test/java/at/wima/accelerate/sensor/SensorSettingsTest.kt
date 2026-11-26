package at.wima.accelerate.sensor

import at.wima.accelerate.measurement.View
import org.junit.Assert.assertEquals
import org.junit.Test

class SensorSettingsTest {

    @Test
    fun jumpHas200HzAndWidestBandwidthWhateverRateIsChosen() {
        for (rate in SampleRate.entries) {
            assertEquals(SensorSettings(SampleRate.HZ_200, 0x00), SensorSettings.of(View.JUMP, rate))
        }
    }

    @Test
    fun otherViewsHaveChosenRateAndFactoryBandwidth() {
        for (view in listOf(View.DEFAULT, View.BARBELL, View.RAW)) {
            assertEquals(SensorSettings(SampleRate.HZ_50, 0x04), SensorSettings.of(view, SampleRate.HZ_50))
        }
    }

    @Test
    fun defaultAndBarbellNeedTheSameSettings() {
        // Switching between them writes nothing (Story 53, plan V2)
        assertEquals(SensorSettings.of(View.DEFAULT, SampleRate.HZ_100), SensorSettings.of(View.BARBELL, SampleRate.HZ_100))
    }
}
