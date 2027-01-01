package me.haroldmartin.risoclock.stopwatch

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import me.haroldmartin.riso.RisoIconButton
import me.haroldmartin.risoclock.AppActions
import me.haroldmartin.risoclock.Navigator
import me.haroldmartin.risoclock.R
import me.haroldmartin.risoclock.look.LineIcon
import me.haroldmartin.risoclock.look.PageContext
import me.haroldmartin.risoclock.look.TabBar
import me.haroldmartin.risoclock.look.rememberBeat
import me.haroldmartin.risoclock.schedule.Stopwatch
import me.haroldmartin.risoclock.schedule.isRunning
import me.haroldmartin.risoclock.schedule.started
import me.haroldmartin.risoclock.schedule.stopped
import me.haroldmartin.risoclock.schedule.total
import me.haroldmartin.risoclock.schedule.withLap
import me.haroldmartin.risoclock.settings.Tab

@Composable
internal fun StopwatchTab(
    stopwatch: Stopwatch?,
    page: PageContext,
    actions: AppActions,
    navigator: Navigator,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val display = stopwatch ?: Stopwatch()
    val now = rememberBeat(display) { now -> nextChange(now) }
    StopwatchPage(
        stopwatch = stopwatch,
        now = now,
        paging = page.paging,
        actions = object : StopwatchActions {
            override fun start() = actions.change { now -> copy(stopwatch = this.stopwatch.started(now)) }

            override fun stop() = actions.change { now -> copy(stopwatch = this.stopwatch.stopped(now)) }

            override fun lap() = actions.change { now -> copy(stopwatch = this.stopwatch.withLap(now)) }

            override fun reset() = actions.change { copy(stopwatch = Stopwatch()) }
        },
        topBar = {
            TabBar(tab = Tab.Stopwatch, navigator = navigator) {
                if (!display.isRunning && display.total(now) > 0) {
                    RisoIconButton(
                        onClick = { context.share(display.report(resources = resources, now = now)) },
                        contentDescription = stringResource(R.string.share),
                    ) { LineIcon(R.drawable.ic_share) }
                }
            }
        },
    )
}

private fun Context.share(text: String) {
    val message = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    startActivity(Intent.createChooser(message, null))
}
