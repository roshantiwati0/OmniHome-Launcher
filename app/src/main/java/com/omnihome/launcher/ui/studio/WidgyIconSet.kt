package com.omnihome.launcher.ui.studio

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.vector.ImageVector
import com.omnihome.launcher.data.model.MediaPlaybackState
import com.omnihome.launcher.data.model.SystemTelemetry

/** Icon names that change with live data instead of showing one fixed picture. */
const val WIDGY_ICON_WEATHER = "live_weather"
const val WIDGY_ICON_PLAY_STATE = "live_play_state"
const val WIDGY_ICON_BATTERY = "live_battery"

/** Live icons first, then the fixed ones. The name is what a design stores. */
val widgyLiveIcons: List<Pair<String, String>> = listOf(
    WIDGY_ICON_WEATHER to "Weather now",
    WIDGY_ICON_PLAY_STATE to "Play or pause",
    WIDGY_ICON_BATTERY to "Battery state"
)

val widgyIcons: List<Pair<String, ImageVector>> = listOf(
    "star" to Icons.Rounded.Star,
    "heart" to Icons.Rounded.Favorite,
    "home" to Icons.Rounded.Home,
    "settings" to Icons.Rounded.Settings,
    "search" to Icons.Rounded.Search,
    "phone" to Icons.Rounded.Phone,
    "email" to Icons.Rounded.Email,
    "camera" to Icons.Rounded.CameraAlt,
    "photo" to Icons.Rounded.Photo,
    "video" to Icons.Rounded.Videocam,
    "mic" to Icons.Rounded.Mic,
    "music" to Icons.Rounded.MusicNote,
    "headphones" to Icons.Rounded.Headphones,
    "play" to Icons.Rounded.PlayArrow,
    "pause" to Icons.Rounded.Pause,
    "next" to Icons.Rounded.SkipNext,
    "previous" to Icons.Rounded.SkipPrevious,
    "sun" to Icons.Rounded.WbSunny,
    "cloud" to Icons.Rounded.Cloud,
    "moon" to Icons.Rounded.NightsStay,
    "rain" to Icons.Rounded.WaterDrop,
    "wind" to Icons.Rounded.Air,
    "thermometer" to Icons.Rounded.Thermostat,
    "bolt" to Icons.Rounded.Bolt,
    "battery" to Icons.Rounded.BatteryFull,
    "charging" to Icons.Rounded.BatteryChargingFull,
    "wifi" to Icons.Rounded.Wifi,
    "bluetooth" to Icons.Rounded.Bluetooth,
    "pin" to Icons.Rounded.LocationOn,
    "map" to Icons.Rounded.Map,
    "globe" to Icons.Rounded.Public,
    "web" to Icons.Rounded.Language,
    "event" to Icons.Rounded.Event,
    "calendar" to Icons.Rounded.CalendarMonth,
    "alarm" to Icons.Rounded.Alarm,
    "clock" to Icons.Rounded.AccessTime,
    "timer" to Icons.Rounded.Timer,
    "fitness" to Icons.Rounded.FitnessCenter,
    "fire" to Icons.Rounded.LocalFireDepartment,
    "memory" to Icons.Rounded.Memory,
    "storage" to Icons.Rounded.Storage,
    "sd_card" to Icons.Rounded.SdStorage,
    "phone_device" to Icons.Rounded.Smartphone,
    "bell" to Icons.Rounded.Notifications,
    "lock" to Icons.Rounded.Lock,
    "person" to Icons.Rounded.Person,
    "work" to Icons.Rounded.Work,
    "school" to Icons.Rounded.School,
    "cart" to Icons.Rounded.ShoppingCart,
    "food" to Icons.Rounded.Restaurant,
    "coffee" to Icons.Rounded.LocalCafe,
    "flight" to Icons.Rounded.Flight,
    "car" to Icons.Rounded.DirectionsCar,
    "share" to Icons.Rounded.Share,
    "check" to Icons.Rounded.Check,
    "close" to Icons.Rounded.Close,
    "plus" to Icons.Rounded.Add,
    "minus" to Icons.Rounded.Remove,
    "bulb" to Icons.Rounded.Lightbulb,
    "torch" to Icons.Rounded.FlashlightOn,
    "palette" to Icons.Rounded.Palette,
    "brush" to Icons.Rounded.Brush,
    "code" to Icons.Rounded.Code,
    "pets" to Icons.Rounded.Pets,
    "cake" to Icons.Rounded.Cake,
    "trophy" to Icons.Rounded.EmojiEvents,
    "game" to Icons.Rounded.SportsEsports,
    "movie" to Icons.Rounded.Movie,
    "book" to Icons.Rounded.Book,
    "money" to Icons.Rounded.AttachMoney
)

private val widgyIconMap: Map<String, ImageVector> = widgyIcons.toMap()

private fun weatherVector(code: Int, night: Boolean): ImageVector = when (code) {
    0, 1 -> if (night) Icons.Rounded.NightsStay else Icons.Rounded.WbSunny
    2, 3, 45, 48 -> Icons.Rounded.Cloud
    51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> Icons.Rounded.WaterDrop
    95, 96, 99 -> Icons.Rounded.Bolt
    else -> Icons.Rounded.Cloud
}

/** The picture for an icon layer; live names follow the real weather, player and battery. */
fun widgyIconFor(name: String, telemetry: SystemTelemetry, media: MediaPlaybackState): ImageVector = when (name) {
    WIDGY_ICON_WEATHER -> weatherVector(telemetry.weatherCode, telemetry.hours < 6 || telemetry.hours >= 19)
    WIDGY_ICON_PLAY_STATE -> if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow
    WIDGY_ICON_BATTERY -> if (telemetry.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryFull
    else -> widgyIconMap[name] ?: Icons.Rounded.Star
}

fun widgyIconTitle(name: String): String =
    widgyLiveIcons.firstOrNull { it.first == name }?.second ?: name.replace('_', ' ')
