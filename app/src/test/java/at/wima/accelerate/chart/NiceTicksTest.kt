package at.wima.accelerate.chart

import org.junit.Assert.assertEquals
import org.junit.Test

class NiceTicksTest {

    private fun assertTicks(expected: List<Double>, actual: List<Double>) {
        assertEquals("count $actual", expected.size, actual.size)
        expected.zip(actual).forEach { (e, a) -> assertEquals(e, a, 1e-9) }
    }

    @Test
    fun zeroToFiveSeconds() {
        assertTicks(listOf(0.0, 1.0, 2.0, 3.0, 4.0, 5.0), NiceTicks.ticks(0.0, 5.0, 6))
        assertEquals(0, NiceTicks.decimals(NiceTicks.step(0.0, 5.0, 6)))
    }

    @Test
    fun minusOneToOneG() {
        assertTicks(listOf(-1.0, -0.5, 0.0, 0.5, 1.0), NiceTicks.ticks(-1.0, 1.0, 6))
        assertEquals(1, NiceTicks.decimals(0.5))
    }

    @Test
    fun smallRangeWhenZoomedIn() {
        assertTicks(listOf(4.9, 4.95, 5.0, 5.05, 5.1), NiceTicks.ticks(4.9, 5.1, 6))
        assertEquals(2, NiceTicks.decimals(0.05))
    }

    @Test
    fun largeRange() {
        assertTicks(listOf(0.0, 50.0, 100.0, 150.0), NiceTicks.ticks(0.0, 180.0, 6))
        assertTicks(listOf(-15.0, -10.0, -5.0, 0.0, 5.0, 10.0, 15.0), NiceTicks.ticks(-16.0, 16.0, 7))
    }

    @Test
    fun zeroIsExactlyZero() {
        val ticks = NiceTicks.ticks(-0.3, 0.3, 6)
        assertEquals(0.0, ticks.first { kotlin.math.abs(it) < 1e-9 }, 0.0)
    }
}
