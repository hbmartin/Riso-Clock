package me.haroldmartin.risoclock.schedule

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import java.time.DayOfWeek
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScheduleStoreTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val file = File(context.createDeviceProtectedStorageContext().filesDir, "datastore/schedule.json")

    @Test
    fun everythingComesBackAsItWasSaved() = runBlocking {
        val clock = Clockwork("2026-03-10T06:00")
        clock.change { now ->
            withAlarm(
                alarm = Alarm(
                    minuteOfDay = at(7),
                    weekdays = setOf(DayOfWeek.MONDAY),
                    label = "Übung",
                    sound = Sound.Custom(uri = "file:///sounds/1", name = "Bells"),
                    city = CityClock(id = "C78", zone = "America/New_York"),
                ),
                now = now,
            ).withNewTimer(length = 90_000, now = now)
        }
        val store = scheduleStore(context)
        store.updateData { clock.schedule }
        val text = file.readText()
        assertEquals(clock.schedule, ScheduleSerializer.readFrom(text.byteInputStream()))
    }

    @Test
    fun aDamagedFileIsKeptAndReported() = runBlocking {
        file.parentFile?.mkdirs()
        file.writeText("{\"alarms\":[{\"id\":")
        val read = scheduleStore(context).data.first()
        assertTrue(read.hasLostData)
        assertTrue(read.alarms.isEmpty())
        assertEquals("{\"alarms\":[{\"id\":", File(file.path + ".damaged").readText())
    }

    @Test
    fun aNewerVersionsExtraFieldsAreIgnored() = runBlocking {
        val read = ScheduleSerializer.readFrom("""{"lastId":3,"planets":[]}""".byteInputStream())
        assertEquals(3, read.lastId)
        assertFalse(read.hasLostData)
    }
}
