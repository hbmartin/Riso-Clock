package me.haroldmartin.risoclock.schedule

import androidx.datastore.core.DataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The parts of the system the schedule needs. */
internal interface Device {
    suspend fun moment(): Moment

    /** Makes the device do what is [wanted]. Doing it again changes nothing. */
    fun arrange(wanted: Wanted)
}

/**
 * The one way to change the schedule. Changes run one after another, each on the state the one before it left, so two
 * taps or a tap and an alarm can never overwrite each other.
 */
internal class Engine(private val store: DataStore<Schedule>, private val device: Device) {
    private val turn = Mutex()

    val schedule: Flow<Schedule> = store.data

    suspend fun change(edit: Schedule.(Moment) -> Schedule): Schedule = turn.withLock {
        val now = device.moment()
        val next = store.updateData { it.settled(now).edit(now).settled(now) }
        device.arrange(next.wanted(now))
        next
    }

    /** Catches up after a wake-up, a restart or a change of the clock. */
    suspend fun catchUp(): Schedule = change { this }
}
