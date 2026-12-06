package de.andi1984.cadence.ui

import de.andi1984.cadence.domain.model.Project
import de.andi1984.cadence.domain.model.Tag
import de.andi1984.cadence.domain.model.Task
import de.andi1984.cadence.domain.stats.Bucket
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * [statistics] — the one place `:ui` reaches `TaskStatsCalculator`. The counting rules are
 * pinned in `:core`'s `TaskStatsCalculatorTest`; what this extension adds is which projects and
 * tags count as *live*, read off the state.
 */
class StatisticsTest {

    private val today = LocalDate.of(2026, 12, 6)
    private val done = today.atTime(12, 0).toInstant(ZoneOffset.UTC)

    @Test
    fun `a task whose project was deleted counts under the Inbox`() {
        val state = CadenceUiState(
            tasks = listOf(
                Task(id = "filed", title = "filed", projectId = "live", tagIds = listOf("t", "gone"), completedAt = done),
                Task(id = "orphan", title = "orphan", projectId = "deleted", completedAt = done),
                Task(id = "inbox", title = "inbox", completedAt = done),
            ),
            projects = listOf(Project(id = "live", name = "Live")),
            tags = listOf(Tag(id = "t", name = "t")),
        )

        val stats = state.statistics(today, ZoneOffset.UTC, DayOfWeek.MONDAY)

        assertEquals(listOf(Bucket<String?>(null, 2), Bucket<String?>("live", 1)), stats.byProject)
        assertEquals(listOf(Bucket("t", 1)), stats.byTag)
    }
}
