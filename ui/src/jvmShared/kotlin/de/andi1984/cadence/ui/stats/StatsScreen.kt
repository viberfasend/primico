package de.andi1984.cadence.ui.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.andi1984.cadence.domain.model.Priority
import de.andi1984.cadence.domain.stats.TaskStats
import de.andi1984.cadence.domain.stats.TaskStatsCalculator
import de.andi1984.cadence.ui.CadenceUiState
import de.andi1984.cadence.ui.statistics
import de.andi1984.cadence.ui.components.AppIcons
import de.andi1984.cadence.ui.components.EmptyState
import de.andi1984.cadence.ui.components.HintedAction
import de.andi1984.cadence.ui.components.ScreenHeader
import de.andi1984.cadence.ui.components.ShortcutTooltip
import de.andi1984.cadence.ui.format.currentLocale
import de.andi1984.cadence.ui.resources.Res
import de.andi1984.cadence.ui.resources.*
import de.andi1984.cadence.ui.stats.charts.BarChart
import de.andi1984.cadence.ui.stats.charts.ChartLegend
import de.andi1984.cadence.ui.stats.charts.GoalRing
import de.andi1984.cadence.ui.stats.charts.HorizontalBarRow
import de.andi1984.cadence.ui.stats.charts.StackedBarChart
import de.andi1984.cadence.ui.theme.LocalCadenceColors
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.ZoneId

/**
 * What you have done: the weekly goal ring (when it is on), the importance mix, the rhythm of the
 * week and where the work went (#253).
 *
 * Stateless like every other screen — the whole [state] in, callbacks out. Everything it shows is
 * derived from the tasks already on the device, counted only while this screen is composed: no
 * new data is recorded, nothing extra syncs. The page shows *completed tasks you still have*,
 * because a reopened task has lost its `completedAt` and a deleted one is a tombstone.
 *
 * [onBack] is Android's: the screen is reached from the Projects list there and pushes on top of
 * it. The desktop reaches it from the sidebar as a view of its own and passes nothing.
 */
@Composable
fun StatsScreen(
    state: CadenceUiState,
    today: LocalDate,
    onBack: (() -> Unit)? = null,
) {
    val firstDay = firstDayOfWeek(currentLocale())
    val zone = remember { ZoneId.systemDefault() }
    // Counted here, while the screen is composed, and again only when the tasks, their projects
    // or tags, the day or the week’s first day change — never while another screen is showing.
    val stats = remember(state.tasks, state.projects, state.tags, today, zone, firstDay) {
        state.statistics(today, zone, firstDay)
    }
    val view = remember(stats, state.projects, state.tags, state.settings) {
        statsViewOf(stats, state)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(
                start = if (onBack != null) 4.dp else 0.dp,
                end = 8.dp,
                top = if (onBack != null) 4.dp else 0.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                ShortcutTooltip(stringResource(Res.string.action_back), HintedAction.Back) {
                    IconButton(onClick = onBack) {
                        Icon(AppIcons.ArrowBack, contentDescription = stringResource(Res.string.action_back))
                    }
                }
            }
            ScreenHeader(
                title = stringResource(Res.string.nav_statistics),
                subtitle = stringResource(Res.string.stats_subtitle),
                modifier = Modifier.weight(1f),
            )
        }

        if (view.isEmpty) {
            EmptyState(
                title = stringResource(Res.string.stats_empty_title),
                supporting = stringResource(Res.string.stats_empty_body),
            )
            return@Column
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val twoColumns = maxWidth >= TWO_COLUMN_MIN_WIDTH
            val padding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(padding),
            ) {
                if (twoColumns) {
                    Row(horizontalArrangement = Arrangement.spacedBy(CARD_GAP)) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(CARD_GAP),
                        ) {
                            view.goal?.let { GoalCard(it) }
                            ImportanceCard(view)
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(CARD_GAP),
                        ) {
                            RhythmCard(view, firstDay)
                            WhereItWentCard(view)
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(CARD_GAP)) {
                        view.goal?.let { GoalCard(it) }
                        ImportanceCard(view)
                        RhythmCard(view, firstDay)
                        WhereItWentCard(view)
                    }
                }
            }
        }
    }
}

/**
 * The numbers the screen draws, in the shape the cards want them — the one seam between the
 * `:core` stats model and the composables below, so neither has to know the other's types.
 */
