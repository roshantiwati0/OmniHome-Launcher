package com.omnihome.launcher.providers

import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.media.AudioDeviceInfo
import android.os.Process
import java.net.URLEncoder
import android.app.NotificationManager
import android.app.WallpaperManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.Geocoder
import android.location.LocationManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.CalendarContract
import android.provider.Settings
import android.text.format.DateFormat
import com.omnihome.launcher.data.model.DayForecast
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
    private val prefs = context.getSharedPreferences("omni_telemetry", Context.MODE_PRIVATE)
    private val _telemetry = MutableStateFlow(SystemTelemetry())
    val telemetry: StateFlow<SystemTelemetry> = _telemetry.asStateFlow()

    private val _wallpaperColors = MutableStateFlow(listOf(0xFF6366F1L, 0xFF22D3EEL, 0xFFFB7185L))
    val wallpaperColors: StateFlow<List<Long>> = _wallpaperColors.asStateFlow()

    private var torchCameraId: String? = null
    private var stepListener: SensorEventListener? = null
    private var lastWeatherFetch = 0L

    init {
        initTorchCamera()
        registerStepSensor()
        startTicker()
        refreshWeatherAsync()
        refreshWallpaperPalette()
    }

    /** Call after the user answers a permission dialog so the data sources reconnect. */
    fun onPermissionsChanged() {
        registerStepSensor()
        refreshWeatherAsync(force = true)
        scope.launch { _telemetry.update { it.copy(nextCalendarEvent = readNextCalendarEvent(), calendarPermission = hasCalendar()) } }
    }

    private fun hasCalendar() =
        context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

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
            if (stepListener != null) return
            if (context.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED) return
            val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
            val stepSensor = sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) ?: return
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val total = event.values.firstOrNull()?.toInt() ?: return
                    val today = (System.currentTimeMillis() / 86_400_000L).toInt()
                    var day = prefs.getInt("steps_day", -1)
                    var base = prefs.getInt("steps_base", total)
                    var carry = prefs.getInt("steps_carry", 0)
                    if (day != today) {
                        day = today; base = total; carry = 0
                    } else if (total < base) {
                        // counter restarted after a reboot
                        carry = _telemetry.value.stepsToday
                        base = total
                    }
                    prefs.edit().putInt("steps_day", day).putInt("steps_base", base).putInt("steps_carry", carry).apply()
                    val steps = (carry + (total - base)).coerceAtLeast(0)
                    val dateKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                    prefs.edit().putInt("step_hist_$dateKey", steps).apply()
                    _telemetry.update { it.copy(stepsToday = steps, stepHistory = readStepHistory()) }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }
            sm.registerListener(listener, stepSensor, SensorManager.SENSOR_DELAY_NORMAL)
            stepListener = listener
        }
    }

    private fun startTicker() {
        scope.launch {
            var tick = 0
            while (true) {
                val now = Date()
                val cal = Calendar.getInstance()
                val is24 = DateFormat.is24HourFormat(context)
                val locale = Locale.getDefault()
                val timeText = SimpleDateFormat(if (is24) "HH:mm" else "h:mm", locale).format(now)
                val amPm = if (is24) "" else SimpleDateFormat("a", locale).format(now)
                val battery = readBattery()
                val slow = tick % 10 == 0
                val cur = _telemetry.value

                val bt = if (slow) readBluetoothBattery() else null
                val ram = if (slow) readRam() else (cur.ramUsedPercent to cur.ramSummary)
                val storage = if (tick % 60 == 0) readStorage() else (cur.storageUsedPercent to cur.storageSummary)
                val nextEvent = if (tick % 60 == 0) readNextCalendarEvent() else cur.nextCalendarEvent
                val conn = if (tick % 3 == 0) readConnectivity() else null
                val earphones = if (tick % 3 == 0) readEarphonesConnected() else cur.earphonesConnected
                val stepHist = if (tick % 30 == 0) readStepHistory() else cur.stepHistory
                val screenTime = if (tick % 60 == 0) readAppScreenTimeMs() else cur.appScreenTimeMs

                _telemetry.update { c ->
                    c.copy(
                        timeText = timeText,
                        amPm = amPm,
                        seconds = cal.get(Calendar.SECOND),
                        minutes = cal.get(Calendar.MINUTE),
                        hours = cal.get(Calendar.HOUR_OF_DAY),
                        dateText = SimpleDateFormat("EEE, d MMM", locale).format(now),
                        dayOfWeek = SimpleDateFormat("EEEE", locale).format(now),
                        dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
                        monthName = SimpleDateFormat("MMMM", locale).format(now),
                        batteryPercent = battery.first,
                        isCharging = battery.second,
                        bluetoothDeviceName = if (slow) (bt?.first ?: "") else c.bluetoothDeviceName,
                        bluetoothBatteryPercent = if (slow) bt?.second else c.bluetoothBatteryPercent,
                        ramUsedPercent = ram.first,
                        ramSummary = ram.second,
                        storageUsedPercent = storage.first,
                        storageSummary = storage.second,
                        brightnessPercent = readBrightnessPercent(),
                        volumePercent = readVolumePercent(),
                        isDndEnabled = readDndState(),
                        nextCalendarEvent = nextEvent,
                        calendarPermission = hasCalendar(),
                        wifiOn = conn?.wifi ?: c.wifiOn,
                        bluetoothOn = conn?.bluetooth ?: c.bluetoothOn,
                        mobileDataOn = conn?.mobile ?: c.mobileDataOn,
                        airplaneOn = conn?.airplane ?: c.airplaneOn,
                        networkLabel = conn?.label ?: c.networkLabel,
                        earphonesConnected = earphones,
                        stepHistory = stepHist,
                        appScreenTimeMs = screenTime
                    )
                }
                if (System.currentTimeMillis() - lastWeatherFetch > 30 * 60_000L) refreshWeatherAsync()
                tick++
                delay(1000L)
            }
        }
    }

    private class Conn(val wifi: Boolean, val bluetooth: Boolean, val mobile: Boolean, val airplane: Boolean, val label: String)

    private fun readConnectivity(): Conn {
        val wifi = runCatching {
            (context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager).isWifiEnabled
        }.getOrDefault(false)
        val bt = runCatching {
            (context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter?.isEnabled == true
        }.getOrDefault(false)
        val airplane = runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
        }.getOrDefault(false)
        var mobile = false
        var label = "Offline"
        runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val caps = cm.getNetworkCapabilities(cm.activeNetwork)
            if (caps != null) {
                mobile = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
                label = when {
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                    mobile -> "Mobile data"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                    else -> "Online"
                }
            }
            if (!mobile) {
                mobile = runCatching {
                    Settings.Global.getInt(context.contentResolver, "mobile_data", 0) == 1
                }.getOrDefault(false) && !airplane
            }
        }
        return Conn(wifi, bt, mobile, airplane, label)
    }

    private fun readBattery(): Pair<Int, Boolean> {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val pct = if (level >= 0 && scale > 0) (level * 100 / scale) else 0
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
        val gb = 1024.0 * 1024.0 * 1024.0
        val used = (info.totalMem - info.availMem).toDouble()
        val pct = ((used / info.totalMem.coerceAtLeast(1L)) * 100).toInt()
        return pct.coerceIn(0, 100) to String.format(Locale.US, "%.1f / %.0f GB", used / gb, Math.ceil(info.totalMem / gb))
    }

    private fun readStorage(): Pair<Int, String> {
        val stat = StatFs(Environment.getDataDirectory().path)
        val total = stat.totalBytes.toDouble()
        val used = total - stat.availableBytes.toDouble()
        val pct = ((used / total.coerceAtLeast(1.0)) * 100).toInt()
        val gb = 1000.0 * 1000.0 * 1000.0
        return pct.coerceIn(0, 100) to String.format(Locale.US, "%.0f / %.0f GB", used / gb, total / gb)
    }

    private fun readNextCalendarEvent(): String {
        if (!hasCalendar()) return ""
        return runCatching {
            val now = System.currentTimeMillis()
            val uri = CalendarContract.Instances.CONTENT_URI.buildUpon()
                .appendPath(now.toString())
                .appendPath((now + 7 * 86_400_000L).toString())
                .build()
            val cursor = context.contentResolver.query(
                uri,
                arrayOf(CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN),
                null, null,
                "${CalendarContract.Instances.BEGIN} ASC"
            )
            cursor?.use {
                if (it.moveToFirst()) {
                    val title = it.getString(0) ?: "Event"
                    val fmt = SimpleDateFormat("EEE h:mm a", Locale.getDefault())
                    "$title • ${fmt.format(Date(it.getLong(1)))}"
                } else "No upcoming events"
            } ?: "No upcoming events"
        }.getOrDefault("No upcoming events")
    }

    fun refreshWeatherAsync(force: Boolean = false) {
        val nowMs = System.currentTimeMillis()
        if (!force && nowMs - lastWeatherFetch < 60_000L) return
        lastWeatherFetch = nowMs
        scope.launch(Dispatchers.IO) {
            runCatching {
                val fresh = resolveLastLocation()
                if (fresh != null) {
                    prefs.edit().putFloat("lat", fresh.first.toFloat()).putFloat("lon", fresh.second.toFloat()).apply()
                }
                if (!prefs.contains("lat")) {
                    _telemetry.update { it.copy(weatherLoaded = false) }
                    return@launch
                }
                val lat = prefs.getFloat("lat", 0f).toDouble()
                val lon = prefs.getFloat("lon", 0f).toDouble()
                val urlStr = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                    "&current=temperature_2m,weather_code&hourly=temperature_2m" +
                    "&daily=weather_code,temperature_2m_max,temperature_2m_min&forecast_days=7&timezone=auto"
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000
                    readTimeout = 15000
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val root = JSONObject(body)
                val current = root.getJSONObject("current")
                val temp = Math.round(current.getDouble("temperature_2m")).toInt()
                val code = current.getInt("weather_code")

                val temps = root.getJSONObject("hourly").getJSONArray("temperature_2m")
                val hourNow = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                val hourly = (0..4).map { i ->
                    val idx = hourNow + i * 3
                    val h = idx % 24
                    val label = if (i == 0) "Now" else String.format(Locale.US, "%02d:00", h)
                    val t = if (idx < temps.length()) Math.round(temps.getDouble(idx)).toInt() else temp
                    label to t
                }

                val daily = root.getJSONObject("daily")
                val codes = daily.getJSONArray("weather_code")
                val maxes = daily.getJSONArray("temperature_2m_max")
                val mins = daily.getJSONArray("temperature_2m_min")
                val dayFmt = SimpleDateFormat("EEE", Locale.getDefault())
                val days = (0 until minOf(codes.length(), 7)).map { i ->
                    val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, i) }
                    DayForecast(
                        label = if (i == 0) "Today" else dayFmt.format(c.time),
                        minC = Math.round(mins.getDouble(i)).toInt(),
                        maxC = Math.round(maxes.getDouble(i)).toInt(),
                        code = codes.getInt(i)
                    )
                }

                val place = runCatching {
                    @Suppress("DEPRECATION")
                    Geocoder(context, Locale.getDefault()).getFromLocation(lat, lon, 1)
                        ?.firstOrNull()?.let { it.locality ?: it.subAdminArea ?: it.adminArea }
                }.getOrNull().orEmpty()

                _telemetry.update {
                    it.copy(
                        weatherLoaded = true,
                        weatherTempC = temp,
                        weatherCode = code,
                        weatherCondition = weatherCodeLabel(code),
                        weatherPlace = place,
                        weatherHourly = hourly,
                        weatherDaily = days
                    )
                }
            }.onFailure { lastWeatherFetch = 0L }
        }
    }

    @SuppressLint("MissingPermission")
    private fun resolveLastLocation(): Pair<Double, Double>? {
        val hasFine = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) return null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val loc = runCatching { lm.getProviders(true) }.getOrDefault(emptyList())
            .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
            ?: return null
        return loc.latitude to loc.longitude
    }

    fun refreshWallpaperPalette() {
        scope.launch(Dispatchers.IO) {
            runCatching {
                val wm = WallpaperManager.getInstance(context)
                val wc = wm.getWallpaperColors(WallpaperManager.FLAG_SYSTEM) ?: return@launch
                val list = listOfNotNull(
                    wc.primaryColor.toArgb().toLong() and 0xFFFFFFFFL,
                    wc.secondaryColor?.toArgb()?.toLong()?.and(0xFFFFFFFFL),
                    wc.tertiaryColor?.toArgb()?.toLong()?.and(0xFFFFFFFFL)
                )
                if (list.isNotEmpty()) _wallpaperColors.value = list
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
        }.getOrDefault(128)
        return ((raw / 255f) * 100f).toInt().coerceIn(1, 100)
    }

    fun canWriteSettings(): Boolean = Settings.System.canWrite(context)

    fun setBrightnessPercent(percent: Int) {
        val clamped = percent.coerceIn(1, 100)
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
                    (clamped * 255 / 100).coerceIn(3, 255)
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
            am.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(clamped * max / 100f), 0)
        }
    }

    private fun readDndState(): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
    }

    fun toggleDnd() {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!nm.isNotificationPolicyAccessGranted) {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            return
        }
        val next = if (_telemetry.value.isDndEnabled) {
            NotificationManager.INTERRUPTION_FILTER_ALL
        } else {
            NotificationManager.INTERRUPTION_FILTER_PRIORITY
        }
        runCatching { nm.setInterruptionFilter(next) }
        _telemetry.update { it.copy(isDndEnabled = next != NotificationManager.INTERRUPTION_FILTER_ALL) }
    }

    private fun readEarphonesConnected(): Boolean = runCatching {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { dev ->
            when (dev.type) {
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_BLE_HEADSET,
                AudioDeviceInfo.TYPE_BLE_SPEAKER -> true
                else -> false
            }
        }
    }.getOrDefault(false)

    private fun readStepHistory(): List<Pair<String, Int>> {
        val dayFmt = SimpleDateFormat("EEE", Locale.getDefault())
        val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val out = ArrayList<Pair<String, Int>>(7)
        for (back in 6 downTo 0) {
            val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -back) }
            val dateKey = keyFmt.format(c.time)
            val label = if (back == 0) "Today" else dayFmt.format(c.time)
            val count = if (back == 0) {
                maxOf(prefs.getInt("step_hist_$dateKey", 0), _telemetry.value.stepsToday)
            } else {
                prefs.getInt("step_hist_$dateKey", 0)
            }
            out.add(label to count)
        }
        return out
    }

    fun hasUsageStatsPermission(): Boolean = runCatching {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        mode == AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)

    private fun readAppScreenTimeMs(): Map<String, Long> {
        if (!hasUsageStatsPermission()) return emptyMap()
        return runCatching {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val start = cal.timeInMillis
            val end = System.currentTimeMillis()
            val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end).orEmpty()
            val map = HashMap<String, Long>()
            for (s in stats) {
                val ms = s.totalTimeInForeground
                if (ms > 0L) {
                    map[s.packageName] = (map[s.packageName] ?: 0L) + ms
                }
            }
            map
        }.getOrDefault(emptyMap())
    }

    data class CityWeatherSnapshot(
        val place: String,
        val tempC: Int,
        val code: Int,
        val condition: String,
        val fetchedAtMs: Long
    )

    private val cityWeatherCache = java.util.concurrent.ConcurrentHashMap<String, CityWeatherSnapshot>()

    suspend fun fetchCityWeather(cityQuery: String): CityWeatherSnapshot? {
        val clean = cityQuery.trim()
        if (clean.isEmpty()) return null
        val key = clean.lowercase()
        val cached = cityWeatherCache[key]
        if (cached != null && System.currentTimeMillis() - cached.fetchedAtMs < 20 * 60_000L) {
            return cached
        }
        return kotlinx.coroutines.withContext(Dispatchers.IO) {
            runCatching {
                val encoded = URLEncoder.encode(clean, "UTF-8")
                val geoUrl = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=en&format=json"
                val geoJson = (URL(geoUrl).openConnection() as HttpURLConnection).run {
                    connectTimeout = 10000
                    readTimeout = 10000
                    inputStream.bufferedReader().use { it.readText() }
                }
                val results = JSONObject(geoJson).optJSONArray("results") ?: return@runCatching null
                if (results.length() == 0) return@runCatching null
                val first = results.getJSONObject(0)
                val lat = first.getDouble("latitude")
                val lon = first.getDouble("longitude")
                val placeName = first.optString("name", clean)

                val fUrl = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code&timezone=auto"
                val fJson = (URL(fUrl).openConnection() as HttpURLConnection).run {
                    connectTimeout = 10000
                    readTimeout = 10000
                    inputStream.bufferedReader().use { it.readText() }
                }
                val current = JSONObject(fJson).getJSONObject("current")
                val temp = Math.round(current.getDouble("temperature_2m")).toInt()
                val code = current.getInt("weather_code")
                val snap = CityWeatherSnapshot(
                    place = placeName,
                    tempC = temp,
                    code = code,
                    condition = weatherCodeLabel(code),
                    fetchedAtMs = System.currentTimeMillis()
                )
                cityWeatherCache[key] = snap
                snap
            }.getOrNull()
        }
    }

    companion object {
        fun weatherCodeLabel(code: Int): String = when (code) {
            0 -> "Clear"
            1 -> "Mostly clear"
            2 -> "Partly cloudy"
            3 -> "Cloudy"
            45, 48 -> "Fog"
            51, 53, 55, 56, 57 -> "Drizzle"
            61, 63, 65, 66, 67, 80, 81, 82 -> "Rain"
            71, 73, 75, 77, 85, 86 -> "Snow"
            95, 96, 99 -> "Thunderstorm"
            else -> "Cloudy"
        }
    }
}
