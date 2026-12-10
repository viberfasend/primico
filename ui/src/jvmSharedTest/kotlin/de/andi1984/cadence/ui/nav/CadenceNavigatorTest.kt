package de.andi1984.cadence.ui.nav

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.ui.unit.dp
import org.junit.Test

/**
 * The navigator both shells drive (ADR 0011): wholly on the desktop, pane-only on Android.
 *
 * Plain state and plain Kotlin, so it is testable — which is the point: the interesting behaviour
 * is not "push a route" but what happens when the window is resized across the two-pane threshold
 * with a detail open, and that is exactly the case nobody re-checks by hand. Moved here from
 * `:app-desktop`'s `DesktopNavigatorTest` when the navigator moved to `:ui`.
 */
class CadenceNavigatorTest {

    private fun navigator(twoPane: Boolean = false) = CadenceNavigator().apply {
        onWidthChanged(twoPane)
    }

    @Test
    fun `a top-level destination replaces the stack rather than growing it`() {
        val navigator = navigator()

        navigator.go(Route.TaskDetail("t1"))
        navigator.switchTo(Route.Inbox)

        assertEquals(Route.Inbox, navigator.current)
        // `canGoBack` is true even here — home is somewhere to go — so the thing that proves the
        // stack was replaced and not grown is where one step back lands, not whether it may.
        navigator.back()
        assertEquals(Route.Today, navigator.current)
    }

    @Test
    fun `back and forward walk the same path in both directions`() {
        val navigator = navigator()

        navigator.go(Route.Search)
        navigator.go(Route.TaskDetail("t1"))
        navigator.back()

        assertEquals(Route.Search, navigator.current)
        assertTrue(navigator.canGoForward)

        navigator.forward()
        assertEquals(Route.TaskDetail("t1"), navigator.current)
    }

    @Test
    fun `going somewhere new drops the forward stack`() {
        val navigator = navigator()
        navigator.go(Route.Search)
        navigator.back()

        navigator.go(Route.Settings)

        assertFalse(navigator.canGoForward)
    }

    @Test
    fun `in two-pane mode a detail route fills the pane instead of the window`() {
        val navigator = navigator(twoPane = true)

        navigator.go(Route.TaskDetail("t1"))

        assertEquals(Route.Today, navigator.current)
        assertEquals(Route.TaskDetail("t1"), navigator.detail)
        // Esc still means "close what I opened".
        navigator.back()
        assertNull(navigator.detail)
        assertEquals(Route.Today, navigator.current)
    }

    @Test
    fun `narrowing the window keeps an open detail on screen`() {
        val navigator = navigator(twoPane = true)
        navigator.go(Route.TaskDetail("t1"))

        navigator.onWidthChanged(false)

        // It was on screen a moment ago; dropping it would be the window eating the user's work.
        assertNull(navigator.detail)
        assertEquals(Route.TaskDetail("t1"), navigator.current)
    }

    @Test
    fun `widening the window moves a detail destination into the pane`() {
        val navigator = navigator()
        navigator.go(Route.TaskDetail("t1"))

        navigator.onWidthChanged(true)

        assertEquals(Route.Today, navigator.current)
        assertEquals(Route.TaskDetail("t1"), navigator.detail)
    }

    @Test
    fun `a non-detail route stays a destination at any width`() {
        val navigator = navigator()
        navigator.go(Route.Settings)

        navigator.onWidthChanged(true)

        assertEquals(Route.Settings, navigator.current)
        assertNull(navigator.detail)
    }

    @Test
    fun `back at the root does nothing`() {
        val navigator = navigator()

        navigator.back()

        assertEquals(Route.Today, navigator.current)
    }

    @Test
    fun `back from a rail destination leaves it for home`() {
        val navigator = navigator()
        // The sidebar reaches its screens with `switchTo`, which replaces the stack instead of
        // growing it; back used to need two entries and so did nothing at all on Settings.
        navigator.switchTo(Route.Settings)

        navigator.back()

        assertEquals(Route.Today, navigator.current)
        assertTrue(navigator.canGoForward)

        navigator.forward()
        assertEquals(Route.Settings, navigator.current)
    }

    @Test
    fun `switching away closes the detail pane`() {
        val navigator = navigator(twoPane = true)
        navigator.go(Route.ProjectDetail("p1"))

        navigator.switchTo(Route.Upcoming)

        assertNull(navigator.detail)
        assertEquals(Route.Upcoming, navigator.current)
    }

    // ---- Pane only: how Android drives it, with `NavHost` owning destinations and back. ----
    //
    // ADR 0011's risk: `androidx.navigation.compose` keeps the system back gesture, so the
    // navigator may answer back only while the pane holds something, and must never grow a stack
    // of its own that could disagree with the host's about what "back" means.

    private fun hosted(twoPane: Boolean) = CadenceNavigator().apply {
        onHostedWidthChanged(twoPane, hostTop = Route.Today, hostCanPop = false)
    }

