package de.andi1984.cadence.data.db

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import de.andi1984.cadence.data.AttachmentStore
import de.andi1984.cadence.domain.model.Attachment
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * How many ids may go into one `IN :list` query.
 *
 * SQLDelight expands `IN :taskIds` into one bind parameter per element, and
 * `SQLITE_MAX_VARIABLE_NUMBER` is **999** on SQLite before 3.32 — which is what Android API
 * 26-29 ship, inside the minSdk 26 range this app supports. Deleting a project with a thousand
 * tasks in it, or wiping the database from the danger zone, hands exactly such a list over.
 * Neither the desktop's xerial driver (32766) nor a recent phone reproduces it, so the limit is
 * pinned here rather than read from the connection: the smallest driver the app runs on is what
 * every driver has to survive.
 */
internal const val SQL_VARIABLE_LIMIT = 900

class SqlDelightAttachmentStore(
    private val database: CadenceDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : AttachmentStore {

    private val queries = database.attachmentQueries

    override fun observeAll(): Flow<List<Attachment>> =
        queries.selectAll(mapper = ::toAttachment).asFlow().mapToList(ioDispatcher)

    override suspend fun byId(id: String): Attachment? = withContext(ioDispatcher) {
        queries.selectById(id, mapper = ::toAttachment).executeAsOneOrNull()
    }

    override suspend fun forTask(taskId: String): List<Attachment> = withContext(ioDispatcher) {
        queries.selectForTask(taskId, mapper = ::toAttachment).executeAsList()
    }

    override suspend fun insert(attachment: Attachment) = withContext(ioDispatcher) {
        queries.insertRow(attachment)
    }

    // `insertOrReplace`, so the same statement covers both — and safely: nothing references an
    // attachment row, so SQLite's delete-then-insert takes nothing with it (the rule the task and
    // project tables had to be rewritten for does not bite here).
    override suspend fun update(attachment: Attachment) = insert(attachment)

    override suspend fun delete(id: String): Unit = withContext(ioDispatcher) {
        queries.delete(id)
    }

    override suspend fun deleteForTasks(taskIds: List<String>): Unit = withContext(ioDispatcher) {
        // One transaction around the chunks, so a delete of 1500 tasks is still all-or-nothing.
        database.transaction {
            taskIds.chunked(SQL_VARIABLE_LIMIT).forEach { queries.deleteForTasks(it) }
        }
    }

    override suspend fun hashesForTasks(taskIds: List<String>): List<String> =
        withContext(ioDispatcher) {
            // `DISTINCT` only dedupes within a chunk, so the fold does it across them.
            taskIds.chunked(SQL_VARIABLE_LIMIT)
                .flatMap { queries.selectHashesForTasks(it).executeAsList() }
                .distinct()
        }

    override suspend fun stillReferenced(hashes: List<String>): List<String> =
        withContext(ioDispatcher) {
            // The generated single-column mapper overload requires a non-null T, so this reads
            // the wrapper row type instead and unwraps — sha256 is nullable only because
            // `IN :hashes` does not narrow it the way `IS NOT NULL` does on the other queries.
            hashes.chunked(SQL_VARIABLE_LIMIT)
                .flatMap { chunk ->
                    queries.selectStillReferenced(chunk).executeAsList().mapNotNull { it.sha256 }
                }
                .distinct()
        }

    override suspend fun referencedHashes(): List<String> = withContext(ioDispatcher) {
        queries.selectReferencedHashes().executeAsList()
    }
}
