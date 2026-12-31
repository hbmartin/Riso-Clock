package me.haroldmartin.risoclock

import android.app.Application
import android.content.Context
import me.haroldmartin.risoclock.ring.AndroidDevice
import me.haroldmartin.risoclock.schedule.Engine
import me.haroldmartin.risoclock.schedule.scheduleStore
import me.haroldmartin.risoclock.settings.DeviceSettings

/** Owns the two files the app keeps. Each may be open only once in a process, so everything gets them from here. */
internal class ClockApp : Application() {
    val settings by lazy { DeviceSettings(this) }
    val engine by lazy {
        val device = AndroidDevice(context = this, settings = settings.settings)
        Engine(store = scheduleStore(this), device = device)
    }
}

internal val Context.clock: ClockApp
    get() = checkNotNull(applicationContext as? ClockApp) { "The application class is missing from the manifest." }
