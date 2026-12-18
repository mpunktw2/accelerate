package at.wima.accelerate.measurement

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime

class LastMeasurementStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val info = ExportInfo(
        appVersion = "Accelerate 55 (Dev)",
        start = ZonedDateTime.of(2026, 11, 24, 10, 8, 52, 0, ZoneId.of("Europe/Vienna")),
        view = View.BARBELL,
        profileName = "Hanteltraining",
        rateHz = 100,
        rateText = "100 Hz",
        sensorAddress = "E3:17:5F:C3:71:CA",
        bandwidthRegister = 4,
        calibration = null,
        curveLabels = listOf("v", "f", "P"),
        endText = "Stopp",
        weight = Weight(4000),
    )

    private fun rec(n: Int) = Recording(View.BARBELL.curves).apply {
        for (i in 0 until n) add(reading(i * 10_000_000L, ax = i / 10.0), doubleArrayOf(i * 0.5, 9.8, 40.0 * 9.8 * i * 0.5))
    }

    @Test
    fun savedMeasurementIsLoaded() {
        val store = LastMeasurementStore(folder.root)
        val saved = store.save(info, rec(20))
        assertTrue(saved is LastMeasurementStore.SaveResult.Ok)
        assertEquals(store.file.length(), (saved as LastMeasurementStore.SaveResult.Ok).bytes)
        val loaded = store.load()
        assertNull(loaded.tmpLeft)
        val r = loaded.result as LastMeasurementStore.LoadResult.Ok
        assertEquals(20, r.recording.size)
        assertEquals(info, r.info) // no calibration: the data class compares all fields
        assertEquals(saved.bytes, r.bytes.toLong())
        assertFalse(File(folder.root, LastMeasurementStore.TMP_NAME).exists())
    }

    @Test
    fun nothingSavedGivesNone() {
        val loaded = LastMeasurementStore(folder.root).load()
        assertNull(loaded.tmpLeft)
        assertTrue(loaded.result is LastMeasurementStore.LoadResult.None)
    }

    @Test
    fun savingCreatesTheFolder() {
        val store = LastMeasurementStore(File(folder.root, "sub"))
        assertTrue(store.save(info, rec(3)) is LastMeasurementStore.SaveResult.Ok)
    }

    @Test
    fun temporaryFileOfAnInterruptedWriteIsReportedAndDeleted() {
        val tmp = File(folder.root, LastMeasurementStore.TMP_NAME)
        tmp.writeBytes(ByteArray(123))
        val loaded = LastMeasurementStore(folder.root).load()
        val left = loaded.tmpLeft!!
        assertEquals(123L, left.bytes)
        assertTrue(left.deleted)
        assertFalse(tmp.exists())
        assertTrue(loaded.result is LastMeasurementStore.LoadResult.None)
    }

    @Test
    fun unreadableFileIsDeleted() {
        val store = LastMeasurementStore(folder.root)
        store.save(info, rec(20))
        store.file.writeBytes(store.file.readBytes().copyOf(1000.coerceAtMost(store.file.length().toInt() - 1)))
        val r = store.load().result as LastMeasurementStore.LoadResult.Unreadable
        assertTrue(r.deleted)
        assertFalse(store.file.exists())
        assertTrue(store.load().result is LastMeasurementStore.LoadResult.None)
    }

    @Test
    fun deleteRemovesTheFileAndReportsAMissingOne() {
        val store = LastMeasurementStore(folder.root)
        store.save(info, rec(5))
        val first = store.delete() as LastMeasurementStore.DeleteResult.Done
        assertTrue(first.deleted)
        assertTrue(store.delete() is LastMeasurementStore.DeleteResult.NoFile)
    }

    @Test
    fun newSaveReplacesTheOldOne() {
        val store = LastMeasurementStore(folder.root)
        store.save(info, rec(5))
        store.save(info.copy(endText = "getrennt"), rec(9))
        val r = store.load().result as LastMeasurementStore.LoadResult.Ok
        assertEquals(9, r.recording.size)
        assertEquals("getrennt", r.info.endText)
    }
}
