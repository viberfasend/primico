package de.andi1984.cadence.data

import de.andi1984.cadence.domain.id.UuidV7
import de.andi1984.cadence.domain.model.Task
import de.andi1984.cadence.domain.recurrence.RecurrenceEngine
import de.andi1984.cadence.domain.reminder.shiftedByDays
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Task lifecycle: create, edit, complete, reopen, delete, reorder, shift, batch actions, subtasks.
 *
 * Every write goes through [RepositoryContext.write] so `localWrites` ticks once per mutation.
 */
internal class TaskOperations(private val ctx: RepositoryContext) {

    private val taskStore get() = ctx.taskStore
    private val attachmentStore get() = ctx.attachmentStore

    fun task(id: String): Flow<Task?> = taskStore.observeById(id)

    suspend fun taskById(id: String): Task? = taskStore.byId(id)

    suspend fun upsertTask(task: Task): String {
        val now = ctx.now()
        val stamped = task.copy(
            createdAt = if (task.createdAt == Instant.EPOCH) now else task.createdAt,
            updatedAt = now,
        )
        return ctx.write {
            if (stamped.id.isBlank()) {
                val minted = stamped.copy(
                    id = UuidV7.random(),
                    sortOrder = if (stamped.sortOrder == 0) nextTaskOrder(stamped) else stamped.sortOrder,
                )
                taskStore.insert(minted)
                minted.id
            } else {
                taskStore.update(stamped)
                stamped.id
            }
        }
    }

    private suspend fun nextTaskOrder(task: Task): Int =
        if (task.parentId != null) {
            taskStore.subtasksOf(task.parentId).size
        } else {
            (taskStore.maxSortOrder(task.projectId) ?: -1) + 1
        }

    suspend fun deleteTask(id: String): Unit = ctx.write {
        val hashes = ctx.storeTransaction.run {
            val ids = listOf(id) + subtasksOf(id).map { it.id }
            val hashes = hashesForTasks(ids)
            deleteAttachmentsForTasks(ids)
            tombstoneTaskWithSubtasks(id, ctx.now())
            hashes
        }
        AttachmentOperations(ctx).reclaim(hashes)
    }

    suspend fun deleteCompletedInboxTasks(candidateIds: List<String>): List<String> = ctx.write {
        val (deletedIds, hashes) = ctx.storeTransaction.run {
            val roots = candidateIds.distinct().mapNotNull { taskById(it) }
                .filter { it.projectId == null && !it.isSubtask && it.isDone }
            val ids = roots.flatMap { root -> listOf(root.id) + subtasksOf(root.id).map { it.id } }
            val hashes = hashesForTasks(ids)
            deleteAttachmentsForTasks(ids)
            val at = ctx.now()
            roots.forEach { tombstoneTaskWithSubtasks(it.id, at) }
            ids to hashes
        }
        AttachmentOperations(ctx).reclaim(hashes)
        deletedIds
    }

    suspend fun deleteEverything(): List<String> = ctx.write {
        val taskIds = taskStore.getAll().map { it.id }
        val hashes = attachmentStore.hashesForTasks(taskIds)
        attachmentStore.deleteForTasks(taskIds)
        val at = ctx.now()
        taskStore.tombstoneAll(at)
        ctx.sectionStore.tombstoneAll(at)
        ctx.tagStore.tombstoneAll(at)
        ctx.projectStore.tombstoneAll(at)
        AttachmentOperations(ctx).reclaim(hashes)
        taskIds
    }

    suspend fun subtasksOf(parentId: String): List<Task> = taskStore.subtasksOf(parentId)

    suspend fun addSubtask(parent: Task, title: String): RepositoryResult<String> {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) {
            return RepositoryResult.ValidationError
        }

        val parentId = parent.parentId ?: parent.id

        val currentSubtaskCount = taskStore.subtasksOf(parentId).size
        if (currentSubtaskCount >= MAX_SUBTASKS_PER_PARENT) {
            return RepositoryResult.Error("Maximum subtask limit ($MAX_SUBTASKS_PER_PARENT) reached for this parent")
        }

        return try {
            val now = ctx.now()
            val newTask = Task(
                id = UuidV7.random(),
                title = trimmed,
                projectId = parent.projectId,
                parentId = parentId,
                createdAt = now,
                updatedAt = now,
                sortOrder = currentSubtaskCount,
            )
            ctx.write { taskStore.insert(newTask) }
            RepositoryResult.Success(newTask.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            RepositoryResult.Error("Failed to add subtask", e)
        }
    }

    suspend fun moveToProject(task: Task, projectId: String?): Unit = ctx.write {
        val now = ctx.now()
        taskStore.update(task.copy(projectId = projectId, sectionId = null, updatedAt = now))
        taskStore.subtasksOf(task.id).forEach {
            taskStore.update(it.copy(projectId = projectId, sectionId = null, updatedAt = now))
        }
    }

    suspend fun moveToSection(task: Task, sectionId: String?): Unit = ctx.write {
        if (task.projectId == null && sectionId != null) return@write
        val now = ctx.now()
        taskStore.update(task.copy(sectionId = sectionId, updatedAt = now))
        taskStore.subtasksOf(task.id)
            .forEach { taskStore.update(it.copy(sectionId = sectionId, updatedAt = now)) }
    }

    suspend fun setCompleted(
        task: Task,
        completed: Boolean,
        today: LocalDate = ctx.today(),
    ): List<String> = ctx.write {
        ctx.storeTransaction.run {
            if (completed) completeTaskTx(task.id, today) else reopenTaskTx(task.id)
        }
    }

