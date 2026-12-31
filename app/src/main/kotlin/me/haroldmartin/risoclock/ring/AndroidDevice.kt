package me.haroldmartin.risoclock.ring

import android.content.Context
import android.os.SystemClock
import android.provider.Settings.Global
import me.haroldmartin.risoclock.schedule.Device
import me.haroldmartin.risoclock.schedule.Moment
import me.haroldmartin.risoclock.schedule.Wanted
import me.haroldmartin.risoclock.settings.Settings
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first

/** The real device: its clocks, its alarm manager, its notifications and the service that makes a sound. */
internal class AndroidDevice(private val context: Context, private val settings: Flow<Settings>) : Device {
    private val notices = Notices(context)
    private val wakeUps = WakeUps(context)

    override suspend fun moment(): Moment {
        val minutes = choices().silenceMinutes
        return Moment(
            wall = Instant.now(),
            elapsed = SystemClock.elapsedRealtime(),
            boot = Global.getInt(context.contentResolver, Global.BOOT_COUNT, 0),
            zone = ZoneId.systemDefault(),
            silence = Duration.ofMinutes(minutes.toLong()),
        )
    }

    private suspend fun choices() = settings.catch { emit(Settings()) }.first()

    override suspend fun arrange(wanted: Wanted) {
        wakeUps.arrange(wanted)
        notices.show(wanted.notices)
        when {
            wanted.ringing.isQuiet -> context.clearStandIn()
            !RingService.start(context) -> context.showStandIn(ringing = wanted.ringing, settings = choices())
        }
    }
}
