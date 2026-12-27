package de.andi1984.cadence.data

import de.andi1984.cadence.domain.id.UuidV7
import de.andi1984.cadence.domain.model.Attachment
import de.andi1984.cadence.domain.model.AttachmentKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream

/**
 * Attachment operations: file/link CRUD, blob store interaction, reclaim, and the attachment
 * index flow.
 *
 * None of these route through [RepositoryContext.write] — an attachment is a local fact, not
 * on the wire or in the backup file, so there is nothing for a sync round to push.
 */
internal class AttachmentOperations(private val ctx: RepositoryContext) {

    private val attachmentStore get() = ctx.attachmentStore
    private val blobStore get() = ctx.blobStore

    val attachments: Flow<List<Attachment>> = attachmentStore.observeAll()

    val attachmentIndex: Flow<AttachmentIndex> = attachments
        .map { rows -> AttachmentIndex(rows, blobStore.present(rows.mapNotNull { it.sha256 })) }
        .flowOn(ctx.ioDispatcher)

    suspend fun addFileAttachment(
        taskId: String,
        source: InputStream,
        name: String,
        mimeType: String,
    ): CadenceRepository.AddAttachmentResult {
        val existing = attachmentStore.forTask(taskId)
        if (existing.size >= MAX_ATTACHMENTS_PER_TASK) return CadenceRepository.AddAttachmentResult.LimitReached
        val id = UuidV7.random()
        val stored = ctx.blobGate.withLock {
            val result = withContext(ctx.ioDispatcher) { blobStore.store(source, MAX_ATTACHMENT_BYTES) }
            if (result is StoreResult.Ok) {
                attachmentStore.insert(
                    Attachment(
                        id = id,
                        taskId = taskId,
                        kind = AttachmentKind.FILE,
                        name = name,
                        mimeType = mimeType,
                        sha256 = result.sha256,
                        sizeBytes = result.sizeBytes,
                        createdAt = ctx.now(),
                        sortOrder = existing.size,
                    ),
                )
            }
            result
        }
        return when (val result = stored) {
            is StoreResult.Ok -> CadenceRepository.AddAttachmentResult.Success(id)
            StoreResult.TooLarge -> CadenceRepository.AddAttachmentResult.TooLarge
            is StoreResult.Failed -> CadenceRepository.AddAttachmentResult.Failed(result.cause)
        }
    }

    suspend fun addLinkAttachment(taskId: String, url: String, name: String): CadenceRepository.AddAttachmentResult {
        val trimmedUrl = url.trim()
        if (trimmedUrl.isBlank()) return CadenceRepository.AddAttachmentResult.ValidationError
        val existing = attachmentStore.forTask(taskId)
        if (existing.size >= MAX_ATTACHMENTS_PER_TASK) return CadenceRepository.AddAttachmentResult.LimitReached
        val id = UuidV7.random()
        attachmentStore.insert(
            Attachment(
                id = id,
                taskId = taskId,
                kind = AttachmentKind.LINK,
                name = name.trim().ifBlank { trimmedUrl },
                mimeType = "text/uri-list",
                url = trimmedUrl,
                createdAt = ctx.now(),
                sortOrder = existing.size,
            ),
        )
        return CadenceRepository.AddAttachmentResult.Success(id)
    }

    suspend fun deleteAttachment(id: String) {
        val attachment = attachmentStore.byId(id) ?: return
        attachmentStore.delete(id)
        reclaim(listOfNotNull(attachment.sha256))
    }

    fun blobFile(sha256: String): File? = blobStore.file(sha256)

    suspend fun relocateAttachment(id: String, source: InputStream): CadenceRepository.AddAttachmentResult {
        val existing = attachmentStore.byId(id) ?: return CadenceRepository.AddAttachmentResult.ValidationError
        if (existing.kind != AttachmentKind.FILE) return CadenceRepository.AddAttachmentResult.ValidationError
        return ctx.blobGate.withLock {
            val stored = withContext(ctx.ioDispatcher) { blobStore.store(source, MAX_ATTACHMENT_BYTES) }
            when (val result = stored) {
                is StoreResult.Ok -> {
                    attachmentStore.update(
                        existing.copy(sha256 = result.sha256, sizeBytes = result.sizeBytes),
                    )
                    val previous = existing.sha256
                    if (previous != null && previous != result.sha256) reclaimLocked(listOf(previous))
                    CadenceRepository.AddAttachmentResult.Success(id)
                }
                StoreResult.TooLarge -> CadenceRepository.AddAttachmentResult.TooLarge
                is StoreResult.Failed -> CadenceRepository.AddAttachmentResult.Failed(result.cause)
            }
        }
    }

    suspend fun reclaim(hashes: List<String>) {
        if (hashes.isEmpty()) return
        ctx.blobGate.withLock { reclaimLocked(hashes) }
    }

    private suspend fun reclaimLocked(hashes: List<String>) {
        if (hashes.isEmpty()) return
        val kept = attachmentStore.stillReferenced(hashes).toSet()
        withContext(ctx.ioDispatcher) { blobStore.deleteAll(hashes.toSet() - kept) }
    }

    suspend fun sweepOrphanBlobs() {
        ctx.blobGate.withLock {
            val referenced = attachmentStore.referencedHashes().toSet()
            withContext(ctx.ioDispatcher) { blobStore.sweepOrphans(referenced) }
        }
    }
}
