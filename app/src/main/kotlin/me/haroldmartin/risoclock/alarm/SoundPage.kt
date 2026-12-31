package me.haroldmartin.risoclock.alarm

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RawRes
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import me.haroldmartin.riso.RisoButton
import me.haroldmartin.riso.RisoPaging
import me.haroldmartin.riso.RisoRadioRow
import me.haroldmartin.riso.RisoScaffold
import me.haroldmartin.riso.RisoTopBar
import me.haroldmartin.riso.RisoUndoBar
import me.haroldmartin.risoclock.R
import me.haroldmartin.risoclock.look.IconLabel
import me.haroldmartin.risoclock.look.PagedList
import me.haroldmartin.risoclock.ring.Voice
import me.haroldmartin.risoclock.ring.play
import me.haroldmartin.risoclock.schedule.Sound
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val SAMPLE = 8_000L

/** Chooses a sound. Picking one plays a few seconds of it. */
@Composable
internal fun SoundPage(
    selected: Sound,
    @RawRes bundled: Int,
    paging: RisoPaging,
    onPick: (Sound) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val device by produceState(initialValue = emptyList(), context) { value = context.deviceSounds() }
    var sample by remember { mutableStateOf<Sound?>(null) }
    var hasFailed by remember { mutableStateOf(false) }
    val pick = { sound: Sound ->
        sample = sound
        onPick(sound)
    }
    Sample(sound = sample, bundled = bundled)
    val own = listOf(selected).filter { it is Sound.Custom && it !in device }
    val options = listOf(Sound.Default, Sound.Bundled, Sound.Silent) + own + device
    RisoScaffold(
        scrollPanes = false,
        topBar = {
            RisoTopBar(title = stringResource(R.string.sound), onBack = onBack) {
                AddFileButton(onAdd = pick, onFailure = { hasFailed = true })
            }
        },
        bottomBar = {
            if (hasFailed) {
                RisoUndoBar(
                    message = stringResource(R.string.cannot_read_sound),
                    onUndo = { hasFailed = false },
                    undoLabel = stringResource(R.string.ok),
                )
            }
        },
        primaryPane = {
            PagedList(items = options, itemKey = Sound::toString, paging = paging) { sound ->
                RisoRadioRow(selected = sound == selected, onClick = { pick(sound) }) { Text(sound.title()) }
            }
        },
    )
}

@Composable
private fun AddFileButton(onAdd: (Sound) -> Unit, onFailure: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val choose = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { file ->
        if (file != null) {
            scope.launch {
                val sound = context.importSound(file)
                if (sound == null) onFailure() else onAdd(sound)
            }
        }
    }
    RisoButton(onClick = { choose.launch(arrayOf("audio/*", "application/ogg")) }) {
        IconLabel(icon = R.drawable.ic_sound, text = stringResource(R.string.add_file))
    }
}

@Composable
private fun Sample(sound: Sound?, @RawRes bundled: Int) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(sound, lifecycle) {
        if (sound != null) {
            // Leaving the app stops the sample.
            withTimeoutOrNull(SAMPLE) {
                lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    context.play(Voice(sound = sound, bundled = bundled))
                }
            }
        }
    }
}
