package me.haroldmartin.risoclock.world

import android.content.res.Resources
import android.icu.text.TimeZoneNames
import android.icu.util.TimeZone
import me.haroldmartin.risoclock.R
import java.time.ZoneId
import java.util.Locale

/**
 * A place with a clock. [place] is null only for a time zone that belongs to no location, such as UTC. [isMain] marks
 * the city that stands for its time zone.
 */
internal data class City(
    val id: String,
    val name: String,
    val zoneId: String,
    val place: Place?,
    val isMain: Boolean = false,
) {
    val zone: ZoneId = ZoneId.of(zoneId)
}

internal fun City.inZone(device: ZoneId): Boolean = device == zone ||
    TimeZone.getCanonicalID(device.id)?.let { it == TimeZone.getCanonicalID(zoneId) } == true

/** The cities the user can choose from, in the list's own order. */
internal class Cities(val all: List<City>, private val zones: Map<String, Place>, private val locale: Locale) {
    private val byId = all.associateBy(City::id)
    private val main = all.filter(City::isMain)

    fun find(id: String?): City? = byId[id]

    /** Even a zone with no named city, such as UTC, has a choice for Here. */
    fun choicesForHere(zone: ZoneId): List<City> = all.filter { it.inZone(zone) }.ifEmpty { listOf(mainOf(zone)) }

    /**
     * The city that stands for a time zone: the one the zone is named after when the list has it, otherwise a city made
     * from the zone's own name.
     */
    fun mainOf(zone: ZoneId): City {
        val canonical = TimeZone.getCanonicalID(zone.id)
        return main.find { it.zoneId == zone.id }
            ?: main.find { TimeZone.getCanonicalID(it.zoneId) == canonical }
            ?: City(id = zone.id, name = nameOf(zone), zoneId = zone.id, place = zones[zone.id] ?: zones[canonical])
    }

    /** Reads a saved choice, which is a city's id or a time zone's. */
    fun resolve(saved: String): City? = find(saved) ?: saved.takeIf { it in ZoneId.getAvailableZoneIds() }
        ?.let { mainOf(ZoneId.of(it)) }

    private fun nameOf(zone: ZoneId): String = TimeZoneNames.getInstance(locale).getExemplarLocationName(zone.id)
        ?: zone.id.substringAfterLast('/').replace(oldChar = '_', newChar = ' ')
}

private const val LONGITUDE = 3
private const val MAIN = 4

private fun Resources.rows(id: Int): List<List<String>> =
    openRawResource(id).bufferedReader().useLines { lines -> lines.map { it.split(',') }.toList() }

private fun placeOf(latitude: String?, longitude: String?): Place? {
    val north = latitude?.toDoubleOrNull()
    val east = longitude?.toDoubleOrNull()
    return if (north == null || east == null) null else Place(latitude = north, longitude = east)
}

/** Reads the city table in the language of these resources. A zone this device doesn't know is left out. */
internal fun Resources.readCities(): Cities {
    val known = ZoneId.getAvailableZoneIds()
    val names = getStringArray(R.array.city_names)
    val cities = rows(R.raw.cities).zip(names.asList()).mapNotNull { (row, name) ->
        val id = row.getOrNull(0)
        val zone = row.getOrNull(1)?.takeIf { it in known }
        if (id == null || zone == null) {
            null
        } else {
            City(
                id = id,
                name = name,
                zoneId = zone,
                place = placeOf(latitude = row.getOrNull(2), longitude = row.getOrNull(LONGITUDE)),
                isMain = row.getOrNull(MAIN) == "main",
            )
        }
    }
    val zones = rows(R.raw.zones).mapNotNull { row ->
        val zone = row.getOrNull(0)
        val place = placeOf(latitude = row.getOrNull(1), longitude = row.getOrNull(2))
        if (zone == null || place == null) null else zone to place
    }
    return Cities(all = cities, zones = zones.toMap(), locale = configuration.locales[0])
}
