package de.andi1984.cadence.desktop.ui

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import de.andi1984.cadence.ui.components.HintedAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The shortcut table is data, and these are the rules it has to keep as data — the ones a person
 * adding a row would not think to check by pressing keys.
 */
class ShortcutsTest {

    private val isMac = System.getProperty("os.name").lowercase().contains("mac")

    /**
     * A key going down, carrying the character it types — what the window's `onKeyEvent` sees.
     *
     * Compose's own test factory, opted into because its public alternative does not exist: the
     * AWT-event conversion the window runs is internal, and a raw `java.awt.event.KeyEvent` cannot
     * be wrapped by hand. If a Compose upgrade breaks this signature, only this helper changes.
     */
    @OptIn(InternalComposeUiApi::class)
    private fun press(
        key: Key,
        char: Char,
        shift: Boolean = false,
        primary: Boolean = false,
    ): KeyEvent = KeyEvent(
        key = key,
        type = KeyEventType.KeyDown,
        codePoint = char.code,
        isCtrlPressed = primary && !isMac,
        isMetaPressed = primary && isMac,
        isShiftPressed = shift,
    )

    @Test
    fun `no two rows answer to the same keys`() {
        val bindings = CADENCE_SHORTCUTS.map { it.char ?: Triple(it.key, it.modifiers, null) }
        val duplicates = bindings.groupingBy { it }.eachCount().filterValues { it > 1 }
        assertTrue("bound twice: ${duplicates.keys}", duplicates.isEmpty())
    }

    @Test
    fun `every action the window dispatches is reachable from some row`() {
        val unbound = ShortcutAction.entries - CADENCE_SHORTCUTS.map { it.action }.toSet()
        assertTrue("no row reaches: $unbound", unbound.isEmpty())
    }

    @Test
    fun `two different actions never share a name on the sheet`() {
        // The regression: J was "More" and K "Back", borrowed from buttons, so the sheet listed
        // "More" twice — once for the next task and once for Forward.
        val labelsByAction = CADENCE_SHORTCUTS.groupBy({ it.label }, { it.action })
        val shared = labelsByAction.filterValues { it.toSet().size > 1 }
        assertTrue("one name, several actions: $shared", shared.isEmpty())
    }

    @Test
    fun `the cheat sheet opens from a German layout, where a question mark is Shift and sharp s`() {
        // On QWERTZ the key right of 0 is ß, which has no key code of its own; the character
        // it types with Shift is '?' all the same.
        val germanQuestionMark = press(Key.Unknown, '?', shift = true)
        assertEquals(ShortcutAction.ShowShortcuts, shortcutFor(germanQuestionMark))
    }

    @Test
    fun `the cheat sheet still opens from a US layout`() {
        val usQuestionMark = press(Key.Slash, '?', shift = true)
        assertEquals(ShortcutAction.ShowShortcuts, shortcutFor(usQuestionMark))
    }

    @Test
    fun `a question mark typed with the primary modifier held is not the cheat sheet`() {
        assertNull(shortcutFor(press(Key.Slash, '?', shift = true, primary = true)))
    }

    @Test
    fun `a bare slash is not the cheat sheet`() {
        assertNull(shortcutFor(press(Key.Slash, '/')))
    }

    @Test
    fun `every hint a screen can ask for names keys the window answers to`() {
        HintedAction.entries.forEach { hinted ->
            assertNotNull("no keys for $hinted", DesktopShortcutHints.keysFor(hinted))
        }
    }

    @Test
    fun `the desktop labels every icon-only control, bound to a key or not`() {
        assertTrue(DesktopShortcutHints.labelsEveryControl)
    }

    @Test
    fun `a back button is hinted with the keys the navigator goes back on`() {
        assertEquals(keysFor(ShortcutAction.Back), DesktopShortcutHints.keysFor(HintedAction.Back))
    }

