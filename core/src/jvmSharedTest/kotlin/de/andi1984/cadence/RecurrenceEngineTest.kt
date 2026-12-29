package de.andi1984.cadence

import de.andi1984.cadence.domain.model.MonthlyMode
import de.andi1984.cadence.domain.model.RecurrenceMode
import de.andi1984.cadence.domain.model.RecurrenceRule
import de.andi1984.cadence.domain.model.RecurrenceUnit
import de.andi1984.cadence.domain.recurrence.MonthlyPhrase
import de.andi1984.cadence.domain.recurrence.RecurrenceEngine
import de.andi1984.cadence.domain.recurrence.RecurrenceSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

class RecurrenceEngineTest {

    @Test
    fun `monthly on a fixed day rolls into the next month`() {
        val rule = RecurrenceRule(
            unit = RecurrenceUnit.MONTH,
            monthlyMode = MonthlyMode.DAY_OF_MONTH,
            dayOfMonth = 1,
        )
        assertEquals(
            LocalDate.of(2026, 9, 1),
            RecurrenceEngine.nextAfter(rule, LocalDate.of(2026, 8, 12)),
        )
    }

    @Test
    fun `a day of month past the end of a short month is clamped`() {
        val rule = RecurrenceRule(
            unit = RecurrenceUnit.MONTH,
            monthlyMode = MonthlyMode.DAY_OF_MONTH,
            dayOfMonth = 31,
        )
        assertEquals(
            LocalDate.of(2026, 2, 28),
            RecurrenceEngine.nextAfter(rule, LocalDate.of(2026, 1, 31)),
        )
    }

    @Test
    fun `last day of month`() {
        val rule = RecurrenceRule(unit = RecurrenceUnit.MONTH, monthlyMode = MonthlyMode.LAST_DAY)
        assertEquals(
            LocalDate.of(2026, 1, 31),
            RecurrenceEngine.nextAfter(rule, LocalDate.of(2026, 1, 15)),
        )
    }

    @Test
    fun `last weekday never lands on a weekend and is the last one in the month`() {
        val rule = RecurrenceRule(
            interval = 3,
            unit = RecurrenceUnit.MONTH,
            monthlyMode = MonthlyMode.LAST_WEEKDAY,
        )
        val next = RecurrenceEngine.nextAfter(rule, LocalDate.of(2026, 1, 5))
        assertTrue(next.dayOfWeek != DayOfWeek.SATURDAY && next.dayOfWeek != DayOfWeek.SUNDAY)
        val endOfMonth = YearMonth.from(next).atEndOfMonth()
        assertTrue(ChronoUnit.DAYS.between(next, endOfMonth) <= 2)
    }

    @Test
    fun `nth weekday of the month`() {
        val rule = RecurrenceRule(
            unit = RecurrenceUnit.MONTH,
            monthlyMode = MonthlyMode.NTH_WEEKDAY,
            nthWeek = 2,
            nthDayOfWeek = DayOfWeek.TUESDAY,
        )
        val next = RecurrenceEngine.nextAfter(rule, LocalDate.of(2026, 3, 20))
        assertEquals(DayOfWeek.TUESDAY, next.dayOfWeek)
        assertTrue(next.dayOfMonth in 8..14)
    }

    @Test
    fun `every two weeks keeps the weekday and skips a week`() {
        val thursday = LocalDate.of(2026, 8, 13).with(java.time.temporal.TemporalAdjusters.nextOrSame(DayOfWeek.THURSDAY))
        val rule = RecurrenceRule(
            interval = 2,
            unit = RecurrenceUnit.WEEK,
            daysOfWeek = setOf(DayOfWeek.THURSDAY),
        )
        val next = RecurrenceEngine.nextAfter(rule, thursday)
        assertEquals(DayOfWeek.THURSDAY, next.dayOfWeek)
        assertEquals(14L, ChronoUnit.DAYS.between(thursday, next))
    }

