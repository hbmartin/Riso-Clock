package me.haroldmartin.risoclock.schedule

import androidx.datastore.core.DataStore
import java.io.IOException
import java.time.DayOfWeek
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineTest {
    private val log = mutableListOf<String>()

    private inner class Memory(var saved: Schedule = Schedule()) : DataStore<Schedule> {
        var isBroken = false

        override val data = flow { if (isBroken) throw IOException("No reading") else emit(saved) }

        override suspend fun updateData(transform: suspend (t: Schedule) -> Schedule): Schedule {
            log.add("save")
            if (isBroken) throw IOException("The disk is full")
            saved = transform(saved)
            return saved
        }
    }

    private inner class Desk(local: String) : Device {
        val clockwork = Clockwork(local)
        var wanted: Wanted? = null

        override suspend fun moment(): Moment = clockwork.now

        override suspend fun arrange(wanted: Wanted) {
            log.add("arrange")
            this.wanted = wanted
        }
    }

    private val store = Memory()
    private val desk = Desk("2026-03-10T06:00")
    private val engine = Engine(store = store, device = desk)
    private val daily = Alarm(minuteOfDay = at(7), weekdays = DayOfWeek.entries.toSet())

    @Test
    fun theDeviceIsToldBeforeTheChangeIsSaved() = runBlocking {
        engine.change { now -> withAlarm(daily, now) }
        assertEquals(listOf("arrange", "save"), log)
        assertEquals(1, store.saved.alarms.size)
        assertEquals(desk.clockwork.now.wall.plusSeconds(3600).toEpochMilli(), desk.wanted?.ringAt)
    }

    @Test
    fun aFullDiskDoesNotStopAnAlarm() = runBlocking {
        engine.catchUp()
        store.isBroken = true
        engine.change { now -> withAlarm(daily, now) }
        assertEquals(StoreProblem.CannotSave, engine.problem.value)
        assertTrue(desk.wanted?.ringAt != null)

        store.isBroken = false
        engine.catchUp()
        assertNull(engine.problem.value)
        assertEquals(1, store.saved.alarms.size)
    }

    @Test
    fun aFileThatCannotBeReadIsNeverOverwritten() = runBlocking {
        store.saved = Schedule(alarms = listOf(daily.copy(id = 1)), lastId = 1)
        store.isBroken = true
        engine.change { withNewTimer(length = 60_000, now = it) }
        assertEquals(StoreProblem.CannotRead, engine.problem.value)
        assertTrue(log.isEmpty())

        store.isBroken = false
        engine.catchUp()
        assertEquals(1, engine.schedule.first().alarms.size)
    }

    @Test
    fun changesAtTheSameTimeAllCount() = runBlocking {
        coroutineScope {
            repeat(50) { launch(Dispatchers.Default) { engine.change { now -> withAlarm(daily, now) } } }
        }
        assertEquals(50, store.saved.alarms.size)
        assertEquals(50, store.saved.alarms.distinctBy(Alarm::id).size)
    }

    @Test
    fun aFailedSaveKeepsBothTheTimerAndTheLapWithoutReplayingThemOnRetry() = runBlocking {
        engine.catchUp()
        store.isBroken = true
        engine.change { now -> withNewTimer(120_000, now).copy(stopwatch = stopwatch.started(now)) }
        desk.clockwork.pass(10.seconds)
        engine.change { now -> copy(stopwatch = stopwatch.withLap(now)) }
        assertEquals(StoreProblem.CannotSave, engine.problem.value)
        val active = engine.schedule.first()
        assertEquals(1, active.timers.size)
        assertEquals(listOf(10_000L), active.stopwatch.laps)
        assertTrue(store.saved.timers.isEmpty())
        store.isBroken = false
        engine.catchUp()
        assertNull(engine.problem.value)
        assertEquals(active, store.saved)
    }
}
