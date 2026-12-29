package de.andi1984.cadence.data

import de.andi1984.cadence.domain.backup.BackupSnapshot
import de.andi1984.cadence.domain.model.Attachment
import de.andi1984.cadence.domain.model.Project
import de.andi1984.cadence.domain.model.Section
import de.andi1984.cadence.domain.model.Tag
import de.andi1984.cadence.domain.model.Task
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import java.io.File
import java.io.InputStream
import java.time.Clock
import java.time.LocalDate

/**
 * The repository the rest of the app talks to — a thin facade that composes the domain slices
 * ([TaskOperations], [ProjectOperations], [TagOperations], [AttachmentOperations],
 * [BackupOperations]) over one shared [RepositoryContext].
 *
 * Split out of a 1,115-line monolith; every public method here is a one-line delegation, and all
 * behaviour lives in the slice it names.
 */
class CadenceRepository(
    taskStore: TaskStore,
    projectStore: ProjectStore,
    sectionStore: SectionStore,
    tagStore: TagStore,
    backupStore: BackupStore,
    attachmentStore: AttachmentStore,
    blobStore: BlobStore,
    storeTransaction: StoreTransaction,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    clock: Clock = Clock.systemDefaultZone(),
    repeatFromCompletion: () -> Boolean = { false },
) {
    private val ctx = RepositoryContext(
        taskStore, projectStore, sectionStore, tagStore, backupStore,
        attachmentStore, blobStore, storeTransaction, ioDispatcher, clock, repeatFromCompletion,
    )
    private val tasks_ = TaskOperations(ctx)
    private val projects_ = ProjectOperations(ctx)
    private val tags_ = TagOperations(ctx)
    private val attachments_ = AttachmentOperations(ctx)
    private val backup_ = BackupOperations(ctx)

    /** Result of adding or relocating an attachment. */
    sealed class AddAttachmentResult {
        data class Success(val id: String) : AddAttachmentResult()
        data object TooLarge : AddAttachmentResult()
        data object LimitReached : AddAttachmentResult()
        data class Failed(val cause: Throwable) : AddAttachmentResult()
        data object ValidationError : AddAttachmentResult()
    }

    val tasks: Flow<List<Task>> = taskStore.observeAll()
    val projects: Flow<List<Project>> = projectStore.observeAll()
    val sections: Flow<List<Section>> = sectionStore.observeAll()
    val tags: Flow<List<Tag>> = tagStore.observeAll()
    val attachments: Flow<List<Attachment>> = attachmentStore.observeAll()
    val localWrites: SharedFlow<Unit> = ctx.localWrites
    val attachmentIndex: Flow<AttachmentIndex> = attachments_.attachmentIndex

    // ── Tasks ──
    fun task(id: String): Flow<Task?> = tasks_.task(id)
    suspend fun taskById(id: String): Task? = tasks_.taskById(id)
    suspend fun upsertTask(task: Task): String = tasks_.upsertTask(task)
    suspend fun deleteTask(id: String) = tasks_.deleteTask(id)
    suspend fun deleteCompletedInboxTasks(candidateIds: List<String>): List<String> =
        tasks_.deleteCompletedInboxTasks(candidateIds)
    suspend fun deleteEverything(): List<String> = tasks_.deleteEverything()
    suspend fun subtasksOf(parentId: String): List<Task> = tasks_.subtasksOf(parentId)
    suspend fun addSubtask(parent: Task, title: String): RepositoryResult<String> =
        tasks_.addSubtask(parent, title)
    suspend fun moveToProject(task: Task, projectId: String?) = tasks_.moveToProject(task, projectId)
    suspend fun moveToSection(task: Task, sectionId: String?) = tasks_.moveToSection(task, sectionId)
    suspend fun setCompleted(task: Task, completed: Boolean, today: LocalDate = ctx.today()): List<String> =
        tasks_.setCompleted(task, completed, today)
    suspend fun applyToTasks(taskIds: List<String>, action: TaskBatchAction): List<String> =
        tasks_.applyToTasks(taskIds, action)
    suspend fun shiftDueDate(task: Task, days: Long, from: LocalDate = ctx.today()) =
        tasks_.shiftDueDate(task, days, from)
    suspend fun setDueDate(task: Task, dueDate: LocalDate?) = tasks_.setDueDate(task, dueDate)
    suspend fun rescheduleOverdueToToday(today: LocalDate = ctx.today()) =
        tasks_.rescheduleOverdueToToday(today)
    suspend fun reorderTasks(orderedIds: List<String>) = tasks_.reorderTasks(orderedIds)

    // ── Projects & sections ──
    suspend fun reorderProjects(parentId: String?, orderedIds: List<String>) =
        projects_.reorderProjects(parentId, orderedIds)
    suspend fun reorderSections(projectId: String, orderedIds: List<String>) =
        projects_.reorderSections(projectId, orderedIds)
    suspend fun upsertProject(project: Project): RepositoryResult<String> = projects_.upsertProject(project)
    suspend fun deleteProject(id: String, deleteTasks: Boolean = false): List<String> =
        projects_.deleteProject(id, deleteTasks)
    suspend fun upsertSection(section: Section): RepositoryResult<String> = projects_.upsertSection(section)
    suspend fun deleteSection(id: String) = projects_.deleteSection(id)

    // ── Tags ──
    suspend fun seedWellKnownTags() = tags_.seedWellKnownTags()
    suspend fun upsertTag(tag: Tag): RepositoryResult<String> = tags_.upsertTag(tag)
    suspend fun deleteTag(id: String) = tags_.deleteTag(id)
    suspend fun reorderTags(orderedIds: List<String>) = tags_.reorderTags(orderedIds)
    suspend fun setTaskTags(task: Task, tagIds: List<String>) = tags_.setTaskTags(task, tagIds)
    suspend fun toggleTaskTag(task: Task, tagId: String) = tags_.toggleTaskTag(task, tagId)

    // ── Attachments ──
    suspend fun addFileAttachment(taskId: String, source: InputStream, name: String, mimeType: String): CadenceRepository.AddAttachmentResult =
        attachments_.addFileAttachment(taskId, source, name, mimeType)
    suspend fun addLinkAttachment(taskId: String, url: String, name: String): CadenceRepository.AddAttachmentResult =
        attachments_.addLinkAttachment(taskId, url, name)
    suspend fun deleteAttachment(id: String) = attachments_.deleteAttachment(id)
    fun blobFile(sha256: String): File? = attachments_.blobFile(sha256)
    suspend fun relocateAttachment(id: String, source: InputStream): CadenceRepository.AddAttachmentResult =
        attachments_.relocateAttachment(id, source)
    suspend fun sweepOrphanBlobs() = attachments_.sweepOrphanBlobs()

    // ── Backup ──
    suspend fun snapshot(): BackupSnapshot = backup_.snapshot()
    suspend fun restore(snapshot: BackupSnapshot) = backup_.restore(snapshot)
}
