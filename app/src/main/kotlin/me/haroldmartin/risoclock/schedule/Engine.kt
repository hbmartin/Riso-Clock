package me.haroldmartin.risoclock.schedule

import androidx.datastore.core.DataStore
import java.io.IOException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The parts of the system the schedule needs. */
internal interface Device {
    suspend fun moment(): Moment

    /** Makes the device do what is [wanted]. Doing it again changes nothing. */
    suspend fun arrange(wanted: Wanted)
}

internal enum class StoreProblem { CannotRead, CannotSave }

/**
 * The one way to change the schedule. Changes run one after another, each on the state the one before it left, so two
 * taps or a tap and an alarm can never overwrite each other. A full disk doesn't stop an alarm: the device is told
 * what to do before the change is saved, and the change is saved with the next one.
 */
internal class Engine(private val store: DataStore<Schedule>, private val device: Device) {
    private val turn = Mutex()
    private val current = MutableStateFlow<Schedule?>(null)
    private val trouble = MutableStateFlow<StoreProblem?>(null)

    val schedule: Flow<Schedule> = current.filterNotNull()
    val problem: StateFlow<StoreProblem?> = trouble.asStateFlow()

    /**
     * Makes a change and returns the moment it was made. A change that has begun is finished, even if the page that
     * asked for it closes.
     */
    suspend fun change(edit: Schedule.(Moment) -> Schedule): Moment = turn.withLock {
        withContext(NonCancellable) {
            val now = device.moment()
            saved()?.let { base ->
                val next = base.settled(now).edit(now).settled(now)
                current.value = next
                device.arrange(next.wanted(now))
                save(next)
            }
            now
        }
    }

    /** Catches up after a wake-up, a restart or a change of the clock. */
    suspend fun catchUp(): Moment = change { this }

    private suspend fun saved(): Schedule? = current.value ?: try {
        store.data.first()
    } catch (_: IOException) {
        trouble.value = StoreProblem.CannotRead
        null
    }

    private suspend fun save(next: Schedule) {
        trouble.value = try {
            store.updateData { next }
            null
        } catch (_: IOException) {
            StoreProblem.CannotSave
        }
    }
}
