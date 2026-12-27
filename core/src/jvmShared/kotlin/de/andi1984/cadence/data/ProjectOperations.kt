package de.andi1984.cadence.data

import de.andi1984.cadence.domain.id.UuidV7
import de.andi1984.cadence.domain.model.Project
import de.andi1984.cadence.domain.model.Section
import kotlinx.coroutines.CancellationException

/**
 * Project and section CRUD, nesting validation, and reordering.
 */
internal class ProjectOperations(private val ctx: RepositoryContext) {

    private val projectStore get() = ctx.projectStore
    private val sectionStore get() = ctx.sectionStore

    suspend fun reorderProjects(parentId: String?, orderedIds: List<String>): Unit = ctx.write {
        val here = projectStore.getAll().filterTo(mutableSetOf()) { it.parentId == parentId }
            .mapTo(mutableSetOf()) { it.id }
        val kept = orderedIds.filter { it in here }
        if (kept.size < 2) return@write
        projectStore.reorder(kept.mapIndexed { index, id -> id to index }, ctx.now())
    }

    suspend fun reorderSections(projectId: String, orderedIds: List<String>): Unit = ctx.write {
        val here = sectionStore.getAll().filterTo(mutableSetOf()) { it.projectId == projectId }
            .mapTo(mutableSetOf()) { it.id }
        val kept = orderedIds.filter { it in here }
        if (kept.size < 2) return@write
        sectionStore.reorder(kept.mapIndexed { index, id -> id to index }, ctx.now())
    }

    suspend fun upsertProject(project: Project): RepositoryResult<String> {
        if (project.name.isBlank()) {
            return RepositoryResult.ValidationError
        }

        val parentId = project.parentId
        if (parentId != null) {
            val parents = projectStore.getAll().associateBy { it.id }
            if (nestingDepth(parentId, parents) >= MAX_PROJECT_NESTING_DEPTH) {
                return RepositoryResult.Error("Maximum project nesting depth ($MAX_PROJECT_NESTING_DEPTH) reached")
            }

            if (ancestorsOf(parentId, parents).contains(project.id)) {
                return RepositoryResult.Error("Cannot create circular reference: project cannot be its own ancestor")
            }
        }

        return try {
            val stamped = project.copy(updatedAt = ctx.now())
            val id = ctx.write {
                if (stamped.id.isBlank()) {
                    val minted = stamped.copy(
                        id = UuidV7.random(),
                        sortOrder = if (stamped.sortOrder == 0) {
                            (projectStore.maxSortOrder(stamped.parentId) ?: -1) + 1
                        } else {
                            stamped.sortOrder
                        },
                    )
                    projectStore.insert(minted)
                    minted.id
                } else {
                    projectStore.update(stamped)
                    stamped.id
                }
            }
            RepositoryResult.Success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            RepositoryResult.Error("Failed to save project", e)
        }
    }

    private fun nestingDepth(projectId: String, projects: Map<String, Project>): Int =
        ancestorsOf(projectId, projects).size

    private fun ancestorsOf(projectId: String, projects: Map<String, Project>): Set<String> {
        val chain = LinkedHashSet<String>()
        var currentId: String? = projectId
        while (currentId != null && chain.add(currentId)) {
            currentId = projects[currentId]?.parentId
        }
        return chain
    }

    suspend fun deleteProject(id: String, deleteTasks: Boolean = false): List<String> = ctx.write {
        val (affected, hashes) = ctx.storeTransaction.run {
            val affected = if (deleteTasks) taskIdsInProject(id) else emptyList()
            val hashes = if (deleteTasks) hashesForTasks(affected) else emptyList()
            if (deleteTasks) deleteAttachmentsForTasks(affected)
            tombstoneProjectWithChildren(id, deleteTasks, ctx.now())
            affected to hashes
        }
        AttachmentOperations(ctx).reclaim(hashes)
        affected
    }

    suspend fun upsertSection(section: Section): RepositoryResult<String> {
        if (section.name.isBlank() || section.projectId.isBlank()) {
            return RepositoryResult.ValidationError
        }
        return try {
            val stamped = section.copy(name = section.name.trim(), updatedAt = ctx.now())
            val id = ctx.write {
                if (stamped.id.isBlank()) {
                    val minted = stamped.copy(
                        id = UuidV7.random(),
                        sortOrder = if (stamped.sortOrder == 0) {
                            (sectionStore.maxSortOrder(stamped.projectId) ?: -1) + 1
                        } else {
                            stamped.sortOrder
                        },
                    )
                    sectionStore.insert(minted)
                    minted.id
                } else {
                    sectionStore.update(stamped)
                    stamped.id
                }
            }
            RepositoryResult.Success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            RepositoryResult.Error("Failed to save section", e)
        }
    }

    suspend fun deleteSection(id: String): Unit = ctx.write {
        sectionStore.tombstone(id, ctx.now())
    }
}
