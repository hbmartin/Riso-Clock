package me.haroldmartin.risoclock.look

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.haroldmartin.riso.RisoBorders
import me.haroldmartin.riso.RisoColors
import me.haroldmartin.riso.RisoLayoutTokens
import me.haroldmartin.riso.RisoShapes
import me.haroldmartin.riso.RisoTheme
import me.haroldmartin.riso.RisoThemeDefaults
import me.haroldmartin.riso.RisoTypography
import me.haroldmartin.risoclock.R
import me.haroldmartin.risoclock.settings.ThemeChoice

internal val Serif = FontFamily(
    Font(R.font.source_serif_light, FontWeight.Light),
    Font(R.font.source_serif, FontWeight.Normal),
    Font(R.font.source_serif_italic, FontWeight.Normal, FontStyle.Italic),
)

private val typography = with(RisoThemeDefaults.typography) {
    copy(
        heading = heading.copy(fontFamily = Serif, fontWeight = FontWeight.Normal),
        title = title.copy(fontFamily = Serif, fontWeight = FontWeight.Normal),
        subheading = subheading.copy(fontFamily = Serif, fontWeight = FontWeight.Normal, fontSize = 20.sp),
        body = body.copy(letterSpacing = 0.sp),
    )
}

private val layout = RisoLayoutTokens(
    singlePaneMaxWidth = 1000.dp,
    screenPadding = 20.dp,
)

/** Large digits that keep their width, so a new minute redraws only the digits that changed. */
@Composable
@ReadOnlyComposable
internal fun digitStyle(size: TextUnit, weight: FontWeight = FontWeight.Light) = TextStyle(
    color = RisoTheme.colors.content,
    fontFamily = Serif,
    fontWeight = weight,
    fontSize = size,
    lineHeight = size * 1.1f,
    fontFeatureSettings = "tnum, lnum",
)

/** The small spaced capitals above a page's main content. */
internal val RisoTypography.overline: TextStyle
    get() = supporting.copy(letterSpacing = 2.sp)

@Composable
@ReadOnlyComposable
internal fun ThemeChoice.palette(): RisoColors = when (this) {
    ThemeChoice.System -> RisoThemeDefaults.systemThemeColors()
    ThemeChoice.Paper -> RisoThemeDefaults.colors
    ThemeChoice.Ink -> RisoThemeDefaults.darkColors
}

@Composable
internal fun ClockTheme(choice: ThemeChoice, content: @Composable () -> Unit) {
    RisoTheme(
        colors = choice.palette(),
        typography = typography,
        borders = RisoBorders(standard = 1.5.dp, strong = 2.5.dp),
        shapes = RisoShapes(
            surface = RoundedCornerShape(15.dp),
            control = RoundedCornerShape(10.dp),
            switch = CircleShape,
        ),
        layout = layout,
        content = content,
    )
}
