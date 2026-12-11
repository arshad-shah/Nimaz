package com.arshadshah.nimaz.data.device

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.arshadshah.nimaz.domain.model.CompassAccuracy
import com.arshadshah.nimaz.domain.repository.CompassOrientation
import com.arshadshah.nimaz.domain.repository.CompassSensors
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** Low-pass coefficient for the accelerometer and magnetometer vectors. */
private const val SMOOTHING = 0.97f

/**
 * Smooths [sample] into [filtered] in place.
 *
 * With [seed] the sample is taken at face value. An unseeded filter starts at zero and needs
 * roughly a hundred samples to converge, which is what used to publish `isCompassReady` on the
 * first successful `getRotationMatrix` — the screen said ready and the needle then swept in
 * from a meaningless heading. One sample is a worse estimate than a hundred, but it is an
 * estimate *of the right thing*, which zero is not.
 */
internal fun smoothInto(filtered: FloatArray, sample: FloatArray, seed: Boolean) {
    for (i in filtered.indices) {
        filtered[i] =
            if (seed) sample[i]
            else SMOOTHING * filtered[i] + (1 - SMOOTHING) * sample[i]
    }
}

/**
 * Past this tilt from flat the phone counts as held upright. `cos(45°)`: the share of gravity
 * along the screen's normal below which the top edge is closer to the sky than to the horizon.
 */
private const val UPRIGHT_GRAVITY_SHARE = 0.7071f

/**
 * Where the phone is pointing, in degrees from magnetic north, `[0, 360)`.
 *
 * `getOrientation`'s azimuth is the direction of the phone's **top edge**. Flat on a table that
 * is the right answer. Held upright — as the AR qibla asks — the top edge points at the sky, its
 * horizontal part is only the few degrees of tilt in the reader's hand, and tipping the top a
 * little towards them flipped the heading by 180° (P11). Upright, the axes are remapped so the
 * heading is where the **back camera** looks, which is also where the top edge pointed just
 * before the phone was raised, so the two agree across the switch.
 *
 * [flatAzimuthRadians] is `getOrientation`'s own azimuth for [rotation], passed in rather than
 * recomputed.
 */
internal fun headingDegrees(
    rotation: FloatArray,
    gravity: FloatArray,
    flatAzimuthRadians: Float,
): Float {
    val norm = kotlin.math.sqrt(gravity[0] * gravity[0] + gravity[1] * gravity[1] + gravity[2] * gravity[2])
    val upright = norm > 0f && kotlin.math.abs(gravity[2]) / norm < UPRIGHT_GRAVITY_SHARE
    val radians = if (upright) {
        val remapped = FloatArray(9)
        SensorManager.remapCoordinateSystem(
            rotation, SensorManager.AXIS_X, SensorManager.AXIS_Z, remapped,
        )
        val orientation = FloatArray(3)
        SensorManager.getOrientation(remapped, orientation)
        orientation[0]
    } else {
        flatAzimuthRadians
    }
    return (Math.toDegrees(radians.toDouble()).toFloat() + 360) % 360
}

@Singleton
class AndroidCompassSensors @Inject constructor(
    @ApplicationContext private val context: Context
) : CompassSensors {

    private val sensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private val accelerometer: Sensor?
        get() = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val magnetometer: Sensor?
        get() = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

    override val isAvailable: Boolean
        get() = accelerometer != null && magnetometer != null

    override fun orientation(): Flow<CompassOrientation> = callbackFlow {
        val gravity = FloatArray(3)
        val geomagnetic = FloatArray(3)
        var hasGravity = false
        var hasMagnetic = false
        var accuracy = CompassAccuracy.UNRELIABLE

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ACCELEROMETER -> {
                        smoothInto(gravity, event.values, seed = !hasGravity)
                        hasGravity = true
                    }

                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        smoothInto(geomagnetic, event.values, seed = !hasMagnetic)
                        hasMagnetic = true
                    }
                }
                if (!hasGravity || !hasMagnetic) return

                val rotation = FloatArray(9)
                val inclination = FloatArray(9)
                if (!SensorManager.getRotationMatrix(rotation, inclination, gravity, geomagnetic)) {
                    return
                }
                val orientation = FloatArray(3)
                SensorManager.getOrientation(rotation, orientation)
                trySend(
                    CompassOrientation(
                        azimuthDegrees = headingDegrees(rotation, gravity, orientation[0]),
                        pitchDegrees = Math.toDegrees(orientation[1].toDouble()).toFloat(),
                        rollDegrees = Math.toDegrees(orientation[2].toDouble()).toFloat(),
                        accuracy = accuracy,
                    )
                )
            }

            override fun onAccuracyChanged(sensor: Sensor, value: Int) {
                if (sensor.type != Sensor.TYPE_MAGNETIC_FIELD) return
                accuracy = when (value) {
                    SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> CompassAccuracy.HIGH
                    SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> CompassAccuracy.MEDIUM
                    SensorManager.SENSOR_STATUS_ACCURACY_LOW -> CompassAccuracy.LOW
                    else -> CompassAccuracy.UNRELIABLE
                }
            }
        }

        accelerometer?.let {
            sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME)
        }
        magnetometer?.let {
            sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME)
        }

        // The listener's lifetime is the collection's. Cancelling the collect unregisters,
        // which is what the ViewModel's onCleared() used to have to remember to do.
        awaitClose { sensorManager.unregisterListener(listener) }
    }
}
