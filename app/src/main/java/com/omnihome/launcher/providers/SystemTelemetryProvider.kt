package com.omnihome.launcher.providers

import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.NotificationManager
import android.app.WallpaperManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.LocationManager
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.CalendarContract
import android.provider.Settings
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import com.omnihome.launcher.data.model.SystemTelemetry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class SystemTelemetryProvider(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _telemetry = MutableStateFlow(SystemTelemetry())
    val telemetry: StateFlow<SystemTelemetry> = _telemetry.asStateFlow()

    private val _wallpaperColors = MutableStateFlow(listOf(0xFF6366F1L, 0xFF22D3EEL, 0xFFFB7185L))
    val wallpaperColors: StateFlow<List<Long>> = _wallpaperColors.asStateFlow()

    private var stepBaseline: Int? = null
    private var torchCameraId: String? = null

    init {
        initTorchCamera()
        registerStepSensor()
        startTicker()
        refreshWeatherAsync()
        refreshWallpaperPalette()
    }

    private fun initTorchCamera() {
        runCatching {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            torchCameraId = cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            cm.registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    if (cameraId == torchCameraId) {
                        _telemetry.update { it.copy(isTorchOn = enabled) }
                    }
                }
            }, null)
        }
    }

    private fun registerStepSensor() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                context.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED
            ) return
            val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
            val stepSensor = sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) ?: return
            sm.registerListener(object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val total = event.values.firstOrNull()?.toInt() ?: return
                    if (stepBaseline == null) stepBaseline = total
                    val sessionSteps = (total - (stepBaseline ?: total)).coerceAtLeast(0)
                    _telemetry.update { it.copy(stepsToday = sessionSteps) }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }, stepSensor, SensorManager.SENSOR_DELAY_UI)
        }
    }

    private fun startTicker() {
        scope.launch {
            val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
            val dateFmt = SimpleDateFormat("EEE, MMM d", Locale.getDefault())
            var tick = 0
            while (true) {
                val now = Date()
                val cal = Calendar.getInstance()
                val batteryInfo = readBattery()
                val btBattery = readBluetoothBattery()
                val ram = readRam()
                val storage = readStorage()
                val brightness = readBrightnessPercent()
                val volume = readVolumePercent()
                val dnd = readDndState()
                val nextEvent = if (tick % 30 == 0) readNextCalendarEvent() else _telemetry.value.nextCalendarEvent

                _telemetry.update { cur ->
                    cur.copy(
                        timeText = timeFmt.format(now),
                        seconds = cal.get(Calendar.SECOND),
                        minutes = cal.get(Calendar.MINUTE),
                        hours = cal.get(Calendar.HOUR_OF_DAY),
                        dateText = dateFmt.format(now),
                        batteryPercent = batteryInfo.first,
                        isCharging = batteryInfo.second,
                        bluetoothDeviceName = btBattery?.first ?: cur.bluetoothDeviceName,
                        bluetoothBatteryPercent = btBattery?.second,
                        ramUsedPercent = ram.first,
                        ramSummary = ram.second,
                        storageUsedPercent = storage.first,
                        storageSummary = storage.second,
                        brightnessPercent = brightness,
                        volumePercent = volume,
                        isDndEnabled = dnd,
                        nextCalendarEvent = nextEvent
                    )
                }
                if (tick % 1800 == 0 && tick > 0) {
                    refreshWeatherAsync()
                }
                tick++
                delay(1000L)
            }
        }
    }

    private fun readBattery(): Pair<Int, Boolean> {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val pct = if (level >= 0 && scale > 0) (level * 100 / scale) else 85
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        return pct to charging
    }

    @SuppressLint("MissingPermission")
    private fun readBluetoothBattery(): Pair<String, Int>? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
            ) return null
            val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return null
            val adapter: BluetoothAdapter = bm.adapter ?: return null
            if (!adapter.isEnabled) return null
            for (device: BluetoothDevice in adapter.bondedDevices) {
                val method = device.javaClass.getMethod("getBatteryLevel")
                val level = (method.invoke(device) as? Int) ?: -1
                if (level in 0..100) {
                    return (device.name ?: "Bluetooth") to level
                }
            }
            null
        }.getOrNull()
    }

    private fun readRam(): Pair<Int, String> {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        val totalGb = info.totalMem / (1024.0 * 1024.0 * 1024.0)
        val usedGb = (info.totalMem - info.availMem) / (1024.0 * 1024.0 * 1024.0)
        val pct = (((info.totalMem - info.availMem).toDouble() / info.totalMem.coerceAtLeast(1L)) * 100).toInt()
        return pct.coerceIn(0, 100) to String.format(Locale.US, "%.1f / %.0f GB", usedGb, totalGb)
    }

    private fun readStorage(): Pair<Int, String> {
        val stat = StatFs(Environment.getDataDirectory().path)
        val total = stat.totalBytes.toDouble()
        val avail = stat.availableBytes.toDouble()
        val used = total - avail
        val pct = ((used / total.coerceAtLeast(1.0)) * 100).toInt()
        val gb = 1024.0 * 1024.0 * 1024.0
        return pct.coerceIn(0, 100) to String.format(Locale.US, "%.0f / %.0f GB", used / gb, total / gb)
    }

    private fun readNextCalendarEvent(): String {
        if (context.checkSelfPermission(Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
            return "Allow Calendar access"
        }
        return runCatching {
            val now = System.currentTimeMillis()
            val cursor = context.contentResolver.query(
                CalendarContract.Events.CONTENT_URI,
                arrayOf(CalendarContract.Events.TITLE, CalendarContract.Events.DTSTART),
                "${CalendarContract.Events.DTSTART} >= ?",
                arrayOf(now.toString()),
                "${CalendarContract.Events.DTSTART} ASC"
            )
            cursor?.use {
                if (it.moveToFirst()) {
                    val title = it.getString(0) ?: "Event"
                    val start = it.getLong(1)
                    val fmt = SimpleDateFormat("EEE h:mm a", Locale.getDefault())
                    "$title • ${fmt.format(Date(start))}"
                } else {
                    "No upcoming events"
                }
            } ?: "No upcoming events"
        }.getOrDefault("No upcoming events")
    }

    fun refreshWeatherAsync() {
        scope.launch(Dispatchers.IO) {
            runCatching {
                val coords = resolveLastLocation() ?: (28.6139 to 77.2090) // Default fallback coordinates
                val urlStr =
                    "https://api.open-meteo.com/v1/forecast?latitude=${coords.first}&longitude=${coords.second}&current=temperature_2m,weather_code&hourly=temperature_2m&forecast_days=1"
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5000
                    readTimeout = 5000
                }
                val body = conn.inputStream.bufferedReader().readText()
                val root = JSONObject(body)
                val current = root.getJSONObject("current")
                val temp = current.getDouble("temperature_2m").toInt()
                val code = current.getInt("weather_code")
                val hourly = root.getJSONObject("hourly")
                val temps = hourly.getJSONArray("temperature_2m")
                val hourSamples = listOf(0, 3, 6, 9, 12).mapIndexed { idx, h ->
                    val label = if (idx == 0) "Now" else "+${h}h"
                    val t = if (h < temps.length()) temps.getDouble(h).toInt() else temp
                    label to t
                }
                _telemetry.update {
                    it.copy(
                        weatherTempC = temp,
                        weatherCondition = weatherCodeLabel(code),
                        weatherHourly = hourSamples
                    )
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun resolveLastLocation(): Pair<Double, Double>? {
        val hasFine = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) return null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val loc = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            ?: lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            ?: return null
        return loc.latitude to loc.longitude
    }

    private fun weatherCodeLabel(code: Int): String = when (code) {
        0 -> "Clear"
        1, 2, 3 -> "Partly Cloudy"
        45, 48 -> "Foggy"
        51, 53, 55, 61, 63, 65 -> "Rain"
        71, 73, 75 -> "Snow"
        95, 96, 99 -> "Thunderstorm"
        else -> "Cloudy"
    }

    fun refreshWallpaperPalette() {
        scope.launch(Dispatchers.IO) {
            runCatching {
                val wm = WallpaperManager.getInstance(context)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    val wc = wm.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
                    if (wc != null) {
                        val list = listOfNotNull(
                            wc.primaryColor.toArgb().toLong() and 0xFFFFFFFFL,
                            wc.secondaryColor?.toArgb()?.toLong()?.and(0xFFFFFFFFL),
                            wc.tertiaryColor?.toArgb()?.toLong()?.and(0xFFFFFFFFL)
                        )
                        if (list.isNotEmpty()) {
                            _wallpaperColors.value = list
                            return@launch
                        }
                    }
                }
                val drawable = wm.drawable
                if (drawable is BitmapDrawable || drawable != null) {
                    val bmp: Bitmap = drawable.toBitmap(128, 128)
                    val palette = Palette.from(bmp).generate()
                    val colors = listOfNotNull(
                        palette.vibrantSwatch?.rgb,
                        palette.lightVibrantSwatch?.rgb,
                        palette.dominantSwatch?.rgb
                    ).map { it.toLong() and 0xFFFFFFFFL }
                    if (colors.isNotEmpty()) {
                        _wallpaperColors.value = colors
                    }
                }
            }
        }
    }

    fun toggleTorch(): Boolean {
        return runCatching {
            val id = torchCameraId ?: return false
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val next = !_telemetry.value.isTorchOn
            cm.setTorchMode(id, next)
            _telemetry.update { it.copy(isTorchOn = next) }
            next
        }.getOrDefault(false)
    }

    private fun readBrightnessPercent(): Int {
        val raw = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        }.getOrDefault(160)
        return ((raw / 255f) * 100f).toInt().coerceIn(5, 100)
    }

    fun setBrightnessPercent(percent: Int) {
        val clamped = percent.coerceIn(5, 100)
        _telemetry.update { it.copy(brightnessPercent = clamped) }
        if (Settings.System.canWrite(context)) {
            runCatching {
                Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                )
                Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS,
                    (clamped * 255 / 100).coerceIn(10, 255)
                )
            }
        }
    }

    private fun readVolumePercent(): Int {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return (cur * 100 / max).coerceIn(0, 100)
    }

    fun setVolumePercent(percent: Int) {
        val clamped = percent.coerceIn(0, 100)
        _telemetry.update { it.copy(volumePercent = clamped) }
        runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            am.setStreamVolume(AudioManager.STREAM_MUSIC, (clamped * max / 100), 0)
        }
    }

    private fun readDndState(): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
    }

    fun toggleDnd() {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!nm.isNotificationPolicyAccessGranted) {
            context.startActivity(
                Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return
        }
        val next = if (_telemetry.value.isDndEnabled) {
            NotificationManager.INTERRUPTION_FILTER_ALL
        } else {
            NotificationManager.INTERRUPTION_FILTER_PRIORITY
        }
        nm.setInterruptionFilter(next)
        _telemetry.update { it.copy(isDndEnabled = next != NotificationManager.INTERRUPTION_FILTER_ALL) }
    }
}
