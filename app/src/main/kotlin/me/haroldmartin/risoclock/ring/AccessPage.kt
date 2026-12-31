package me.haroldmartin.risoclock.ring

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import me.haroldmartin.riso.RisoButton
import me.haroldmartin.riso.RisoGlyph
import me.haroldmartin.riso.RisoGlyphKind
import me.haroldmartin.riso.RisoListItem
import me.haroldmartin.riso.RisoPaging
import me.haroldmartin.riso.RisoTheme
import me.haroldmartin.riso.RisoTopBar
import me.haroldmartin.risoclock.R
import me.haroldmartin.risoclock.look.Page

private val Need.title: Int
    get() = when (this) {
        Need.ExactTime -> R.string.need_exact_time
        Need.Notifications -> R.string.need_notifications
        Need.FullScreen -> R.string.need_full_screen
        Need.Battery -> R.string.need_battery
    }

private val Need.reason: Int
    get() = when (this) {
        Need.ExactTime -> R.string.need_exact_time_why
        Need.Notifications -> R.string.need_notifications_why
        Need.FullScreen -> R.string.need_full_screen_why
        Need.Battery -> R.string.need_battery_why
    }

/** One plain page with everything that alarms and timers need, and a button for each thing still missing. */
@Composable
internal fun AccessPage(missing: Set<Need>, paging: RisoPaging, onBack: () -> Unit) {
    val context = LocalContext.current
    // The page looks again when it resumes, so the answers themselves aren't needed here.
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        if (!isGranted) context.openSettingsFor(Need.Notifications)
    }
    Page(topBar = { RisoTopBar(title = stringResource(R.string.access_title), onBack = onBack) }, paging = paging) {
        Text(stringResource(R.string.access_intro))
        Need.entries.forEach { need ->
            NeedRow(
                need = need,
                isMissing = need in missing,
                onAllow = {
                    if (need == Need.Notifications && isAskingPossible) {
                        ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        context.openSettingsFor(need)
                    }
                },
            )
        }
        if (Build.MANUFACTURER.equals("ONYX", ignoreCase = true)) {
            Text(stringResource(R.string.access_boox), style = RisoTheme.typography.supporting)
        }
        RisoButton(onClick = onBack) { Text(stringResource(R.string.done)) }
    }
}

private val isAskingPossible = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

@Composable
private fun NeedRow(need: Need, isMissing: Boolean, onAllow: () -> Unit) {
    RisoListItem(
        title = { Text(stringResource(need.title), style = RisoTheme.typography.label) },
        supporting = { Text(stringResource(need.reason)) },
        trailing = {
            if (isMissing) {
                RisoButton(onClick = onAllow) { Text(stringResource(R.string.allow)) }
            } else {
                RisoGlyph(RisoGlyphKind.Check)
            }
        },
    )
}

// Waking someone up is one of the uses for which the system lets an app ask to be left alone by battery saving.
@SuppressLint("BatteryLife", "InlinedApi")
private fun Context.openSettingsFor(need: Need) {
    val app: Uri = "package:$packageName".toUri()
    val page = when (need) {
        Need.ExactTime -> Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, app)

        Need.Notifications -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)

        Need.FullScreen -> Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, app)

        Need.Battery -> Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, app)
    }
    // Some e-readers leave these pages out. The app's own page in the system settings is always there.
    if (!open(page)) open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app))
}

private fun Context.open(page: Intent): Boolean = try {
    startActivity(page.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (_: ActivityNotFoundException) {
    false
}
