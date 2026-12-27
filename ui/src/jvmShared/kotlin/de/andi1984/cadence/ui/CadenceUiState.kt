package de.andi1984.cadence.ui

import de.andi1984.cadence.ui.settings.SyncUiState
import de.andi1984.cadence.domain.backup.BackupOutcome
import de.andi1984.cadence.domain.model.Attachment
import de.andi1984.cadence.domain.model.AttachmentKind
import de.andi1984.cadence.domain.model.Project
import de.andi1984.cadence.domain.model.ProjectKind
import de.andi1984.cadence.domain.model.Section
import de.andi1984.cadence.domain.model.SubtaskProgress
import de.andi1984.cadence.domain.model.Tag
import de.andi1984.cadence.domain.model.Task
import de.andi1984.cadence.domain.model.projectPath
import de.andi1984.cadence.domain.model.withoutSupersededOccurrences
import de.andi1984.cadence.ui.platform.IcsOutcome
import de.andi1984.cadence.ui.settings.CadenceSettings
import de.andi1984.cadence.ui.undo.UndoAction
import org.jetbrains.compose.resources.StringResource
import java.time.LocalDate

/**
 * A message the shell raises as a snackbar.
 *
 * The text is a resource rather than ready-made prose, so no user-visible string lives in Kotlin
 * (the project rule). When [undoAction] is set the snackbar shows a **Undo** action button; the
 * action is otherwise informational.
 */
sealed class SnackbarMessage {
    /** The delete this snackbar can undo, or null when the message is informational. */
    abstract val undoAction: UndoAction?

    /** A plain string resource, with optional format args. */
    data class Text(
        val text: StringResource,
        val args: List<Any> = emptyList(),
        override val undoAction: UndoAction? = null,
    ) : SnackbarMessage()

    /** A plural resource resolved against [count], with optional further format args. */
    data class Counted(
        val plural: org.jetbrains.compose.resources.PluralStringResource,
        val count: Int,
        val args: List<Any> = emptyList(),
        override val undoAction: UndoAction? = null,
    ) : SnackbarMessage()
}

data class TaskListRow(val task: Task, val isSubtaskRow: Boolean)

/**
 * Today's coarse weather as the UI sees it (ADR 0007).
 *
 * [todayDry] is null unless the weather was actually fetched for today — disabled, blank location
 * or a failed fetch all read as null, and null is never drawn as a good-weather day: the outdoor
 * section exists only when this is `true`.
 */
data class WeatherUiState(val todayDry: Boolean? = null)

