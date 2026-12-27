package de.andi1984.cadence.data.db

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.cash.sqldelight.coroutines.mapToOneOrNull
import de.andi1984.cadence.data.TaskStore
import de.andi1984.cadence.domain.model.Task
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.time.Instant

/**
 * SQLDelight behind the [TaskStore] port — task rows, their tombstones, completion and
 * reordering. The mappers [toTask] live in [StoreMappers] and [upsertRow]/[mergeRow] in
 * [StoreMerge].
 */
class SqlDelightTaskStore(
    private val database: CadenceDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : TaskStore {

    private val queries = database.taskQueries

    override fun observeAll(): Flow<List<Task>> =
        queries.selectAll(mapper = ::toTask).asFlow().mapToList(ioDispatcher)

    override fun observeById(id: String): Flow<Task?> =
        queries.selectById(id, mapper = ::toTask).asFlow().mapToOneOrNull(ioDispatcher)

    override suspend fun getAll(): List<Task> = withContext(ioDispatcher) {
        queries.selectAll(mapper = ::toTask).executeAsList()
    }

    override suspend fun byId(id: String): Task? = withContext(ioDispatcher) {
        queries.selectById(id, mapper = ::toTask).executeAsOneOrNull()
    }

    override suspend fun subtasksOf(parentId: String): List<Task> = withContext(ioDispatcher) {
        queries.selectSubtasksOf(parentId, mapper = ::toTask).executeAsList()
    }

    override suspend fun insert(task: Task) = withContext(ioDispatcher) {
        database.transaction { queries.upsertRow(task) }
    }

    override suspend fun update(task: Task) = insert(task)

    override suspend fun tombstoneWithSubtasks(id: String, at: Instant): Unit =
        withContext(ioDispatcher) {
            queries.tombstoneWithSubtasks(at = at.toEpochMilli(), id = id)
        }

    override suspend fun tombstoneAll(at: Instant): Unit =
        withContext(ioDispatcher) {
            queries.tombstoneAll(at = at.toEpochMilli())
        }

    override suspend fun completeIfOpen(id: String, completedAt: Instant): Int =
        withContext(ioDispatcher) {
            database.transactionWithResult {
                queries.completeIfOpen(completedAt.toEpochMilli(), id)
                queries.changes().executeAsOne().toInt()
            }
        }

    override suspend fun reopenIfDone(id: String, updatedAt: Instant): Int =
        withContext(ioDispatcher) {
            database.transactionWithResult {
                queries.reopenIfDone(updatedAt.toEpochMilli(), id)
                queries.changes().executeAsOne().toInt()
            }
        }

    override suspend fun openSuccessorsOf(id: String): List<String> = withContext(ioDispatcher) {
        queries.selectOpenSuccessorsOf(id).executeAsList()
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

    override suspend fun maxSortOrder(projectId: String?): Int? = withContext(ioDispatcher) {
        // The query COALESCEs an empty bucket to -1 so SQLDelight can type the column NOT NULL;
        // the port speaks null, which is the shape the caller branches on.
        queries.maxSortOrderIn(projectId).executeAsOne().toInt().takeIf { it >= 0 }
    }
}
