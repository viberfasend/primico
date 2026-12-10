package de.andi1984.cadence.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Which bubble a hover over a control draws — the rule [ShortcutTooltip] reads, kept apart from
 * the composable so it can be pinned without a Compose test runtime.
 */
class ControlTooltipTest {

    /** What a phone gets: no keys bound, no label tooltips. */
    private val android = object : ShortcutHints {
        override fun keysFor(action: HintedAction): String? = null
    }

    /** What a pointer shell gets: one bound key, and a label on everything else. */
    private val desktop = object : ShortcutHints {
        override fun keysFor(action: HintedAction): String? =
            if (action == HintedAction.Search) "Ctrl+F" else null

        override val labelsEveryControl: Boolean get() = true
    }

    @Test
    fun `android draws no tooltip on a control no key reaches`() {
        assertNull(android.tooltipFor("Delete task", keys = null))
    }

    @Test
    fun `the default hints draw no label tooltips`() {
        assertEquals(false, android.labelsEveryControl)
    }

    @Test
    fun `the desktop names a control no key reaches`() {
        assertEquals(ControlTooltip("Delete task", null), desktop.tooltipFor("Delete task", keys = null))
    }

    @Test
    fun `a bound control shows its keys beside its name`() {
        val keys = desktop.keysFor(HintedAction.Search)
        assertEquals(ControlTooltip("Search", "Ctrl+F"), desktop.tooltipFor("Search", keys))
    }

    @Test
    fun `keys earn a tooltip even where the shell does not label every control`() {
        // The arrangement before label tooltips existed, which a shell can still choose.
        assertEquals(ControlTooltip("Search", "Ctrl+F"), android.tooltipFor("Search", "Ctrl+F"))
    }

    @Test
    fun `a blank label draws nothing, so a control with no icon showing hovers no empty bubble`() {
        assertNull(desktop.tooltipFor("", keys = null))
        assertNull(desktop.tooltipFor("  ", keys = null))
    }
}
