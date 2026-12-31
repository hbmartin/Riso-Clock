@file:Suppress("OneTopLevelClassOrObjectPerFile")

package me.haroldmartin.risoclock.settings

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import me.haroldmartin.risoclock.schedule.DEFAULT_SILENCE
import me.haroldmartin.risoclock.schedule.DEFAULT_SNOOZE
import me.haroldmartin.risoclock.schedule.Sound
import kotlin.enums.enumEntries
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

internal enum class ThemeChoice { System, Paper, Ink }

/** The five tools, in the order of their tabs. */
internal enum class Tab { Alarm, Clock, World, Timer, Stopwatch }

/** The pattern along the top of each page. */
internal enum class BandChoice { Dials, Ruler, SunMoon, Daylight, None }

internal enum class FaceChoice { Digits, Dial, Plate, Words }

/** What the device's side buttons do while an alarm or timer rings. */
internal enum class SideButtons { Snooze, Stop, Volume }

internal data class Settings(
    val theme: ThemeChoice = ThemeChoice.System,
    val isHardwarePagingEnabled: Boolean = true,
    val band: BandChoice = BandChoice.Dials,
    val face: FaceChoice = FaceChoice.Digits,
    val tab: Tab = Tab.Clock,
    /** A city's id, or a time zone's for a place that isn't in the list. Set when the app first starts. */
    val home: String? = null,
    /** The city that stands for Here in each time zone where the user chose one. */
    val hereByZone: Map<String, String> = emptyMap(),
    val cities: List<String> = emptyList(),
    val sideButtons: SideButtons = SideButtons.Snooze,
    val silenceMinutes: Int = DEFAULT_SILENCE.toInt(),
    val snoozeMinutes: Int = DEFAULT_SNOOZE,
    val fadeSeconds: Int = 0,
    val timerSound: Sound = Sound.Bundled,
    /** True once the page about permissions has opened by itself. */
    val hasSeenAccess: Boolean = false,
)

// These names and the enum values are on people's devices. Keep them or migrate them.
private val themeKey = stringPreferencesKey("theme")
private val pagingKey = booleanPreferencesKey("hardware_paging")
private val bandKey = stringPreferencesKey("band")
private val faceKey = stringPreferencesKey("face")
private val tabKey = stringPreferencesKey("tab")
private val homeKey = stringPreferencesKey("home")
private val citiesKey = stringPreferencesKey("cities")
private val sideButtonsKey = stringPreferencesKey("side_buttons")
private val silenceKey = intPreferencesKey("silence_minutes")
private val snoozeKey = intPreferencesKey("snooze_minutes")
private val fadeKey = intPreferencesKey("fade_seconds")
private val timerSoundKey = stringPreferencesKey("timer_sound")
private val seenAccessKey = booleanPreferencesKey("seen_access")
private const val HERE_PREFIX = "here:"
private const val SEPARATOR = ","

private inline fun <reified T : Enum<T>> Preferences.choice(key: Preferences.Key<String>, default: T): T =
    enumEntries<T>().find { it.name == this[key] } ?: default

private fun String.toSound(): Sound? = try {
    Json.decodeFromString<Sound>(this)
} catch (_: SerializationException) {
    null
}

internal fun Preferences.toSettings(): Settings {
    val default = Settings()
    val here = asMap().mapNotNull { (key, value) ->
        val zone = key.name.removePrefix(HERE_PREFIX)
        if (zone == key.name) null else zone to value.toString()
    }
    return Settings(
        theme = choice(key = themeKey, default = default.theme),
        isHardwarePagingEnabled = this[pagingKey] ?: default.isHardwarePagingEnabled,
        band = choice(key = bandKey, default = default.band),
        face = choice(key = faceKey, default = default.face),
        tab = choice(key = tabKey, default = default.tab),
        home = this[homeKey],
        hereByZone = here.toMap(),
        cities = this[citiesKey].orEmpty().split(SEPARATOR).filter(String::isNotEmpty),
        sideButtons = choice(key = sideButtonsKey, default = default.sideButtons),
        silenceMinutes = this[silenceKey] ?: default.silenceMinutes,
        snoozeMinutes = this[snoozeKey] ?: default.snoozeMinutes,
        fadeSeconds = this[fadeKey] ?: default.fadeSeconds,
        timerSound = this[timerSoundKey]?.toSound() ?: default.timerSound,
        hasSeenAccess = this[seenAccessKey] ?: default.hasSeenAccess,
    )
}

internal fun MutablePreferences.put(settings: Settings) {
    this[themeKey] = settings.theme.name
    this[pagingKey] = settings.isHardwarePagingEnabled
    this[bandKey] = settings.band.name
    this[faceKey] = settings.face.name
    this[tabKey] = settings.tab.name
    settings.home?.let { this[homeKey] = it }
    settings.hereByZone.forEach { (zone, city) -> this[stringPreferencesKey(HERE_PREFIX + zone)] = city }
    this[citiesKey] = settings.cities.joinToString(SEPARATOR)
    this[sideButtonsKey] = settings.sideButtons.name
    this[silenceKey] = settings.silenceMinutes
    this[snoozeKey] = settings.snoozeMinutes
    this[fadeKey] = settings.fadeSeconds
    this[timerSoundKey] = Json.encodeToString(settings.timerSound)
    this[seenAccessKey] = settings.hasSeenAccess
}