data class CadenceUiState(
    val tasks: List<Task> = emptyList(),
    val projects: List<Project> = emptyList(),
    val sections: List<Section> = emptyList(),
    val tags: List<Tag> = emptyList(),
    /** Every attachment on every task — grouped per task by [attachmentsOf], never scanned per row. */
    val attachments: List<Attachment> = emptyList(),
    /**
     * The hashes whose bytes are on this device, as of the last emission.
     *
     * Presence is a property of the disk, not of the row, so it travels beside the rows rather
     * than on them — see `CadenceRepository.attachmentIndex`, which stats each distinct hash once
     * per emission so no screen ever touches the filesystem while drawing.
     */
    val presentBlobs: Set<String> = emptySet(),
    val settings: CadenceSettings = CadenceSettings(),
    /** Result of the last export or import, shown once under the Settings buttons. */
    val backupOutcome: BackupOutcome? = null,
    /** Result of the last ICS export, shown once under the Settings buttons. */
    val icsOutcome: IcsOutcome? = null,
    /** Sign-in state and where the last sync round got to. */
    val sync: SyncUiState = SyncUiState(),
    /** Today's coarse weather — null-safe, see [WeatherUiState]. */
    val weather: WeatherUiState = WeatherUiState(),
    /** Current snackbar message to display, if any. */
    val snackbarMessage: SnackbarMessage? = null,
    /**
     * Ids of tasks and projects whose destructive write is held back while an undo is on offer.
     *
     * The rows are filtered out of every list below the moment one lands here — so the user
     * sees the item disappear immediately — even though no database transaction has happened
     * yet. Undo clears the set, and the rows reappear straight from the flow that was feeding
     * them all along.
     */
    val pendingDeleteIds: Set<String> = emptySet(),
) {
    // ── Derived indexes ────────────────────────────────────────────────────────────
    //
    // Everything below this line used to be a scan of `tasks` or `projects` per call, and the
    // calls are per *row*: `ProjectsScreen` asked `tasksIn(id)` four times for every project it
    // drew, inside a `LazyColumn`, on every recomposition, and `rootTasks()` rebuilt a set of
    // superseded ids each time. With twenty projects and two thousand tasks that is six figures
    // of comparisons a frame, and it gets worse exactly as someone's list grows.
    //
    // These are `by lazy`, so a state that nobody asks about costs nothing and a state that is
    // asked about builds each index once. A new emission is a new `CadenceUiState`, which is what
    // invalidates them — there is no cache to expire.

    private val taskById: Map<String, Task> by lazy { tasks.associateBy { it.id } }

    private val projectById: Map<String, Project> by lazy { projects.associateBy { it.id } }

    private val sectionById: Map<String, Section> by lazy { sections.associateBy { it.id } }

    private val tagById: Map<String, Tag> by lazy { tags.associateBy { it.id } }

    /**
     * Every task that wears each tag, built in one pass rather than a scan per chip.
     *
     * Over `tasks` and not [rootTaskList]: a tag on a subtask is a label on that step, and the
     * filtered list a chip opens is a date-free *search*, not a container view — the same reason
     * Search reads `tasks` directly.
     */
    private val tasksByTag: Map<String, List<Task>> by lazy {
        val index = mutableMapOf<String, MutableList<Task>>()
        tasks.forEach { task ->
            task.tagIds.forEach { id -> index.getOrPut(id) { mutableListOf() }.add(task) }
        }
        index
    }

    /**
     * Every task's attachments, in the order they were filed, built in one pass.
     *
     * A list draws a paperclip count on each row, which is a lookup per row per frame; a scan of
     * [attachments] per row would put the whole table under that loop.
     */
    private val attachmentsByTask: Map<String, List<Attachment>> by lazy {
        attachments
            .groupBy { it.taskId }
            .mapValues { (_, rows) -> rows.sortedWith(compareBy({ it.sortOrder }, { it.id })) }
    }

    /** [rootTasks]'s answer, computed once — the superseded-occurrence set is the expensive half. */
    private val rootTaskList: List<Task> by lazy {
        tasks.withoutSupersededOccurrences().filter { !it.isSubtask }
    }

    private val rootTasksByProject: Map<String?, List<Task>> by lazy {
        rootTaskList.groupBy { it.projectId }
    }

    private val subtasksByParent: Map<String, List<Task>> by lazy {
        tasks.filter { it.isSubtask }
            .groupBy { checkNotNull(it.parentId) }
            .mapValues { (_, steps) -> steps.sortedWith(compareBy({ it.sortOrder }, { it.id })) }
    }

    private val subprojectsByParent: Map<String, List<Project>> by lazy {
        projects.filter { it.parentId != null }
            .groupBy { checkNotNull(it.parentId) }
            .mapValues { (_, children) -> children.sortedWith(compareBy({ it.sortOrder }, { it.id })) }
    }

    private val sectionsByProject: Map<String, List<Section>> by lazy {
        sections.groupBy { it.projectId }
            .mapValues { (_, bands) -> bands.sortedWith(compareBy({ it.sortOrder }, { it.id })) }
    }

    /**
     * What [tasksIn] answers, for every project at once: a project's own tasks *and* those of its
     * subprojects, in the order they stand in [tasks].
     *
     * Built in one pass over the roots — appending each task to its own project and to that
     * project's parent — which is exactly the order the per-project filter produced, so no screen
     * sees a different list than before.
     */
    private val rootTasksInProjectTree: Map<String, List<Task>> by lazy {
        buildTaskTreeIndex(rootTaskList)
    }

    /** The same index over *every* row — see [allTasksIn] for why a delete asks a different
     *  question than a screen does. */
    private val allTasksInProjectTree: Map<String, List<Task>> by lazy {
        buildTaskTreeIndex(tasks)
    }

    private fun buildTaskTreeIndex(source: List<Task>): Map<String, List<Task>> {
        val parentOfProject = projects.associate { it.id to it.parentId }
        val index = mutableMapOf<String, MutableList<Task>>()
        source.forEach { task ->
            val projectId = task.projectId ?: return@forEach
            index.getOrPut(projectId) { mutableListOf() }.add(task)
            parentOfProject[projectId]?.let { index.getOrPut(it) { mutableListOf() }.add(task) }
        }
        return index
    }

    fun project(id: String?): Project? = id?.let { projectById[it] }

    /** "Home / Finance" for a task's project, or null for Inbox items. */
    fun projectLabel(task: Task): String? = projectPath(project(task.projectId), projects)

    /** Whether [projectId] names a live gift-list project (#261) — the one gate every gift-only
     *  surface (Find online, the person wording for sections) reads. */
    fun isGiftList(projectId: String?): Boolean = project(projectId)?.isGiftList == true

    fun isShoppingList(projectId: String?): Boolean = project(projectId)?.isShoppingList == true

    /**
     * "3 of 7 bought" for a gift list's header (#262), or null for any other project. Counts the
     * project's own ideas only, not its subprojects' — a subproject has a kind of its own — and
     * goes through [rootTasks], so a step under an idea is not an idea of its own.
     */
    fun giftProgress(projectId: String): PurchaseProgress? = purchaseProgress(projectId, ProjectKind.GIFTS)

    /** "3 of 7 purchased" for a shopping list's header (ADR 0012) — the same count as [giftProgress]. */

    fun shoppingProgress(projectId: String): PurchaseProgress? =
        purchaseProgress(projectId, ProjectKind.SHOPPING)

    private fun purchaseProgress(projectId: String, kind: ProjectKind): PurchaseProgress? {
        if (project(projectId)?.kind != kind) return null
        val items = rootTasksByProject[projectId].orEmpty()
        return PurchaseProgress(bought = items.count { it.isDone }, total = items.size)
    }

    fun openTasks(): List<Task> = tasks.filter { !it.isDone }

    fun overdue(today: LocalDate): List<Task> = tasks.filter { it.isOverdue(today) }

    /**
     * Tasks that stand on their own.
     *
     * The lists that stand for a container — the Inbox, a project — show these, because the
     * parent already speaks for its steps there. The date-driven views (Today, Upcoming, Search)
     * deliberately do not filter: a subtask with its own due date is work for that day, and it
     * carries its parent's title as context.
     *
     * The same reasoning drops a recurring occurrence that has already been replaced: its
     * successor speaks for it here. Only these undated lists need that — Today and Upcoming are
     * scoped to a day, and Search is meant to reach history.
     */
    fun rootTasks(): List<Task> = rootTaskList

    fun inboxTasks(): List<Task> = rootTasksByProject[null].orEmpty()

    /** Includes recurring history and tasks hidden by the Show completed setting. */
    fun completedInboxTasks(): List<Task> =
        tasks.filter { it.projectId == null && !it.isSubtask && it.isDone }

    /** The steps under a task, in the order they were added. */
    fun subtasks(parentId: String): List<Task> = subtasksByParent[parentId].orEmpty()

    /** Null when a task has no checklist at all, so rows can leave the chip out entirely. */
    fun subtaskProgress(parentId: String): SubtaskProgress? {
        val steps = subtasks(parentId)
        return if (steps.isEmpty()) {
            null
        } else {
            SubtaskProgress(done = steps.count { it.isDone }, total = steps.size)
        }
    }

    fun parentOf(task: Task): Task? = task.parentId?.let { taskById[it] }

    /**
     * [roots] with the subtasks of any parent in [expandedIds] spliced in directly below it —
     * the "show subtasks" toggle on a row in a container list (Inbox, a project). Container
     * lists otherwise never show a subtask at all ([rootTasks] drops them), so this is the one
     * place they become visible outside the task's own detail screen.
     */
    fun expandedRows(roots: List<Task>, expandedIds: Set<String>): List<TaskListRow> =
        roots.flatMap { task ->
            val children = if (task.id in expandedIds) subtasks(task.id) else emptyList()
            listOf(TaskListRow(task, isSubtaskRow = false)) +
                children.map { TaskListRow(it, isSubtaskRow = true) }
        }

    /** Subprojects of a project, in the order they were added. */
    fun subprojects(parentId: String): List<Project> = subprojectsByParent[parentId].orEmpty()

    /** Tasks in a project, including everything filed under its subprojects. */
    fun tasksIn(projectId: String): List<Task> = rootTasksInProjectTree[projectId].orEmpty()

    /**
     * Every task filed under [projectId] or one of its subprojects — subtasks and superseded
     * occurrences included.
     *
     * [tasksIn] answers what a *screen* draws, so it goes through [rootTasks] and a parent speaks
     * for its steps. This answers what a *delete* acts on, which is a different question: a step
     * under a task in the project is a row that goes with it, and an alarm outlives the row it
     * belongs to unless someone cancels it.
     */
    fun allTasksIn(projectId: String): List<Task> = allTasksInProjectTree[projectId].orEmpty()

    fun section(id: String?): Section? = id?.let { sectionById[it] }

    fun tag(id: String?): Tag? = id?.let { tagById[it] }

    /**
     * The live tags on a task, in the order it lists them.
     *
     * Ids naming a tag that is gone are dropped here rather than in storage: deleting a tag is one
     * row and leaves the ids behind on every task that wore it, so this is where the link is
     * repaired — the same rule `BackupCodec` follows for a record its file lacks. It is also why
     * reviving a tag brings it back on exactly the right tasks.
     */
    fun tagsOf(task: Task): List<Tag> = task.tagIds.mapNotNull { tagById[it] }

    /** Every task wearing [tagId], completed ones included — see [tasksByTag]. */
    fun tasksWithTag(tagId: String): List<Task> = tasksByTag[tagId].orEmpty()

    /** How many open tasks wear [tagId] — the count beside a tag in the sidebar and the list. */
    fun openCountForTag(tagId: String): Int = tasksWithTag(tagId).count { !it.isDone }

    /** The bands of a project's list, in the order they are drawn. */
    fun sectionsIn(projectId: String): List<Section> = sectionsByProject[projectId].orEmpty()

    /** One task's attachments, oldest first — the order the card draws them in. */
    fun attachmentsOf(taskId: String): List<Attachment> = attachmentsByTask[taskId].orEmpty()

    /** How many the row's paperclip should say. Zero draws nothing. */
    fun attachmentCount(taskId: String): Int = attachmentsByTask[taskId]?.size ?: 0

    /**
     * Whether this attachment can actually be opened right now.
     *
     * A LINK is always "present" — there are no bytes to be missing. A FILE is present while its
     * blob is on this device; a backup restored without one, a second device that has never seen
     * the file, or a process killed mid-copy all leave a row whose bytes are gone, and that is a
     * state to *draw*, not an error to hide.
     */
    fun isPresent(attachment: Attachment): Boolean =
        attachment.kind == AttachmentKind.LINK || attachment.sha256 in presentBlobs

    /**
     * One band of a project's list: [sectionId]'s tasks, or the ungrouped band for null.
     *
     * The ungrouped band deliberately catches more than `sectionId == null`. A project's screen
     * also shows the tasks of its subprojects, and one of those may be filed under a section of
     * *its own* project — a heading this list never draws. Matching only nulls would leave that
     * task in no band at all and drop it off the screen, which is the same failure the "deleting a
     * project never silently hides tasks" rule exists to prevent.
     */
    fun tasksInSection(projectId: String, sectionId: String?): List<Task> {
        val tasks = tasksIn(projectId)
        if (sectionId != null) return tasks.filter { it.sectionId == sectionId }
        val drawn = sectionsIn(projectId).mapTo(mutableSetOf()) { it.id }
        return tasks.filter { it.sectionId == null || it.sectionId !in drawn }
    }

    /**
     * Projects that can be parents for a new project.
     * A project cannot be nested under itself or any of its descendants, and a project that
     * already has subprojects cannot be nested under anything else — projects nest exactly
     * one level.
     */
    fun nestingCandidates(exclude: Project?): List<Project> {
        if (exclude == null) return projects.filter { it.parentId == null }
        if (projects.any { it.parentId == exclude.id }) return emptyList()

        // Find all descendants of the excluded project
        val descendants = mutableSetOf<String>()
        var current = listOf(exclude)
        while (current.isNotEmpty()) {
            val childIds = current.map { it.id }
            descendants.addAll(childIds)
            current = projects.filter { it.parentId in childIds }
        }

        // Return root projects that are not the excluded project or its descendants
        return projects.filter {
            it.parentId == null && it.id != exclude.id && it.id !in descendants
        }
    }

}

data class PurchaseProgress(val bought: Int, val total: Int)
