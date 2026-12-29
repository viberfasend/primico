package de.andi1984.cadence.domain.recurrence

import de.andi1984.cadence.domain.model.MonthlyMode
import de.andi1984.cadence.domain.model.RecurrenceMode
import de.andi1984.cadence.domain.model.RecurrenceRule
import de.andi1984.cadence.domain.model.RecurrenceUnit
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

/**
 * Turns a [RecurrenceRule] into concrete dates.
 *
 * `SCHEDULE` rules walk the calendar from the previous occurrence; `AFTER_COMPLETION`
 * rules are anchored to the day the task was finished.
 */
object RecurrenceEngine {

    /**
     * The first occurrence strictly after [from].
     *
     * @param from for schedule rules this is the previous due date, for completion-anchored
     *   rules it is the day the task was completed.
     */
    fun nextAfter(rule: RecurrenceRule, from: LocalDate): LocalDate =
        RecurrencePattern.of(rule).nextAfter(from)

    /** The next [count] occurrences after [from], used by the "Next three" preview. */
    fun nextOccurrences(rule: RecurrenceRule, from: LocalDate, count: Int): List<LocalDate> =
        RecurrencePattern.of(rule).occurrencesAfter(from).take(count).toList()

    /**
     * The due date a rescheduled instance should land on when the previous one is completed.
     *
     * A task completed on its day, or early, steps on from its own due date, which is already
     * today or later. An *overdue* one hands over to the first occurrence that is not behind
     * us — today's, when the rule names today, otherwise the next one in the future — however
     * many it missed in between: ticking off a daily task last due in March must not hand back
     * one due in March, and a Monday task done a week late on a Monday is due today, not next
     * week. The occurrence being completed is never handed back, since it is strictly before
     * the completion day in that branch and strictly the anchor in the other.
     *
     * @param fromCompletion the "repeat from the day I finish" setting: the interval counts from
     *   [completedOn], the day the work was really done, not from the day it was planned for —
     *   see [RecurrencePattern.nextFromCompletion].
     */
    fun dueDateAfterCompletion(
        rule: RecurrenceRule,
        previousDue: LocalDate?,
        completedOn: LocalDate,
        fromCompletion: Boolean = false,
    ): LocalDate {
        val pattern = RecurrencePattern.of(rule)
        if (fromCompletion || rule.mode == RecurrenceMode.AFTER_COMPLETION) {
            return pattern.nextFromCompletion(completedOn, previousDue)
        }
        return pattern.occurrencesAfter(previousDue ?: completedOn).first { !it.isBefore(completedOn) }
    }

    /** Resolves the rule's monthly mode inside a concrete month. */
    fun dateInMonth(rule: RecurrenceRule, month: YearMonth): LocalDate = when (rule.monthlyMode) {
        MonthlyMode.DAY_OF_MONTH -> {
            val day = (rule.dayOfMonth ?: 1).coerceIn(1, month.lengthOfMonth())
            month.atDay(day)
        }

        MonthlyMode.LAST_DAY -> month.atEndOfMonth()

        MonthlyMode.LAST_WEEKDAY -> {
            var day = month.atEndOfMonth()
            while (day.dayOfWeek == DayOfWeek.SATURDAY || day.dayOfWeek == DayOfWeek.SUNDAY) {
                day = day.minusDays(1)
            }
            day
        }

        MonthlyMode.NTH_WEEKDAY -> {
            val dow = rule.nthDayOfWeek ?: DayOfWeek.MONDAY
            val nth = (rule.nthWeek ?: 1).coerceIn(1, 5)
            if (nth >= 5) {
                month.atDay(1).with(TemporalAdjusters.lastInMonth(dow))
            } else {
                month.atDay(1).with(TemporalAdjusters.dayOfWeekInMonth(nth, dow))
            }
        }
    }

    /**
     * Breaks a rule down into the pieces a sentence needs — "every 2 weeks", "on Thu" — without
     * committing to any wording. [de.andi1984.cadence.ui.format.describeRecurrence] turns the
     * result into localised text.
     */
    fun summarize(rule: RecurrenceRule): RecurrenceSummary {
        val interval = rule.interval.coerceAtLeast(1)
        if (rule.mode == RecurrenceMode.AFTER_COMPLETION) {
            return RecurrenceSummary.AfterCompletion(interval = interval, unit = rule.unit)
        }
        return RecurrenceSummary.Schedule(
            interval = interval,
            unit = rule.unit,
            daysOfWeek = if (rule.unit == RecurrenceUnit.WEEK) {
                rule.daysOfWeek.sortedBy { it.value }
            } else {
                emptyList()
            },
            monthly = if (rule.unit == RecurrenceUnit.MONTH) monthlyPhrase(rule) else null,
        )
    }

    private fun monthlyPhrase(rule: RecurrenceRule): MonthlyPhrase = when (rule.monthlyMode) {
        MonthlyMode.DAY_OF_MONTH -> MonthlyPhrase.DayOfMonth(rule.dayOfMonth ?: 1)
        MonthlyMode.LAST_DAY -> MonthlyPhrase.LastDay
        MonthlyMode.LAST_WEEKDAY -> MonthlyPhrase.LastWeekday
        MonthlyMode.NTH_WEEKDAY -> MonthlyPhrase.NthWeekday(
            nth = rule.nthWeek ?: 1,
            day = rule.nthDayOfWeek ?: DayOfWeek.MONDAY,
        )
    }
}
