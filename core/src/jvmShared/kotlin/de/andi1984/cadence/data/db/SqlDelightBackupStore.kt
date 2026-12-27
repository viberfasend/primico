package de.andi1984.cadence.data.db

import de.andi1984.cadence.data.BackupStore
import de.andi1984.cadence.domain.model.Project
import de.andi1984.cadence.domain.model.Section
import de.andi1984.cadence.domain.model.Tag
import de.andi1984.cadence.domain.model.Task
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant

class SqlDelightBackupStore(
    private val database: CadenceDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : BackupStore {

    /**
     * Last-writer-wins for every record, with one exception a file is entitled to: a record that
     * lands on a row this device has *tombstoned* comes back, stamped [revivedAt].
     *
     * The rule everywhere else is uniform on purpose — the greater `updatedAt` wins, ties keep
     * what is stored, and a tombstone is a version of the record rather than a special case. An
     * early cut turned `deletedAt != null` into an unconditional delete, which let a stale delete
     * beat a newer edit, and dropped incoming tombstones for ids it had never seen, which
     * resurrects a task the moment some other path delivers the row.
     *
     * Importing is the one caller that is not two devices agreeing on a version: it is a person
     * pointing at a file and asking for its contents. Answering that by writing nothing — while
     * still reporting the file's counts — is what made a re-imported Todoist export come back
     * empty, since the tool derives ids from project names and the file was written before the
     * delete it was meant to undo. Only a record that is not itself a tombstone revives anything,
     * and the revived row carries the import's clock rather than the file's, or the server's
     * tombstone wins the next round and deletes it straight back.
     *
     * All or nothing, in one transaction: a failed merge must not leave the app half-written.
     * Attachment rows are untouched — the backup format does not carry attachments
     * (`docs/attachments-and-share.md`), so there is nothing here that could repopulate them,
     * and a merge that discarded them would lose files no incoming record ever mentioned.
     */
    override suspend fun mergeAll(
        projects: List<Project>,
        sections: List<Section>,
        tags: List<Tag>,
        tasks: List<Task>,
        revivedAt: Instant,
    ): Unit = withContext(ioDispatcher) {
        database.transaction { database.mergeRecords(projects, sections, tags, tasks, revivedAt) }
    }

}
