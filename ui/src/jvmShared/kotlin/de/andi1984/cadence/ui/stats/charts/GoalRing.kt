package de.andi1984.cadence.ui.stats.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.andi1984.cadence.ui.components.FittedLabel
import de.andi1984.cadence.ui.theme.LocalCadenceColors

/**
 * The weekly goal ring (#254): a track and an arc from twelve o'clock, clockwise, [fraction] of
 * the way round — the same `drawArc(-90°, 360°·f)` the progress widget paints into its bitmap.
 *
 * There is no failure look. Below the goal the ring is simply partly filled, at or past it the
 * ring is full; nothing turns red and nothing resets. [fraction] is clamped here as well as by the
 * caller, since an arc past 360° would draw over itself. [value] and [unit] sit in the centre
 * ("34 / 40", "points"), and a screen reader hears [description] instead of either.
 */
@Composable
fun GoalRing(
    fraction: Float,
    value: String,
    unit: String,
    description: String,
    modifier: Modifier = Modifier,
    diameter: Dp = 112.dp,
    strokeWidth: Dp = 14.dp,
) {
    val colors = LocalCadenceColors.current
    val sweep = 360f * fraction.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .size(diameter)
            .clearAndSetSemantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = strokeWidth.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(
                color = colors.chartTrack,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke),
            )
            if (sweep > 0f) {
                drawArc(
                    color = colors.chartBar,
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke),
                )
            }
        }
        Column(
            modifier = Modifier.padding(horizontal = strokeWidth + 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Shrinks rather than wraps: "480 / 500" at 200% font has to stay inside the ring.
            CompositionLocalProvider(
                LocalTextStyle provides MaterialTheme.typography.titleMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                ),
            ) {
                FittedLabel(text = value)
            }
            Text(
                text = unit,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}
