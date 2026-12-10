package de.andi1984.cadence.desktop.data

import de.andi1984.cadence.ui.platform.BackupFilePicker
import de.andi1984.cadence.ui.platform.BackupTarget
import java.io.File
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

/** The desktop's answer to [BackupFilePicker]: Swing's file chooser instead of a SAF intent.
 *  Both methods call back synchronously — `showSaveDialog`/`showOpenDialog` are modal, so
 *  [onPicked] has already run by the time the call returns — but the port stays callback-shaped
 *  because Android's genuinely can't be.
 *
 *  Every chooser opens in [startFolder] — the folder picked the last time for that direction, or
 *  the user's home folder until there is one (#65). Swing's own default is the process's working
 *  directory, which for a packaged install is nowhere a person keeps their files. There is no
 *  Drive in the chooser on purpose: a cloud drive is reached the way the OS mounts it — the
 *  supported path is `docs/how-to/backup-to-a-cloud-drive.md` (#65). */
class DesktopBackupFilePicker(
    private val workspace: DesktopWorkspaceStore,
    private val home: File = File(System.getProperty("user.home")),
) : BackupFilePicker {

    private val jsonFilter = FileNameExtensionFilter("Primico backup (*.json)", "json")
    private val icsFilter = FileNameExtensionFilter("iCalendar (*.ics)", "ics")

    override fun pickExportTarget(suggestedName: String, onPicked: (BackupTarget) -> Unit) {
        val start = startFolder(workspace.state.value.exportDir, home)
        val chooser = JFileChooser().apply {
            fileFilter = jsonFilter
            currentDirectory = start
            selectedFile = File(start, suggestedName)
        }
        if (chooser.showSaveDialog(null) == JFileChooser.APPROVE_OPTION) {
            val chosen = chooser.selectedFile
            val withExtension = if (chosen.extension.equals("json", ignoreCase = true)) {
                chosen
            } else {
                File(chosen.parentFile, "${chosen.name}.json")
            }
            workspace.setExportDir(withExtension.parentFile?.absolutePath)
            onPicked(BackupTarget(withExtension.absolutePath))
        }
    }

    override fun pickImportSource(onPicked: (List<BackupTarget>) -> Unit) {
        val chooser = JFileChooser().apply {
            fileFilter = jsonFilter
            isMultiSelectionEnabled = true
            currentDirectory = startFolder(workspace.state.value.importDir, home)
        }
        if (chooser.showOpenDialog(null) != JFileChooser.APPROVE_OPTION) return
        // `selectedFiles` is empty when the chooser was not in multi-selection mode at the
        // moment of the pick, which is why the single file is the fallback rather than the path.
        val chosen = chooser.selectedFiles.takeIf { it.isNotEmpty() }
            ?: arrayOf(chooser.selectedFile)
        val targets = chosen.filterNotNull().map { BackupTarget(it.absolutePath) }
        if (targets.isNotEmpty()) {
            workspace.setImportDir(chosen.firstOrNull()?.parentFile?.absolutePath)
            onPicked(targets)
        }
    }

    override fun pickIcsExportTarget(suggestedName: String, onPicked: (BackupTarget) -> Unit) {
        val start = startFolder(workspace.state.value.exportDir, home)
        val chooser = JFileChooser().apply {
            fileFilter = icsFilter
            currentDirectory = start
            selectedFile = File(start, suggestedName)
        }
        if (chooser.showSaveDialog(null) == JFileChooser.APPROVE_OPTION) {
            val chosen = chooser.selectedFile
            val withExtension = if (chosen.extension.equals("ics", ignoreCase = true)) {
                chosen
            } else {
                File(chosen.parentFile, "${chosen.name}.ics")
            }
            workspace.setExportDir(withExtension.parentFile?.absolutePath)
            onPicked(BackupTarget(withExtension.absolutePath))
        }
    }
}

/**
 * Where a backup chooser opens: [remembered], as long as it is still a folder, and [home]
 * otherwise.
 *
 * A remembered folder comes from a previous run of the app, so it is checked rather than trusted,
 * the same way [DesktopWorkspaceStore] clamps the rest of its file: the drive it named can be
 * unmounted, a cloud client can have removed the folder, an external disk can be unplugged. A
 * chooser pointed at a path that is not there draws an empty window the user cannot navigate out
 * of, and the home folder is the answer nobody has to think about.
 *
 * The `JFileChooser` itself is not unit-testable on a headless machine, which is why this
 * decision is a function of its own ([startFolder] is what `DesktopBackupFilePickerTest` pins).
 */
internal fun startFolder(remembered: String?, home: File): File {
    val folder = remembered?.let { File(it) }
    return if (folder != null && folder.isDirectory) folder else home
}
