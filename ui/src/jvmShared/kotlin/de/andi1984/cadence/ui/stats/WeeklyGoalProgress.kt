package de.andi1984.cadence.ui.stats

/**
 * How far this week's importance points are towards the weekly goal — what the goal ring draws
 * (#254, ADR 0009).
 *
 * Deliberately calm: below the goal the ring is simply partly filled, at or past it full and
 * [reached]. There is no negative, overdue or "behind" state to draw.
 *
 * @property points this week's points, `TaskStats.thisWeek.points`.
 * @property goal `CadenceSettings.weeklyGoalPoints`, already clamped by the store.
 */
data class WeeklyGoalProgress(val points: Int, val goal: Int) {

    /** 0 to 1 for drawing; past the goal the ring stays full rather than wrapping round. */
    val fraction: Float
        get() = if (goal <= 0) 0f else (points.toFloat() / goal).coerceIn(0f, 1f)

    val reached: Boolean get() = goal > 0 && points >= goal
}
