package de.andi1984.cadence.ui.stats.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.andi1984.cadence.ui.theme.LocalCadenceColors

/**
 * One vertical bar per value, its count written above it — the rhythm chart's seven weekdays.
 *
 * The bar at [highlightIndex] (the strongest day) is drawn in `chartBar`, the rest in
 * `chartBarMuted`: one bar is the point, the others are context. Counts are drawn with the theme's
 * own type, measured each frame, so they grow with the font scale instead of being clipped. As
 * with every chart here, a screen reader hears [summary] and nothing else.
 */
@Composable
fun BarChart(
    values: List<Int>,
    labels: List<String>,
    summary: String,
    modifier: Modifier = Modifier,
    highlightIndex: Int? = null,
    chartHeight: Dp = 120.dp,
) {
    val colors = LocalCadenceColors.current
    val measurer = rememberTextMeasurer()
    val countStyle = MaterialTheme.typography.labelSmall.copy(
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val tallest = values.maxOrNull()?.coerceAtLeast(1) ?: 1

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = summary },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(chartHeight)) {
            if (values.isEmpty()) return@Canvas
            val slot = size.width / values.size
            val barWidth = slot * BAR_FILL
            val labelGap = 4.dp.toPx()
            val radius = CornerRadius(4.dp.toPx())
            val minimum = 2.dp.toPx()
            // Room for the count above the tallest bar, measured once rather than guessed.
            val countHeight = measurer.measure("0", countStyle).size.height
            val barArea = (size.height - countHeight - labelGap).coerceAtLeast(0f)

            values.forEachIndexed { index, value ->
                val left = slot * index + (slot - barWidth) / 2
                val height = if (value > 0) (barArea * value / tallest).coerceAtLeast(minimum) else 0f
                val top = size.height - height
                if (height > 0f) {
                    drawRoundRect(
                        color = if (index == highlightIndex) colors.chartBar else colors.chartBarMuted,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, height),
                        cornerRadius = radius,
                    )
                }
                val text = measurer.measure(value.toString(), countStyle)
                drawText(
                    textLayoutResult = text,
                    topLeft = Offset(
                        x = slot * index + (slot - text.size.width) / 2,
                        y = top - labelGap - text.size.height,
                    ),
                )
            }
        }
        AxisLabels(labels = labels, emphasizedIndex = null)
    }
}
