package de.andi1984.cadence.data.db

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import de.andi1984.cadence.data.TagStore
import de.andi1984.cadence.domain.model.Tag
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.time.Instant

class SqlDelightTagStore(
    private val database: CadenceDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : TagStore {

    private val queries = database.tagQueries

    override fun observeAll(): Flow<List<Tag>> =
        queries.selectAll(mapper = ::toTag).asFlow().mapToList(ioDispatcher)

    override suspend fun getAll(): List<Tag> = withContext(ioDispatcher) {
        queries.selectAll(mapper = ::toTag).executeAsList()
    }

    override suspend fun byIdIncludingDeleted(id: String): Tag? = withContext(ioDispatcher) {
        queries.selectByIdIncludingDeleted(id, mapper = ::toTag).executeAsOneOrNull()
    }

    override suspend fun insert(tag: Tag) = withContext(ioDispatcher) {
        database.transaction { queries.upsertRow(tag) }
    }

    /** The same upsert as [insert] — see [SqlDelightProjectStore.update] for why an update alone
     *  is not enough. */
    override suspend fun update(tag: Tag) = insert(tag)

    /**
     * One statement, and deliberately only one: no task is rewritten to drop the id.
     *
     * A tag on two thousand tasks would otherwise turn one delete into two thousand rows on the
     * next push — for a change nobody can see, since the read side already drops an id no live
     * tag answers to.
     */
    override suspend fun tombstone(id: String, at: Instant): Unit = withContext(ioDispatcher) {
        queries.tombstoneRow(at = at.toEpochMilli(), id = id)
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

    override suspend fun maxSortOrder(): Int? = withContext(ioDispatcher) {
        queries.maxSortOrder().executeAsOne().toInt().takeIf { it >= 0 }
    }
}
