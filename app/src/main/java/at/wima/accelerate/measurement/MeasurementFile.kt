package at.wima.accelerate.measurement

import at.wima.accelerate.sensor.AxisCalibration
import at.wima.accelerate.sensor.Sample
import at.wima.accelerate.sensor.SensorReading
import at.wima.accelerate.sensor.Vec3
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.IOException
import java.io.OutputStream
import java.time.DateTimeException
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import java.util.zip.CRC32
import java.util.zip.CheckedOutputStream

/**
 * Binary file of the last stopped measurement (Story 62): [ExportInfo] and [Recording] without any loss.
 * Layout (big endian, DataOutputStream): magic "ACLM", version, ExportInfo, curve keys, size, per sample the arrival
 * time, the curve values (raw double bits) and the nine raw values (raw float bits), then CRC32 over all bytes before.
 * Version 2 (Story 72): after the end text the weight (flag + Int in 1/100 kg). Version 1 is still read (no weight);
 * a Hanteltraining file of version 1 does not match the curves v, f, p and is unreadable (decision 8, F2 (a)).
 * The recording is rebuilt with [Recording.add] in the original order, so min/max and the rate are bit-identical.
 * Pure Kotlin.
 */
object MeasurementFile {
    /** "ACLM" */
    const val MAGIC = 0x41434C4D
    const val VERSION = 2

    /** Versions [read] accepts (Story 72, F2 (a)). */
    private val READABLE_VERSIONS = 1..VERSION

    /** Magic, version and CRC: a shorter file cannot be valid. */
    private const val MIN_BYTES = 4 + 4 + 8
    private const val CRC_BYTES = 8

    sealed class ReadResult {
        class Ok(val info: ExportInfo, val recording: Recording) : ReadResult()

        /** [key] for the log (e.g. "crc_mismatch"), [detail] with the values found. */
        class Unreadable(val key: String, val detail: String) : ReadResult()
    }

    /** Writes the whole file to [out] (not closed). The recording must belong to the view of [info]. */
    fun write(out: OutputStream, info: ExportInfo, rec: Recording) {
        require(rec.curves == info.view.curves) { "curves ${rec.curves} do not belong to view ${info.view.key}" }
        val crc = CRC32()
        val d = DataOutputStream(CheckedOutputStream(out, crc))
        d.writeInt(MAGIC)
        d.writeInt(VERSION)

        d.writeUTF(info.appVersion)
        val start = info.start.toInstant()
        d.writeLong(start.epochSecond)
        d.writeInt(start.nano)
        d.writeUTF(info.start.zone.id)
        d.writeUTF(info.view.key)
        d.writeUTF(info.profileName)
        d.writeInt(info.rateHz)
        d.writeUTF(info.rateText)
        d.writeUTF(info.sensorAddress)
        val bandwidth = info.bandwidthRegister
        d.writeBoolean(bandwidth != null)
        d.writeInt(bandwidth ?: 0)
        val c = info.calibration
        d.writeBoolean(c != null)
        if (c != null) {
            for (v in listOf(c.xAxis, c.yAxis, c.zAxis)) {
                d.writeDouble(v.x)
                d.writeDouble(v.y)
                d.writeDouble(v.z)
            }
            d.writeDouble(c.gravityG)
            d.writeLong(c.calibratedAtMillis)
        }
        d.writeInt(info.curveLabels.size)
        for (label in info.curveLabels) d.writeUTF(label)
        d.writeUTF(info.endText)
        val weight = info.weight
        d.writeBoolean(weight != null)
        d.writeInt(weight?.hundredthsKg ?: 0)

        d.writeInt(rec.curves.size)
        for (curve in rec.curves) d.writeUTF(curve.key)
        d.writeInt(rec.size)
        for (i in 0 until rec.size) {
            d.writeLong(rec.arrivalNanos(i))
            for (curve in rec.curves) d.writeLong(java.lang.Double.doubleToRawLongBits(rec.value(curve, i)))
            for (k in 0 until Recording.RAW_COUNT) d.writeInt(java.lang.Float.floatToRawIntBits(rec.raw(i, k).toFloat()))
        }
        d.flush()
        // The checksum itself is not part of the checked bytes
        DataOutputStream(out).apply {
            writeLong(crc.value)
            flush()
        }
    }

