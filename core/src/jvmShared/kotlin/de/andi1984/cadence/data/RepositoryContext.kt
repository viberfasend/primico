package de.andi1984.cadence.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.sync.Mutex
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * The dependencies every domain slice of [CadenceRepository] shares: the store ports, the
 * transaction seam, the blob store and its gate, the write-tick flow, and the clock.
 *
 * Internal to the package — the domain slices ([TaskOperations], [ProjectOperations],
 * [TagOperations], [AttachmentOperations], [BackupOperations]) are constructed by
 * [CadenceRepository] and never appear in a call site.
 */
internal class RepositoryContext(
    val taskStore: TaskStore,
    val projectStore: ProjectStore,
    val sectionStore: SectionStore,
    val tagStore: TagStore,
    val backupStore: BackupStore,
    val attachmentStore: AttachmentStore,
    val blobStore: BlobStore,
    val storeTransaction: StoreTransaction,
    val ioDispatcher: CoroutineDispatcher,
    val clock: Clock,
    /** The per-device "repeat from the day I finish" setting, asked at each completion. */
    val repeatFromCompletion: () -> Boolean,
) {
    /**
     * Serializes the two blob critical sections against each other: filing a row that names a
     * hash against reading which hashes are still referenced and deleting the rest.
     */
    val blobGate = Mutex()

    private val _localWrites = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /**
     * Ticks once after this device writes a task, project, section or tag — never after a pull.
     */
    val localWrites: SharedFlow<Unit> = _localWrites.asSharedFlow()

    /**
     * Runs [block] and ticks [localWrites] once it returns without throwing.
     */
    suspend fun <T> write(block: suspend () -> T): T {
        val result = block()
        _localWrites.tryEmit(Unit)
        return result
    }

    /**
     * Every timestamp the repository stamps, truncated to the millisecond.
     *
     * Local storage is epoch millis, Postgres `timestamptz` is microseconds, and `Instant.now()`
     * on JDK 17 has microsecond precision. Left alone, a row pushed to the server and pulled
     * back returns with a strictly greater `updatedAt` than the local copy — so the merge
     * overwrites it, which bumps `updatedAt`, which pushes it again, forever. Truncating at the
     * source is what makes the database, the wire and the merge agree exactly
     * (docs/adr/0002-supabase-sync.md, decision 8).
     */
    fun now(): Instant = Instant.now(clock).truncatedTo(ChronoUnit.MILLIS)

    /** What "today" means for a write that lands on it — read from [clock] for the same reason
     *  [now] is. */
    fun today(): LocalDate = LocalDate.now(clock)
}
