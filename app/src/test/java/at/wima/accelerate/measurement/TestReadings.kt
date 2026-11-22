package at.wima.accelerate.measurement

import at.wima.accelerate.sensor.Sample
import at.wima.accelerate.sensor.SensorReading

/** A reading that arrived at [arrivalNanos]; all other values default to 0 (tests only). */
fun reading(
    arrivalNanos: Long,
    ax: Double = 0.0,
    ay: Double = 0.0,
    az: Double = 0.0,
    wx: Double = 0.0,
    wy: Double = 0.0,
    wz: Double = 0.0,
    roll: Double = 0.0,
    pitch: Double = 0.0,
    yaw: Double = 0.0,
) = SensorReading(Sample(arrivalNanos, ax, ay, az), wx, wy, wz, roll, pitch, yaw)