internal data class StatsView(
    /** The start of each of the last eight weeks, oldest first, the current week last. */
    val weekStarts: List<LocalDate>,
    /** Completions per priority for each of [weekStarts]. */
    val importanceByWeek: List<Map<Priority, Int>>,
    /** Completions per weekday over the last [WINDOW_DAYS] days. */
    val byWeekday: Map<DayOfWeek, Int>,
    /** Completions per project, `null` for the Inbox, largest first. */
    val byProject: List<Pair<String?, Int>>,
    /** Completions per tag, largest first. */
    val byTag: List<Pair<String, Int>>,
    val projectNames: Map<String, String>,
    val tagNames: Map<String, String>,
    /** This week against the weekly goal, or `null` while the goal is switched off. */
    val goal: GoalView?,
) {
    val isEmpty: Boolean
        get() = nothingToCount(byWeekday.values, importanceByWeek.map { it.values.sum() })

    companion object {
        const val WINDOW_DAYS = TaskStatsCalculator.WINDOW_DAYS
    }
}

/** This week's completions, and its points against the goal set in Settings. */
internal data class GoalView(val done: Int, val progress: WeeklyGoalProgress)

private fun statsViewOf(stats: TaskStats, state: CadenceUiState): StatsView {
    val settings = state.settings
    return StatsView(
        weekStarts = stats.importanceByWeek.map { it.weekStart },
        importanceByWeek = stats.importanceByWeek.map { it.counts },
        byWeekday = stats.byWeekday,
        byProject = stats.byProject.map { it.key to it.count },
        byTag = stats.byTag.map { it.key to it.count },
        projectNames = state.projects.associate { it.id to it.name },
        tagNames = state.tags.associate { it.id to "@" + it.handle },
        goal = if (settings.weeklyGoalEnabled) {
            GoalView(
                done = stats.thisWeek.done,
                progress = WeeklyGoalProgress(stats.thisWeek.points, settings.weeklyGoalPoints),
            )
        } else {
            null
        },
    )
}

