package at.wima.accelerate.measurement

import at.wima.accelerate.sensor.AxisCalibration
import at.wima.accelerate.sensor.Vec3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.time.ZoneId
import java.time.ZonedDateTime

class MeasurementFileTest {

    private val vienna = ZoneId.of("Europe/Vienna")
    private val ms = 1_000_000L

    private val calibration = AxisCalibration(
        Vec3(-0.5212, 0.8532, 0.0196), Vec3(-0.8534, -0.5209, -0.0184), Vec3(-0.0055, -0.0263, 0.9996),
        1.0127, ZonedDateTime.of(2026, 11, 21, 15, 23, 0, 0, vienna).toInstant().toEpochMilli(),
    )

    private fun info(view: View, calibration: AxisCalibration?, bandwidth: Int?, endText: String) = ExportInfo(
        appVersion = "Accelerate 55 (Dev)",
        // with nanoseconds, so the sub-second part must survive as well
        start = ZonedDateTime.of(2026, 11, 24, 10, 8, 52, 123_456_789, vienna),
        view = view,
        profileName = when (view) {
            View.BARBELL -> "Hanteltraining"
            View.JUMP -> "Reaktivsprung"
            else -> "Default"
        },
        rateHz = 200,
        rateText = "200 Hz – nicht bestätigt",
        sensorAddress = "E3:17:5F:C3:71:CA",
        bandwidthRegister = bandwidth,
        calibration = calibration,
        curveLabels = when (view) {
            View.BARBELL -> listOf("Z")
            View.JUMP -> listOf("XYZ", "Z")
            else -> listOf("X", "Y", "Z", "XYZ")
        },
        endText = endText,
    )

    /** Values with irregular digits, bundled arrival times, NaN and −0.0, so nothing is equal by chance. */
    private fun recording(view: View, n: Int): Recording {
        val r = Recording(view.curves)
        for (i in 0 until n) {
            val x = Math.sin(i * 0.37) / 3.0
            val arrival = 1_234_567_890_123L + (i / 4) * 20 * ms + (i % 4) * 17L // bundled by four
            val values = DoubleArray(view.curves.size) { k -> x * (k + 1) + i * 1e-7 }
            if (i == 3) values[0] = Double.NaN
            if (i == 5) values[values.size - 1] = -0.0
            r.add(
                reading(arrival, ax = x, ay = -x / 7, az = 1.0 + x / 11, wx = i * 0.061, wy = -0.183, wz = x * 250,
                    roll = 1.329 + x, pitch = -0.698, yaw = -126.211 + i),
                values,
            )
        }
        return r
    }

    private fun bytes(info: ExportInfo, rec: Recording): ByteArray =
        ByteArrayOutputStream().also { MeasurementFile.write(it, info, rec) }.toByteArray()

    private fun readOk(bytes: ByteArray): MeasurementFile.ReadResult.Ok {
        val r = MeasurementFile.read(bytes)
        if (r is MeasurementFile.ReadResult.Unreadable) fail("unreadable ${r.key}: ${r.detail}")
        return r as MeasurementFile.ReadResult.Ok
    }

    private fun assertUnreadable(expectedKey: String, bytes: ByteArray) {
        when (val r = MeasurementFile.read(bytes)) {
            is MeasurementFile.ReadResult.Ok -> fail("expected $expectedKey, but the file was read")
            is MeasurementFile.ReadResult.Unreadable -> assertEquals(r.detail, expectedKey, r.key)
        }
    }

