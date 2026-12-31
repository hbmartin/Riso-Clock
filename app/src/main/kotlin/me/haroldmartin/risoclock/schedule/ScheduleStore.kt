package me.haroldmartin.risoclock.schedule

import android.content.Context
import android.util.Log
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

private val format = Json { ignoreUnknownKeys = true }

internal object ScheduleSerializer : Serializer<Schedule> {
    override val defaultValue = Schedule()

    override suspend fun readFrom(input: InputStream): Schedule {
        val text = input.readBytes().decodeToString()
        return try {
            format.decodeFromString<Schedule>(text)
        } catch (error: SerializationException) {
            throw CorruptionException("The saved alarms and timers can't be read.", error)
        } catch (error: IllegalArgumentException) {
            throw CorruptionException("The saved alarms and timers hold a value that makes no sense.", error)
        }
    }

    // DataStore closes the stream and calls this away from the main thread.
    override suspend fun writeTo(t: Schedule, output: OutputStream) {
        output.write(format.encodeToString(t).encodeToByteArray())
    }
}

/**
 * Opens the schedule in storage that can be read before the first unlock, so that alarms ring after the device
 * restarts in the night. A damaged file is kept beside the new one, and the user is told.
 */
internal fun scheduleStore(context: Context): DataStore<Schedule> {
    val file = File(context.createDeviceProtectedStorageContext().filesDir, "datastore/schedule.json")
    return DataStoreFactory.create(
        serializer = ScheduleSerializer,
        corruptionHandler = ReplaceFileCorruptionHandler {
            setAside(file)
            Schedule(hasLostData = true)
        },
        produceFile = { file },
    )
}

private fun setAside(file: File) {
    try {
        file.copyTo(File(file.path + ".damaged"), overwrite = true)
    } catch (error: IOException) {
        // The copy is only for support. Without it the clock still has to start.
        Log.w("RisoClock", "Could not keep the damaged schedule", error)
    }
}