@Composable
private fun GoalCard(view: GoalView) {
    val goal = view.progress
    val unit = pluralStringResource(Res.plurals.stats_goal_points_unit, goal.goal)
    val description = pluralStringResource(Res.plurals.stats_goal_description, goal.goal, goal.points, goal.goal)
    StatsCard(title = stringResource(Res.string.stats_goal_title)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            GoalRing(
                fraction = goal.fraction,
                value = stringResource(Res.string.stats_goal_progress, goal.points, goal.goal),
                unit = unit,
                description = description,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = pluralStringResource(Res.plurals.stats_goal_done_this_week, view.done, view.done),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val remaining = goal.goal - goal.points
                val body = when {
                    goal.reached -> stringResource(Res.string.stats_goal_reached)
                    goal.points == 0 -> stringResource(Res.string.stats_goal_quiet) + " " +
                        stringResource(Res.string.stats_goal_weights)
                    else -> pluralStringResource(Res.plurals.stats_goal_to_go, remaining, remaining) + " " +
                        stringResource(Res.string.stats_goal_weights)
                }
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ImportanceCard(view: StatsView) {
    val colors = LocalCadenceColors.current
    val chartColors = listOf(colors.chartP1, colors.chartP2, colors.chartP3, colors.chartP4)
    val locale = currentLocale()
    val monthPattern = stringResource(Res.string.stats_week_pattern_month)
    val dayPattern = stringResource(Res.string.stats_week_pattern_day)
    val labels = remember(view.weekStarts, monthPattern, dayPattern, locale) {
        val withMonth = DateTimeFormatter.ofPattern(monthPattern, locale)
        val dayOnly = DateTimeFormatter.ofPattern(dayPattern, locale)
        view.weekStarts.zip(weekLabelShowsMonth(view.weekStarts)) { start, showMonth ->
            (if (showMonth) withMonth else dayOnly).format(start)
        }
    }

    val thisWeek = view.importanceByWeek.lastOrNull().orEmpty()
    val separator = stringResource(Res.string.stats_list_separator)
    val parts = Priority.entries.mapNotNull { priority ->
        val count = thisWeek[priority] ?: 0
        if (count > 0) stringResource(Res.string.stats_importance_part, count, priority.shortLabel) else null
    }
    val thisWeekLine = if (parts.isEmpty()) {
        stringResource(Res.string.stats_importance_this_week_quiet)
    } else {
        stringResource(Res.string.stats_importance_this_week, parts.joinToString(separator))
    }
    val mostly = mostWeeksMostly(view.importanceByWeek)
    val summary = listOfNotNull(
        thisWeekLine,
        mostly?.let { stringResource(Res.string.stats_importance_mostly, it.shortLabel) },
    ).joinToString(" ")

    StatsCard(
        title = stringResource(Res.string.stats_importance_title),
        subtitle = pluralStringResource(Res.plurals.stats_last_weeks, view.weekStarts.size, view.weekStarts.size),
    ) {
        ChartLegend(items = Priority.entries.map { it.shortLabel }.zip(chartColors))
        StackedBarChart(
            // P1 first, so it is drawn at the bottom of every stack.
            stacks = view.importanceByWeek.map { week -> Priority.entries.map { week[it] ?: 0 } },
            colors = chartColors,
            labels = labels,
            summary = summary,
            emphasizedIndex = view.weekStarts.lastIndex,
        )
        SummaryLine(summary)
    }
}

@Composable
private fun RhythmCard(view: StatsView, firstDay: DayOfWeek) {
    val locale = currentLocale()
    val ordered = orderedWeekdays(view.byWeekday, firstDay)
    val counts = ordered.map { it.second }
    val strongest = strongestIndex(counts)
    val summary = if (strongest == null) {
        stringResource(Res.string.stats_quiet_stretch)
    } else {
        val (day, count) = ordered[strongest]
        stringResource(Res.string.stats_rhythm_strongest, day.getDisplayName(TextStyle.FULL, locale), count)
    }

    StatsCard(
        title = stringResource(Res.string.stats_rhythm_title),
        subtitle = pluralStringResource(
            Res.plurals.stats_rhythm_subtitle,
            StatsView.WINDOW_DAYS,
            StatsView.WINDOW_DAYS,
        ),
    ) {
        BarChart(
            values = counts,
            labels = ordered.map { it.first.getDisplayName(TextStyle.SHORT, locale) },
            summary = summary,
            highlightIndex = strongest,
        )
        SummaryLine(summary)
    }
}

@Composable
private fun WhereItWentCard(view: StatsView) {
    val inbox = stringResource(Res.string.inbox_title)
    val other = stringResource(Res.string.stats_where_other)
    val projectRows = topWithOther(view.byProject).map { bar ->
        when (bar) {
            is StatsBar.Single -> when (val label = projectLabel(bar.key, view.projectNames)) {
                StatsLabel.Inbox -> inbox
                is StatsLabel.Named -> label.name
            } to bar.count
            is StatsBar.Other -> other to bar.count
        }
    }
    val tagRows = topOnly(view.byTag).mapNotNull { bar ->
        tagLabel(bar.key, view.tagNames)?.let { it.name to bar.count }
    }

    StatsCard(
        title = stringResource(Res.string.stats_where_title),
        subtitle = pluralStringResource(Res.plurals.stats_last_days, StatsView.WINDOW_DAYS, StatsView.WINDOW_DAYS),
    ) {
        if (projectRows.isNotEmpty()) {
            CardSectionLabel(stringResource(Res.string.stats_where_projects))
            BarRows(projectRows)
        }
        if (tagRows.isNotEmpty()) {
            CardSectionLabel(stringResource(Res.string.stats_where_tags))
            BarRows(tagRows)
        }
        if (projectRows.isEmpty() && tagRows.isEmpty()) {
            SummaryLine(stringResource(Res.string.stats_quiet_stretch))
        }
    }
}

@Composable
private fun BarRows(rows: List<Pair<String, Int>>) {
    val max = rows.maxOfOrNull { it.second } ?: 0
    Column {
        rows.forEach { (label, count) ->
            HorizontalBarRow(
                label = label,
                count = count,
                max = max,
                description = pluralStringResource(Res.plurals.stats_bar_row_description, count, count, label),
            )
        }
    }
}

/** The card every section sits on: surface/container-low, 16dp corners, 16dp in. */
@Composable
private fun StatsCard(
    title: String,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            content()
        }
    }
}

/** "PROJECTS", "TAGS" — a small caps heading inside a card. */
@Composable
private fun CardSectionLabel(text: String) {
    Text(
        text = text.uppercase(currentLocale()),
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * The sentence under a chart. The chart announces the same words, so this one is hidden from a
 * screen reader rather than read twice.
 */
@Composable
private fun SummaryLine(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.clearAndSetSemantics { },
    )
}

/** Wide enough for two cards side by side — the desktop at its two-pane width, minus the sidebar. */
private val TWO_COLUMN_MIN_WIDTH = 720.dp

private val CARD_GAP = 12.dp
