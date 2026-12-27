package de.andi1984.cadence.data

import de.andi1984.cadence.domain.model.Attachment

/** Maximum number of subtasks allowed per parent task. */
const val MAX_SUBTASKS_PER_PARENT = 100

/** Maximum depth of project nesting allowed. */
const val MAX_PROJECT_NESTING_DEPTH = 5

/** No progress UI on the copy, and the number Android's own auto-backup ceiling already trains
 *  people to expect. */
const val MAX_ATTACHMENT_BYTES = 25L * 1024 * 1024

/** Maximum number of attachments allowed per task. */
const val MAX_ATTACHMENTS_PER_TASK = 20

/**
 * The attachment rows, plus the hashes among them whose bytes are on disk.
 *
 * One value rather than two flows so the pair can never be drawn half-updated — a row added and
 * a presence set from before it existed would render the new attachment as missing for a frame.
 */
data class AttachmentIndex(
    val attachments: List<Attachment> = emptyList(),
    val presentBlobs: Set<String> = emptySet(),
)

/** Result of a repository operation that can fail. */
sealed class RepositoryResult<out T> {
    data class Success<T>(val data: T) : RepositoryResult<T>()
    data class Error(val message: String, val cause: Throwable? = null) : RepositoryResult<Nothing>()
    object ValidationError : RepositoryResult<Nothing>()
}
