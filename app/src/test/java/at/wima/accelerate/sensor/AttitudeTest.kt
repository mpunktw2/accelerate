package at.wima.accelerate.sensor

import org.junit.Assert.assertEquals
import org.junit.Test

class AttitudeTest {

    private val eps = 1e-9

    private fun assertVec(expected: Vec3, actual: Vec3, tolerance: Double = eps) {
        assertEquals("x", expected.x, actual.x, tolerance)
        assertEquals("y", expected.y, actual.y, tolerance)
        assertEquals("z", expected.z, actual.z, tolerance)
    }

    @Test
    fun flatIsZUp() {
        assertVec(Vec3(0.0, 0.0, 1.0), Attitude.up(0.0, 0.0))
    }

    @Test
    fun upsideDownIsZDown() {
        assertVec(Vec3(0.0, 0.0, -1.0), Attitude.up(180.0, 0.0))
        assertVec(Vec3(0.0, 0.0, -1.0), Attitude.up(-180.0, 0.0))
    }

    @Test
    fun rollNinetyAboutX() {
        // A2: positive roll turns +Y upwards
        assertVec(Vec3(0.0, 1.0, 0.0), Attitude.up(90.0, 0.0))
        assertVec(Vec3(0.0, -1.0, 0.0), Attitude.up(-90.0, 0.0))
    }

    @Test
    fun pitchNinetyAboutY() {
        // A2: positive pitch turns +X downwards
        assertVec(Vec3(-1.0, 0.0, 0.0), Attitude.up(0.0, 90.0))
        assertVec(Vec3(1.0, 0.0, 0.0), Attitude.up(0.0, -90.0))
    }

    @Test
    fun upIsUnitVectorForManyAngles() {
        var roll = -180.0
        while (roll <= 180.0) {
            var pitch = -90.0
            while (pitch <= 90.0) {
                assertEquals("roll=$roll pitch=$pitch", 1.0, Attitude.up(roll, pitch).length, eps)
                pitch += 7.5
            }
            roll += 15.0
        }
    }

    @Test
    fun nearPitchNinetyRollHardlyMatters() {
        for (roll in listOf(-170.0, -45.0, 0.0, 60.0, 179.0)) {
            assertVec(Vec3(-1.0, 0.0, 0.0), Attitude.up(roll, 90.0))
            assertVec(Vec3(1.0, 0.0, 0.0), Attitude.up(roll, -90.0))
            assertVec(Vec3(-1.0, 0.0, 0.0), Attitude.up(roll, 89.9), 2e-3)
        }
    }

    @Test
    fun sensorJumpBeyondNinetyGivesSameUp() {
        // Beyond 90° pitch the sensor reports 180° − θ and roll + 180°: same orientation, same u
        for ((roll, pitch) in listOf(10.0 to 80.0, -30.0 to 85.0, 120.0 to -70.0, 0.0 to 89.0)) {
            val flipped = Attitude.up(roll + 180.0, 180.0 - pitch)
            assertVec(Attitude.up(roll, pitch), flipped)
        }
    }

    @Test
    fun restInSeveralAttitudesGivesZero() {
        for ((roll, pitch) in listOf(0.0 to 0.0, 180.0 to 0.0, 90.0 to 0.0, -90.0 to 0.0, 0.0 to 90.0, 0.0 to -90.0, 33.0 to -20.0)) {
            val u = Attitude.up(roll, pitch)
            val a = u * 1.0 // at rest the sensor reads +1 g along "up" (A4)
            assertEquals("vertical roll=$roll pitch=$pitch", 0.0, Attitude.vertical(a, u), eps)
            assertEquals("horizontal roll=$roll pitch=$pitch", 0.0, Attitude.horizontal(a, u), eps)
        }
    }

    @Test
    fun upwardAccelerationOnlyInVertical() {
        val u = Attitude.up(25.0, -40.0)
        val a = u * 1.5 // 0.5 g upwards on top of gravity
        assertEquals(0.5, Attitude.vertical(a, u), eps)
        assertEquals(0.0, Attitude.horizontal(a, u), eps)
    }

    @Test
    fun sidewaysAccelerationOnlyInHorizontal() {
        val u = Attitude.up(25.0, -40.0)
        val side = (u cross Vec3(1.0, 0.0, 0.0)).let { it / it.length } // perpendicular to u
        val a = u + side * 0.3
        assertEquals(0.0, Attitude.vertical(a, u), eps)
        assertEquals(0.3, Attitude.horizontal(a, u), eps)
    }

    @Test
    fun ofUsesRollAndPitchOfTheReading() {
        // Sensor on its side (+Y up, roll 90°), reading +1 g on Y: at rest
        val r = SensorReading(Sample(0L, 0.0, 1.0, 0.0), 0.0, 0.0, 0.0, 90.0, 0.0, 123.0)
        val (v, h) = Attitude.of(r)
        assertEquals(0.0, v, eps)
        assertEquals(0.0, h, eps)
    }
}
