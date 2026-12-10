package de.andi1984.cadence.desktop.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Which folder a backup chooser opens in (#65).
 *
 * The `JFileChooser` itself cannot be tested here — it needs a display — so the decision it is
 * handed is a function of its own, [startFolder], and this is the test of that decision. Every
 * case is silent in the app: a chooser pointed at a path that is not there draws an empty window
 * the user has to navigate out of by hand.
 */
class DesktopBackupFilePickerTest {

    private fun tempDir(): File = Files.createTempDirectory("cadence-backup-folder").toFile()

    private val home = File("/home/somebody")

    @Test
    fun `with nothing remembered the chooser opens in the home folder`() {
        assertEquals(home, startFolder(remembered = null, home = home))
    }

    @Test
    fun `the folder picked last time wins`() {
        val lastUsed = tempDir()

        assertEquals(lastUsed, startFolder(remembered = lastUsed.absolutePath, home = home))
    }

    @Test
    fun `a remembered folder that is gone falls back to the home folder`() {
        val unmounted = File(tempDir(), "Drive").absolutePath

        assertEquals(home, startFolder(remembered = unmounted, home = home))
    }

    @Test
    fun `a remembered path that is a file, not a folder, falls back to the home folder`() {
        val file = File(tempDir(), "backup.json").apply { writeText("{}") }

        assertEquals(home, startFolder(remembered = file.absolutePath, home = home))
    }
}