    @Test
    fun `a hint is written exactly as the cheat sheet writes it`() {
        val quickAdd = CADENCE_SHORTCUTS.first { it.action == ShortcutAction.QuickAdd }
        assertEquals(quickAdd.combination(), DesktopShortcutHints.keysFor(HintedAction.QuickAdd))
        assertEquals(if (isMac) "⌘N" else "Ctrl+N", quickAdd.combination())
    }

    @Test
    fun `an action with two rows is hinted by its letter, not its arrow`() {
        assertEquals("J", keysFor(ShortcutAction.SelectNext))
    }

    @Test
    fun `space toggles the cursor row's membership and x still marks it done`() {
        // #237: `x` keeps the meaning the row menu and the checkbox tooltips advertise, and the
        // multi-select set gets its own key, so a keyboard-only user can build a selection
        // without the pointer.
        assertEquals(ShortcutAction.ToggleSelection, shortcutFor(press(Key.Spacebar, ' ')))
        assertEquals(ShortcutAction.ToggleDone, shortcutFor(press(Key.X, 'x')))
    }

    @Test
    fun `space with a modifier held is not the selection toggle`() {
        assertNull(shortcutFor(press(Key.Spacebar, ' ', primary = true)))
        assertNull(shortcutFor(press(Key.Spacebar, ' ', shift = true)))
    }

    @Test
    fun `backspace deletes too, and the hint still names the Del row`() {
        // macOS's main delete key sends VK_BACK_SPACE; Key.Delete is forward-delete only. The
        // Backspace row sits after the Del row, so keysFor still hints "Del".
        assertEquals(ShortcutAction.DeleteSelected, shortcutFor(press(Key.Backspace, '\u0008')))
        assertEquals("Del", keysFor(ShortcutAction.DeleteSelected))
    }

    @Test
    fun `the numpad enter opens too, and the hint still names the Enter row`() {
        assertEquals(ShortcutAction.OpenSelected, shortcutFor(press(Key.NumPadEnter, '\n')))
        assertEquals("Enter", keysFor(ShortcutAction.OpenSelected))
    }

    @Test
    fun `ctrl+shift+T goes to Tags and ctrl+shift+N starts a new project`() {
        assertEquals(
            ShortcutAction.GoTags,
            shortcutFor(press(Key.T, 'T', shift = true, primary = true)),
        )
        assertEquals(
            ShortcutAction.NewProject,
            shortcutFor(press(Key.N, 'N', shift = true, primary = true)),
        )
        // The plainer bindings are untouched: a bare T still dates the cursor's row and
        // Ctrl+N still quick-adds.
        assertEquals(ShortcutAction.SelectedDueToday, shortcutFor(press(Key.T, 't')))
        assertEquals(ShortcutAction.QuickAdd, shortcutFor(press(Key.N, 'n', primary = true)))
    }

    @Test
    fun `every new hinted action resolves to its shortcut row`() {
        val expected = mapOf(
            HintedAction.Forward to ShortcutAction.Forward,
            HintedAction.ToggleSidebar to ShortcutAction.ToggleSidebar,
            HintedAction.Undo to ShortcutAction.Undo,
            HintedAction.ShowShortcuts to ShortcutAction.ShowShortcuts,
            HintedAction.GoToday to ShortcutAction.GoToday,
            HintedAction.GoUpcoming to ShortcutAction.GoUpcoming,
            HintedAction.GoInbox to ShortcutAction.GoInbox,
            HintedAction.GoProjects to ShortcutAction.GoProjects,
            HintedAction.GoTags to ShortcutAction.GoTags,
            HintedAction.NewProject to ShortcutAction.NewProject,
            HintedAction.Priority1 to ShortcutAction.SelectedPriority1,
            HintedAction.Priority2 to ShortcutAction.SelectedPriority2,
            HintedAction.Priority3 to ShortcutAction.SelectedPriority3,
            HintedAction.Priority4 to ShortcutAction.SelectedPriority4,
        )
        expected.forEach { (hinted, action) ->
            assertEquals("wrong keys for $hinted", keysFor(action), DesktopShortcutHints.keysFor(hinted))
        }
    }
}
