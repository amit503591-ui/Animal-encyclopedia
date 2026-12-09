package com.example.util

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.util.Log
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private const val SENSOR_TAG = "FieldSensors"

data class FieldSensorSnapshot(
    val azimuthDegrees: Float = 0f,
    val cardinalDirection: String = "N",
    val hasCompassSensor: Boolean = false,
    val pressureHpa: Float? = null,
    val pressureBaselineHpa: Float? = null,
    val pressureDeltaHpa: Float = 0f,
    val barometricAltitudeM: Float? = null,
    val stormDropAlert: Boolean = false
)

class FieldSensorsManager(private val context: Context) {

    private val sensorManager: SensorManager? =
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    fun observeFieldSensors(): Flow<FieldSensorSnapshot> = callbackFlow {
        val sm = sensorManager
        if (sm == null) {
            trySend(FieldSensorSnapshot())
            awaitClose { }
            return@callbackFlow
        }

        val rotationSensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelSensor = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magnetSensor = sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        val pressureSensor = sm.getDefaultSensor(Sensor.TYPE_PRESSURE)

        val hasCompass = rotationSensor != null || (accelSensor != null && magnetSensor != null)
        var currentAzimuth = 0f
        var currentPressure: Float? = null
        var baselinePressure: Float? = null

        val accelReading = FloatArray(3)
        val magnetReading = FloatArray(3)
        var hasAccel = false
        var hasMagnet = false
        val rotationMatrix = FloatArray(9)
        val orientationAngles = FloatArray(3)

        fun emitState() {
            val delta = if (currentPressure != null && baselinePressure != null) {
                currentPressure!! - baselinePressure!!
            } else {
                0f
            }
            val baroAlt = currentPressure?.let {
                SensorManager.getAltitude(SensorManager.PRESSURE_STANDARD_ATMOSPHERE, it)
            }
            trySend(
                FieldSensorSnapshot(
                    azimuthDegrees = currentAzimuth,
                    cardinalDirection = azimuthToCardinal(currentAzimuth),
                    hasCompassSensor = hasCompass,
                    pressureHpa = currentPressure,
                    pressureBaselineHpa = baselinePressure,
                    pressureDeltaHpa = delta,
                    barometricAltitudeM = baroAlt,
                    stormDropAlert = delta <= -3.0f
                )
            )
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        SensorManager.getOrientation(rotationMatrix, orientationAngles)
                        val deg = ((Math.toDegrees(orientationAngles[0].toDouble()) + 360.0) % 360.0).toFloat()
                        // Low-pass filter for smooth compass dial
                        currentAzimuth = smoothAngle(currentAzimuth, deg, 0.25f)
                        emitState()
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, accelReading, 0, 3)
                        hasAccel = true
                        if (rotationSensor == null && hasMagnet) {
                            if (SensorManager.getRotationMatrix(rotationMatrix, null, accelReading, magnetReading)) {
                                SensorManager.getOrientation(rotationMatrix, orientationAngles)
                                val deg = ((Math.toDegrees(orientationAngles[0].toDouble()) + 360.0) % 360.0).toFloat()
                                currentAzimuth = smoothAngle(currentAzimuth, deg, 0.25f)
                                emitState()
                            }
                        }
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, magnetReading, 0, 3)
                        hasMagnet = true
                    }
                    Sensor.TYPE_PRESSURE -> {
                        val p = event.values[0]
                        if (baselinePressure == null && p > 300f) {
                            baselinePressure = p
                        }
                        currentPressure = p
                        emitState()
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        if (rotationSensor != null) {
            sm.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
        } else {
            if (accelSensor != null) sm.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_UI)
            if (magnetSensor != null) sm.registerListener(listener, magnetSensor, SensorManager.SENSOR_DELAY_UI)
        }
        if (pressureSensor != null) {
            sm.registerListener(listener, pressureSensor, SensorManager.SENSOR_DELAY_NORMAL)
        }

        emitState()

        awaitClose {
            sm.unregisterListener(listener)
        }
    }

    fun findTorchCameraId(): String? {
        return try {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return null
            cm.cameraIdList.firstOrNull { id ->
                val chars = cm.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facingBack = chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
                hasFlash && facingBack
            } ?: cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (e: Exception) {
            Log.w(SENSOR_TAG, "No camera torch available: ${e.message}")
            null
        }
    }

    fun setTorch(enabled: Boolean): Boolean {
        val camId = findTorchCameraId() ?: return false
        return try {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return false
            cm.setTorchMode(camId, enabled)
            true
        } catch (e: Exception) {
            Log.w(SENSOR_TAG, "Torch toggle failed: ${e.message}")
            false
        }
    }

    suspend fun runMorseSosLoop(onPulseChanged: (Boolean) -> Unit) {
        // Standard Morse SOS: ... --- ...
        val patternMs = listOf(
            // S: 3 dots
            200L to true, 200L to false,
            200L to true, 200L to false,
            200L to true, 500L to false,
            // O: 3 dashes
            600L to true, 200L to false,
            600L to true, 200L to false,
            600L to true, 500L to false,
            // S: 3 dots
            200L to true, 200L to false,
            200L to true, 200L to false,
            200L to true, 1200L to false
        )
        try {
            while (true) {
                for ((dur, isOn) in patternMs) {
                    setTorch(isOn)
                    onPulseChanged(isOn)
                    delay(dur)
                }
            }
        } finally {
            setTorch(false)
            onPulseChanged(false)
        }
    }

    companion object {
        fun smoothAngle(previous: Float, target: Float, alpha: Float): Float {
            var diff = target - previous
            while (diff < -180f) diff += 360f
            while (diff > 180f) diff -= 360f
            return ((previous + alpha * diff) + 360f) % 360f
        }

        fun azimuthToCardinal(deg: Float): String {
            val dirs = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
            val idx = (((deg % 360f) + 360f) % 360f / 45f).roundToInt() % 8
            return dirs[idx]
        }

        fun formatDms(lat: Double, lng: Double): String {
            fun convert(value: Double, pos: Char, neg: Char): String {
                val hemi = if (value >= 0) pos else neg
                val absVal = abs(value)
                val d = floor(absVal).toInt()
                val mFull = (absVal - d) * 60.0
                val m = floor(mFull).toInt()
                val s = (mFull - m) * 60.0
                return String.format(Locale.US, "%d°%02d'%04.1f\"%c", d, m, s, hemi)
            }
            return "${convert(lat, 'N', 'S')}  ${convert(lng, 'E', 'W')}"
        }

        fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val r = 6371000.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
            val c = 2 * atan2(sqrt(a), sqrt(1 - a))
            return r * c
        }
    }
}
