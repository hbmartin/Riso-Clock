package me.haroldmartin.risoclock.alarm

import android.content.Context
import android.database.Cursor
import android.media.RingtoneManager
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.net.toUri
import me.haroldmartin.risoclock.schedule.Sound
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val Context.soundFolder: File
    get() = File(createDeviceProtectedStorageContext().filesDir, "sounds")

private fun <T> Cursor.rows(read: Cursor.() -> T): List<T> = generateSequence {
    if (moveToNext()) read() else null
}.toList()

/** The alarm sounds that came with the device. */
internal suspend fun Context.deviceSounds(dispatcher: CoroutineDispatcher = Dispatchers.IO): List<Sound.Custom> =
    withContext(dispatcher) {
        val manager = RingtoneManager(this@deviceSounds).apply { setType(RingtoneManager.TYPE_ALARM) }
        // The manager closes this cursor itself.
        manager.cursor.rows {
            Sound.Custom(
                uri = manager.getRingtoneUri(position).toString(),
                name = getString(RingtoneManager.TITLE_COLUMN_INDEX),
            )
        }
    }

/**
 * Copies a file the user picked into the app, so that it still plays after the original is gone and before the first
 * unlock. Returns null when it can't be read.
 */
internal suspend fun Context.importSound(source: Uri, dispatcher: CoroutineDispatcher = Dispatchers.IO): Sound.Custom? =
    withContext(dispatcher) {
        val target = File(soundFolder.apply { mkdirs() }, UUID.randomUUID().toString())
        try {
            val copied = contentResolver.openInputStream(source)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
            copied?.let { Sound.Custom(uri = target.toUri().toString(), name = nameOf(source)) }
        } catch (_: IOException) {
            target.delete()
            null
        } catch (_: SecurityException) {
            null
        }
    }

private fun Context.nameOf(source: Uri): String {
    val columns = arrayOf(OpenableColumns.DISPLAY_NAME)
    val name = contentResolver.query(source, columns, null, null, null)?.use { cursor ->
        cursor.rows { getString(0) }.firstOrNull()
    }
    return name?.substringBeforeLast('.') ?: source.lastPathSegment.orEmpty()
}

/** Deletes copies that nothing uses any more. A copy from today stays, in case an alarm is still being edited. */
internal suspend fun Context.pruneSounds(used: Set<Sound>, dispatcher: CoroutineDispatcher = Dispatchers.IO) {
    withContext(dispatcher) {
        val kept = used.filterIsInstance<Sound.Custom>().map { it.uri }
        val yesterday = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(1)
        soundFolder.listFiles().orEmpty()
            .filter { file -> file.toUri().toString() !in kept && file.lastModified() < yesterday }
            .forEach(File::delete)
    }
}
