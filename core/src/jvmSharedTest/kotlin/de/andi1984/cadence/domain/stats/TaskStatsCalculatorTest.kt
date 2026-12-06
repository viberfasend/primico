package de.andi1984.cadence.domain.stats

import de.andi1984.cadence.domain.model.Priority
import de.andi1984.cadence.domain.model.Task
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.test.assertTrue

/**
 * [TaskStatsCalculator] — the numbers every Statistics surface draws (ADR 0009).
 *
 * Plain [Task] values, no database: the rules are about which rows count and which bucket they
 * land in, and every one of them is a property of the list alone. `today` is a Sunday, which is
 * what makes the first-day-of-week case bite.
 */
class TaskStatsCalculatorTest {

    private val utc: ZoneId = ZoneOffset.UTC
    private val berlin: ZoneId = ZoneId.of("Europe/Berlin")

    /** Sunday. */
    private val today = LocalDate.of(2026, 12, 6)

    private val monday = DayOfWeek.MONDAY

    private fun at(day: LocalDate, zone: ZoneId = utc): Instant = day.atTime(12, 0).atZone(zone).toInstant()

    private fun task(
        id: String,
        completedOn: LocalDate? = null,
        completedAt: Instant? = completedOn?.let { at(it) },
        priority: Priority = Priority.DEFAULT,
        projectId: String? = null,
        tagIds: List<String> = emptyList(),
        parentId: String? = null,
        spawnedFromId: String? = null,
        deleted: Boolean = false,
    ) = Task(
        id = id,
        title = id,
        priority = priority,
        projectId = projectId,
        tagIds = tagIds,
        parentId = parentId,
        spawnedFromId = spawnedFromId,
        completedAt = completedAt,
        deletedAt = if (deleted) at(today) else null,
    )

    private fun stats(
        vararg tasks: Task,
        zone: ZoneId = utc,
        firstDayOfWeek: DayOfWeek = monday,
        projects: Set<String> = emptySet(),
        tags: Set<String> = emptySet(),
    ): TaskStats = TaskStatsCalculator.compute(
        tasks = tasks.toList(),
        window = StatsWindow(today = today, zone = zone, firstDayOfWeek = firstDayOfWeek),
        liveProjectIds = projects,
        liveTagIds = tags,
    )

    /** Everything the calculator counted, read off the one view that sees every completion. */
    private fun TaskStats.total(): Int = byWeekday.values.sum()

    @Test
    fun `an empty list yields zero in every bucket and all seven weekdays`() {
        val result = stats()

        assertEquals(DayOfWeek.entries.toSet(), result.byWeekday.keys)
        assertTrue(result.byWeekday.values.all { it == 0 })
        assertEquals(emptyList<Bucket<String?>>(), result.byProject)
        assertEquals(emptyList<Bucket<String>>(), result.byTag)
        assertEquals(TaskStatsCalculator.WEEKS, result.importanceByWeek.size)
        result.importanceByWeek.forEach { week ->
            assertEquals(Priority.entries.toSet(), week.counts.keys)
            assertTrue(week.counts.values.all { it == 0 })
        }
        assertEquals(WeekPoints(weekStart = LocalDate.of(2026, 11, 30), done = 0, points = 0), result.thisWeek)
    }

    @Test
    fun `open and deleted tasks are not completions`() {
        val result = stats(
            task("open"),
            task("deleted-done", completedOn = today, deleted = true),
            task("deleted-open", deleted = true),
            task("done", completedOn = today),
        )

        assertEquals(1, result.total())
        assertEquals(listOf(Bucket<String?>(null, 1)), result.byProject)
        assertEquals(1, result.thisWeek.done)
    }

    @Test
    fun `subtasks are not counted even when their parent is`() {
        // Finishing a parent stamps its open steps with the same instant; counting them would turn
        // one tick into four completions.
        val result = stats(
            task("parent", completedOn = today, tagIds = listOf("t")),
            task("step-1", completedOn = today, parentId = "parent", tagIds = listOf("t")),
            task("step-2", completedOn = today, parentId = "parent", tagIds = listOf("t")),
            task("step-3", completedOn = today, parentId = "parent", tagIds = listOf("t")),
            tags = setOf("t"),
        )

        assertEquals(1, result.total())
        assertEquals(listOf(Bucket("t", 1)), result.byTag)
        assertEquals(1, result.thisWeek.done)
        assertEquals(1, result.importanceByWeek.last().counts.values.sum())
    }

