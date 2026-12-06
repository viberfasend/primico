package de.andi1984.cadence.domain.stats

import de.andi1984.cadence.domain.model.Priority
import de.andi1984.cadence.domain.model.Task
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * The pure calculator every Statistics surface reads from (ADR 0009): numbers and enums in, no
 * Compose, no flows and no prose — `:ui` turns the result into words.
 *
 * Stats are **derived, never stored**: nothing here is recorded, synced or backed up, so both
 * devices compute the same figures from the same synced rows.
 *
 * What counts as a **completion**, and why each rule is there:
 *
 * - `completedAt != null` and `deletedAt == null` — only completed tasks you still have. A
 *   reopened task has lost its `completedAt`; a deleted one is a tombstone.
 * - `parentId == null` — subtasks are left out. Finishing a parent stamps every open step with
 *   the same instant, so counting them would reward one tick with N completions.
 * - Every row of a recurring chain is its own completion, so the full task list is read — never
 *   `rootTasks()` or `withoutSupersededOccurrences`, which would fold a chain into one.
 * - The day is `completedAt` in [StatsWindow.zone]; a day after [StatsWindow.today] (a skewed
 *   clock on another device) is dropped rather than counted into a bucket that has not happened.
 * - A `projectId` no live project answers to counts under the Inbox, and a tag id no live tag
 *   answers to is dropped — the "links are repaired rather than trusted" rule `BackupCodec` and
 *   `CadenceUiState.tagsOf` follow.
 */
object TaskStatsCalculator {

    /** "The last 30 days" is `today - 29 … today`, both ends included. */
    const val WINDOW_DAYS = 30

    /** Weeks of importance history, the current partial week included. */
    const val WEEKS = 8

    /**
     * What one completion is worth towards the weekly goal: P1 = 4 down to P4 = 1.
     *
     * Weights, not a score — "importance first" made visible: finishing one P1 counts for as much
     * as four trivial things. Read off [Priority.level] so a fifth level could not silently be
     * worth nothing.
     */
    fun pointsFor(priority: Priority): Int = Priority.entries.size + 1 - priority.level

    fun compute(
        tasks: List<Task>,
        window: StatsWindow,
        liveProjectIds: Set<String>,
        liveTagIds: Set<String>,
    ): TaskStats {
        val today = window.today
        val windowStart = today.minusDays((WINDOW_DAYS - 1).toLong())
        val weekStart = today.with(TemporalAdjusters.previousOrSame(window.firstDayOfWeek))
        val oldestWeekStart = weekStart.minusWeeks((WEEKS - 1).toLong())

        // The weekday map iterates in the locale's order, so a chart can draw it as it comes.
        val byWeekday = LinkedHashMap<DayOfWeek, Int>()
        repeat(7) { byWeekday[window.firstDayOfWeek.plus(it.toLong())] = 0 }
        val byProject = mutableMapOf<String?, Int>()
        val byTag = mutableMapOf<String, Int>()
        val weekCounts = List(WEEKS) { Priority.entries.associateWithTo(LinkedHashMap()) { 0 } }
        var thisWeekDone = 0
        var thisWeekPoints = 0

        for (task in tasks) {
            if (task.deletedAt != null || task.parentId != null) continue
            val completedAt = task.completedAt ?: continue
            val day = completedAt.atZone(window.zone).toLocalDate()
            if (day.isAfter(today)) continue

            if (!day.isBefore(windowStart)) {
                byWeekday.merge(day.dayOfWeek, 1, Int::plus)
                val project = task.projectId?.takeIf { it in liveProjectIds }
                byProject.merge(project, 1, Int::plus)
                task.tagIds.distinct().filter { it in liveTagIds }.forEach { byTag.merge(it, 1, Int::plus) }
            }

            if (!day.isBefore(oldestWeekStart)) {
                val week = weeksBetween(oldestWeekStart, day)
                weekCounts[week].merge(task.priority, 1, Int::plus)
            }

            if (!day.isBefore(weekStart)) {
                thisWeekDone++
                thisWeekPoints += pointsFor(task.priority)
            }
        }

        return TaskStats(
            byWeekday = byWeekday,
            byProject = byProject.toBuckets(compareBy(nullsFirst()) { it }),
            byTag = byTag.toBuckets(naturalOrder()),
            importanceByWeek = weekCounts.mapIndexed { index, counts ->
                WeekImportance(weekStart = oldestWeekStart.plusWeeks(index.toLong()), counts = counts)
            },
            thisWeek = WeekPoints(weekStart = weekStart, done = thisWeekDone, points = thisWeekPoints),
        )
    }

    private fun weeksBetween(from: LocalDate, day: LocalDate): Int =
        (ChronoUnit.DAYS.between(from, day) / 7).toInt()

    /** Count descending, then key — so equal counts keep one order from emission to emission. */
    private fun <K> Map<K, Int>.toBuckets(keyOrder: Comparator<in K>): List<Bucket<K>> =
        entries
            .sortedWith(compareByDescending<Map.Entry<K, Int>> { it.value }.thenBy(keyOrder) { it.key })
            .map { Bucket(it.key, it.value) }
}
