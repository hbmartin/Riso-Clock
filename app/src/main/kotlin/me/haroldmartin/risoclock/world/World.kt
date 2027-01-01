@file:Suppress("OneTopLevelClassOrObjectPerFile")

package me.haroldmartin.risoclock.world

import me.haroldmartin.risoclock.look.DayShares
import me.haroldmartin.risoclock.settings.Settings
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.time.zone.ZoneOffsetTransition

private const val NOTICE_DAYS = 7L

internal enum class Standing { Here, Home, Other }

/** The day at Here that every strip spans. It is an hour short or long when the clocks change. */
internal data class StripDay(val start: Instant, val end: Instant)

private val StripDay.length: Duration get() = Duration.between(start, end)

/** Where a moment falls in the day, from 0 at its start to 1 at its end. */
internal fun StripDay.shareOf(time: Instant): Float =
    Duration.between(start, time).toMillis().toFloat() / length.toMillis()

internal fun StripDay.timeAt(share: Float): Instant =
    start.plusMillis((length.toMillis() * share.coerceIn(minimumValue = 0f, maximumValue = 1f)).toLong())

/** One city in the World list at the moment shown. */
internal data class WorldRow(
    val city: City,
    val standing: Standing,
    val local: ZonedDateTime,
    /** Minutes this city's clock is ahead of Here's, negative when behind. */
    val ahead: Int,
    /** Calendar days between Here's date and this city's: -1, 0 or 1. */
    val dayOffset: Int,
    /** The next change of this city's clocks, when it is a week away or less. */
    val change: ZoneOffsetTransition?,
)

internal data class World(val day: StripDay, val shown: Instant, val rows: List<WorldRow>)

private const val SECONDS_PER_MINUTE = 60

internal fun Settings.hereIn(cities: Cities, zone: ZoneId): City =
    cities.find(hereByZone[zone.id])?.takeIf { it.inZone(zone) } ?: cities.mainOf(zone)

/** Everything the World page shows at [shown], or at [now] when that is null or belongs to a day that is over. */
internal fun Settings.world(cities: Cities, now: ZonedDateTime, shown: Instant?): World {
    val here = hereIn(cities = cities, zone = now.zone)
    val today = now.toLocalDate()
    val day = StripDay(
        start = today.atStartOfDay(now.zone).toInstant(),
        end = today.plusDays(1).atStartOfDay(now.zone).toInstant(),
    )
    val moment = shown?.takeIf { it in day.start..day.end } ?: now.toInstant()
    val away = home?.let(cities::resolve)?.takeUnless { it.inZone(now.zone) }
    val others = this.cities.mapNotNull(cities::find).map { city -> city to Standing.Other }
    val listed = listOfNotNull(away?.let { it to Standing.Home }) + others
    val rows = listed.map { (city, standing) ->
        rowOf(city = city, standing = standing, local = moment.atZone(city.zone), here = moment.atZone(now.zone))
    }
    val first = moment.atZone(now.zone)
    return World(
        day = day,
        shown = moment,
        rows = listOf(rowOf(city = here, standing = Standing.Here, local = first, here = first)) + rows,
    )
}

private fun rowOf(city: City, standing: Standing, local: ZonedDateTime, here: ZonedDateTime) = WorldRow(
    city = city,
    standing = standing,
    local = local,
    ahead = (local.offset.totalSeconds - here.offset.totalSeconds) / SECONDS_PER_MINUTE,
    dayOffset = ChronoUnit.DAYS.between(here.toLocalDate(), local.toLocalDate()).toInt(),
    change = local.zone.rules.nextTransition(local.toInstant())
        ?.takeIf { it.instant <= local.toInstant().plus(NOTICE_DAYS, ChronoUnit.DAYS) },
)

/** Every actual local hour in the shared day, including both occurrences of a repeated hour. */
internal fun StripDay.hoursIn(city: ZoneId): List<Instant> {
    // A rollback can put an in-range hour outside the local times at either boundary.
    val first = start.atOffset(ZoneOffset.MIN).toLocalDateTime().truncatedTo(ChronoUnit.HOURS)
    val last = end.atOffset(ZoneOffset.MAX).toLocalDateTime()
    return generateSequence(first) { it.plusHours(1) }.takeWhile { it <= last }
        .flatMap { local -> city.rules.getValidOffsets(local).map { offset -> local.toInstant(offset) } }
        .filter { it in start..end }
        .sorted()
        .toList()
}

internal fun List<Instant>.nearestHour(time: Instant): Instant = minByOrNull {
    Duration.between(time, it).abs()
} ?: time

/** The dark part of the day over a place, for the band. The time moves on every quarter of an hour. */
internal fun daySharesOf(place: Place?, now: ZonedDateTime): DayShares {
    val today = now.toLocalDate()
    val day = StripDay(
        start = today.atStartOfDay(now.zone).toInstant(),
        end = today.plusDays(1).atStartOfDay(now.zone).toInstant(),
    )
    val quarter = now.withMinute(now.minute / QUARTER * QUARTER).toInstant()
    val nights = place?.nights(from = day.start, until = day.end).orEmpty()
    return DayShares(
        nights = nights.map { night -> day.shareOf(night.start)..day.shareOf(night.end) },
        now = day.shareOf(quarter),
    )
}

private const val QUARTER = 15
