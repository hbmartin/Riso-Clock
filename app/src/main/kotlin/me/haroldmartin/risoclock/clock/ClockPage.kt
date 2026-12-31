package me.haroldmartin.risoclock.clock

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.core.content.ContextCompat
import me.haroldmartin.riso.RisoHideSystemBars
import me.haroldmartin.riso.RisoRadioRow
import me.haroldmartin.riso.RisoScaffold
import me.haroldmartin.riso.RisoTheme
import me.haroldmartin.riso.RisoTopBar
import me.haroldmartin.riso.risoClickable
import me.haroldmartin.risoclock.R
import me.haroldmartin.risoclock.look.Page
import me.haroldmartin.risoclock.look.PageContext
import me.haroldmartin.risoclock.look.TimeText
import me.haroldmartin.risoclock.look.day
import me.haroldmartin.risoclock.look.time
import me.haroldmartin.risoclock.settings.FaceChoice
import java.time.ZonedDateTime

private val FaceChoice.title: Int
    get() = when (this) {
        FaceChoice.Digits -> R.string.face_digits
        FaceChoice.Dial -> R.string.face_dial
        FaceChoice.Plate -> R.string.face_plate
        FaceChoice.Words -> R.string.face_words
    }

/** The Clock tab: one large clock. A tap opens it on the full screen. */
@Composable
internal fun ClockPage(
    face: FaceChoice,
    now: ZonedDateTime,
    text: TimeText,
    onOpenDesk: () -> Unit,
    topBar: @Composable () -> Unit,
) {
    RisoScaffold(
        scrollPanes = false,
        topBar = topBar,
        primaryPane = {
            ClickableFace(
                face = face,
                now = now,
                text = text,
                clickLabel = stringResource(R.string.full_screen),
                onClick = onOpenDesk,
            )
        },
    )
}

@Composable
private fun ClickableFace(
    face: FaceChoice,
    now: ZonedDateTime,
    text: TimeText,
    clickLabel: String,
    onClick: () -> Unit,
) {
    val spoken = "${text.time(now)}, ${text.day(now)}"
    Box(
        modifier = Modifier
            .fillMaxSize()
            .risoClickable(role = Role.Button, onClickLabel = clickLabel, onClick = onClick)
            .semantics { contentDescription = spoken }
            .padding(RisoTheme.spacing.medium),
        contentAlignment = Alignment.Center,
    ) {
        Face(choice = face, now = now, text = text, modifier = Modifier.clearAndSetSemantics {})
    }
}

/** The clock alone on the screen. It keeps the screen on only while the device is plugged in. */
@Composable
internal fun DeskPage(face: FaceChoice, now: ZonedDateTime, text: TimeText, onClose: () -> Unit) {
    RisoHideSystemBars()
    KeepScreenOnWhilePluggedIn()
    Box(Modifier.fillMaxSize().background(RisoTheme.colors.background)) {
        ClickableFace(
            face = face,
            now = now,
            text = text,
            clickLabel = stringResource(R.string.leave_full_screen),
            onClick = onClose,
        )
    }
}

@Composable
private fun KeepScreenOnWhilePluggedIn() {
    val context = LocalContext.current
    val activity = LocalActivity.current
    DisposableEffect(context, activity) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                activity?.keepScreenOn(intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0)
            }
        }
        // The system repeats the last battery state as soon as the receiver is there.
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose {
            context.unregisterReceiver(receiver)
            activity?.keepScreenOn(false)
        }
    }
}

private fun Activity.keepScreenOn(isOn: Boolean) {
    val flag = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
    if (isOn) window.addFlags(flag) else window.clearFlags(flag)
}

/** Shows the four faces at once to choose from. */
@Composable
internal fun FacesPage(
    selected: FaceChoice,
    page: PageContext,
    onSelect: (FaceChoice) -> Unit,
    onBack: () -> Unit,
) {
    Page(
        topBar = { RisoTopBar(title = stringResource(R.string.faces), onBack = onBack) },
        paging = page.paging,
        spacing = RisoTheme.spacing.large,
    ) {
        FaceChoice.entries.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(RisoTheme.spacing.large)) {
                pair.forEach { face ->
                    Column(Modifier.weight(1f)) {
                        Miniature(
                            choice = face,
                            now = page.now,
                            text = page.text,
                            modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
                        )
                        RisoRadioRow(selected = face == selected, onClick = { onSelect(face) }) {
                            Text(stringResource(face.title))
                        }
                    }
                }
            }
        }
    }
}