    @Test
    fun `a completion just after midnight local time lands on the local day`() {
        // 23:30 UTC on Tuesday 1 December is 00:30 on Wednesday 2 December in Berlin.
        val lateTuesdayUtc = LocalDate.of(2026, 12, 1).atTime(23, 30).toInstant(ZoneOffset.UTC)
        val done = task("night-owl", completedAt = lateTuesdayUtc)

        val inUtc = stats(done, zone = utc)
        val inBerlin = stats(done, zone = berlin)

        assertEquals(1, inUtc.byWeekday[DayOfWeek.TUESDAY])
        assertEquals(0, inUtc.byWeekday[DayOfWeek.WEDNESDAY])
        assertEquals(0, inBerlin.byWeekday[DayOfWeek.TUESDAY])
        assertEquals(1, inBerlin.byWeekday[DayOfWeek.WEDNESDAY])
    }

    @Test
    fun `a completion dated after today is ignored`() {
        // A skewed clock on the other device: never counted into a future bucket, nor this week.
        val result = stats(
            task("tomorrow", completedOn = today.plusDays(1), projectId = "p", tagIds = listOf("t")),
            task("next-month", completedOn = today.plusDays(30)),
            // The control: one completion today that does count.
            task("today", completedOn = today, priority = Priority.P4),
            projects = setOf("p"),
            tags = setOf("t"),
        )

        assertEquals(1, result.total())
        assertEquals(listOf(Bucket<String?>(null, 1)), result.byProject)
        assertEquals(emptyList<Bucket<String>>(), result.byTag)
        assertEquals(1, result.importanceByWeek.sumOf { it.counts.values.sum() })
        assertEquals(1, result.thisWeek.done)
        assertEquals(1, result.thisWeek.points)
    }

    @Test
    fun `the 30 day window includes today and day minus 29 but not minus 30`() {
        val result = stats(
            task("today", completedOn = today, projectId = "p", tagIds = listOf("t")),
            task("minus-29", completedOn = today.minusDays(29), projectId = "p", tagIds = listOf("t")),
            task("minus-30", completedOn = today.minusDays(30), projectId = "p", tagIds = listOf("t")),
            projects = setOf("p"),
            tags = setOf("t"),
        )

        assertEquals(2, result.total())
        assertEquals(listOf(Bucket<String?>("p", 2)), result.byProject)
        assertEquals(listOf(Bucket("t", 2)), result.byTag)
    }

    @Test
    fun `each completed occurrence of a recurring chain counts once`() {
        // Three rows of one daily task: two finished occurrences and the open successor.
        val result = stats(
            task("mon", completedOn = today.minusDays(2)),
            task("tue", completedOn = today.minusDays(1), spawnedFromId = "mon"),
            task("wed", spawnedFromId = "tue"),
        )

        assertEquals(2, result.total())
        assertEquals(1, result.byWeekday[DayOfWeek.FRIDAY])
        assertEquals(1, result.byWeekday[DayOfWeek.SATURDAY])
    }

    @Test
    fun `a task in a deleted project counts under the Inbox`() {
        val result = stats(
            task("inbox", completedOn = today),
            task("orphan", completedOn = today, projectId = "deleted-project"),
            task("filed", completedOn = today, projectId = "live"),
            projects = setOf("live"),
        )

        assertEquals(listOf(Bucket<String?>(null, 2), Bucket<String?>("live", 1)), result.byProject)
    }

    @Test
    fun `a dangling tag id is dropped and a two-tag task counts in both`() {
        val result = stats(
            task("both", completedOn = today, tagIds = listOf("home", "errand")),
            task("dangling", completedOn = today, tagIds = listOf("gone")),
            task("half", completedOn = today, tagIds = listOf("gone", "home")),
            tags = setOf("home", "errand"),
        )

        assertEquals(listOf(Bucket("home", 2), Bucket("errand", 1)), result.byTag)
        // Dropping a label never drops the completion itself.
        assertEquals(3, result.total())
    }

    @Test
    fun `project and tag buckets are sorted by count then id`() {
        val result = stats(
            task("1", completedOn = today, projectId = "b", tagIds = listOf("y")),
            task("2", completedOn = today, projectId = "b", tagIds = listOf("y")),
            task("3", completedOn = today, projectId = "c", tagIds = listOf("z")),
            task("4", completedOn = today, projectId = "a", tagIds = listOf("x")),
            task("5", completedOn = today, projectId = "c", tagIds = listOf("z")),
            task("6", completedOn = today, projectId = "c", tagIds = listOf("z")),
            projects = setOf("a", "b", "c"),
            tags = setOf("x", "y", "z"),
        )

        assertEquals(
            listOf(Bucket<String?>("c", 3), Bucket<String?>("b", 2), Bucket<String?>("a", 1)),
            result.byProject,
        )
        assertEquals(listOf(Bucket("z", 3), Bucket("y", 2), Bucket("x", 1)), result.byTag)

        // Equal counts fall back to the id, so the order is stable from one emission to the next.
        val ties = stats(
            task("1", completedOn = today, projectId = "b", tagIds = listOf("y", "x")),
            task("2", completedOn = today, projectId = "a"),
            projects = setOf("a", "b"),
            tags = setOf("x", "y"),
        )
        assertEquals(listOf(Bucket<String?>("a", 1), Bucket<String?>("b", 1)), ties.byProject)
        assertEquals(listOf(Bucket("x", 1), Bucket("y", 1)), ties.byTag)
    }