    private fun assertSameInfo(a: ExportInfo, b: ExportInfo) {
        assertEquals(a.appVersion, b.appVersion)
        assertEquals(a.start, b.start)
        assertEquals(a.view, b.view)
        assertEquals(a.profileName, b.profileName)
        assertEquals(a.rateHz, b.rateHz)
        assertEquals(a.rateText, b.rateText)
        assertEquals(a.sensorAddress, b.sensorAddress)
        assertEquals(a.bandwidthRegister, b.bandwidthRegister)
        assertEquals(a.curveLabels, b.curveLabels)
        assertEquals(a.endText, b.endText)
        val ca = a.calibration
        val cb = b.calibration
        if (ca == null) {
            assertNull(cb)
        } else {
            requireNotNull(cb)
            assertEquals(ca.xAxis, cb.xAxis)
            assertEquals(ca.yAxis, cb.yAxis)
            assertEquals(ca.zAxis, cb.zAxis)
            assertEquals(ca.gravityG.toRawBits(), cb.gravityG.toRawBits())
            assertEquals(ca.calibratedAtMillis, cb.calibratedAtMillis)
        }
    }

    private fun assertSameRecording(a: Recording, b: Recording) {
        assertEquals(a.curves, b.curves)
        assertEquals(a.size, b.size)
        assertEquals(a.rateHz()!!.toRawBits(), b.rateHz()!!.toRawBits())
        assertEquals(a.durationS()!!.toRawBits(), b.durationS()!!.toRawBits())
        for (c in a.curves) {
            assertEquals(a.min(c)!!.toRawBits(), b.min(c)!!.toRawBits())
            assertEquals(a.max(c)!!.toRawBits(), b.max(c)!!.toRawBits())
        }
        for (i in 0 until a.size) {
            assertEquals("arrival $i", a.arrivalNanos(i), b.arrivalNanos(i))
            for (c in a.curves) assertEquals("$c $i", a.value(c, i).toRawBits(), b.value(c, i).toRawBits())
            for (k in 0 until Recording.RAW_COUNT) assertEquals("raw $i $k", a.raw(i, k).toRawBits(), b.raw(i, k).toRawBits())
        }
    }

    private fun csv(info: ExportInfo, rec: Recording) = StringBuilder().also { CsvExport.write(it, info, rec) }.toString()

    // ------------------------------------------------------------------ round trip

    @Test
    fun defaultWithCalibrationIsBitIdenticalAfterReading() {
        val info = info(View.DEFAULT, calibration, bandwidth = 4, endText = "App im Hintergrund")
        val rec = recording(View.DEFAULT, 2500) // grows beyond the initial capacity
        val r = readOk(bytes(info, rec))
        assertSameInfo(info, r.info)
        assertSameRecording(rec, r.recording)
    }

    @Test
    fun barbellWithoutCalibrationAndBandwidthIsBitIdenticalAfterReading() {
        val info = info(View.BARBELL, null, bandwidth = null, endText = "Stopp")
        val rec = recording(View.BARBELL, 300)
        val r = readOk(bytes(info, rec))
        assertSameInfo(info, r.info)
        assertSameRecording(rec, r.recording)
    }

    @Test
    fun jumpIsBitIdenticalAfterReading() {
        val info = info(View.JUMP, null, bandwidth = 0, endText = "Stopp")
        val rec = recording(View.JUMP, 1500)
        val r = readOk(bytes(info, rec))
        assertSameInfo(info, r.info)
        assertSameRecording(rec, r.recording)
    }

    @Test
    fun csvFromTheReadMeasurementEqualsCsvFromTheOriginal() {
        for (view in listOf(View.DEFAULT, View.BARBELL, View.JUMP)) {
            val info = info(view, if (view == View.DEFAULT) calibration else null, 4, "Verbindung verloren")
            val rec = recording(view, 777)
            val r = readOk(bytes(info, rec))
            assertEquals(view.key, csv(info, rec), csv(r.info, r.recording))
        }
    }

    @Test
    fun sizeIsHeadPlusFixedBytesPerSample() {
        val info = info(View.DEFAULT, calibration, 4, "Stopp")
        val a = bytes(info, recording(View.DEFAULT, 10)).size
        val b = bytes(info, recording(View.DEFAULT, 110)).size
        assertEquals(100 * (8 + 4 * 8 + 9 * 4), b - a)
    }

    // ------------------------------------------------------------------ unreadable

