package com.example.camera.hardware

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import android.view.WindowManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.atan2
import kotlin.math.roundToInt

class HorizonSensorMonitor(context: Context) {

    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val windowManager = appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager

    fun rollDegreesFlow(): Flow<Float> = callbackFlow {
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        if (sensorManager == null || sensor == null) {
            trySend(0f)
            awaitClose {}
            return@callbackFlow
        }

        var smoothedRoll = 0f
        val alpha = 0.18f

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val gx = event.values[0]
                val gy = event.values[1]
                val gz = event.values[2]

                // Ignore roll calculation when phone is aimed nearly straight down/up (flat lay)
                val horizMag = kotlin.math.hypot(gx, gy)
                if (horizMag < 2.5f && kotlin.math.abs(gz) > 8.5f) {
                    trySend(0f)
                    return
                }

                @Suppress("DEPRECATION")
                val rotation = windowManager?.defaultDisplay?.rotation ?: Surface.ROTATION_0
                val rawDegrees = when (rotation) {
                    Surface.ROTATION_90 -> Math.toDegrees(atan2(-gy.toDouble(), gx.toDouble())).toFloat()
                    Surface.ROTATION_270 -> Math.toDegrees(atan2(gy.toDouble(), -gx.toDouble())).toFloat()
                    Surface.ROTATION_180 -> Math.toDegrees(atan2(gx.toDouble(), -gy.toDouble())).toFloat()
                    else -> Math.toDegrees(atan2(-gx.toDouble(), gy.toDouble())).toFloat()
                }

                smoothedRoll += alpha * (rawDegrees - smoothedRoll)
                // Quantize gently to 0.5 degree steps to avoid jitter in HUD text
                val quantized = (smoothedRoll * 2f).roundToInt() / 2f
                trySend(quantized)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        awaitClose {
            sensorManager.unregisterListener(listener)
        }
    }
}
