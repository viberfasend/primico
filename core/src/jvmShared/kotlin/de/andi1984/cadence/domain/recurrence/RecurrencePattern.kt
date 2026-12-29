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
 * What kind of repetition a [RecurrenceRule] describes. The rule is one flat record because that
 * is what gets stored and synced; [of] is the only place that reads its fields to tell the kinds
 * apart, and everything after it is a method on the kind.
 */
internal sealed interface RecurrencePattern {

    /** The first occurrence strictly after [from] on the pattern's own calendar. */
    fun nextAfter(from: LocalDate): LocalDate

    /** The next occurrence when the interval counts from the day the work was really done. */
    fun nextFromCompletion(completedOn: LocalDate, previousDue: LocalDate?): LocalDate

    /** Every occurrence after [from], in order and without end. */
    fun occurrencesAfter(from: LocalDate): Sequence<LocalDate> =
        generateSequence(nextAfter(from), ::nextAfter)

    companion object {
        fun of(rule: RecurrenceRule): RecurrencePattern {
            val interval = PlainInterval(rule.interval.coerceAtLeast(1).toLong(), rule.unit)
            if (rule.mode == RecurrenceMode.AFTER_COMPLETION) return interval
            val namesDayInMonth = rule.monthlyMode != MonthlyMode.DAY_OF_MONTH || rule.dayOfMonth != null
            return when (rule.unit) {
                RecurrenceUnit.DAY -> interval
                RecurrenceUnit.WEEK -> when (rule.daysOfWeek.size) {
                    0 -> interval
                    1 -> OnWeekday(interval, rule.daysOfWeek.single())
                    else -> Timetable(interval, rule.daysOfWeek)
                }
                RecurrenceUnit.MONTH ->
                    if (namesDayInMonth) OnDayOfMonth(interval, rule) else MonthlyOnNoDay(interval, rule)
                RecurrenceUnit.YEAR -> if (namesDayInMonth) OnDayOfYear(interval, rule) else interval
            }
        }
    }
}

/** "Every 6 days", "3 months after done": a distance and nothing else. */
internal class PlainInterval(val count: Long, val unit: RecurrenceUnit) : RecurrencePattern {
    override fun nextAfter(from: LocalDate): LocalDate = from.plus(count, unit.chronoUnit)

    override fun nextFromCompletion(completedOn: LocalDate, previousDue: LocalDate?) =
        nextAfter(completedOn)
}

/** "Every Monday and Thursday": several days share no one interval to count, so a completion
 *  never moves them. The one just worked on is over, and the next one stands. */
internal class Timetable(
    private val interval: PlainInterval,
    private val days: Set<DayOfWeek>,
) : RecurrencePattern {
    override fun nextAfter(from: LocalDate): LocalDate {
        val monday = from.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        fun daysOf(week: LocalDate) = days.sorted().map { week.with(TemporalAdjusters.nextOrSame(it)) }
        return daysOf(monday).firstOrNull { it.isAfter(from) } ?: daysOf(interval.nextAfter(monday)).first()
    }

    override fun nextFromCompletion(completedOn: LocalDate, previousDue: LocalDate?) =
        occurrencesAfter(previousDue ?: completedOn).first { it.isAfter(completedOn) }
}

/**
 * An interval that also names the day it lands on. Counted from completion, that is the named day
 * *closest* to one interval later, so the gap stays as near to the interval as the day allows.
 * It is always after [previousDue][nextFromCompletion]: a Monday task done the Thursday before
 * must not come back for the very Monday it was done for.
 */
internal sealed class NamedDay(protected val interval: PlainInterval) : RecurrencePattern {

    /** Whether this pattern lands on [date]. [anchor] is the occurrence being completed. */
    protected abstract fun names(date: LocalDate, anchor: LocalDate): Boolean

    override fun nextFromCompletion(completedOn: LocalDate, previousDue: LocalDate?): LocalDate {
        val anchor = previousDue ?: completedOn
        val lastTaken = maxOf(anchor, completedOn)
        val target = interval.nextAfter(completedOn)
        return generateSequence(0L) { it + 1 }
            .flatMap { distance -> sequenceOf(target.minusDays(distance), target.plusDays(distance)) }
            .first { it.isAfter(lastTaken) && names(it, anchor) }
    }
}

/** "Every 2 weeks on Monday". */
internal class OnWeekday(interval: PlainInterval, private val day: DayOfWeek) : NamedDay(interval) {
    private val calendar = Timetable(interval, setOf(day))

    override fun nextAfter(from: LocalDate) = calendar.nextAfter(from)

    override fun names(date: LocalDate, anchor: LocalDate) = date.dayOfWeek == day
}

/** "Every 3 months on the last weekday". */
internal open class OnDayOfMonth(
    interval: PlainInterval,
    private val rule: RecurrenceRule,
) : NamedDay(interval) {
    override fun nextAfter(from: LocalDate): LocalDate =
        generateSequence(YearMonth.from(from)) { it.plus(interval.count, interval.unit.chronoUnit) }
            .map { RecurrenceEngine.dateInMonth(rule, it) }
            .first { it.isAfter(from) }

    override fun names(date: LocalDate, anchor: LocalDate) =
        date == RecurrenceEngine.dateInMonth(rule, YearMonth.from(date))
}

/** "Every year on the 24th": the month is the due date's, since the rule stores none. */
internal class OnDayOfYear(interval: PlainInterval, rule: RecurrenceRule) : OnDayOfMonth(interval, rule) {
    override fun names(date: LocalDate, anchor: LocalDate) =
        date.month == anchor.month && super.names(date, anchor)
}

/** "Every 3 months", no day given: the calendar puts it on the 1st, but nobody asked for the
 *  1st, so counted from completion it is the plain interval. */
internal class MonthlyOnNoDay(interval: PlainInterval, rule: RecurrenceRule) : OnDayOfMonth(interval, rule) {
    override fun nextFromCompletion(completedOn: LocalDate, previousDue: LocalDate?) =
        interval.nextFromCompletion(completedOn, previousDue)
}
