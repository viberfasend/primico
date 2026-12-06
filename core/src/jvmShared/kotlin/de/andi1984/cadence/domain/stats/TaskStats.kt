package de.andi1984.cadence.domain.stats

import de.andi1984.cadence.domain.model.Priority
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

/**
 * Where "today" and "this week" are, for [TaskStatsCalculator.compute].
 *
 * @property zone where a completion's instant becomes a day — `completedAt` is an [java.time.Instant].
 * @property firstDayOfWeek from the locale (`WeekFields.of(locale).firstDayOfWeek`), never a
 *   hardcoded Monday — the same rule the month grid follows (ADR 0008).
 */
data class StatsWindow(
    val today: LocalDate,
    val zone: ZoneId,
    val firstDayOfWeek: DayOfWeek,
)

/**
 * Everything the Statistics page draws, as numbers and enums — no prose (ADR 0009).
 *
 * Every figure counts **completed tasks you still have**: a reopened task has lost its
 * `completedAt` and a deleted one is a tombstone, and neither leaves a trace to count.
 */
data class TaskStats(
    /** Completions per weekday over the last [TaskStatsCalculator.WINDOW_DAYS] days, today
     *  included. All seven keys are present, iterating from the window's first day of week. */
    val byWeekday: Map<DayOfWeek, Int>,
    /** Completions per project over the same window; a `null` key is the Inbox. Count
     *  descending, then id (the Inbox before any id on a tie). Empty buckets are left out. */
    val byProject: List<Bucket<String?>>,
    /** Completions per live tag over the same window; a task with two tags counts in both.
     *  Count descending, then id. Empty buckets are left out. */
    val byTag: List<Bucket<String>>,
    /** The last [TaskStatsCalculator.WEEKS] weeks, the current partial one included, oldest
     *  first. */
    val importanceByWeek: List<WeekImportance>,
    /** The current week, from its first day through today. */
    val thisWeek: WeekPoints,
)

data class Bucket<K>(val key: K, val count: Int)

/** Completions in the week starting [weekStart], per *current* priority — all four keys present.
 *  No priority history is recorded, so a task re-prioritised later moves with it. */
data class WeekImportance(val weekStart: LocalDate, val counts: Map<Priority, Int>)

/** [done] completions this week, worth [points] by [TaskStatsCalculator.pointsFor]. */
data class WeekPoints(val weekStart: LocalDate, val done: Int, val points: Int)
