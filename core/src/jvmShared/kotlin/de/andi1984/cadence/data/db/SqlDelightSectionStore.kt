package de.andi1984.cadence.data.db

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import de.andi1984.cadence.data.SectionStore
import de.andi1984.cadence.domain.model.Section
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.time.Instant

class SqlDelightSectionStore(
    private val database: CadenceDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : SectionStore {

    private val queries = database.sectionQueries

    override fun observeAll(): Flow<List<Section>> =
        queries.selectAll(mapper = ::toSection).asFlow().mapToList(ioDispatcher)

    override suspend fun getAll(): List<Section> = withContext(ioDispatcher) {
        queries.selectAll(mapper = ::toSection).executeAsList()
    }

    override suspend fun insert(section: Section) = withContext(ioDispatcher) {
        database.transaction { queries.upsertRow(section) }
    }

    /** The same upsert as [insert] — see [SqlDelightProjectStore.update] for why an update alone
     *  is not enough. */
    override suspend fun update(section: Section) = insert(section)

    override suspend fun tombstone(id: String, at: Instant): Unit = withContext(ioDispatcher) {
        val stamp = at.toEpochMilli()
        database.transaction {
            // The tasks first: `clearTasksIn` selects by `sectionId = :id`, which the tombstone
            // does not change, but keeping the pair in one transaction is what makes "the heading
            // is gone and its tasks are ungrouped" a single fact rather than two.
            queries.clearTasksIn(updatedAt = stamp, id = id)
            queries.tombstoneRow(at = stamp, id = id)
        }
    }

    override suspend fun tombstoneAll(at: Instant): Unit = withContext(ioDispatcher) {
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

    override suspend fun maxSortOrder(projectId: String): Int? = withContext(ioDispatcher) {
        queries.maxSortOrderIn(projectId).executeAsOne().toInt().takeIf { it >= 0 }
    }
}
