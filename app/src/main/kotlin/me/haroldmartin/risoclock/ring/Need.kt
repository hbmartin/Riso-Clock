package me.haroldmartin.risoclock.ring

import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.getSystemService
import androidx.lifecycle.compose.LifecycleResumeEffect

/** What an alarm needs from the device so that nobody oversleeps. */
internal enum class Need { ExactTime, Notifications, FullScreen, Battery }

private val Context.missingNeeds: Set<Need>
    get() {
        val isFullScreenAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
            getSystemService<NotificationManager>()?.canUseFullScreenIntent() == true
        val isLeftAlone = getSystemService<PowerManager>()?.isIgnoringBatteryOptimizations(packageName) == true
        return buildMap {
            put(Need.ExactTime, isExactWakingAllowed)
            put(Need.Notifications, areNoticesAllowed)
            put(Need.FullScreen, isFullScreenAllowed)
            put(Need.Battery, isLeftAlone)
        }.filterValues { isGranted -> !isGranted }.keys
    }

/** What is missing now. It looks again whenever the user comes back to the app. */
@Composable
internal fun rememberMissingNeeds(): Set<Need> {
    val context = LocalContext.current
    var missing by remember(context) { mutableStateOf(context.missingNeeds) }
    LifecycleResumeEffect(context) {
        missing = context.missingNeeds
        onPauseOrDispose {}
    }
    return missing
}
