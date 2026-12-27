package de.andi1984.cadence.data.db

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import de.andi1984.cadence.data.ProjectStore
import de.andi1984.cadence.domain.model.Project
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.time.Instant

class SqlDelightProjectStore(
    private val database: CadenceDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ProjectStore {

    private val queries = database.projectQueries

    override fun observeAll(): Flow<List<Project>> =
        queries.selectAll(mapper = ::toProject).asFlow().mapToList(ioDispatcher)

    override suspend fun getAll(): List<Project> = withContext(ioDispatcher) {
        queries.selectAll(mapper = ::toProject).executeAsList()
    }

    override suspend fun insert(project: Project) = withContext(ioDispatcher) {
        database.transaction { queries.upsertRow(project) }
    }

    /**
     * The same upsert as [insert], deliberately.
     *
     * It used to be a bare `UPDATE … WHERE id = ?`, which is a silent no-op against a row that is
     * not there — and "not there" is reachable: the 90-day tombstone sweep collects a deleted
     * project outright, so restoring one from a snackbar's Undo after that wrote nothing at all
     * and the project simply never came back.
     */
    override suspend fun update(project: Project) = insert(project)

    override suspend fun taskIdsIn(id: String): List<String> = withContext(ioDispatcher) {
        queries.selectTaskIdsIn(id).executeAsList()
    }

    override suspend fun tombstoneWithChildren(id: String, deleteTasks: Boolean, at: Instant): Unit =
        withContext(ioDispatcher) {
            val stamp = at.toEpochMilli()
            database.transaction {
                if (deleteTasks) {
                    queries.tombstoneTasksIn(at = stamp, id = id)
                } else {
                    queries.moveTasksToInbox(updatedAt = stamp, id = id)
                }
                queries.tombstoneSectionsIn(at = stamp, id = id)
                // Last, not first: all three statements above select by `parentId = :id` against
                // rows this one is about to tombstone, and a tombstoned subproject is excluded
                // there.
                queries.tombstoneWithChildrenRows(at = stamp, id = id)
            }
        }

    override suspend fun tombstoneAll(at: Instant): Unit =
        withContext(ioDispatcher) {
            queries.tombstoneAllRows(at = at.toEpochMilli())
        }

    override suspend fun reorder(orders: List<Pair<String, Int>>, at: Instant): Unit =
        withContext(ioDispatcher) {
            val stamp = at.toEpochMilli()
            database.transaction {
                orders.forEach { (id, position) ->
                    queries.updateSortOrder(sortOrder = position.toLong(), updatedAt = stamp, id = id)
                }
            }
        }

    override suspend fun maxSortOrder(parentId: String?): Int? = withContext(ioDispatcher) {
        queries.maxSortOrderUnder(parentId).executeAsOne().toInt().takeIf { it >= 0 }
    }
}