    @Test
    fun emptyFileIsUnreadable() {
        assertUnreadable("too_short", ByteArray(0))
    }

    @Test
    fun everyShortenedFileIsUnreadable() {
        val full = bytes(info(View.BARBELL, null, 4, "Stopp"), recording(View.BARBELL, 5))
        for (len in 0 until full.size) {
            val r = MeasurementFile.read(full.copyOf(len))
            assertTrue("length $len of ${full.size} was read", r is MeasurementFile.ReadResult.Unreadable)
        }
    }

    @Test
    fun changedByteIsDetectedByTheChecksum() {
        val full = bytes(info(View.DEFAULT, calibration, 4, "Stopp"), recording(View.DEFAULT, 50))
        for (pos in listOf(8, 100, full.size / 2, full.size - 9)) {
            val broken = full.copyOf()
            broken[pos] = (broken[pos].toInt() xor 0x01).toByte()
            assertUnreadable("crc_mismatch", broken)
        }
    }

    @Test
    fun bytesAfterTheChecksumMakeItUnreadable() {
        val full = bytes(info(View.BARBELL, null, 4, "Stopp"), recording(View.BARBELL, 5))
        assertUnreadable("crc_mismatch", full + byteArrayOf(0))
    }

    @Test
    fun wrongMagicIsUnreadable() {
        val full = bytes(info(View.BARBELL, null, 4, "Stopp"), recording(View.BARBELL, 5))
        full[0] = 'X'.code.toByte()
        assertUnreadable("bad_magic", full)
    }

    @Test
    fun otherVersionIsUnreadable() {
        val full = bytes(info(View.BARBELL, null, 4, "Stopp"), recording(View.BARBELL, 5))
        full[7] = (MeasurementFile.VERSION + 1).toByte() // last byte of the version int
        assertUnreadable("unknown_version", full)
    }

    /** A barbell file with a valid checksum, [labels] and [curveKeys] as given, no samples. */
    private fun barbellFile(labels: List<String>, curveKeys: List<String>): ByteArray {
        val out = ByteArrayOutputStream()
        val crc = java.util.zip.CRC32()
        val d = DataOutputStream(java.util.zip.CheckedOutputStream(out, crc))
        d.writeInt(MeasurementFile.MAGIC)
        d.writeInt(MeasurementFile.VERSION)
        d.writeUTF("Accelerate 55 (Dev)")
        d.writeLong(0L)
        d.writeInt(0)
        d.writeUTF("Europe/Vienna")
        d.writeUTF(View.BARBELL.key)
        d.writeUTF("Hanteltraining")
        d.writeInt(100)
        d.writeUTF("100 Hz")
        d.writeUTF("E3:17:5F:C3:71:CA")
        d.writeBoolean(false)
        d.writeInt(0)
        d.writeBoolean(false)
        d.writeInt(labels.size)
        for (l in labels) d.writeUTF(l)
        d.writeUTF("Stopp")
        d.writeInt(curveKeys.size)
        for (k in curveKeys) d.writeUTF(k)
        d.writeInt(0)
        d.flush()
        DataOutputStream(out).writeLong(crc.value)
        return out.toByteArray()
    }

    @Test
    fun curvesNotMatchingTheViewAreUnreadable() {
        // A valid file (correct checksum) whose view says barbell but whose curve is a default one
        assertUnreadable("curves_mismatch", barbellFile(listOf("Z"), listOf(Curve.AX.key)))
    }

    @Test
    fun barbellFileOfVersion55IsUnreadable() {
        // Story 51, rule 10: before, Hanteltraining had the curves av and ah (labels Z, XY)
        assertUnreadable("labels_mismatch", barbellFile(listOf("Z", "XY"), listOf("av", "ah")))
    }

    @Test(expected = IllegalArgumentException::class)
    fun recordingOfAnotherViewIsNotWritten() {
        MeasurementFile.write(ByteArrayOutputStream(), info(View.BARBELL, null, 4, "Stopp"), recording(View.DEFAULT, 3))
    }
}
