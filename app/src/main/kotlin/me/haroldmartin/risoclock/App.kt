package me.haroldmartin.risoclock

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import me.haroldmartin.riso.RisoBanner
import me.haroldmartin.riso.RisoButton
import me.haroldmartin.riso.RisoGlyphKind
import me.haroldmartin.riso.RisoIconButton
import me.haroldmartin.riso.RisoTheme
import me.haroldmartin.riso.RisoTopBar
import me.haroldmartin.risoclock.alarm.AlarmDesk
import me.haroldmartin.risoclock.alarm.AlarmTab
import me.haroldmartin.risoclock.alarm.SoundPage
import me.haroldmartin.risoclock.clock.ClockPage
import me.haroldmartin.risoclock.clock.DeskPage
import me.haroldmartin.risoclock.clock.FacesPage
import me.haroldmartin.risoclock.diagnostics.Diagnostics
import me.haroldmartin.risoclock.look.AppTabs
import me.haroldmartin.risoclock.look.Band
import me.haroldmartin.risoclock.look.ClockTheme
import me.haroldmartin.risoclock.look.LineIcon
import me.haroldmartin.risoclock.look.Page
import me.haroldmartin.risoclock.look.Shell
import me.haroldmartin.risoclock.look.TabBar
import me.haroldmartin.risoclock.ring.AccessPage
import me.haroldmartin.risoclock.schedule.StoreProblem
import me.haroldmartin.risoclock.settings.AboutPage
import me.haroldmartin.risoclock.settings.SettingsScreen
import me.haroldmartin.risoclock.settings.Status
import me.haroldmartin.risoclock.settings.Tab
import me.haroldmartin.risoclock.stopwatch.StopwatchTab
import me.haroldmartin.risoclock.timer.TimerTab
import me.haroldmartin.risoclock.world.AddCitiesPage
import me.haroldmartin.risoclock.world.PickCityPage
import me.haroldmartin.risoclock.world.WorldTab
import me.haroldmartin.risoclock.world.daySharesOf
import me.haroldmartin.risoclock.world.hereIn
import me.haroldmartin.risoclock.world.inZone

@Composable
internal fun App(state: AppState, actions: AppActions) {
    ClockTheme(state.settings.settings.theme) {
        val isReading = state.settings.status == Status.Loading || (state.schedule == null && state.problem == null)
        if (isReading) {
            Box(Modifier.fillMaxSize().background(RisoTheme.colors.background))
        } else {
            SetHome(state = state, actions = actions)
            Routes(state = state, actions = actions)
        }
    }
}

// Home is where the user was when the app first started, until Settings say otherwise.
@Composable
private fun SetHome(state: AppState, actions: AppActions) {
    val isMissing = state.settings.status == Status.Ready && state.settings.settings.home == null
    SideEffect(isMissing) {
        val here = state.cities.mainOf(state.now.zone).id
        if (isMissing) actions.edit { copy(home = home ?: here) }
    }
}

@Composable
private fun Routes(state: AppState, actions: AppActions) {
    val settings = state.settings.settings
    var current by rememberSaveable { mutableStateOf(Route.Main) }
    val route = current
    var tab by rememberSaveable { mutableStateOf(settings.tab) }
    val desk = rememberSaveable(saver = AlarmDesk.Saver) { AlarmDesk() }
    val navigator = object : Navigator {
        override fun open(route: Route) {
            current = route
        }

        override fun back() {
            current = current.parent ?: Route.Main
        }

        override fun explainAccess() {
            if (state.missing.isNotEmpty() && !settings.hasSeenAccess) {
                actions.edit { copy(hasSeenAccess = true) }
                current = Route.Access
            }
        }
    }
    BackHandler(enabled = route != Route.Main, onBack = navigator::back)
    if (route == Route.Desk) {
        DeskPage(face = settings.face, now = state.now, text = state.text, onClose = navigator::back)
    } else {
        Shell(
            band = {
                if (route == Route.Main && state.problem != null && tab in scheduleTabs) {
                    ScheduleWarning(problem = state.problem, onRetry = { actions.change { this } })
                } else {
                    val here = settings.hereIn(cities = state.cities, zone = state.now.zone)
                    Band(choice = settings.band, day = daySharesOf(place = here.place, now = state.now))
                }
            },
            tabs = {
                if (route == Route.Main) {
                    AppTabs(
                        selected = tab,
                        onSelect = { choice ->
                            tab = choice
                            actions.edit { copy(tab = choice) }
                        },
                    )
                }
            },
        ) {
            if (route == Route.Main) {
                MainPage(tab = tab, state = state, actions = actions, desk = desk, navigator = navigator)
            } else {
                SubPage(route = route, state = state, actions = actions, navigator = navigator)
            }
        }
    }
}

