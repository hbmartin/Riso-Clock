package me.haroldmartin.risoclock.diagnostics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import me.haroldmartin.riso.RisoButton
import me.haroldmartin.riso.RisoTheme
import me.haroldmartin.risoclock.AppActions
import me.haroldmartin.risoclock.AppState
import me.haroldmartin.risoclock.schedule.Alarm
import me.haroldmartin.risoclock.schedule.withAlarm
import me.haroldmartin.risoclock.schedule.withNewTimer
import java.time.ZonedDateTime

private const val SOON = 10_000L
private const val MINUTES_PER_HOUR = 60

/** Sets a real alarm or timer that goes off shortly, to try ringing on a device. */
@Composable
internal fun RingSoon(state: AppState, actions: AppActions) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(RisoTheme.spacing.small)) {
        Text("Permissions missing · ${state.missing.ifEmpty { "None" }}")
        RisoButton(onClick = { actions.change { now -> withNewTimer(length = SOON, now = now) } }) {
            Text("Timer in 10 s")
        }
        RisoButton(onClick = {
            val time = ZonedDateTime.now().plusMinutes(1)
            val alarm = Alarm(minuteOfDay = time.hour * MINUTES_PER_HOUR + time.minute, label = "Diagnostics")
            actions.change { now -> withAlarm(alarm = alarm, now = now) }
        }) { Text("Alarm next minute") }
    }
}
