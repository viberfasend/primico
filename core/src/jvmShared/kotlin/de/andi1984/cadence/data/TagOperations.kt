package de.andi1984.cadence.data

import de.andi1984.cadence.domain.id.UuidV7
import de.andi1984.cadence.domain.model.Tag
import de.andi1984.cadence.domain.model.Task
import de.andi1984.cadence.domain.model.WellKnownTags
import kotlinx.coroutines.CancellationException

/**
 * Tag CRUD, task-tag membership, and well-known tag seeding.
 */
internal class TagOperations(private val ctx: RepositoryContext) {

    private val tagStore get() = ctx.tagStore
    private val taskStore get() = ctx.taskStore

    suspend fun seedWellKnownTags() {
        if (tagStore.byIdIncludingDeleted(WellKnownTags.OUTDOOR) != null) return
        ctx.write {
            if (tagStore.byIdIncludingDeleted(WellKnownTags.OUTDOOR) == null) {
                tagStore.insert(
                    Tag(
                        id = WellKnownTags.OUTDOOR,
                        name = WellKnownTags.OUTDOOR_NAME,
                        colorHex = WellKnownTags.OUTDOOR_COLOR,
                        sortOrder = (tagStore.maxSortOrder() ?: -1) + 1,
                        updatedAt = ctx.now(),
                    ),
                )
            }
        }
    }

    suspend fun upsertTag(tag: Tag): RepositoryResult<String> {
        val name = tag.name.trim()
        if (name.isBlank()) return RepositoryResult.ValidationError
        val clash = tagStore.getAll()
            .any { it.id != tag.id && it.name.equals(name, ignoreCase = true) }
        if (clash) return RepositoryResult.Error("A tag called \"$name\" already exists")

        return try {
            val stamped = tag.copy(name = name, updatedAt = ctx.now())
            val id = ctx.write {
                if (stamped.id.isBlank()) {
                    val minted = stamped.copy(
                        id = UuidV7.random(),
                        sortOrder = if (stamped.sortOrder == 0) {
                            (tagStore.maxSortOrder() ?: -1) + 1
                        } else {
                            stamped.sortOrder
                        },
                    )
                    tagStore.insert(minted)
                    minted.id
                } else {
                    tagStore.update(stamped)
                    stamped.id
                }
            }
            RepositoryResult.Success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            RepositoryResult.Error("Failed to save tag", e)
        }
    }

    suspend fun deleteTag(id: String): Unit = ctx.write {
        tagStore.tombstone(id, ctx.now())
    }

    suspend fun reorderTags(orderedIds: List<String>): Unit = ctx.write {
        if (orderedIds.size < 2) return@write
        tagStore.reorder(orderedIds.mapIndexed { index, id -> id to index }, ctx.now())
    }

    suspend fun setTaskTags(task: Task, tagIds: List<String>): Unit = ctx.write {
        val cleaned = tagIds.filter { it.isNotBlank() }.distinct()
        if (cleaned == task.tagIds) return@write
        taskStore.update(task.copy(tagIds = cleaned, updatedAt = ctx.now()))
    }

    suspend fun toggleTaskTag(task: Task, tagId: String) {
        val next =
            if (tagId in task.tagIds) task.tagIds - tagId else task.tagIds + tagId
        setTaskTags(task, next)
    }
}
