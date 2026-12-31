package me.haroldmartin.risoclock.settings

import androidx.activity.compose.BackHandler
import androidx.annotation.RawRes
import androidx.annotation.StringRes
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import me.haroldmartin.riso.RisoPaging
import me.haroldmartin.riso.RisoSectionHeading
import me.haroldmartin.riso.RisoTheme
import me.haroldmartin.riso.RisoTopBar
import me.haroldmartin.riso.RisoValueRow
import me.haroldmartin.risoclock.R
import me.haroldmartin.risoclock.look.Page

/** What the app must show about work by others, as text files inside it. */
private enum class License(@StringRes val title: Int, @StringRes val covers: Int, @RawRes val file: Int) {
    App(title = R.string.license_gpl, covers = R.string.covers_app, file = R.raw.license_gpl),
    Apache(title = R.string.license_apache, covers = R.string.covers_apache, file = R.raw.license_apache),
    Notice(title = R.string.notices, covers = R.string.covers_apache, file = R.raw.notice),
    Font(title = R.string.license_ofl, covers = R.string.covers_font, file = R.raw.license_ofl),
}

/** What the app is, whom it owes thanks and under which terms. */
@Composable
internal fun AboutPage(paging: RisoPaging, onBack: () -> Unit) {
    var open by rememberSaveable { mutableStateOf<License?>(null) }
    val license = open
    BackHandler(enabled = license != null) { open = null }
    if (license == null) {
        val context = LocalContext.current
        val version = remember(context) {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
        }
        Page(topBar = { RisoTopBar(title = stringResource(R.string.about), onBack = onBack) }, paging = paging) {
            Text(stringResource(R.string.app_name), style = RisoTheme.typography.title)
            Text(stringResource(R.string.version, version))
            Text(stringResource(R.string.about_text))
            RisoSectionHeading(stringResource(R.string.credits))
            Text(stringResource(R.string.credit_lheure))
            Text(stringResource(R.string.credit_data))
            RisoSectionHeading(stringResource(R.string.licenses))
            License.entries.forEach { item ->
                RisoValueRow(
                    label = stringResource(item.title),
                    value = stringResource(item.covers),
                    onClick = { open = item },
                )
            }
        }
    } else {
        val resources = LocalResources.current
        val text = remember(resources, license) {
            resources.openRawResource(license.file).bufferedReader().use { it.readText() }
        }
        Page(
            topBar = { RisoTopBar(title = stringResource(license.title), onBack = { open = null }) },
            paging = paging,
        ) { Text(text, style = RisoTheme.typography.supporting) }
    }
}
