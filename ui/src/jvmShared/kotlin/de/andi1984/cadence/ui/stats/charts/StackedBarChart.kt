package de.andi1984.cadence.ui.stats.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.andi1984.cadence.ui.components.FittedLabel

/**
 * One stacked bar per slot, each made of [stacks]' segments drawn bottom to top in [colors]' order
 * — for the importance mix, P1 at the bottom up to P4 at the top, so the important work is the
 * foundation of every week.
 *
 * Plain numbers in, no stats model: the screen decides what a slot is. [labels] sit under the
 * bars, one per slot, shrinking rather than wrapping; [emphasizedIndex] (the current week) is set
 * in bold. The whole chart is one node for a screen reader, announcing [summary] — the bars
 * themselves say nothing a sentence cannot, and colour never stands alone: the caller pairs this
 * with a [ChartLegend] that spells out P1…P4.
 */
@Composable
fun StackedBarChart(
    stacks: List<List<Int>>,
    colors: List<Color>,
    labels: List<String>,
    summary: String,
    modifier: Modifier = Modifier,
    emphasizedIndex: Int? = null,
    chartHeight: Dp = 120.dp,
) {
    val tallest = stacks.maxOfOrNull { it.sum() }?.coerceAtLeast(1) ?: 1
    val gapColor = MaterialTheme.colorScheme.surfaceContainerLow

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = summary },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(chartHeight)) {
            if (stacks.isEmpty()) return@Canvas
            val slot = size.width / stacks.size
            val barWidth = slot * BAR_FILL
            val gap = 1.5.dp.toPx()
            val radius = CornerRadius(4.dp.toPx())

            stacks.forEachIndexed { index, segments ->
                val total = segments.sum()
                if (total <= 0) return@forEachIndexed
                val left = slot * index + (slot - barWidth) / 2
                val barHeight = size.height * total / tallest
                val top = size.height - barHeight
                val outline = Path().apply {
                    addRoundRect(RoundRect(left, top, left + barWidth, size.height, radius))
                }
                clipPath(outline) {
                    var bottom = size.height
                    segments.forEachIndexed { segment, count ->
                        if (count <= 0) return@forEachIndexed
                        val height = size.height * count / tallest
                        drawRect(
                            color = colors.getOrElse(segment) { Color.Gray },
                            topLeft = Offset(left, bottom - height),
                            size = Size(barWidth, height),
                        )
                        // A hairline of the card's own colour between segments, so two
                        // neighbouring colours never read as one block.
                        if (bottom < size.height) {
                            drawRect(
                                color = gapColor,
                                topLeft = Offset(left, bottom - gap / 2),
                                size = Size(barWidth, gap),
                            )
                        }
                        bottom -= height
                    }
                }
            }
        }
        AxisLabels(labels = labels, emphasizedIndex = emphasizedIndex)
    }
}

/** The legend under the importance mix: a swatch and its text, so no colour has to speak alone. */
@Composable
fun ChartLegend(items: List<Pair<String, Color>>, modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items.forEach { (label, color) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(color, RoundedCornerShape(2.dp)),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * A row of labels, one under each slot of a bar chart, shrinking to fit rather than wrapping —
 * "Nov 3" and "Mi" have to share the same width at 200% font scale.
 */
@Composable
internal fun AxisLabels(labels: List<String>, emphasizedIndex: Int?) {
    Row(modifier = Modifier.fillMaxWidth()) {
        labels.forEachIndexed { index, label ->
            val base = MaterialTheme.typography.labelSmall
            val style = if (index == emphasizedIndex) base.copy(fontWeight = FontWeight.Bold) else base
            CompositionLocalProvider(
                LocalTextStyle provides style.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
            ) {
                FittedLabel(text = label, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** How much of its slot a bar fills; the rest is the gap to its neighbours. */
internal const val BAR_FILL = 0.6f