    @Test
    fun `pane-only back is the navigator's exactly while the pane is open`() {
        val navigator = hosted(twoPane = true)
        assertFalse(navigator.paneOwnsBack)

        assertTrue(navigator.openInPane(Route.TaskDetail("t1")))
        assertTrue(navigator.paneOwnsBack)

        navigator.closePane()

        // Back is the host's again: the NavHost pops, the navigator is not consulted.
        assertFalse(navigator.paneOwnsBack)
        assertNull(navigator.detail)
    }

    @Test
    fun `pane-only use never touches the navigator's own stacks`() {
        val navigator = hosted(twoPane = true)

        navigator.openInPane(Route.TaskDetail("t1"))
        navigator.openInPane(Route.ProjectDetail("p1"))
        navigator.closePane()

        assertEquals(Route.Today, navigator.current)
        assertFalse(navigator.canGoBack)
        assertFalse(navigator.canGoForward)
    }

    @Test
    fun `a narrow window leaves opening to the host`() {
        val navigator = hosted(twoPane = false)

        assertFalse(navigator.openInPane(Route.TaskDetail("t1")))

        assertNull(navigator.detail)
        assertFalse(navigator.paneOwnsBack)
    }

    @Test
    fun `a whole-window route never goes in the pane`() {
        val navigator = hosted(twoPane = true)

        assertFalse(navigator.openInPane(Route.Settings))
        assertNull(navigator.detail)
    }

    @Test
    fun `narrowing hands the open pane to the host to push`() {
        val navigator = hosted(twoPane = true)
        navigator.openInPane(Route.TaskDetail("t1"))

        val handover = navigator.onHostedWidthChanged(false, hostTop = Route.Today, hostCanPop = false)

        assertEquals(PaneHandover.PushToHost(Route.TaskDetail("t1")), handover)
        assertNull(navigator.detail)
        assertEquals(Route.Today, navigator.current)
    }

    @Test
    fun `widening takes a detail off the host's stack into the pane`() {
        val navigator = hosted(twoPane = false)

        val handover = navigator.onHostedWidthChanged(
            true, hostTop = Route.TaskDetail("t1"), hostCanPop = true,
        )

        assertEquals(PaneHandover.PopFromHost(Route.TaskDetail("t1")), handover)
        assertEquals(Route.TaskDetail("t1"), navigator.detail)
    }

    @Test
    fun `widening leaves a detail the app started on as a destination`() {
        val navigator = CadenceNavigator()

        // A reminder opened the task as the NavHost's start destination: nothing is beneath it,
        // so moving it into the pane would leave an empty list beside it.
        val handover = navigator.onHostedWidthChanged(
            true, hostTop = Route.TaskDetail("t1"), hostCanPop = false,
        )

        assertEquals(PaneHandover.None, handover)
        assertNull(navigator.detail)
        assertTrue(navigator.twoPane)
    }

    @Test
    fun `an unchanged width hands nothing over`() {
        val navigator = hosted(twoPane = true)
        navigator.openInPane(Route.TaskDetail("t1"))

        val handover = navigator.onHostedWidthChanged(true, hostTop = Route.Today, hostCanPop = false)

        assertEquals(PaneHandover.None, handover)
        assertEquals(Route.TaskDetail("t1"), navigator.detail)
    }

    // ---- Saved state and the threshold. ----

    @Test
    fun `the saver round-trips stacks, pane and width`() {
        val navigator = navigator(twoPane = true)
        navigator.go(Route.Search)
        navigator.go(Route.Settings)
        navigator.back()
        navigator.go(Route.TagDetail("g1"))

        val saved = with(CadenceNavigator.Saver) {
            object : SaverScope { override fun canBeSaved(value: Any) = true }.save(navigator)
        }!!
        val restored = CadenceNavigator.Saver.restore(saved)!!

        assertTrue(restored.twoPane)
        assertEquals(Route.TagDetail("g1"), restored.detail)
        assertEquals(Route.Search, restored.current)
        restored.back()
        restored.back()
        assertEquals(Route.Today, restored.current)
    }

    @Test
    fun `every route survives encoding`() {
        val routes = listOf(
            Route.Today, Route.Upcoming, Route.Inbox, Route.Projects, Route.Calendar, Route.Stats,
            Route.Search, Route.Settings, Route.Triage, Route.Tags,
            Route.TaskDetail("0190-a"), Route.ProjectDetail("p:1"), Route.TagDetail("g"),
        )
        routes.forEach { assertEquals(it, Route.decode(Route.encode(it))) }
        assertNull(Route.decode("nonsense"))
    }

    @Test
    fun `two panes start at the expanded breakpoint and not before`() {
        assertEquals(WindowWidthClass.Compact, WindowWidthClass.of(599.dp))
        assertEquals(WindowWidthClass.Medium, WindowWidthClass.of(600.dp))
        assertFalse(WindowWidthClass.of(839.dp).showsTwoPanes)
        assertTrue(WindowWidthClass.of(840.dp).showsTwoPanes)
        assertTrue(WindowWidthClass.of(1280.dp).showsTwoPanes)
    }
}
