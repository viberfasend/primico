package de.andi1984.cadence.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import de.andi1984.cadence.ui.resources.Res
import de.andi1984.cadence.ui.resources.*
import org.jetbrains.compose.resources.stringResource

/**
 * The controls `:ui` draws that a shell may also have bound to a key.
 *
 * `:ui` cannot see the desktop's shortcut table — it lives in `:app-desktop`, next to the window
 * that dispatches from it — so this names the *verbs* a screen offers, and the shell answers which
 * keys reach each one. That keeps the table the only place a binding is written down: a hint that
 * names a key the window does not answer to cannot be drawn, because the hint is read from the
 * same row the dispatcher matches.
 */
enum class HintedAction {
    QuickAdd,
    Search,
    Settings,
    SyncNow,
    OpenTask,
    ToggleTask,
    DeleteTask,
    DueToday,
    DueTomorrow,
    DueNextWeek,
    NoDueDate,
    Calendar,
    Statistics,
    Back,
    Forward,
    ToggleSidebar,
    Undo,
    ShowShortcuts,
    GoToday,
    GoUpcoming,
    GoInbox,
    GoProjects,
    GoTags,
    NewProject,
    Priority1,
    Priority2,
    Priority3,
    Priority4,
}

/**
 * "Ctrl+F" for an action the shell bound, `null` for one it did not — and whether the shell wants
 * a hover tooltip on every icon-only control, bound or not.
 *
 * The default answers `null` for everything and draws no label tooltips, which is Android: a phone
 * has no keyboard to hint at and no pointer to hover with, so every tooltip and key chip below
 * simply is not drawn there — the same "Android leaves it at its default" arrangement
 * [RowInteractions] and [LocalRowSelection] use (ADR 0003, decision 3).
 */
interface ShortcutHints {
    fun keysFor(action: HintedAction): String?

    /**
     * Whether a control with no keys still gets a tooltip naming it. A pointer user has no other
     * way to learn what an icon-only button does; a touch user would have to long-press for it,
     * which the phone build has never asked of anyone.
     */
    val labelsEveryControl: Boolean get() = false
}

/** The Android default: no keys, no tooltips. */
private object NoShortcutHints : ShortcutHints {
    override fun keysFor(action: HintedAction): String? = null
}

val LocalShortcutHints = staticCompositionLocalOf<ShortcutHints> { NoShortcutHints }

/** What a hover tooltip over a control says: its name, and the keys that reach it if any. */
data class ControlTooltip(val label: String, val keys: String?)

/**
 * The tooltip [ShortcutTooltip] draws for a control named [label] reachable by [keys], or `null`
 * for none. Keys always earn one; a bare label only where the shell [labels every
 * control][ShortcutHints.labelsEveryControl], and never a blank one — an icon with nothing to say
 * would hover an empty bubble.
 */
fun ShortcutHints.tooltipFor(label: String, keys: String?): ControlTooltip? = when {
    keys != null -> ControlTooltip(label, keys)
    labelsEveryControl && label.isNotBlank() -> ControlTooltip(label, null)
    else -> null
}

/** The keys bound to [action] in this shell, or `null`. */
@Composable
fun shortcutKeys(action: HintedAction): String? = LocalShortcutHints.current.keysFor(action)

/**
 * [label] with the keys that reach [action] appended — "Search (Ctrl+F)" — or the bare label
 * where the shell bound no key, which is Android, so a visible button label can carry the hint
 * unconditionally and a phone is left exactly as it was. The on-label suffix for the controls
 * that already say their name; icon-only controls get [ShortcutTooltip] instead.
 */
@Composable
fun shortcutLabel(label: String, action: HintedAction): String {
    val keys = shortcutKeys(action) ?: return label
    return stringResource(Res.string.label_with_keys, label, keys)
}

/** [ShortcutTooltip] for a control `:ui` draws, its keys looked up from the shell. */
@Composable
fun ShortcutTooltip(label: String, action: HintedAction, content: @Composable () -> Unit) =
    ShortcutTooltip(label = label, keys = shortcutKeys(action), content = content)

/**
 * A hover tooltip naming an icon-only control that no key reaches — the same bubble
 * [ShortcutTooltip] draws, without the keys. On Android it draws [content] and nothing else.
 */
@Composable
fun LabelTooltip(label: String, content: @Composable () -> Unit) =
    ShortcutTooltip(label = label, keys = null, content = content)

/**
 * A hover tooltip naming a control and the keys that do the same thing — "Search  Ctrl+F".
 *
 * Which bubble is drawn is [tooltipFor]'s answer: with [keys], the name and the keys; without, the
 * name alone where the shell labels every control (the desktop) and nothing at all where it does
 * not (Android), so a screen can wrap every button unconditionally and Android is left exactly as
 * it was. Icon-only header buttons are where this matters most: they carry no visible label at
 * all, and hovering is how a pointer user finds out both what one does and that a key does it
 * faster.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShortcutTooltip(label: String, keys: String?, content: @Composable () -> Unit) {
    val tooltip = LocalShortcutHints.current.tooltipFor(label, keys)
    if (tooltip == null) {
        content()
        return
    }
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = {
            PlainTooltip {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(tooltip.label)
                    tooltip.keys?.let { keys ->
                        Text(
                            text = keys,
                            style = MaterialTheme.typography.labelMedium,
                            color = LocalContentColor.current.copy(alpha = 0.7f),
                        )
                    }
                }
            }
        },
        state = rememberTooltipState(),
    ) {
        content()
    }
}
