package de.andi1984.cadence.ui.nav

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue

/**
 * Where the app can be — the shared vocabulary of navigation intent (ADR 0011).
 *
 * The desktop stores routes as these values directly; Android's `NavHost` stores them as strings
 * and translates at its edge. Either way the *rule* below — what is a detail, what goes in the
 * second pane — is decided here once.
 */
sealed interface Route {
    data object Today : Route
    data object Upcoming : Route
    data object Inbox : Route
    data object Projects : Route
    data object Calendar : Route
    data object Stats : Route
    data object Search : Route
    data object Settings : Route
    data object Triage : Route
    data object Tags : Route
    data class TaskDetail(val taskId: String) : Route
    data class ProjectDetail(val projectId: String) : Route
    data class TagDetail(val tagId: String) : Route

    /**
     * Detail routes fill the second pane when the window is wide enough, rather than replacing
     * the list (issue #131). Everything else is a whole-window destination.
     *
     * A tag's list is a detail route for the same reason a project's is: the sidebar names it, so
     * clicking one on a wide window should fill the pane beside the sidebar rather than take the
     * whole window over.
     */
    val isDetail: Boolean
        get() = this is TaskDetail || this is ProjectDetail || this is TagDetail

    companion object {
        // A function, not a stored list: a companion property naming the nested objects is
        // initialised while those objects may still be initialising, and reads back nulls.
        private fun simple(): List<Route> =
            listOf(Today, Upcoming, Inbox, Projects, Calendar, Stats, Search, Settings, Triage, Tags)

        /** A stable string for saved state; [decode] reads it back. */
        fun encode(route: Route): String = when (route) {
            is TaskDetail -> "task:${route.taskId}"
            is ProjectDetail -> "project:${route.projectId}"
            is TagDetail -> "tag:${route.tagId}"
            else -> route.toString()
        }

        /** The inverse of [encode]; anything it does not recognise is null, never a throw. */
        fun decode(value: String): Route? = when {
            value.startsWith("task:") -> TaskDetail(value.removePrefix("task:"))
            value.startsWith("project:") -> ProjectDetail(value.removePrefix("project:"))
            value.startsWith("tag:") -> TagDetail(value.removePrefix("tag:"))
            else -> simple().firstOrNull { it.toString() == value }
        }
    }
}

/**
 * What a shell whose own stack owns destinations must do after the width changed — see
 * [CadenceNavigator.onHostedWidthChanged].
 */
sealed interface PaneHandover {
    /** Nothing moves. */
    data object None : PaneHandover

    /** The pane closed while narrowing; push [route] onto the host's stack so it stays on screen. */
    data class PushToHost(val route: Route) : PaneHandover

    /** The host's top destination moved into the pane while widening; pop it off the host's stack. */
    data class PopFromHost(val route: Route) : PaneHandover
}

/**
 * The back stack, a forward stack, and the detail pane's current occupant.
 *
 * Two-pane and single-pane are the same navigator seen from two widths: [go] puts a detail route
 * in [detail] when [twoPane] is set and pushes it as a destination otherwise, and [back] undoes
 * whichever of the two happened. That is what keeps `Esc` and `Alt`+`←` meaning one thing while
 * the window is being resized across the threshold (ADR 0003, decision 7).
 *
 * It is driven two ways (ADR 0011):
 *
 * - **Whole.** The desktop has no navigation library, so it uses everything here: [switchTo],
 *   [go], [back], [forward] and [onWidthChanged]. [current] is what its list pane draws.
 * - **Pane only.** Android's `androidx.navigation.compose` keeps owning destinations, the system
 *   back gesture and the state it restores, so the navigator is the source of truth for the
 *   detail pane and nothing else: [openInPane], [closePane], [paneOwnsBack] and
 *   [onHostedWidthChanged]. In that mode the navigator's own stacks are never touched and
 *   [current] stays [Route.Today] — the `NavHost` is what knows where the list pane is.
 */
@Stable
class CadenceNavigator {

    var twoPane: Boolean by mutableStateOf(false)
        private set

    private var backStack: List<Route> by mutableStateOf(listOf(Route.Today))
    private var forwardStack: List<Route> by mutableStateOf(emptyList())

    /** What the list pane draws. */
    val current: Route get() = backStack.last()

    /** What the detail pane draws, or null when it is empty. Always null in single-pane mode. */
    var detail: Route? by mutableStateOf(null)
        private set

    val canGoBack: Boolean
        get() = detail != null || backStack.size > 1 || current != Route.Today

    val canGoForward: Boolean get() = forwardStack.isNotEmpty()

    /** A top-level destination: replaces the stack, the way tapping a rail item always has. */
    fun switchTo(route: Route) {
        if (current == route && detail == null) return
        backStack = listOf(route)
        forwardStack = emptyList()
        detail = null
    }

