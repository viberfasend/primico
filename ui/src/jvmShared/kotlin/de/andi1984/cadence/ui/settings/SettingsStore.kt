package de.andi1984.cadence.ui.settings

import de.andi1984.cadence.ui.resources.Res
import de.andi1984.cadence.ui.resources.sort_date
import de.andi1984.cadence.ui.resources.sort_importance
import de.andi1984.cadence.ui.resources.sort_manual
import kotlinx.coroutines.flow.StateFlow
import org.jetbrains.compose.resources.StringResource

enum class ThemeChoice { SYSTEM, LIGHT, DARK }

/** 64dp comfortable rows (1a) or 52dp compact rows (1b). */
enum class Density { COMFORTABLE, COMPACT }

enum class SortMode(val label: StringResource) {
    IMPORTANCE(Res.string.sort_importance),
    DATE(Res.string.sort_date),
    MANUAL(Res.string.sort_manual),
}

data class CadenceSettings(
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
    val density: Density = Density.COMFORTABLE,
    val sortMode: SortMode = SortMode.IMPORTANCE,
    val showCompleted: Boolean = true,
    /**
     * Whether ticking off a repeating task counts the next date from the day it was ticked
     * instead of from its due date — `RecurrenceEngine.dueDateAfterCompletion`'s
     * `fromCompletion`. **Off by default**: a schedule keeps its schedule.
     *
     * Per-device like the rest: it decides what a completion *on this device* writes, and the
     * resulting occurrence syncs as an ordinary task.
     */
    val repeatFromCompletion: Boolean = false,
    /**
     * Whether *this* device fires reminders.
     *
     * A per-device switch because a task now exists on both devices: without it the phone's
     * notification and the desktop's tray balloon both go off for the same task at the same
     * minute (ADR 0002, decision 9). The default differs per shell — on for Android, off for the
     * desktop — which is why it is the store, not this data class, that decides it.
     *
     * The alternative, a synced "already fired" marker, needs both devices online exactly when a
     * reminder is due, which is when the desktop is most likely closed. A missed reminder is
     * worse than a doubled one.
     */
    val remindersEnabled: Boolean = true,
    /**
     * How long before a task's [de.andi1984.cadence.domain.model.Task.dueTime] this device fires
     * a notification — one per entry, so `[20, 10, 5]` posts three. Independent of
     * [de.andi1984.cadence.domain.model.Task.reminders], which fire at their own triggers for a
     * task that sets them instead of, or alongside, a due time.
     *
     * Empty by default rather than seeded with a preset: a fresh install (or an existing
     * install's tasks that already carry a due time) must not suddenly start notifying for
     * something nobody asked for. The task detail's job is choosing the reminders themselves.
     */
    val reminderLeadMinutes: List<Int> = emptyList(),
    /**
     * Whether the Today screen may show its outdoor section at all — **off by default**, so the
     * app makes no weather request unless the user asked for one (ADR 0007, decision 4).
     *
     * Per-device and out of sync like theme and density: it switches a network call on this
     * machine, which is not a fact about the task list (ADR 0001, decision 9).
     */
    val weatherEnabled: Boolean = false,
    /**
     * Where today's weather is read for: a city name ("Berlin") or `"lat,lon"`. Empty means the
     * outdoor section stays off even when [weatherEnabled] is on — and it is what keeps the
     * feature permission-free, since no device location is ever read.
     *
     * This string is the only thing sent to Open-Meteo, about once an hour while the app runs and
     * the section is on.
     */
    val weatherLocation: String = "",
    /**
     * Whether the Statistics page shows the weekly goal ring — **off by default**, and the only
     * game-like piece of the page (ADR 0009, #254). No notification, reset or failure state
     * hangs off it: below the goal the ring is simply partly filled.
     *
     * Per-device and out of sync like theme and reminders. The points it measures come from
     * synced tasks, so both devices show the same progress towards their own goal.
     */
    val weeklyGoalEnabled: Boolean = false,
    /**
     * The week's target in importance points (P1 = 4 down to P4 = 1,
     * `TaskStatsCalculator.pointsFor`). Always within [WEEKLY_GOAL_RANGE]: every store clamps
     * through [clampWeeklyGoal] on read and on write.
     */
    val weeklyGoalPoints: Int = DEFAULT_WEEKLY_GOAL,
    /**
     * Which sites "Find online" offers on a gift-list task (#263), by
     * `de.andi1984.cadence.ui.gifts.GiftSearchSite.id`. **Null means "the defaults for the app
     * language"** (`defaultGiftSites`), which is what a fresh install has — so a German phone
     * opens on idealo and Geizhals and an English one on the UK sites without anyone choosing.
     * An empty set is a real choice: no sites, and the card says where to switch some on.
     *
     * Per-device and out of sync like theme: which shops someone uses is a fact about where they
     * are, and two devices in two languages would otherwise fight over it.
     */
    val giftSearchSites: Set<String>? = null,
) {
    companion object {
        const val DEFAULT_WEEKLY_GOAL = 20

        /** What a weekly goal may be. One point is one P4 task; 500 is far past any real week. */
        val WEEKLY_GOAL_RANGE: IntRange = 1..500

        /** The one clamp every [SettingsStore] applies to [weeklyGoalPoints], on read and write. */
        fun clampWeeklyGoal(points: Int): Int = points.coerceIn(WEEKLY_GOAL_RANGE)
    }
}

/**
 * Where the settings live, stated as a port for the same reason storage is one: Android has
 * `SharedPreferences` and the desktop a JSON file under `PlatformDirs`, and nothing above this
 * line should be able to tell which it got. Settings stay per-device and out of sync — density,
 * theme, language and now reminders describe a screen or a machine, not a task list (ADR 0001,
 * decision 9).
 */
interface SettingsStore {

    val state: StateFlow<CadenceSettings>

    fun setTheme(theme: ThemeChoice)

    fun setDensity(density: Density)

    fun setSortMode(sortMode: SortMode)

    fun setShowCompleted(show: Boolean)

    fun setRepeatFromCompletion(enabled: Boolean)

    fun setRemindersEnabled(enabled: Boolean)

    fun setReminderLeadMinutes(minutes: List<Int>)

    fun setWeatherEnabled(enabled: Boolean)

    fun setWeatherLocation(location: String)

    fun setWeeklyGoalEnabled(enabled: Boolean)

    /** Clamped into [CadenceSettings.WEEKLY_GOAL_RANGE] before it reaches [state]. */
    fun setWeeklyGoalPoints(points: Int)

    /** Null goes back to the app language's defaults — see [CadenceSettings.giftSearchSites]. */
    fun setGiftSearchSites(ids: Set<String>?)
}
