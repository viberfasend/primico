package de.andi1984.cadence.ui.stats

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [WeeklyGoalProgress] — what the goal ring draws. Below the goal it is simply partly filled;
 * at or past it, full and "reached". There is no state below empty and nothing that reads as
 * failure (#254).
 */
class WeeklyGoalProgressTest {

    @Test
    fun `fraction is points over goal`() {
        assertEquals(0.25f, WeeklyGoalProgress(points = 5, goal = 20).fraction, 0.0001f)
        assertFalse(WeeklyGoalProgress(points = 5, goal = 20).reached)
    }

    @Test
    fun `fraction is clamped at one past the goal`() {
        val progress = WeeklyGoalProgress(points = 34, goal = 20)
        assertEquals(1f, progress.fraction, 0f)
        assertTrue(progress.reached)
    }

    @Test
    fun `reached at exactly the goal`() {
        val progress = WeeklyGoalProgress(points = 20, goal = 20)
        assertTrue(progress.reached)
        assertEquals(1f, progress.fraction, 0f)
        assertFalse(WeeklyGoalProgress(points = 19, goal = 20).reached)
    }

    @Test
    fun `zero points is zero not negative`() {
        val progress = WeeklyGoalProgress(points = 0, goal = 20)
        assertEquals(0f, progress.fraction, 0f)
        assertFalse(progress.reached)
        // A goal that somehow slipped below the range never divides by zero or goes negative.
        assertEquals(0f, WeeklyGoalProgress(points = 0, goal = 0).fraction, 0f)
    }
}
