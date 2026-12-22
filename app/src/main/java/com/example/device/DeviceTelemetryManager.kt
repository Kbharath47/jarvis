package com.example.device

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.view.Display
import android.view.Surface
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.atan2
import kotlin.math.sqrt

data class DeviceTelemetry(
    val deviceName: String = "${(Build.MANUFACTURER ?: "ANDROID").uppercase()} ${Build.MODEL ?: "DEVICE"}",
    val isSamsungS23Ultra: Boolean = (Build.MODEL ?: "").contains("S918", ignoreCase = true) ||
        (Build.MODEL ?: "").contains("S23 Ultra", ignoreCase = true),
    val androidVersion: String = "Android ${Build.VERSION.RELEASE ?: "17"} (API ${Build.VERSION.SDK_INT})",
    val batteryPercent: Int = 0,
    val isCharging: Boolean = false,
    val batteryTempC: Float = 0f,
    val batteryVoltageMv: Int = 0,
    val batteryHealth: String = "GOOD",
    val ramUsedGb: Float = 0f,
    val ramTotalGb: Float = 0f,
    val storageUsedGb: Float = 0f,
    val storageTotalGb: Float = 0f,
    val networkStatus: String = "SCANNING",
    val compassHeadingDeg: Float = 0f,
    val pitchDeg: Float = 0f,
    val rollDeg: Float = 0f,
    val accelGForce: Float = 1.0f,
    val ambientLux: Float = 0f,
    val lastPowerEvent: String? = null,
) {
    val ramRatio: Float get() = if (ramTotalGb > 0f) (ramUsedGb / ramTotalGb).coerceIn(0f, 1f) else 0f
    val storageRatio: Float get() = if (storageTotalGb > 0f) (storageUsedGb / storageTotalGb).coerceIn(0f, 1f) else 0f

    fun toContextSummary(): String =
        "Device=$deviceName | Battery=${batteryPercent}% (${if (isCharging) "Charging" else "Discharging"}, ${"%.1f".format(batteryTempC)}°C) | RAM=${"%.1f".format(ramUsedGb)}/${"%.1f".format(ramTotalGb)}GB | Storage=${"%.0f".format(storageUsedGb)}/${"%.0f".format(storageTotalGb)}GB | Net=$networkStatus | Heading=${"%.0f".format(compassHeadingDeg)}° | Light=${"%.0f".format(ambientLux)}lx"
}