    /** Opens [route], as a pane or as a destination depending on the width. */
    fun go(route: Route) {
        forwardStack = emptyList()
        if (twoPane && route.isDetail) {
            detail = route
        } else {
            if (current == route) return
            backStack = backStack + route
            detail = null
        }
    }

    /**
     * Undoes the last step: closes what the pane holds, pops a destination, or — when [switchTo]
     * replaced the stack and there is nothing to pop — goes home.
     *
     * That last case is what gives a screen's own back arrow meaning. The sidebar reaches its
     * screens with [switchTo], which deliberately forgets where you were; with a single entry
     * left, back used to fall through both branches and do nothing, so the arrow on Settings (and
     * on the Search and Tags screens) was dead. [Route.Today] is where "back" from the root of a
     * replaced stack ends, and the route it left is remembered forward, like every other back.
     */
    fun back() {
        when {
            detail != null -> detail = null
            backStack.size > 1 -> {
                forwardStack = forwardStack + backStack.last()
                backStack = backStack.dropLast(1)
            }
            current != Route.Today -> {
                forwardStack = forwardStack + current
                backStack = listOf(Route.Today)
            }
        }
    }

    fun forward() {
        val next = forwardStack.lastOrNull() ?: return
        forwardStack = forwardStack.dropLast(1)
        if (twoPane && next.isDetail) detail = next else backStack = backStack + next
    }

    /**
     * Keeps the two panes honest as the window crosses the threshold.
     *
     * Narrowing with a detail pane open pushes it onto the stack — it was on screen a moment ago
     * and must not vanish. Widening pulls a detail route off the top of the stack into the pane,
     * so the same window state means the same thing at either width.
     */
    fun onWidthChanged(enabled: Boolean) {
        if (enabled == twoPane) return
        twoPane = enabled
        if (enabled) {
            val top = backStack.last()
            if (top.isDetail && backStack.size > 1) {
                backStack = backStack.dropLast(1)
                detail = top
            }
        } else {
            detail?.let { open ->
                detail = null
                backStack = backStack + open
            }
        }
    }

    // ---- Pane only: a shell whose own stack owns destinations (Android's NavHost). ----

    /**
     * True while the pane holds something, which is exactly when the system back gesture is the
     * navigator's to answer: closing the pane. Otherwise back belongs to the host's stack.
     */
    val paneOwnsBack: Boolean get() = detail != null

    /**
     * Puts [route] in the pane when it is wide and [route] is a detail, and says whether it did.
     * False means the caller pushes [route] onto its own stack as it always has; nothing here
     * changed.
     */
    fun openInPane(route: Route): Boolean {
        if (!twoPane || !route.isDetail) return false
        detail = route
        return true
    }

    /** Empties the pane — back from it, or the host navigating somewhere new. */
    fun closePane() {
        detail = null
    }

    /**
     * [onWidthChanged]'s rule for a host that owns the stack: the same two moves, but handed back
     * to the caller instead of applied to the navigator's own stack.
     *
     * [hostTop] is the host's current destination, and [hostCanPop] whether anything sits beneath
     * it — a detail the app was *started* on (a reminder, a widget row) has nothing beneath it,
     * so it stays a destination rather than leaving an empty list behind the pane.
     */
    fun onHostedWidthChanged(enabled: Boolean, hostTop: Route?, hostCanPop: Boolean): PaneHandover {
        if (enabled == twoPane) return PaneHandover.None
        twoPane = enabled
        return if (enabled) {
            if (hostTop != null && hostTop.isDetail && hostCanPop) {
                detail = hostTop
                PaneHandover.PopFromHost(hostTop)
            } else {
                PaneHandover.None
            }
        } else {
            val open = detail ?: return PaneHandover.None
            detail = null
            PaneHandover.PushToHost(open)
        }
    }

    companion object {
        /**
         * Survives an Activity being recreated — a tablet rotated across the threshold is exactly
         * the case the pane rule exists for, and a plain `remember` would forget the pane.
         */
        val Saver: Saver<CadenceNavigator, List<String>> = Saver(
            save = { nav ->
                buildList {
                    add(nav.twoPane.toString())
                    add(nav.detail?.let(Route::encode).orEmpty())
                    add(nav.backStack.size.toString())
                    nav.backStack.forEach { add(Route.encode(it)) }
                    nav.forwardStack.forEach { add(Route.encode(it)) }
                }
            },
            restore = { saved -> restore(saved) },
        )

        internal fun restore(saved: List<String>): CadenceNavigator = CadenceNavigator().apply {
            twoPane = saved.getOrNull(0) == "true"
            detail = saved.getOrNull(1)?.takeIf { it.isNotEmpty() }?.let(Route::decode)
            val backSize = saved.getOrNull(2)?.toIntOrNull() ?: 0
            val back = saved.drop(3).take(backSize).mapNotNull(Route::decode)
            if (back.isNotEmpty()) backStack = back
            forwardStack = saved.drop(3 + backSize).mapNotNull(Route::decode)
        }
    }
}
