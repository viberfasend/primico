package de.andi1984.cadence.ui.nav

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The window width size class, with Material's breakpoints — and the one place the two-pane
 * threshold is spelled (ADR 0011).
 *
 * Both shells measure the width the two panes would share — on the desktop the area beside the
 * sidebar, on Android the window — and ask [of]. They cannot drift apart, because neither holds a
 * number of its own. Measured from the layout rather than read from `androidx.window`, so `:ui`
 * takes no Android-only dependency and the desktop gets the same answer; hinge postures are not
 * considered (#48 leaves `WindowLayoutInfo` for later).
 */
enum class WindowWidthClass {
    Compact,
    Medium,
    Expanded,
    ;

    /**
     * Expanded draws list and detail side by side; anything narrower pushes a detail over the
     * list, as a phone does. At the threshold each pane is still about a phone's width
     * ([LIST_PANE_FRACTION] of it, ~350dp, for the list; ~490dp for the detail), which is what
     * the screens were designed for.
     */
    val showsTwoPanes: Boolean get() = this == Expanded

    companion object {
        /** Material's medium breakpoint. */
        val MEDIUM_MIN_WIDTH: Dp = 600.dp

        /** Material's expanded breakpoint, and the two-pane threshold on every platform. */
        val EXPANDED_MIN_WIDTH: Dp = 840.dp

        /** How much of the shared width the list keeps once a detail pane opens beside it. */
        const val LIST_PANE_FRACTION: Float = 0.42f

        fun of(width: Dp): WindowWidthClass = when {
            width >= EXPANDED_MIN_WIDTH -> Expanded
            width >= MEDIUM_MIN_WIDTH -> Medium
            else -> Compact
        }
    }
}
