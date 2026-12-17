package com.stormn64.emulator.ui.emulator

import android.app.Activity
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.Surface
import androidx.annotation.RequiresApi
import com.stormn64.emulator.data.N64Prefs
import ru.stormgames.n64.NativeCore
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Manages Depth3D gyro parallax motion sensors and Android PowerManager thermal throttling
 * callbacks on behalf of [EmulatorController].
 */
internal class EmulatorMotionAndThermal(
    private val activity: Activity,
    private val sensorListener: SensorEventListener,
    private val isThermalThrottled: AtomicBoolean,
    private val onThermalChanged: () -> Unit,
) {
    private val sensorManager = activity.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val powerManager = activity.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private var thermalListenerObj: Any? = null

    @Volatile private var activeDepth3dMode = 0
    @Volatile private var depthUsesRotationVector = false
    @Volatile private var hasDepthBaseline = false
    @Volatile private var baseDepthPitch = 0f
    @Volatile private var baseDepthRoll = 0f
    @Volatile private var smoothDepthTiltX = 0f
    @Volatile private var smoothDepthTiltY = 0f

    private val depthRotMatrix = FloatArray(9)
    private val depthRemappedMatrix = FloatArray(9)
    private val depthOrientAngles = FloatArray(3)

    fun onDepthModeChanged(dMode: Int, isActivityResumed: Boolean) {
        if (dMode != NativeCore.DEPTH_3D_GYRO_PARALLAX) {
            smoothDepthTiltX = 0f
            smoothDepthTiltY = 0f
            hasDepthBaseline = false
            runCatching { NativeCore.nativeSetDepth3dTilt(0f, 0f) }
        }
        if (dMode != activeDepth3dMode) {
            activeDepth3dMode = dMode
            if (isActivityResumed) registerMotionSensorsIfNeeded()
        }
    }

    fun registerMotionSensorsIfNeeded() {
        val mgr = sensorManager ?: return
        mgr.unregisterListener(sensorListener)
        depthUsesRotationVector = false
        hasDepthBaseline = false
        smoothDepthTiltX = 0f
        smoothDepthTiltY = 0f
        if (N64Prefs.coreConfigState.value.depth3dMode != NativeCore.DEPTH_3D_GYRO_PARALLAX) return
        val rot = mgr.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: mgr.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (rot != null) {
            depthUsesRotationVector = true
            mgr.registerListener(sensorListener, rot, SensorManager.SENSOR_DELAY_GAME)
        } else {
            mgr.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
                mgr.registerListener(sensorListener, it, SensorManager.SENSOR_DELAY_GAME)
            }
        }
    }

    fun unregisterMotionSensors() {
        sensorManager?.unregisterListener(sensorListener)
    }

    fun onSensorChanged(event: SensorEvent?, nativeHandle: Long) {
        if (event == null || nativeHandle == 0L ||
            N64Prefs.coreConfigState.value.depth3dMode != NativeCore.DEPTH_3D_GYRO_PARALLAX
        ) return
        @Suppress("DEPRECATION")
        val dispRot = activity.windowManager?.defaultDisplay?.rotation ?: Surface.ROTATION_0
        if (event.sensor.type == Sensor.TYPE_GAME_ROTATION_VECTOR || event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
            SensorManager.getRotationMatrixFromVector(depthRotMatrix, event.values)
            val (ax, ay) = when (dispRot) {
                Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
            }
            SensorManager.remapCoordinateSystem(depthRotMatrix, ax, ay, depthRemappedMatrix)
            SensorManager.getOrientation(depthRemappedMatrix, depthOrientAngles)
            updateDepthParallaxTilt(depthOrientAngles[2], depthOrientAngles[1])
        } else if (event.sensor.type == Sensor.TYPE_ACCELEROMETER && !depthUsesRotationVector) {
            val ax = event.values[0] / 9.81f
            val ay = event.values[1] / 9.81f
            val (rx, ry) = when (dispRot) {
                Surface.ROTATION_90 -> -ay to ax
                Surface.ROTATION_180 -> -ax to -ay
                Surface.ROTATION_270 -> ay to -ax
                else -> ax to ay
            }
            updateDepthParallaxTilt(rx.coerceIn(-1f, 1f), ry.coerceIn(-1f, 1f))
        }
    }

    private fun updateDepthParallaxTilt(rawRoll: Float, rawPitch: Float) {
        if (!hasDepthBaseline) {
            baseDepthRoll = rawRoll
            baseDepthPitch = rawPitch
            hasDepthBaseline = true
            return
        }
        smoothDepthTiltX += (((rawRoll - baseDepthRoll) / 0.42f).coerceIn(-1f, 1f) - smoothDepthTiltX) * 0.18f
        smoothDepthTiltY += (((rawPitch - baseDepthPitch) / 0.42f).coerceIn(-1f, 1f) - smoothDepthTiltY) * 0.18f
        NativeCore.nativeSetDepth3dTilt(smoothDepthTiltX.coerceIn(-1f, 1f), smoothDepthTiltY.coerceIn(-1f, 1f))
    }

    fun registerThermal() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) registerThermalListenerApi29()
    }

    fun unregisterThermal() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) unregisterThermalListenerApi29()
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun registerThermalListenerApi29() {
        val pm = powerManager ?: return
        val init = pm.currentThermalStatus >= PowerManager.THERMAL_STATUS_MODERATE
        if (isThermalThrottled.getAndSet(init) != init) onThermalChanged()
        val l = (thermalListenerObj as? PowerManager.OnThermalStatusChangedListener)
            ?: PowerManager.OnThermalStatusChangedListener { s ->
                val t = s >= PowerManager.THERMAL_STATUS_MODERATE
                if (isThermalThrottled.getAndSet(t) != t) mainHandler.post { onThermalChanged() }
            }.also { thermalListenerObj = it }
        runCatching { pm.addThermalStatusListener(l) }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun unregisterThermalListenerApi29() {
        val pm = powerManager ?: return
        (thermalListenerObj as? PowerManager.OnThermalStatusChangedListener)?.let {
            runCatching { pm.removeThermalStatusListener(it) }
        }
    }
}
