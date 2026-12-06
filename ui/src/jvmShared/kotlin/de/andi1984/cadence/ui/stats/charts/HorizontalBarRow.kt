package de.andi1984.cadence.ui.stats.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.andi1984.cadence.ui.theme.LocalCadenceColors

/**
 * One row of "Where it went": a label, a bar on a track, and the count written out on the right.
 *
 * The count is the information; the bar is decoration that makes the ranking visible at a glance,
 * scaled against [max] — the largest count in the list, so the top row always fills its track.
 * The row is one node for a screen reader, announcing [description] ("Work: 14 done").
 */
@Composable
fun HorizontalBarRow(
    label: String,
    count: Int,
    max: Int,
    description: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalCadenceColors.current
    val fraction = if (max > 0) (count.toFloat() / max).coerceIn(0f, 1f) else 0f

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(LABEL_WIDTH),
        )
        Canvas(modifier = Modifier.weight(1f).height(8.dp)) {
            val radius = CornerRadius(size.height / 2)
            drawRoundRect(color = colors.chartTrack, cornerRadius = radius)
            if (fraction > 0f) {
                drawRoundRect(
                    color = colors.chartBar,
                    // Never thinner than its own height, so a count of one still reads as a bar.
                    size = Size((size.width * fraction).coerceAtLeast(size.height), size.height),
                    cornerRadius = radius,
                )
            }
        }
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.widthIn(min = 24.dp),
        )
    }
}

/** The label column's width — wide enough for a project name, narrow enough to leave the bar. */
private val LABEL_WIDTH = 96.dp