    @Test
    fun `weeks start on the locale's first day`() {
        val germany = WeekFields.of(Locale.GERMANY).firstDayOfWeek
        val us = WeekFields.of(Locale.US).firstDayOfWeek
        assertEquals(DayOfWeek.MONDAY, germany)
        assertEquals(DayOfWeek.SUNDAY, us)

        // Saturday is the end of the German week and the end of the *previous* American one.
        val saturday = task("saturday", completedOn = today.minusDays(1), priority = Priority.P1)

        val de = stats(saturday, firstDayOfWeek = germany)
        val en = stats(saturday, firstDayOfWeek = us)

        assertEquals(WeekPoints(weekStart = LocalDate.of(2026, 11, 30), done = 1, points = 4), de.thisWeek)
        assertEquals(WeekPoints(weekStart = today, done = 0, points = 0), en.thisWeek)
        assertEquals(LocalDate.of(2026, 11, 30), de.importanceByWeek.last().weekStart)
        assertEquals(today, en.importanceByWeek.last().weekStart)
        // The weekday chart reads in the locale's order too.
        assertEquals(DayOfWeek.MONDAY, de.byWeekday.keys.first())
        assertEquals(DayOfWeek.SUNDAY, en.byWeekday.keys.first())
    }

    @Test
    fun `importance by week holds eight weeks oldest first with all four priorities`() {
        val thisMonday = LocalDate.of(2026, 11, 30)
        val oldestMonday = thisMonday.minusWeeks(7)
        val result = stats(
            task("now-p1", completedOn = today, priority = Priority.P1),
            task("now-p1b", completedOn = thisMonday, priority = Priority.P1),
            task("last-week-p4", completedOn = thisMonday.minusDays(1), priority = Priority.P4),
            task("oldest-p2", completedOn = oldestMonday, priority = Priority.P2),
            task("too-old", completedOn = oldestMonday.minusDays(1), priority = Priority.P2),
        )

        val weeks = result.importanceByWeek
        assertEquals(8, weeks.size)
        assertEquals((7 downTo 0).map { thisMonday.minusWeeks(it.toLong()) }, weeks.map { it.weekStart })
        weeks.forEach { assertEquals(Priority.entries.toSet(), it.counts.keys) }

        assertEquals(mapOf(Priority.P1 to 0, Priority.P2 to 1, Priority.P3 to 0, Priority.P4 to 0), weeks.first().counts)
        assertEquals(mapOf(Priority.P1 to 0, Priority.P2 to 0, Priority.P3 to 0, Priority.P4 to 1), weeks[6].counts)
        assertEquals(mapOf(Priority.P1 to 2, Priority.P2 to 0, Priority.P3 to 0, Priority.P4 to 0), weeks.last().counts)
        assertEquals(4, weeks.sumOf { it.counts.values.sum() })
    }

    @Test
    fun `points weigh P1 four down to P4 one`() {
        assertEquals(4, TaskStatsCalculator.pointsFor(Priority.P1))
        assertEquals(3, TaskStatsCalculator.pointsFor(Priority.P2))
        assertEquals(2, TaskStatsCalculator.pointsFor(Priority.P3))
        assertEquals(1, TaskStatsCalculator.pointsFor(Priority.P4))
    }

    @Test
    fun `this week counts done tasks and points since the week start`() {
        val thisMonday = LocalDate.of(2026, 11, 30)
        val result = stats(
            task("p1", completedOn = today, priority = Priority.P1),
            task("p2", completedOn = thisMonday, priority = Priority.P2),
            task("p4", completedOn = today.minusDays(3), priority = Priority.P4),
            task("last-sunday", completedOn = thisMonday.minusDays(1), priority = Priority.P1),
            task("open-p1", priority = Priority.P1),
        )

        assertEquals(WeekPoints(weekStart = thisMonday, done = 3, points = 4 + 3 + 1), result.thisWeek)
    }
}