    private fun TransactionScope.completeTaskTx(id: String, today: LocalDate): List<String> {
        val now = ctx.now()
        if (completeTaskIfOpen(id, now) == 0) return emptyList()

        val current = taskById(id) ?: return emptyList()

        val subtasks = subtasksOf(current.id)
        subtasks.filter { !it.isDone }
            .forEach { updateTask(it.copy(completedAt = now, updatedAt = now)) }

        val rule = current.recurrence ?: return emptyList()
        val nextDue = RecurrenceEngine.dueDateAfterCompletion(
            rule = rule,
            previousDue = current.dueDate,
            completedOn = today,
            fromCompletion = ctx.repeatFromCompletion(),
        )
        val nextId = UuidV7.successorId(current.id, nextDue)
        val shift = current.dueDate?.let { ChronoUnit.DAYS.between(it, nextDue) } ?: 0L
        insertTask(
            current.copy(
                id = nextId,
                completedAt = null,
                dueDate = nextDue,
                reminders = current.reminders.shiftedByDays(shift, now, ctx.clock.zone),
                createdAt = now,
                updatedAt = now,
                spawnedFromId = current.id,
            ),
        )
        subtasks.forEach { subtask ->
            insertTask(
                subtask.copy(
                    id = UuidV7.successorId(current.id, nextDue, discriminant = subtask.id),
                    parentId = nextId,
                    completedAt = null,
                    dueDate = subtask.dueDate?.plusDays(shift),
                    createdAt = now,
                    updatedAt = now,
                    spawnedFromId = null,
                ),
            )
        }

        attachmentsForTask(current.id).forEach { attachment ->
            insertAttachment(attachment.copy(id = UuidV7.random(), taskId = nextId))
        }
        return emptyList()
    }

    private fun TransactionScope.reopenTaskTx(id: String): List<String> {
        if (reopenTaskIfDone(id, ctx.now()) == 0) return emptyList()
        val successors = openSuccessorsOf(id)
        val at = ctx.now()
        successors.forEach { tombstoneTaskWithSubtasks(it, at) }
        return successors
    }

    suspend fun applyToTasks(taskIds: List<String>, action: TaskBatchAction): List<String> = ctx.write {
        val tombstoned = mutableListOf<String>()
        val hashes = ctx.storeTransaction.run {
            val reclaimed = mutableListOf<String>()
            for (id in taskIds.distinct()) {
                when (action) {
                    TaskBatchAction.Complete -> tombstoned += completeTaskTx(id, ctx.today())
                    TaskBatchAction.Reopen -> tombstoned += reopenTaskTx(id)
                    TaskBatchAction.Delete -> {
                        val ids = listOf(id) + subtasksOf(id).map { it.id }
                        reclaimed += hashesForTasks(ids)
                        deleteAttachmentsForTasks(ids)
                        tombstoneTaskWithSubtasks(id, ctx.now())
                        tombstoned += ids
                    }
                    is TaskBatchAction.MoveToProject -> {
                        val task = taskById(id)
                        if (task != null) {
                            val now = ctx.now()
                            val sectionId = if (action.projectId == null) null else action.sectionId
                            updateTask(
                                task.copy(projectId = action.projectId, sectionId = sectionId, updatedAt = now),
                            )
                            subtasksOf(id).forEach {
                                updateTask(
                                    it.copy(projectId = action.projectId, sectionId = sectionId, updatedAt = now),
                                )
                            }
                        }
                    }
                    is TaskBatchAction.SetDueDate -> {
                        val task = taskById(id)
                        if (task != null) updateTask(task.copy(dueDate = action.dueDate, updatedAt = ctx.now()))
                    }
                    is TaskBatchAction.SetPriority -> {
                        val task = taskById(id)
                        if (task != null) updateTask(task.copy(priority = action.priority, updatedAt = ctx.now()))
                    }
                    is TaskBatchAction.AddTag -> {
                        val task = taskById(id)
                        if (task != null && action.tagId !in task.tagIds) {
                            updateTask(
                                task.copy(tagIds = (task.tagIds + action.tagId).distinct(), updatedAt = ctx.now()),
                            )
                        }
                    }
                    is TaskBatchAction.RemoveTag -> {
                        val task = taskById(id)
                        if (task != null && action.tagId in task.tagIds) {
                            updateTask(task.copy(tagIds = task.tagIds - action.tagId, updatedAt = ctx.now()))
                        }
                    }
                }
            }
            reclaimed
        }
        AttachmentOperations(ctx).reclaim(hashes)
        tombstoned
    }

    suspend fun shiftDueDate(task: Task, days: Long, from: LocalDate = ctx.today()): Unit = ctx.write {
        val base = task.dueDate?.takeIf { it.isAfter(from) } ?: from
        taskStore.update(task.copy(dueDate = base.plusDays(days), updatedAt = ctx.now()))
    }

    suspend fun setDueDate(task: Task, dueDate: LocalDate?): Unit = ctx.write {
        taskStore.update(task.copy(dueDate = dueDate, updatedAt = ctx.now()))
    }

    suspend fun rescheduleOverdueToToday(today: LocalDate = ctx.today()): Unit = ctx.write {
        val now = ctx.now()
        taskStore.getAll()
            .filter { it.isOverdue(today) }
            .forEach { taskStore.update(it.copy(dueDate = today, updatedAt = now)) }
    }

    suspend fun reorderTasks(orderedIds: List<String>): Unit = ctx.write {
        if (orderedIds.size < 2) return@write
        taskStore.reorder(orderedIds.mapIndexed { index, id -> id to index }, ctx.now())
    }
}