class DeviceTelemetryManager(
    private val context: Context,
    private val onPowerStateChanged: (charging: Boolean, batteryPercent: Int) -> Unit,
    private val onMotionSpike: (gForce: Float) -> Unit,
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val displayManager = context.getSystemService(DisplayManager::class.java)
    private val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val _telemetry = MutableStateFlow(DeviceTelemetry())
    val telemetry: StateFlow<DeviceTelemetry> = _telemetry.asStateFlow()

    private val gravityValues = FloatArray(3)
    private val magnetValues = FloatArray(3)
    private val rotationMatrix = FloatArray(9)
    private val remappedMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)
    private var hasGravity = false
    private var hasMagnet = false
    private var lastMotionTriggerMs = 0L
    private var isRegistered = false

    private val powerReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            refreshSystemSnapshot()
            val pct = _telemetry.value.batteryPercent
            when (action) {
                Intent.ACTION_POWER_CONNECTED -> {
                    _telemetry.value = _telemetry.value.copy(isCharging = true, lastPowerEvent = "CHARGER LINKED")
                    onPowerStateChanged(true, pct)
                }
                Intent.ACTION_POWER_DISCONNECTED -> {
                    _telemetry.value = _telemetry.value.copy(isCharging = false, lastPowerEvent = "CHARGER UNLINKED")
                    onPowerStateChanged(false, pct)
                }
                Intent.ACTION_BATTERY_CHANGED -> {
                    updateFromBatteryIntent(intent)
                }
            }
        }
    }

    fun start() {
        refreshSystemSnapshot()
        if (isRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        context.registerReceiver(powerReceiver, filter)

        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
        sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
        sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
        isRegistered = true
    }

    fun stop() {
        if (!isRegistered) return
        try {
            context.unregisterReceiver(powerReceiver)
        } catch (_: Exception) {
        }
        sensorManager?.unregisterListener(this)
        isRegistered = false
    }

    fun refreshSystemSnapshot() {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        if (batteryIntent != null) {
            updateFromBatteryIntent(batteryIntent)
        }

        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)
        val totalRamGb = memInfo.totalMem / (1024f * 1024f * 1024f)
        val availRamGb = memInfo.availMem / (1024f * 1024f * 1024f)
        val usedRamGb = (totalRamGb - availRamGb).coerceAtLeast(0f)

        val statFs = StatFs(Environment.getDataDirectory().path)
        val totalStorageGb = statFs.totalBytes / (1024f * 1024f * 1024f)
        val availStorageGb = statFs.availableBytes / (1024f * 1024f * 1024f)
        val usedStorageGb = (totalStorageGb - availStorageGb).coerceAtLeast(0f)

        val netLabel = readNetworkLabel()

        _telemetry.value = _telemetry.value.copy(
            ramUsedGb = usedRamGb,
            ramTotalGb = totalRamGb,
            storageUsedGb = usedStorageGb,
            storageTotalGb = totalStorageGb,
            networkStatus = netLabel,
        )
    }

    private fun updateFromBatteryIntent(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val pct = if (level >= 0) (level * 100) / scale else 0
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val tempC = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f
        val voltageMv = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
        val health = when (intent.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "OPTIMAL"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "THERMAL"
            BatteryManager.BATTERY_HEALTH_COLD -> "COLD"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "OVER-VOLT"
            BatteryManager.BATTERY_HEALTH_DEAD -> "CRITICAL"
            else -> "NOMINAL"
        }

        _telemetry.value = _telemetry.value.copy(
            batteryPercent = pct,
            isCharging = charging,
            batteryTempC = tempC,
            batteryVoltageMv = voltageMv,
            batteryHealth = health,
        )
    }

    private fun readNetworkLabel(): String {
        val cm = connectivityManager ?: return "OFFLINE"
        val network = cm.activeNetwork ?: return "OFFLINE"
        val caps = cm.getNetworkCapabilities(network) ?: return "OFFLINE"
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "WI-FI"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "5G / CELL"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ETHERNET"
            else -> "LINKED"
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val e = event ?: return
        when (e.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
                System.arraycopy(e.values, 0, gravityValues, 0, 3)
                hasGravity = true
                val x = e.values[0]
                val y = e.values[1]
                val z = e.values[2]
                val gForce = sqrt(x * x + y * y + z * z) / SensorManager.GRAVITY_EARTH
                val pitch = Math.toDegrees(atan2(-x.toDouble(), sqrt((y * y + z * z).toDouble()))).toFloat()
                val roll = Math.toDegrees(atan2(y.toDouble(), z.toDouble())).toFloat()
                _telemetry.value = _telemetry.value.copy(
                    accelGForce = gForce,
                    pitchDeg = pitch,
                    rollDeg = roll,
                )

                val now = System.currentTimeMillis()
                if (gForce > 1.38f && now - lastMotionTriggerMs > 3000L) {
                    lastMotionTriggerMs = now
                    onMotionSpike(gForce)
                }
                updateCompassHeading()
            }
            Sensor.TYPE_MAGNETIC_FIELD -> {
                System.arraycopy(e.values, 0, magnetValues, 0, 3)
                hasMagnet = true
                updateCompassHeading()
            }
            Sensor.TYPE_LIGHT -> {
                _telemetry.value = _telemetry.value.copy(ambientLux = e.values[0].coerceAtLeast(0f))
            }
        }
    }

    private fun updateCompassHeading() {
        if (!hasGravity || !hasMagnet) return
        if (!SensorManager.getRotationMatrix(rotationMatrix, null, gravityValues, magnetValues)) return

        val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
        val (axisX, axisY) = when (rotation) {
            Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
            Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
            Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
            else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
        }

        val mapped = SensorManager.remapCoordinateSystem(rotationMatrix, axisX, axisY, remappedMatrix)
        SensorManager.getOrientation(if (mapped) remappedMatrix else rotationMatrix, orientationAngles)
        val deg = ((Math.toDegrees(orientationAngles[0].toDouble()) + 360.0) % 360.0).toFloat()
        _telemetry.value = _telemetry.value.copy(compassHeadingDeg = deg)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
