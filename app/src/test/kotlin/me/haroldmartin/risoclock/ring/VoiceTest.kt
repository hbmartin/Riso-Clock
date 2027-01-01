package me.haroldmartin.risoclock.ring

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import me.haroldmartin.risoclock.R
import me.haroldmartin.risoclock.schedule.Alarm
import me.haroldmartin.risoclock.schedule.RingingNow
import me.haroldmartin.risoclock.schedule.Sound
import me.haroldmartin.risoclock.schedule.Timer
import me.haroldmartin.risoclock.schedule.TimerState
import me.haroldmartin.risoclock.settings.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VoiceTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val bells = Sound.Custom(uri = "file:///sounds/bells", name = "Bells")
    private val loud = Alarm(id = 1, minuteOfDay = 0, sound = bells, isVibrating = false, fadeSeconds = 30)
    private val silent = Alarm(id = 2, minuteOfDay = 0, sound = Sound.Silent, isVibrating = true)
    private val timer = Timer(id = 3, length = 1, state = TimerState.Paused(1))

    @Test
    fun oneSoundServesAlarmsThatRingTogether() {
        val voice = RingingNow(alarms = listOf(silent, loud), timers = listOf(timer)).voice(Settings())
        assertEquals(Voice(sound = bells, bundled = R.raw.fallback_alarm, isVibrating = true, fadeSeconds = 30), voice)
    }

    @Test
    fun aTimerHasTheSoundFromSettings() {
        val voice = RingingNow(timers = listOf(timer)).voice(Settings(timerSound = bells))
        assertEquals(Voice(sound = bells, bundled = R.raw.timer_done), voice)
        assertNull(RingingNow().voice(Settings()))
    }

    @Test
    fun theAppsOwnSoundIsTheLastResort() {
        val own = "android.resource://${context.packageName}/${R.raw.fallback_alarm}"
        listOf(bells, Sound.Default, Sound.Bundled).forEach { sound ->
            val sources = Voice(sound = sound, bundled = R.raw.fallback_alarm).sources(context)
            assertEquals(own, sources.last().toString())
        }
        assertTrue(Voice(sound = Sound.Silent, bundled = R.raw.fallback_alarm).sources(context).isEmpty())
    }

    @Test
    fun aSilentAlarmKeepsItsVibrationWithoutMutingTheTimer() {
        val now = RingingNow(alarms = listOf(silent), timers = listOf(timer))
        assertEquals(Voice(sound = bells, bundled = R.raw.timer_done, isVibrating = true), now.voice(Settings(timerSound = bells)))
        val silentVoice = Voice(sound = Sound.Silent, bundled = R.raw.timer_done, isVibrating = true)
        assertEquals(silentVoice, now.voice(Settings(timerSound = Sound.Silent)))
    }
}
