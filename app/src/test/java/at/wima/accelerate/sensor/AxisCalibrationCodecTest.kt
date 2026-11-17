package at.wima.accelerate.sensor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

class AxisCalibrationCodecTest {

    private val r = 1 / sqrt(2.0)

    /** Sensor rotated 45° about z: X' = (r, r, 0), Y' = (−r, r, 0), Z' = (0, 0, 1). */
    private val valid = AxisCalibration(
        Vec3(r, r, 0.0), Vec3(-r, r, 0.0), Vec3(0.0, 0.0, 1.0), 0.987654321, 1_763_370_000_000L,
    )

    private fun line(vararg fields: Any) = fields.joinToString(";")

    private fun errorKey(text: String): String {
        val result = AxisCalibration.decode(text)
        assertTrue("expected error for $text", result is AxisCalibration.DecodeResult.Error)
        return (result as AxisCalibration.DecodeResult.Error).invalid.key
    }

    @Test
    fun encodeDecodeRoundTrip() {
        val text = valid.encode()
        assertTrue(text, text.startsWith("1;"))
        val result = AxisCalibration.decode(text)
        assertTrue(result is AxisCalibration.DecodeResult.Ok)
        val c = (result as AxisCalibration.DecodeResult.Ok).calibration
        assertEquals(valid.xAxis, c.xAxis)
        assertEquals(valid.yAxis, c.yAxis)
        assertEquals(valid.zAxis, c.zAxis)
        assertEquals(valid.gravityG, c.gravityG, 0.0)
        assertEquals(valid.calibratedAtMillis, c.calibratedAtMillis)
    }

    @Test
    fun invalidEntriesAreRecognizedWithReason() {
        assertEquals("bad_version", errorKey(valid.encode().replaceFirst("1;", "2;")))
        assertEquals("bad_field_count", errorKey(line(1, 1, 0, 0, 0, 1, 0, 0, 0, 1, 1.0)))
        assertEquals("bad_number", errorKey(line(1, "abc", 0, 0, 0, 1, 0, 0, 0, 1, 1.0, 5)))
        assertEquals("bad_number", errorKey(line(1, "NaN", 0, 0, 0, 1, 0, 0, 0, 1, 1.0, 5)))
        assertEquals("bad_time", errorKey(line(1, 1, 0, 0, 0, 1, 0, 0, 0, 1, 1.0, "x")))
        assertEquals("axis_not_unit", errorKey(line(1, 2, 0, 0, 0, 1, 0, 0, 0, 1, 1.0, 5)))
        assertEquals("axes_not_orthogonal", errorKey(line(1, 1, 0, 0, r, r, 0, 0, 0, 1, 1.0, 5)))
        assertEquals("not_right_handed", errorKey(line(1, 1, 0, 0, 0, -1, 0, 0, 0, 1, 1.0, 5)))
        assertEquals("gravity_out_of_range", errorKey(line(1, 1, 0, 0, 0, 1, 0, 0, 0, 1, 1.5, 5)))
        assertEquals("bad_time", errorKey(line(1, 1, 0, 0, 0, 1, 0, 0, 0, 1, 1.0, 0)))
        assertEquals("bad_version", errorKey(""))
    }

    @Test
    fun validFlatLineIsAccepted() {
        assertTrue(AxisCalibration.decode(line(1, 1, 0, 0, 0, 1, 0, 0, 0, 1, 1.0, 5)) is AxisCalibration.DecodeResult.Ok)
    }
}