    /** Reads a whole file; anything that does not match the layout exactly is [ReadResult.Unreadable]. */
    fun read(bytes: ByteArray): ReadResult {
        if (bytes.size < MIN_BYTES) return unreadable("too_short", "bytes=${bytes.size}")
        val d = DataInputStream(ByteArrayInputStream(bytes, 0, bytes.size - CRC_BYTES))
        return try {
            val magic = d.readInt()
            if (magic != MAGIC) return unreadable("bad_magic", String.format(Locale.ROOT, "found=0x%08X", magic))
            val version = d.readInt()
            if (version !in READABLE_VERSIONS) {
                return unreadable("unknown_version", "found=$version expected=$READABLE_VERSIONS")
            }
            val crc = CRC32().apply { update(bytes, 0, bytes.size - CRC_BYTES) }.value
            val stored = DataInputStream(ByteArrayInputStream(bytes, bytes.size - CRC_BYTES, CRC_BYTES)).readLong()
            if (crc != stored) {
                return unreadable("crc_mismatch", String.format(Locale.ROOT, "stored=%08X computed=%08X", stored, crc))
            }
            readContent(d, version)
        } catch (e: EOFException) {
            unreadable("truncated", "bytes=${bytes.size}")
        } catch (e: IOException) {
            unreadable("corrupt", "${e.javaClass.simpleName}: ${e.message}")
        } catch (e: DateTimeException) {
            unreadable("corrupt", "${e.javaClass.simpleName}: ${e.message}")
        } catch (e: IllegalArgumentException) {
            unreadable("corrupt", "${e.javaClass.simpleName}: ${e.message}")
        }
    }

    /** Everything after magic and version; the CRC is already checked. */
    private fun readContent(d: DataInputStream, version: Int): ReadResult {
        val appVersion = d.readUTF()
        val epochSecond = d.readLong()
        val nano = d.readInt()
        val zone = ZoneId.of(d.readUTF())
        val start = ZonedDateTime.ofInstant(Instant.ofEpochSecond(epochSecond, nano.toLong()), zone)
        val viewKey = d.readUTF()
        val view = View.fromKey(viewKey) ?: return unreadable("unknown_view", "view=$viewKey")
        val profileName = d.readUTF()
        val rateHz = d.readInt()
        val rateText = d.readUTF()
        val sensorAddress = d.readUTF()
        val hasBandwidth = d.readBoolean()
        val bandwidthValue = d.readInt()
        val calibration = if (d.readBoolean()) {
            val axes = List(3) { Vec3(d.readDouble(), d.readDouble(), d.readDouble()) }
            val gravity = d.readDouble()
            AxisCalibration(axes[0], axes[1], axes[2], gravity, d.readLong())
        } else {
            null
        }
        val labelCount = d.readInt()
        if (labelCount != view.curves.size) {
            return unreadable("labels_mismatch", "labels=$labelCount curves=${view.curves.size} view=${view.key}")
        }
        val curveLabels = List(labelCount) { d.readUTF() }
        val endText = d.readUTF()
        var weight: Weight? = null
        if (version >= 2) {
            val hasWeight = d.readBoolean()
            val stored = d.readInt()
            if (hasWeight) {
                weight = Weight.ofStored(stored) ?: return unreadable("bad_weight", "weight_hundredths_kg=$stored")
            }
        }
        if (view == View.BARBELL && weight == null) return unreadable("no_weight", "view=${view.key} version=$version")

        val curveCount = d.readInt()
        if (curveCount != view.curves.size) {
            return unreadable("curves_mismatch", "curves=$curveCount expected=${view.curves.size} view=${view.key}")
        }
        val keys = List(curveCount) { d.readUTF() }
        if (keys != view.curves.map { it.key }) {
            return unreadable("curves_mismatch", "curves=$keys view=${view.key}")
        }
        val size = d.readInt()
        if (size < 2) return unreadable("too_few_samples", "size=$size")
        val perSample = 8L + 8L * curveCount + 4L * Recording.RAW_COUNT
        val remaining = d.available().toLong()
        if (remaining != size * perSample) {
            return unreadable("length_mismatch", "size=$size expected_bytes=${size * perSample} found_bytes=$remaining")
        }

        val rec = Recording(view.curves)
        val raw = DoubleArray(Recording.RAW_COUNT)
        for (i in 0 until size) {
            val arrival = d.readLong()
            val values = DoubleArray(curveCount) { java.lang.Double.longBitsToDouble(d.readLong()) }
            for (k in raw.indices) raw[k] = java.lang.Float.intBitsToFloat(d.readInt()).toDouble()
            val reading = SensorReading(
                Sample(arrival, raw[0], raw[1], raw[2]), raw[3], raw[4], raw[5], raw[6], raw[7], raw[8],
            )
            rec.add(reading, values)
        }
        if (rec.rateHz() == null) return unreadable("no_rate", "size=$size, no time span between the arrivals")

        val info = ExportInfo(
            appVersion = appVersion,
            start = start,
            view = view,
            profileName = profileName,
            rateHz = rateHz,
            rateText = rateText,
            sensorAddress = sensorAddress,
            bandwidthRegister = if (hasBandwidth) bandwidthValue else null,
            calibration = calibration,
            curveLabels = curveLabels,
            endText = endText,
            weight = weight,
        )
        return ReadResult.Ok(info, rec)
    }

    private fun unreadable(key: String, detail: String) = ReadResult.Unreadable(key, detail)
}
