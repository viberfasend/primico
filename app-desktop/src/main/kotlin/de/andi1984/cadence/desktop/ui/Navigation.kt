package de.andi1984.cadence.desktop.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.unit.Dp
import de.andi1984.cadence.ui.nav.CadenceNavigator
import de.andi1984.cadence.ui.nav.WindowWidthClass

/**
 * The desktop's binding to `:ui`'s [CadenceNavigator] (ADR 0011).
 *
 * The navigator — back stack, forward stack, detail-pane occupant and the resize rule — used to
 * live here as `DesktopNavigator`. It moved to `:ui` so Android's tablets and foldables could use
 * the same rule; what stays is what only a desktop window has: it drives the navigator *whole*,
 * since there is no `NavHost` here (ADR 0001 §8), and reports the width beside the sidebar. The
 * key dispatch that calls [CadenceNavigator.back]/[CadenceNavigator.forward] is `Main.kt`'s.
 */
@Composable
internal fun TrackPaneWidth(navigator: CadenceNavigator, contentWidth: Dp) {
    // The area beside the sidebar is what the two panes share, so that is what is classified —
    // the same question Android asks of its whole window, answered by the same constant.
    val twoPane = WindowWidthClass.of(contentWidth).showsTwoPanes
    LaunchedEffect(twoPane) { navigator.onWidthChanged(twoPane) }
}
