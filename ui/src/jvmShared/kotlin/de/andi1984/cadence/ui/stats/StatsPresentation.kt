package de.andi1984.cadence.ui.stats

import de.andi1984.cadence.domain.model.Priority
import de.andi1984.cadence.ui.settings.CadenceSettings
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.WeekFields
import java.util.Locale

/**
 * The plain-Kotlin half of the Statistics screen: how buckets are cut down to what fits on a
 * card, which order the weekdays go in, and when there is nothing to draw at all.
 *
 * None of it knows the `:core` stats model. Every helper takes plain pairs, maps and lists, so the
 * rules are pinned by `StatsPresentationTest` without a task in sight, and the screen is the only
 * place the model's types and these meet.
 */

/** One row on "Where it went": a key's own count, or everything past the top folded together. */
sealed interface StatsBar<out K> {
    val count: Int

    data class Single<K>(val key: K, override val count: Int) : StatsBar<K>

    data class Other(override val count: Int) : StatsBar<Nothing>
}

/**
 * What a project row is called, before it becomes words. The Inbox is a bucket in its own right
 * and is labelled from resources, never as a blank name or a missing project.
 */
sealed interface StatsLabel {
    data object Inbox : StatsLabel

    data class Named(val name: String) : StatsLabel
}

/** How many named rows a "Where it went" list shows before folding the rest into Other. */
const val TOP_BUCKETS = 5

/**
 * The [limit] largest [buckets] in the order given, plus an [StatsBar.Other] summing the rest
 * when there is a rest. Expects the calculator's order (count descending, then id) and keeps it;
 * empty buckets are dropped, since a bar of nothing says nothing.
 */
fun <K> topWithOther(buckets: List<Pair<K, Int>>, limit: Int = TOP_BUCKETS): List<StatsBar<K>> {
    val nonEmpty = buckets.filter { it.second > 0 }
    val top: List<StatsBar<K>> = nonEmpty.take(limit).map { (key, count) -> StatsBar.Single(key, count) }
    val rest = nonEmpty.drop(limit).sumOf { it.second }
    return if (rest > 0) top + StatsBar.Other(rest) else top
}

/**
 * The [limit] largest [buckets] and nothing else. Tags do not fold into an Other row: a task can
 * wear several, so a remainder would count some completions twice and read as a total it is not.
 */
fun <K> topOnly(buckets: List<Pair<K, Int>>, limit: Int = TOP_BUCKETS): List<StatsBar.Single<K>> =
    buckets.filter { it.second > 0 }.take(limit).map { (key, count) -> StatsBar.Single(key, count) }

/**
 * A project bucket's label. `null` is the Inbox, and so is an id no live project answers to — the
 * same repair the calculator, `BackupCodec` and project deletion apply.
 */
fun projectLabel(projectId: String?, projectNames: Map<String, String>): StatsLabel {
    val name = projectId?.let(projectNames::get) ?: return StatsLabel.Inbox
    return StatsLabel.Named(name)
}

/** A tag bucket's label, or `null` for an id no live tag answers to — dropped, never drawn. */
fun tagLabel(tagId: String, tagNames: Map<String, String>): StatsLabel.Named? =
    tagNames[tagId]?.let(StatsLabel::Named)

/** The first day of the week for [locale] — Monday in Germany, Sunday in the US. Never assumed. */
fun firstDayOfWeek(locale: Locale): DayOfWeek = WeekFields.of(locale).firstDayOfWeek

/** All seven days, starting at [first]. */
fun weekdaysFrom(first: DayOfWeek): List<DayOfWeek> = (0L until 7L).map { first.plus(it) }

/** [counts] in the week's order from [first], a day the map lacks counting as zero. */
fun orderedWeekdays(counts: Map<DayOfWeek, Int>, first: DayOfWeek): List<Pair<DayOfWeek, Int>> =
    weekdaysFrom(first).map { it to (counts[it] ?: 0) }

/** True when every count in every list is zero — the screen's empty state. */
fun nothingToCount(vararg counts: Iterable<Int>): Boolean = counts.all { list -> list.all { it == 0 } }

/** The index of the largest count, the first one on a tie; `null` when nothing was counted. */
fun strongestIndex(counts: List<Int>): Int? {
    val max = counts.maxOrNull() ?: return null
    if (max <= 0) return null
    return counts.indexOf(max)
}

/**
 * The priority a week is mostly made of, a tie going to the more important one — the app's own
 * rule, importance first. `null` for a quiet week.
 */
fun dominantPriority(counts: Map<Priority, Int>): Priority? {
    val max = counts.values.maxOrNull() ?: return null
    if (max <= 0) return null
    return Priority.entries.first { (counts[it] ?: 0) == max }
}

/**
 * The priority that leads the most weeks, for "Most weeks are mostly P3." Quiet weeks lead
 * nothing; a tie goes to the more important priority. `null` when every week was quiet.
 */
fun mostWeeksMostly(weeks: List<Map<Priority, Int>>): Priority? {
    val leads = weeks.mapNotNull(::dominantPriority).groupingBy { it }.eachCount()
    val max = leads.values.maxOrNull() ?: return null
    return Priority.entries.first { (leads[it] ?: 0) == max }
}

/**
 * Whether each week's axis label names its month: the first week does, and so does any week
 * whose month differs from the one before — "Oct 13, 20, 27, Nov 3".
 */
fun weekLabelShowsMonth(weekStarts: List<LocalDate>): List<Boolean> =
    weekStarts.mapIndexed { index, start ->
        index == 0 || start.month != weekStarts[index - 1].month
    }

/**
 * The Settings stepper's next weekly goal: by one up to ten, where every point is a task, and by
 * fives above, landing on a multiple of five so 23 goes to 25 or 20 rather than 28 or 18. Kept
 * inside [CadenceSettings.WEEKLY_GOAL_RANGE]; the store clamps again on write regardless.
 */
fun stepWeeklyGoal(points: Int, up: Boolean): Int {
    val next = when {
        up && points < FINE_STEP_LIMIT -> points + 1
        up -> (points / COARSE_STEP + 1) * COARSE_STEP
        points <= FINE_STEP_LIMIT -> points - 1
        points % COARSE_STEP != 0 -> points / COARSE_STEP * COARSE_STEP
        else -> points - COARSE_STEP
    }
    return CadenceSettings.clampWeeklyGoal(next)
}

private const val FINE_STEP_LIMIT = 10
private const val COARSE_STEP = 5
