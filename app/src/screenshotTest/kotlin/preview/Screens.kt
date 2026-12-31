package preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import me.haroldmartin.riso.RisoTheme
import me.haroldmartin.risoclock.App
import me.haroldmartin.risoclock.AppState
import me.haroldmartin.risoclock.Navigator
import me.haroldmartin.risoclock.Route
import me.haroldmartin.risoclock.alarm.AlarmDesk
import me.haroldmartin.risoclock.alarm.AlarmEditing
import me.haroldmartin.risoclock.alarm.AlarmTab
import me.haroldmartin.risoclock.clock.FacesPage
import me.haroldmartin.risoclock.look.AppTabs
import me.haroldmartin.risoclock.look.Band
import me.haroldmartin.risoclock.look.ClockTheme
import me.haroldmartin.risoclock.look.Page
import me.haroldmartin.risoclock.look.Shell
import me.haroldmartin.risoclock.look.TabBar
import me.haroldmartin.risoclock.page
import me.haroldmartin.risoclock.ring.AccessPage
import me.haroldmartin.risoclock.ring.Need
import me.haroldmartin.risoclock.ring.RingScreen
import me.haroldmartin.risoclock.schedule.RingingNow
import me.haroldmartin.risoclock.schedule.quickLengths
import me.haroldmartin.risoclock.settings.BandChoice
import me.haroldmartin.risoclock.settings.FaceChoice
import me.haroldmartin.risoclock.settings.SettingsScreen
import me.haroldmartin.risoclock.settings.Tab
import me.haroldmartin.risoclock.settings.ThemeChoice
import me.haroldmartin.risoclock.stopwatch.StopwatchActions
import me.haroldmartin.risoclock.stopwatch.StopwatchPage
import me.haroldmartin.risoclock.timer.TimerActions
import me.haroldmartin.risoclock.timer.TimerPage
import me.haroldmartin.risoclock.timer.TimersState
import me.haroldmartin.risoclock.world.daySharesOf
import me.haroldmartin.risoclock.world.hereIn

// A phone, a ten-inch reader both ways round, and a phone with double-size text in a right-to-left layout.
@Preview(name = "Small", widthDp = 360, heightDp = 700, locale = "en")
@Preview(name = "Tablet", widthDp = 992, heightDp = 1322, locale = "en")
private annotation class Sizes

@Preview(name = "Large", widthDp = 360, heightDp = 700, locale = "ar", fontScale = 2f)
private annotation class LargeText

@Preview(name = "German", widthDp = 360, heightDp = 700, locale = "de")
@Preview(name = "Spanish", widthDp = 360, heightDp = 700, locale = "es")
@Preview(name = "French", widthDp = 360, heightDp = 700, locale = "fr")
@Preview(name = "Russian", widthDp = 360, heightDp = 700, locale = "ru")
@Preview(name = "Chinese", widthDp = 360, heightDp = 700, locale = "zh-rCN")
private annotation class Languages

private object NoNavigator : Navigator {
    override fun open(route: Route) = Unit

    override fun back() = Unit

    override fun explainAccess() = Unit
}

@Composable
private fun Tabbed(tab: Tab, theme: ThemeChoice = ThemeChoice.Paper, band: BandChoice = BandChoice.Dials, face: FaceChoice = FaceChoice.Digits) {
    val settings = sampleSettings.copy(tab = tab, theme = theme, band = band, face = face)
    App(state = sampleState(settings), actions = NoActions)
}

/** The parts around a page that the app itself adds, for pages that would otherwise read the real clock. */
@Composable
private fun Framed(tab: Tab?, content: @Composable (AppState) -> Unit) {
    val state = sampleState()
    val here = sampleSettings.hereIn(cities = state.cities, zone = sampleNow.zone)
    ClockTheme(ThemeChoice.Paper) {
        Shell(
            band = { Band(choice = BandChoice.Dials, day = daySharesOf(place = here.place, now = sampleNow)) },
            tabs = { if (tab != null) AppTabs(selected = tab, onSelect = {}) },
        ) { content(state) }
    }
}

@PreviewTest
@Sizes
@LargeText
@Composable
private fun ClockDigits() = Tabbed(Tab.Clock)

@PreviewTest
@Sizes
@Composable
private fun ClockDial() = Tabbed(tab = Tab.Clock, theme = ThemeChoice.Ink, band = BandChoice.SunMoon, face = FaceChoice.Dial)