    @Test
    fun `weekly with several days picks the next one in the same week`() {
        val rule = RecurrenceRule(
            unit = RecurrenceUnit.WEEK,
            daysOfWeek = setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY),
        )
        val monday = LocalDate.of(2026, 8, 10)
        assertEquals(DayOfWeek.MONDAY, monday.dayOfWeek)
        assertEquals(LocalDate.of(2026, 8, 13), RecurrenceEngine.nextAfter(rule, monday))
    }

    @Test
    fun `after completion counts from the day it was finished`() {
        val rule = RecurrenceRule(
            mode = RecurrenceMode.AFTER_COMPLETION,
            interval = 3,
            unit = RecurrenceUnit.DAY,
        )
        assertEquals(
            LocalDate.of(2026, 8, 15),
            RecurrenceEngine.dueDateAfterCompletion(
                rule = rule,
                previousDue = LocalDate.of(2026, 8, 1),
                completedOn = LocalDate.of(2026, 8, 12),
            ),
        )
    }

    @Test
    fun `a task completed on its day steps on to the next occurrence`() {
        val rule = RecurrenceRule(unit = RecurrenceUnit.DAY)
        assertEquals(
            LocalDate.of(2026, 8, 2),
            RecurrenceEngine.dueDateAfterCompletion(
                rule = rule,
                previousDue = LocalDate.of(2026, 8, 1),
                completedOn = LocalDate.of(2026, 8, 1),
            ),
        )
    }

    @Test
    fun `an overdue daily task lands on today, not on the day after the one it missed`() {
        // A month of missed instances is not a month of ticking: the next occurrence that is
        // not behind us is today's, and it is still open.
        val rule = RecurrenceRule(unit = RecurrenceUnit.DAY)
        assertEquals(
            LocalDate.of(2026, 8, 1),
            RecurrenceEngine.dueDateAfterCompletion(
                rule = rule,
                previousDue = LocalDate.of(2026, 7, 1),
                completedOn = LocalDate.of(2026, 8, 1),
            ),
        )
    }

    @Test
    fun `an overdue series catches up however far behind it fell`() {
        val rule = RecurrenceRule(unit = RecurrenceUnit.DAY)
        assertEquals(
            LocalDate.of(2026, 8, 1),
            RecurrenceEngine.dueDateAfterCompletion(
                rule = rule,
                previousDue = LocalDate.of(2026, 3, 4), // ~150 days before completion
                completedOn = LocalDate.of(2026, 8, 1),
            ),
        )
    }

    @Test
    fun `a weekly task done a week late on its weekday is due today`() {
        // Last Monday's instance is being ticked off; this Monday's has not been, so it is
        // the one handed back rather than next week's.
        val rule = RecurrenceRule(
            unit = RecurrenceUnit.WEEK,
            daysOfWeek = setOf(DayOfWeek.MONDAY),
        )
        assertEquals(
            LocalDate.of(2026, 8, 10),
            RecurrenceEngine.dueDateAfterCompletion(
                rule = rule,
                previousDue = LocalDate.of(2026, 8, 3),
                completedOn = LocalDate.of(2026, 8, 10),
            ),
        )
    }

    @Test
    fun `a weekly task done late on another day is due on the next weekday it names`() {
        val rule = RecurrenceRule(
            unit = RecurrenceUnit.WEEK,
            daysOfWeek = setOf(DayOfWeek.MONDAY),
        )
        assertEquals(
            LocalDate.of(2026, 8, 17),
            RecurrenceEngine.dueDateAfterCompletion(
                rule = rule,
                previousDue = LocalDate.of(2026, 8, 3),
                completedOn = LocalDate.of(2026, 8, 12), // a Wednesday
            ),
        )
    }

    @Test
    fun `a task completed early keeps stepping from its own due date`() {
        val rule = RecurrenceRule(unit = RecurrenceUnit.DAY)
        assertEquals(
            LocalDate.of(2026, 8, 6),
            RecurrenceEngine.dueDateAfterCompletion(
                rule = rule,
                previousDue = LocalDate.of(2026, 8, 5),
                completedOn = LocalDate.of(2026, 8, 1),
            ),
        )
    }

    // ── "Repeat from the day I finish" ──────────────────────────────────────────────

    private fun nextFromCompletion(rule: RecurrenceRule, due: LocalDate?, done: LocalDate) =
        RecurrenceEngine.dueDateAfterCompletion(rule, due, done, fromCompletion = true)

    @Test
    fun `from completion, an interval restarts on the day it was ticked, late or early`() {
        val everySixDays = RecurrenceRule(interval = 6, unit = RecurrenceUnit.DAY)
        val done = LocalDate.of(2026, 8, 12)
        // Four days overdue: the schedule would say the 14th.
        assertEquals(LocalDate.of(2026, 8, 18), nextFromCompletion(everySixDays, done.minusDays(4), done))
        assertEquals(LocalDate.of(2026, 8, 18), nextFromCompletion(everySixDays, done, done))
        assertEquals(LocalDate.of(2026, 8, 18), nextFromCompletion(everySixDays, done.plusDays(2), done))
        assertEquals(LocalDate.of(2026, 8, 18), nextFromCompletion(everySixDays, null, done))
    }

    @Test
    fun `from completion, weeks and years that name no day restart too`() {
        val done = LocalDate.of(2026, 8, 12)
        val fortnightly = RecurrenceRule(interval = 2, unit = RecurrenceUnit.WEEK)
        val yearly = RecurrenceRule(unit = RecurrenceUnit.YEAR)
        assertEquals(LocalDate.of(2026, 8, 26), nextFromCompletion(fortnightly, done.minusDays(4), done))
        assertEquals(LocalDate.of(2027, 8, 12), nextFromCompletion(yearly, done.minusDays(4), done))
    }

    @Test
    fun `from completion, an overdue daily task is due tomorrow, not today again`() {
        val done = LocalDate.of(2026, 8, 12)
        assertEquals(
            LocalDate.of(2026, 8, 13),
            nextFromCompletion(RecurrenceRule(unit = RecurrenceUnit.DAY), done.minusDays(4), done),
        )
    }

    @Test
    fun `from completion, three months count from the day the maintenance was done`() {
        val quarterly = RecurrenceRule(interval = 3, unit = RecurrenceUnit.MONTH)
        assertEquals(
            LocalDate.of(2026, 5, 10),
            nextFromCompletion(quarterly, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 2, 10)),
        )
    }

    @Test
    fun `from completion, a named weekday lands closest to one interval later`() {
        val mondays = RecurrenceRule(unit = RecurrenceUnit.WEEK, daysOfWeek = setOf(DayOfWeek.MONDAY))
        val due = LocalDate.of(2026, 8, 3)
        assertEquals(LocalDate.of(2026, 8, 17), nextFromCompletion(mondays, due, LocalDate.of(2026, 8, 10)))
        assertEquals(LocalDate.of(2026, 8, 17), nextFromCompletion(mondays, due, LocalDate.of(2026, 8, 12)))
        // Fortnightly, done on Wednesday the 12th: two weeks later is the 26th, so the 24th.
        assertEquals(
            LocalDate.of(2026, 8, 24),
            nextFromCompletion(mondays.copy(interval = 2), due, LocalDate.of(2026, 8, 12)),
        )
    }

    @Test
    fun `from completion, a named day done early is not handed back`() {
        val mondays = RecurrenceRule(unit = RecurrenceUnit.WEEK, daysOfWeek = setOf(DayOfWeek.MONDAY))
        // Done on the Thursday before: a week later is closest to the very Monday it was due.
        assertEquals(
            LocalDate.of(2026, 8, 24),
            nextFromCompletion(mondays, LocalDate.of(2026, 8, 17), LocalDate.of(2026, 8, 13)),
        )
    }

    @Test
    fun `from completion, a named day done weeks early takes the first one after its due date`() {
        val rule = RecurrenceRule(
            interval = 2,
            unit = RecurrenceUnit.WEEK,
            daysOfWeek = setOf(DayOfWeek.MONDAY),
        )
        assertEquals(
            LocalDate.of(2026, 8, 31),
            nextFromCompletion(rule, LocalDate.of(2026, 8, 24), LocalDate.of(2026, 8, 3)),
        )
    }

    @Test
    fun `from completion, a named day of the month lands closest to one interval later`() {
        val rule = RecurrenceRule(interval = 2, unit = RecurrenceUnit.MONTH, dayOfMonth = 15)
        assertEquals(
            LocalDate.of(2026, 4, 15),
            nextFromCompletion(rule, LocalDate.of(2026, 1, 15), LocalDate.of(2026, 2, 10)),
        )
        // Monthly on the 1st, done on the 31st: not due again the next morning.
        assertEquals(
            LocalDate.of(2026, 5, 1),
            nextFromCompletion(
                rule.copy(interval = 1, dayOfMonth = 1), LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31),
            ),
        )
    }

    @Test
    fun `from completion, a yearly rule keeps its month`() {
        // The last weekday of December, done in January: next December, not next January.
        val rule = RecurrenceRule(unit = RecurrenceUnit.YEAR, monthlyMode = MonthlyMode.LAST_WEEKDAY)
        assertEquals(
            LocalDate.of(2026, 12, 31),
            nextFromCompletion(rule, LocalDate.of(2025, 12, 31), LocalDate.of(2026, 1, 9)),
        )
    }

    @Test
    fun `from completion, several weekdays stay a timetable`() {
        val rule = RecurrenceRule(
            unit = RecurrenceUnit.WEEK,
            daysOfWeek = setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY),
        )
        val due = LocalDate.of(2026, 8, 3)
        assertEquals(LocalDate.of(2026, 8, 13), nextFromCompletion(rule, due, LocalDate.of(2026, 8, 12)))
        assertEquals(LocalDate.of(2026, 8, 17), nextFromCompletion(rule, due, LocalDate.of(2026, 8, 13)))
    }

    @Test
    fun `from completion, every way to name a day in the month lands closest`() {
        // Done on 10 February, so one month later is 10 March 2026, a Tuesday.
        val due = LocalDate.of(2026, 1, 31)
        val done = LocalDate.of(2026, 2, 10)
        fun next(mode: MonthlyMode, nth: Int? = null, day: DayOfWeek? = null) = nextFromCompletion(
            RecurrenceRule(unit = RecurrenceUnit.MONTH, monthlyMode = mode, nthWeek = nth, nthDayOfWeek = day),
            due,
            done,
        )
        assertEquals(LocalDate.of(2026, 2, 28), next(MonthlyMode.LAST_DAY))
        assertEquals(LocalDate.of(2026, 2, 27), next(MonthlyMode.LAST_WEEKDAY))
        assertEquals(LocalDate.of(2026, 3, 10), next(MonthlyMode.NTH_WEEKDAY, 2, DayOfWeek.TUESDAY))
        assertEquals(LocalDate.of(2026, 2, 27), next(MonthlyMode.NTH_WEEKDAY, 5, DayOfWeek.FRIDAY))
    }

    @Test
    fun `from completion, an undated task with a named day counts from today`() {
        val mondays = RecurrenceRule(unit = RecurrenceUnit.WEEK, daysOfWeek = setOf(DayOfWeek.MONDAY))
        assertEquals(LocalDate.of(2026, 8, 17), nextFromCompletion(mondays, null, LocalDate.of(2026, 8, 12)))
    }

    @Test
    fun `from completion, a month that is too short clamps the day`() {
        val monthly = RecurrenceRule(unit = RecurrenceUnit.MONTH)
        assertEquals(LocalDate.of(2026, 2, 28), nextFromCompletion(monthly, null, LocalDate.of(2026, 1, 31)))
    }

    @Test
    fun `an after-completion rule does not depend on the setting`() {
        val rule = RecurrenceRule(
            mode = RecurrenceMode.AFTER_COMPLETION,
            unit = RecurrenceUnit.WEEK,
            // Left over from before the mode was switched in the sheet; the mode ignores it.
            daysOfWeek = setOf(DayOfWeek.MONDAY),
        )
        val due = LocalDate.of(2026, 8, 3)
        val done = LocalDate.of(2026, 8, 12)
        listOf(true, false).forEach { setting ->
            assertEquals(
                LocalDate.of(2026, 8, 19),
                RecurrenceEngine.dueDateAfterCompletion(rule, due, done, fromCompletion = setting),
            )
        }
    }

    // ── The schedule, setting off ───────────────────────────────────────────────────

    @Test
    fun `on schedule, a late completion keeps the planned rhythm`() {
        fun next(rule: RecurrenceRule, due: LocalDate, done: LocalDate) =
            RecurrenceEngine.dueDateAfterCompletion(rule, due, done)
        val done = LocalDate.of(2026, 8, 12)
        assertEquals(
            LocalDate.of(2026, 8, 14),
            next(RecurrenceRule(interval = 6, unit = RecurrenceUnit.DAY), done.minusDays(4), done),
        )
        assertEquals(
            LocalDate.of(2026, 8, 22),
            next(RecurrenceRule(interval = 2, unit = RecurrenceUnit.WEEK), done.minusDays(4), done),
        )
        assertEquals(
            LocalDate.of(2026, 10, 1),
            next(RecurrenceRule(interval = 3, unit = RecurrenceUnit.MONTH), LocalDate.of(2026, 7, 1), done),
        )
        assertEquals(
            LocalDate.of(2027, 8, 8),
            next(RecurrenceRule(unit = RecurrenceUnit.YEAR), done.minusDays(4), done),
        )
        assertEquals(
            LocalDate.of(2027, 8, 31),
            next(
                RecurrenceRule(unit = RecurrenceUnit.YEAR, monthlyMode = MonthlyMode.LAST_DAY),
                LocalDate.of(2026, 8, 31),
                LocalDate.of(2026, 9, 2),
            ),
        )
    }

    @Test
    fun `on schedule, a daily task years behind still lands on today`() {
        val done = LocalDate.of(2026, 8, 12)
        assertEquals(
            done,
            RecurrenceEngine.dueDateAfterCompletion(
                RecurrenceRule(unit = RecurrenceUnit.DAY), done.minusDays(1000), done,
            ),
        )
    }

    @Test
    fun `several weekdays roll into the first one of the next active week`() {
        val rule = RecurrenceRule(
            interval = 2,
            unit = RecurrenceUnit.WEEK,
            daysOfWeek = setOf(DayOfWeek.THURSDAY, DayOfWeek.MONDAY),
        )
        assertEquals(LocalDate.of(2026, 8, 24), RecurrenceEngine.nextAfter(rule, LocalDate.of(2026, 8, 13)))
    }

    @Test
    fun `summaries carry the pieces the wording needs`() {
        assertEquals(
            RecurrenceSummary.Schedule(
                interval = 1,
                unit = RecurrenceUnit.MONTH,
                monthly = MonthlyPhrase.DayOfMonth(1),
            ),
            RecurrenceEngine.summarize(
                RecurrenceRule(
                    unit = RecurrenceUnit.MONTH,
                    monthlyMode = MonthlyMode.DAY_OF_MONTH,
                    dayOfMonth = 1,
                ),
            ),
        )
        assertEquals(
            RecurrenceSummary.Schedule(
                interval = 3,
                unit = RecurrenceUnit.MONTH,
                monthly = MonthlyPhrase.LastWeekday,
            ),
            RecurrenceEngine.summarize(
                RecurrenceRule(
                    interval = 3,
                    unit = RecurrenceUnit.MONTH,
                    monthlyMode = MonthlyMode.LAST_WEEKDAY,
                ),
            ),
        )
        assertEquals(
            RecurrenceSummary.AfterCompletion(interval = 3, unit = RecurrenceUnit.DAY),
            RecurrenceEngine.summarize(
                RecurrenceRule(
                    mode = RecurrenceMode.AFTER_COMPLETION,
                    interval = 3,
                    unit = RecurrenceUnit.DAY,
                ),
            ),
        )
        assertEquals(
            RecurrenceSummary.Schedule(interval = 1, unit = RecurrenceUnit.DAY),
            RecurrenceEngine.summarize(RecurrenceRule(unit = RecurrenceUnit.DAY)),
        )
    }

    @Test
    fun `weekly summaries keep the selected days in order`() {
        val summary = RecurrenceEngine.summarize(
            RecurrenceRule(
                interval = 2,
                unit = RecurrenceUnit.WEEK,
                daysOfWeek = setOf(DayOfWeek.THURSDAY, DayOfWeek.MONDAY),
            ),
        )
        assertEquals(
            RecurrenceSummary.Schedule(
                interval = 2,
                unit = RecurrenceUnit.WEEK,
                daysOfWeek = listOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY),
            ),
            summary,
        )
    }

    @Test
    fun `the preview returns three increasing dates`() {
        val rule = RecurrenceRule(
            unit = RecurrenceUnit.MONTH,
            monthlyMode = MonthlyMode.LAST_DAY,
        )
        val dates = RecurrenceEngine.nextOccurrences(rule, LocalDate.of(2026, 1, 10), 3)
        assertEquals(3, dates.size)
        assertTrue(dates[0] < dates[1] && dates[1] < dates[2])
    }
}