private val scheduleTabs = setOf(Tab.Alarm, Tab.Timer, Tab.Stopwatch)

@Composable
private fun ScheduleWarning(problem: StoreProblem, onRetry: () -> Unit) {
    val message = when (problem) {
        StoreProblem.CannotRead -> R.string.cannot_read_alarms
        StoreProblem.CannotSave -> R.string.cannot_save_alarms
    }
    RisoBanner(message = stringResource(message), glyph = RisoGlyphKind.Error) {
        RisoButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
    }
}

@Composable
private fun MainPage(tab: Tab, state: AppState, actions: AppActions, desk: AlarmDesk, navigator: Navigator) {
    when (tab) {
        Tab.Alarm -> AlarmTab(state = state, actions = actions, desk = desk, navigator = navigator)

        Tab.Clock -> ClockPage(
            face = state.settings.settings.face,
            now = state.now,
            text = state.text,
            onOpenDesk = { navigator.open(Route.Desk) },
            topBar = {
                TabBar(tab = tab, navigator = navigator) {
                    RisoIconButton(
                        onClick = { navigator.open(Route.Faces) },
                        contentDescription = stringResource(R.string.faces),
                    ) { LineIcon(R.drawable.ic_faces) }
                }
            },
        )

        Tab.World -> WorldTab(state = state, actions = actions, navigator = navigator)

        Tab.Timer -> TimerTab(schedule = state.schedule, page = state.page, actions = actions, navigator = navigator)

        Tab.Stopwatch -> StopwatchTab(
            stopwatch = state.schedule?.stopwatch,
            page = state.page,
            actions = actions,
            navigator = navigator,
        )
    }
}

@Composable
private fun SubPage(route: Route, state: AppState, actions: AppActions, navigator: Navigator) {
    val settings = state.settings.settings
    when (route) {
        Route.Main, Route.Desk -> Unit

        Route.Faces -> FacesPage(
            selected = settings.face,
            page = state.page,
            onSelect = { face -> actions.edit { copy(face = face) } },
            onBack = navigator::back,
        )

        Route.AddCities -> AddCitiesPage(
            cities = state.cities,
            chosen = settings.cities,
            page = state.page,
            onToggle = { id, isChosen ->
                actions.edit { copy(cities = if (isChosen) (cities + id).distinct() else cities - id) }
            },
            onBack = navigator::back,
        )

        Route.Here -> HerePage(state = state, actions = actions, onBack = navigator::back)

        Route.Home -> HomePage(state = state, actions = actions, onBack = navigator::back)

        Route.Access -> AccessPage(missing = state.missing, paging = state.page.paging, onBack = navigator::back)

        Route.Settings -> SettingsPage(state = state, actions = actions, navigator = navigator)

        Route.TimerSound -> SoundPage(
            selected = settings.timerSound,
            bundled = R.raw.timer_done,
            paging = state.page.paging,
            onPick = { sound -> actions.edit { copy(timerSound = sound) } },
            onBack = navigator::back,
        )

        Route.About -> AboutPage(paging = state.page.paging, onBack = navigator::back)
    }
}

@Composable
private fun HerePage(state: AppState, actions: AppActions, onBack: () -> Unit) {
    val zone = state.now.zone
    state.page.PickCityPage(
        title = stringResource(R.string.choose_here),
        // A city in another zone would show the wrong time as the user's own.
        cities = state.cities.all.filter { it.inZone(zone) },
        selected = state.settings.settings.hereIn(cities = state.cities, zone = zone),
        onPick = { city ->
            actions.edit { copy(hereByZone = hereByZone + (zone.id to city.id)) }
            onBack()
        },
        onBack = onBack,
    )
}

@Composable
private fun HomePage(state: AppState, actions: AppActions, onBack: () -> Unit) {
    state.page.PickCityPage(
        title = stringResource(R.string.home),
        cities = state.cities.all,
        selected = state.settings.settings.home?.let(state.cities::resolve),
        onPick = { city ->
            actions.edit { copy(home = city.id) }
            onBack()
        },
        onBack = onBack,
    )
}

@Composable
private fun SettingsPage(state: AppState, actions: AppActions, navigator: Navigator) {
    Diagnostics(state = state, actions = actions) { tools ->
        Page(
            topBar = { RisoTopBar(title = stringResource(R.string.settings), onBack = navigator::back) },
            paging = state.page.paging,
        ) {
            val home = state.settings.settings.home?.let(state.cities::resolve)
            SettingsScreen(
                state = state.settings,
                homeName = home?.name.orEmpty(),
                onUpdate = actions::edit,
                onRetry = actions::retry,
                onOpen = navigator::open,
            )
            tools()
        }
    }
}
