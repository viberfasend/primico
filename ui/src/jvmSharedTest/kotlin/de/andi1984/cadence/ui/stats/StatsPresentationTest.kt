package de.andi1984.cadence.ui.stats

import de.andi1984.cadence.domain.model.Priority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale

/**
 * The part of the Statistics screen that is plain Kotlin: how buckets are cut down to what fits,
 * which order the weekdays go in, and when there is nothing to draw at all. Generic over the key,
 * so none of it depends on the `:core` stats model.
 */
class StatsPresentationTest {

    @Test
    fun `top five projects plus an other bucket summing the rest`() {
        val buckets = listOf("a" to 9, "b" to 7, "c" to 5, "d" to 4, "e" to 3, "f" to 2, "g" to 1)

        val bars = topWithOther(buckets)

        assertEquals(
            listOf(
                StatsBar.Single("a", 9),
                StatsBar.Single("b", 7),
                StatsBar.Single("c", 5),
                StatsBar.Single("d", 4),
                StatsBar.Single("e", 3),
                StatsBar.Other(3),
            ),
            bars,
        )
    }

    @Test
    fun `five or fewer buckets get no other bar`() {
        val buckets = listOf("a" to 2, "b" to 1)

        assertEquals(listOf(StatsBar.Single("a", 2), StatsBar.Single("b", 1)), topWithOther(buckets))
    }

    @Test
    fun `buckets with nothing in them are left out`() {
        val buckets = listOf("a" to 2, "b" to 0)

        assertEquals(listOf(StatsBar.Single("a", 2)), topWithOther(buckets))
        assertEquals(listOf(StatsBar.Single("a", 2)), topOnly(buckets))
    }

    @Test
    fun `tags keep their top five and fold nothing into other`() {
        val buckets = (1..7).map { "t$it" to (10 - it) }

        val bars = topOnly(buckets)

        assertEquals(5, bars.size)
        assertEquals(StatsBar.Single("t1", 9), bars.first())
    }

    @Test
    fun `inbox bucket is labelled as inbox not as a missing project`() {
        val names = mapOf("p1" to "Work")

        assertEquals(StatsLabel.Inbox, projectLabel(null, names))
        assertEquals(StatsLabel.Named("Work"), projectLabel("p1", names))
        // A project id that answers to nothing is the same repair the calculator applies: Inbox,
        // never a blank row or a raw id.
        assertEquals(StatsLabel.Inbox, projectLabel("gone", names))
    }

    @Test
    fun `a tag with no name left is dropped rather than drawn as an id`() {
        val names = mapOf("t1" to "errand")

        assertEquals(StatsLabel.Named("errand"), tagLabel("t1", names))
        assertNull(tagLabel("gone", names))
    }

    @Test
    fun `weekday bars start on the locale's first day`() {
        assertEquals(DayOfWeek.MONDAY, firstDayOfWeek(Locale.GERMANY))
        assertEquals(DayOfWeek.SUNDAY, firstDayOfWeek(Locale.US))

        val sundayFirst = weekdaysFrom(DayOfWeek.SUNDAY)
        assertEquals(
            listOf(
                DayOfWeek.SUNDAY, DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY,
            ),
            sundayFirst,
        )
        assertEquals(DayOfWeek.MONDAY, weekdaysFrom(DayOfWeek.MONDAY).first())
        assertEquals(DayOfWeek.SUNDAY, weekdaysFrom(DayOfWeek.MONDAY).last())
    }

    @Test
    fun `weekday counts come out in the locale's order with missing days as zero`() {
        val counts = mapOf(DayOfWeek.MONDAY to 3, DayOfWeek.SUNDAY to 1)

        val ordered = orderedWeekdays(counts, DayOfWeek.SUNDAY)

        assertEquals(DayOfWeek.SUNDAY to 1, ordered.first())
        assertEquals(DayOfWeek.MONDAY to 3, ordered[1])
        assertEquals(DayOfWeek.SATURDAY to 0, ordered.last())
        assertEquals(7, ordered.size)
    }

    @Test
    fun `empty window reports empty state`() {
        assertTrue(nothingToCount(listOf(0, 0, 0), emptyList()))
        assertFalse(nothingToCount(listOf(0, 1, 0)))
        assertFalse(nothingToCount(listOf(0, 0), listOf(0, 2)))
    }

    @Test
    fun `the strongest day is the first of the highest, and there is none when all are zero`() {
        assertEquals(1, strongestIndex(listOf(3, 9, 9, 1)))
        assertNull(strongestIndex(listOf(0, 0, 0)))
        assertNull(strongestIndex(emptyList()))
    }

    @Test
    fun `the importance a week is mostly made of is its largest priority, ties to the more important`() {
        val week = mapOf(Priority.P1 to 2, Priority.P2 to 2, Priority.P3 to 1, Priority.P4 to 0)

        assertEquals(Priority.P1, dominantPriority(week))
        assertNull(dominantPriority(Priority.entries.associateWith { 0 }))
    }

    @Test
    fun `most weeks are mostly the priority that leads the most weeks`() {
        val p3Week = mapOf(Priority.P3 to 4, Priority.P1 to 1)
        val p2Week = mapOf(Priority.P2 to 3)
        val quiet = emptyMap<Priority, Int>()

        assertEquals(Priority.P3, mostWeeksMostly(listOf(p3Week, p2Week, p3Week, quiet)))
        assertNull(mostWeeksMostly(listOf(quiet, quiet)))
    }

    @Test
    fun `a week label names its month only when the month changes`() {
        val weeks = listOf(
            LocalDate.of(2026, 10, 13),
            LocalDate.of(2026, 10, 20),
            LocalDate.of(2026, 10, 27),
            LocalDate.of(2026, 11, 3),
            LocalDate.of(2026, 11, 10),
        )

        assertEquals(listOf(true, false, false, true, false), weekLabelShowsMonth(weeks))
    }

    @Test
    fun `the goal stepper moves by one up to ten and by fives above`() {
        assertEquals(2, stepWeeklyGoal(1, up = true))
        assertEquals(10, stepWeeklyGoal(9, up = true))
        assertEquals(15, stepWeeklyGoal(10, up = true))
        assertEquals(25, stepWeeklyGoal(20, up = true))
        assertEquals(9, stepWeeklyGoal(10, up = false))
        assertEquals(20, stepWeeklyGoal(25, up = false))
    }

    @Test
    fun `an odd goal steps onto the next multiple of five`() {
        assertEquals(25, stepWeeklyGoal(23, up = true))
        assertEquals(20, stepWeeklyGoal(23, up = false))
    }

    @Test
    fun `the goal stepper stays inside one to five hundred`() {
        assertEquals(1, stepWeeklyGoal(1, up = false))
        assertEquals(500, stepWeeklyGoal(500, up = true))
        assertEquals(500, stepWeeklyGoal(498, up = true))
    }
}
