package de.andi1984.cadence.ui.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.RippleDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.andi1984.cadence.ui.components.CadenceIndication
import de.andi1984.cadence.ui.format.LocalAppLocale
import de.andi1984.cadence.ui.settings.Density
import de.andi1984.cadence.ui.settings.ThemeChoice
import java.util.Locale

/** Row metrics for the two densities the design specifies: 64dp comfortable, 52dp compact. */
data class CadenceDensity(
    val rowMinHeight: Dp,
    val rowVerticalPadding: Dp,
    val showMetaLine: Boolean,
    val checkboxSize: Dp,
)

val ComfortableDensity = CadenceDensity(
    rowMinHeight = 64.dp,
    rowVerticalPadding = 12.dp,
    showMetaLine = true,
    checkboxSize = 24.dp,
)

val CompactDensity = CadenceDensity(
    rowMinHeight = 52.dp,
    rowVerticalPadding = 6.dp,
    showMetaLine = false,
    checkboxSize = 22.dp,
)

val LocalCadenceDensity = staticCompositionLocalOf { ComfortableDensity }

/**
 * Material's own ripple, with a focus layer that can be seen (#133). Buttons, icon buttons, chips
 * and switches show keyboard focus only as the ripple's state layer, and the default 10% of the
 * content colour all but vanishes on the dark theme's surfaces. 24% reads as "this one" in both
 * themes; press, drag and hover keep Material's values. A touchscreen never shows a focus layer,
 * so Android looks the same until a keyboard drives it.
 */
private val CadenceRippleConfiguration = RippleConfiguration(
    rippleAlpha = RippleAlpha(
        draggedAlpha = RippleDefaults.RippleAlpha.draggedAlpha,
        focusedAlpha = 0.24f,
        hoveredAlpha = RippleDefaults.RippleAlpha.hoveredAlpha,
        pressedAlpha = RippleDefaults.RippleAlpha.pressedAlpha,
    ),
)

/**
 * [locale] is passed in rather than read here: the shell is what knows where the app language
 * comes from — Android's per-app picker, a desktop setting — and every formatter downstream
 * reads it back through `currentLocale()`.
 */
@Composable
fun CadenceTheme(
    theme: ThemeChoice = ThemeChoice.SYSTEM,
    density: Density = Density.COMFORTABLE,
    locale: Locale = Locale.getDefault(),
    content: @Composable () -> Unit,
) {
    val dark = when (theme) {
        ThemeChoice.SYSTEM -> isSystemInDarkTheme()
        ThemeChoice.LIGHT -> false
        ThemeChoice.DARK -> true
    }
    val colorScheme = if (dark) CadenceDarkColors else CadenceLightColors
    val extendedColors = if (dark) DarkCadenceColors else LightCadenceColors
    val densityMetrics = when (density) {
        Density.COMFORTABLE -> ComfortableDensity
        Density.COMPACT -> CompactDensity
    }

    CompositionLocalProvider(
        LocalCadenceColors provides extendedColors,
        LocalCadenceDensity provides densityMetrics,
        LocalAppLocale provides locale,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CadenceTypography,
        ) {
            // Inside MaterialTheme, which provides its own ripple as LocalIndication: these two
            // have to win over it. Hover and focus for every row (#133) — see CadenceIndication.
            val indication = remember(colorScheme) {
                CadenceIndication(
                    hoverColor = colorScheme.onSurface.copy(alpha = CadenceIndication.HOVER_ALPHA),
                    focusRingColor = colorScheme.primary,
                    focusRingInnerColor = colorScheme.surface,
                )
            }
            CompositionLocalProvider(
                LocalIndication provides indication,
                LocalRippleConfiguration provides CadenceRippleConfiguration,
                content = content,
            )
        }
    }
}
