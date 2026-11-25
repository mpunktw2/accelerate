package at.wima.accelerate.measurement

import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * Keeps the last stopped measurement in one file in [dir] (the app's filesDir, Story 62), format [MeasurementFile].
 * Saving writes a temporary file, syncs it and renames it, so the file is either complete or absent. An unreadable
 * file and a temporary file left by an interrupted write are deleted on [load]. No logging here (the caller logs).
 * Pure Kotlin (java.io only).
 */
class LastMeasurementStore(private val dir: File) {

    val file = File(dir, FILE_NAME)
    private val tmp = File(dir, TMP_NAME)

    sealed class SaveResult {
        class Ok(val bytes: Long, val ms: Long) : SaveResult()
        class Failed(val detail: String) : SaveResult()
    }

    /** A temporary file of an interrupted write was found ([bytes]) and deleted ([deleted]). */
    class TmpLeft(val bytes: Long, val deleted: Boolean)

    sealed class LoadResult {
        object None : LoadResult()
        class Ok(val info: ExportInfo, val recording: Recording, val bytes: Int, val ms: Long) : LoadResult()

        /** The file was not usable ([key], [detail]); [deleted] tells whether it could be removed. */
        class Unreadable(val key: String, val detail: String, val bytes: Long, val deleted: Boolean) : LoadResult()
    }

    class Loaded(val tmpLeft: TmpLeft?, val result: LoadResult)

    sealed class DeleteResult {
        object NoFile : DeleteResult()
        class Done(val deleted: Boolean) : DeleteResult()
    }

    fun save(info: ExportInfo, rec: Recording): SaveResult {
        val t0 = System.nanoTime()
        return try {
            if (!dir.isDirectory && !dir.mkdirs()) return SaveResult.Failed("folder not created: ${dir.path}")
            FileOutputStream(tmp).use { f ->
                val out = BufferedOutputStream(f, BUFFER)
                MeasurementFile.write(out, info, rec)
                out.flush()
                f.fd.sync()
            }
            if (!tmp.renameTo(file)) {
                return SaveResult.Failed("rename ${tmp.name} -> ${file.name} failed, tmp_deleted=${tmp.delete()}")
            }
            SaveResult.Ok(file.length(), msSince(t0))
        } catch (e: IOException) {
            SaveResult.Failed("${e.javaClass.simpleName}: ${e.message}, tmp_deleted=${tmp.delete()}")
        }
    }

    fun load(): Loaded {
        val tmpLeft = if (tmp.exists()) TmpLeft(tmp.length(), tmp.delete()) else null
        if (!file.exists()) return Loaded(tmpLeft, LoadResult.None)
        val t0 = System.nanoTime()
        val bytes = try {
            file.readBytes()
        } catch (e: IOException) {
            val length = file.length()
            val detail = "${e.javaClass.simpleName}: ${e.message}"
            return Loaded(tmpLeft, LoadResult.Unreadable("read_failed", detail, length, file.delete()))
        }
        val result = when (val r = MeasurementFile.read(bytes)) {
            is MeasurementFile.ReadResult.Ok -> LoadResult.Ok(r.info, r.recording, bytes.size, msSince(t0))
            is MeasurementFile.ReadResult.Unreadable ->
                LoadResult.Unreadable(r.key, r.detail, bytes.size.toLong(), file.delete())
        }
        return Loaded(tmpLeft, result)
    }

    fun delete(): DeleteResult = if (file.exists()) DeleteResult.Done(file.delete()) else DeleteResult.NoFile

    private fun msSince(t0: Long) = (System.nanoTime() - t0) / 1_000_000

    companion object {
        const val FILE_NAME = "last_measurement.bin"
        const val TMP_NAME = "last_measurement.tmp"
        const val BUFFER = 64 * 1024
    }
}