@PreviewTest
@Sizes
@LargeText
@Composable
private fun ClockPlate() = Tabbed(tab = Tab.Clock, band = BandChoice.Ruler, face = FaceChoice.Plate)

@PreviewTest
@Languages
@Sizes
@LargeText
@Composable
private fun ClockWords() = Tabbed(tab = Tab.Clock, band = BandChoice.Daylight, face = FaceChoice.Words)

@PreviewTest
@Sizes
@Composable
private fun Faces() = Framed(tab = null) { state ->
    FacesPage(selected = FaceChoice.Digits, page = state.page, onSelect = {}, onBack = {})
}

@PreviewTest
@Sizes
@LargeText
@Preview(name = "Landscape", widthDp = 1322, heightDp = 992, locale = "en")
@Composable
private fun World() = Tabbed(Tab.World)

@PreviewTest
@Sizes
@Composable
private fun WorldInk() = Tabbed(tab = Tab.World, theme = ThemeChoice.Ink, band = BandChoice.Daylight)

@PreviewTest
@Languages
@Sizes
@LargeText
@Preview(name = "Landscape", widthDp = 1322, heightDp = 992, locale = "en")
@Composable
private fun Alarms() = Tabbed(Tab.Alarm)

@PreviewTest
@Sizes
@LargeText
@Composable
private fun EditAlarm() = Framed(Tab.Alarm) { state ->
    AlarmTab(
        state = state,
        actions = NoActions,
        desk = remember { AlarmDesk(AlarmEditing(draft = sampleAlarms.first())) },
        navigator = NoNavigator,
    )
}

@PreviewTest
@Languages
@Sizes
@LargeText
@Composable
private fun Ringing() = ClockTheme(ThemeChoice.Paper) {
    RingScreen(
        ringing = RingingNow(alarms = sampleAlarms.take(1)),
        snoozedUntil = null,
        now = sampleNow,
        text = sampleState().text,
        onAction = {},
    )
}

@PreviewTest
@Languages
@Sizes
@Composable
private fun Permissions() = Framed(tab = null) { state ->
    AccessPage(missing = setOf(Need.Notifications, Need.Battery), paging = state.page.paging, onBack = {})
}

@PreviewTest
@Languages
@Sizes
@LargeText
@Preview(name = "Landscape", widthDp = 1322, heightDp = 992, locale = "en")
@Composable
private fun Timers() = TimerPreview(isAdding = false)

@PreviewTest
@Sizes
@LargeText
@Composable
private fun NewTimer() = TimerPreview(isAdding = true)

@Composable
private fun TimerPreview(isAdding: Boolean) = Framed(Tab.Timer) { state ->
    TimerPage(
        state = TimersState(
            timers = sampleTimers,
            quickLengths = sampleSchedule.quickLengths,
            now = sampleMoment,
            isAdding = isAdding,
        ),
        page = state.page,
        actions = NoTimerActions,
        onStart = {},
        topBar = { TabBar(tab = Tab.Timer, navigator = NoNavigator) },
    )
}

private object NoTimerActions : TimerActions {
    override fun add() = Unit

    override fun start(id: Int) = Unit

    override fun pause(id: Int) = Unit

    override fun reset(id: Int) = Unit

    override fun addMinute(id: Int) = Unit

    override fun rename(id: Int, label: String) = Unit

    override fun delete(id: Int) = Unit
}

private object NoStopwatchActions : StopwatchActions {
    override fun start() = Unit

    override fun stop() = Unit

    override fun lap() = Unit

    override fun reset() = Unit
}

@PreviewTest
@Sizes
@LargeText
@Composable
private fun Stopwatch() = Framed(Tab.Stopwatch) { state ->
    StopwatchPage(
        stopwatch = sampleSchedule.stopwatch,
        now = sampleMoment,
        paging = state.page.paging,
        actions = NoStopwatchActions,
        topBar = { TabBar(tab = Tab.Stopwatch, navigator = NoNavigator) },
    )
}

@PreviewTest
@Preview(name = "Small", widthDp = 360, heightDp = 1900, locale = "en")
@Preview(name = "Large", widthDp = 360, heightDp = 700, locale = "ar", fontScale = 2f)
@Composable
private fun Preferences() = ClockTheme(ThemeChoice.Ink) {
    Box(Modifier.fillMaxSize().background(RisoTheme.colors.background)) {
        Page(topBar = {}, paging = sampleState().page.paging) {
            SettingsScreen(
                state = sampleState().settings,
                homeName = "New York",
                onUpdate = {},
                onRetry = {},
                onOpen = {},
            )
        }
    }
}
