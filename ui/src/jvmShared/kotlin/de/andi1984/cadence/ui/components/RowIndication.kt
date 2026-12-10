package de.andi1984.cadence.ui.components

import androidx.compose.foundation.Indication
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * What every plain `clickable`/`selectable` in the app draws (#133): a hover tint for the
 * pointer, a focus ring for the keyboard, and the Material ripple for a press.
 *
 * `CadenceTheme` provides it as `LocalIndication`, so the rows — task rows, the sidebar, the
 * palette, project, tag and section rows, settings choices — all get it without each call site
 * opting in. Material's own components (buttons, icon buttons, chips, switches) name `ripple()`
 * explicitly and never read `LocalIndication`, so this does not reach them; their focus is the
 * ripple's state layer, made legible by the `LocalRippleConfiguration` the theme sets beside it.
 *
 * The ripple is still the one that answers a press, so a tap on Android looks exactly as it did.
 * It is only fed the press and drag interactions, though: left alone it would also paint its own
 * 8% hover and 10% focus layers under ours, and a 10% fill was the whole of the old focus
 * indication — next to invisible on the dark theme's surfaces, which is what this replaces.
 * Neither of the other two states can happen on a touchscreen: nothing hovers, and a `clickable`
 * takes focus only in keyboard input mode — so on a phone this paints nothing new unless a
 * hardware keyboard is driving it, where a ring is what it should paint.
 *
 * The ring is two-tone — 2dp of `primary` with 1dp of `surface` inside it — because one colour
 * cannot be seen on every background it lands on: a lone `primary` ring vanishes on the task
 * detail's `primary` "Done" button, and the inner line is what still shows there.
 *
 * [shape] is the outline the ring follows. An indication cannot see the `clip` before it, so a
 * call site that knows its shape passes it through [rowIndication]; without one the ring takes a
 * shape that sits *inside* any clip the app uses (see [fallbackRingShape]) — a ring rounder than
 * its row is a small mismatch, a ring whose corners the clip cuts off is a broken one. The hover
 * tint needs no shape: it is a fill, and the clip already gives it the right one.
 */
@Immutable
class CadenceIndication(
    private val hoverColor: Color,
    private val focusRingColor: Color,
    private val focusRingInnerColor: Color,
    private val shape: Shape? = null,
) : IndicationNodeFactory {

    fun withShape(shape: Shape): CadenceIndication =
        CadenceIndication(hoverColor, focusRingColor, focusRingInnerColor, shape)

    override fun create(interactionSource: InteractionSource): DelegatableNode =
        CadenceIndicationNode(interactionSource, hoverColor, focusRingColor, focusRingInnerColor, shape)

    override fun equals(other: Any?): Boolean =
        other is CadenceIndication &&
            other.hoverColor == hoverColor &&
            other.focusRingColor == focusRingColor &&
            other.focusRingInnerColor == focusRingInnerColor &&
            other.shape == shape

    override fun hashCode(): Int {
        var result = hoverColor.hashCode()
        result = 31 * result + focusRingColor.hashCode()
        result = 31 * result + focusRingInnerColor.hashCode()
        result = 31 * result + (shape?.hashCode() ?: 0)
        return result
    }

    companion object {
        /** Over `onSurface`: enough to see which row the pointer is on in either theme, and still
         *  quieter than the multi-select fill and the selected-row container it may sit on. */
        const val HOVER_ALPHA = 0.10f
    }
}

/**
 * The theme's indication, with its focus ring following [shape] — for a row that clips itself to
 * a known shape, so ring and row agree. Falls back to whatever `LocalIndication` holds when that
 * is not ours (a preview, a test host).
 */
@Composable
fun rowIndication(shape: Shape): Indication {
    val base = LocalIndication.current
    return remember(base, shape) { (base as? CadenceIndication)?.withShape(shape) ?: base }
}

private val FocusRingWidth = 2.dp
private val FocusRingInnerWidth = 1.dp

/** The largest corner radius anything taller than a chip clips to with a known-shape-less call. */
private val LargeElementRingRadius = 16.dp

/** Up to this height an element is a chip, a pill, a button or an icon target — a pill or a circle. */
private val SmallElementMaxSide = 56.dp

private val PillShape = RoundedCornerShape(percent = 50)
private val LargeElementShape = RoundedCornerShape(LargeElementRingRadius)

private class CadenceIndicationNode(
    private val interactionSource: InteractionSource,
    private val hoverColor: Color,
    private val focusRingColor: Color,
    private val focusRingInnerColor: Color,
    private val shape: Shape?,
) : DelegatingNode(), DrawModifierNode {

    /** What the delegated ripple listens to: presses and drags only, forwarded from the real source. */
    private val pressSource = MutableInteractionSource()

    private var hovered = false
    private var focused = false

    init {
        delegate(ripple().create(pressSource))
    }

    override fun onAttach() {
        coroutineScope.launch {
            val hovers = mutableListOf<HoverInteraction.Enter>()
            val focuses = mutableListOf<FocusInteraction.Focus>()
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is HoverInteraction.Enter -> hovers += interaction
                    is HoverInteraction.Exit -> hovers -= interaction.enter
                    is FocusInteraction.Focus -> focuses += interaction
                    is FocusInteraction.Unfocus -> focuses -= interaction.focus
                    is PressInteraction, is DragInteraction -> pressSource.emit(interaction)
                }
                val nowHovered = hovers.isNotEmpty()
                val nowFocused = focuses.isNotEmpty()
                if (nowHovered != hovered || nowFocused != focused) {
                    hovered = nowHovered
                    focused = nowFocused
                    invalidateDraw()
                }
            }
        }
    }

    override fun onDetach() {
        // A lazy list reuses the node for another row; the collector above starts over with
        // empty sets, so the drawn state has to as well.
        hovered = false
        focused = false
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if (hovered) drawRect(hoverColor)
        if (focused) {
            val ringShape = shape ?: fallbackRingShape(size)
            val outer = FocusRingWidth.toPx()
            val inner = FocusRingInnerWidth.toPx()
            drawRing(ringShape, inset = 0f, width = outer, color = focusRingColor)
            drawRing(ringShape, inset = outer, width = inner, color = focusRingInnerColor)
        }
    }

    /** A stroke of [width] following [ringShape], its outer edge [inset] from the bounds. */
    private fun ContentDrawScope.drawRing(ringShape: Shape, inset: Float, width: Float, color: Color) {
        val offset = inset + width / 2
        val ringSize = Size(size.width - 2 * offset, size.height - 2 * offset)
        if (ringSize.width <= 0f || ringSize.height <= 0f) return
        val outline = ringShape.createOutline(ringSize, layoutDirection, this)
        translate(offset, offset) {
            drawOutline(outline, color, style = Stroke(width = width))
        }
    }

    /**
     * A ring shape that stays inside the clip of a call site that did not say which it uses.
     * Chips, pills, the 56dp buttons and the 44dp icon targets clip to a circle or to corners no
     * rounder than half their height, so a pill fits them all; taller rows clip to 16dp or less,
     * and a 16dp ring fits inside those. A larger radius always sits inside a smaller one — never the reverse.
     */
    private fun ContentDrawScope.fallbackRingShape(size: Size): Shape =
        if (size.minDimension <= SmallElementMaxSide.toPx()) PillShape else LargeElementShape
}
