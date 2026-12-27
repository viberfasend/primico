package de.andi1984.cadence.data.db

import de.andi1984.cadence.domain.model.Attachment
import de.andi1984.cadence.domain.model.AttachmentKind
import de.andi1984.cadence.domain.model.Priority
import de.andi1984.cadence.domain.model.Project
import de.andi1984.cadence.domain.model.ProjectKind
import de.andi1984.cadence.domain.model.Section
import de.andi1984.cadence.domain.model.Tag
import de.andi1984.cadence.domain.model.Task
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

// ── Domain → column ────────────────────────────────────────────────────────────────
//
// One function per entity, and the only place a domain value becomes a column: epoch day,
// second of day, epoch millis, the packed recurrence and the packed tag list are converted here
// and nowhere else on the way in — `toTask`/`toProject`/`toSection`/`toTag` below are the same
// single place on the way out. The UPDATE wrappers in StoreMerge.kt forward the row's fields
// untouched and `insertIfAbsent` binds the row whole (`VALUES ?`), so a new column is converted
// exactly twice in this file: once in `toRow`, once in the read mapper.
//
// Named arguments, deliberately: the generated row class lists the table's columns in the
// table's own order, which is *not* the domain order — `sectionId` and `tagIds` come last
// because `3.sqm`/`4.sqm` could only append them (see the note on `taskRow.sectionId`).

internal fun Task.toRow() = TaskRow(
    id = id,
    title = title,
    notes = notes,
    priority = priority.level.toLong(),
    projectId = projectId,
    parentId = parentId,
    spawnedFromId = spawnedFromId,
    dueDate = dueDate?.toEpochDay(),
    dueTime = dueTime?.toSecondOfDay()?.toLong(),
    // The column is no longer read (`5.sqm` converted it into `reminders`), but it is still
    // written — as the time of the first same-day reminder, the same value the wire's
    // `reminder_time` carries — so the raw row never disagrees with what the app fires.
    reminderTime = reminders.firstNotNullOfOrNull { r ->
        (r.trigger as? de.andi1984.cadence.domain.reminder.ReminderTrigger.DaysBeforeDue)
            ?.takeIf { it.days == 0 }?.at?.toSecondOfDay()?.toLong()
    },
    completedAt = completedAt?.toEpochMilli(),
    createdAt = createdAt.toEpochMilli(),
    sortOrder = sortOrder.toLong(),
    recurrence = RecurrenceCodec.encode(recurrence),
    updatedAt = updatedAt.toEpochMilli(),
    deletedAt = deletedAt?.toEpochMilli(),
    sectionId = sectionId,
    tagIds = TagIdsCodec.encode(tagIds),
    reminders = ReminderCodec.encode(reminders),
)

internal fun Project.toRow() = ProjectRow(
    id = id,
    name = name,
    colorHex = colorHex,
    parentId = parentId,
    sortOrder = sortOrder.toLong(),
    updatedAt = updatedAt.toEpochMilli(),
    deletedAt = deletedAt?.toEpochMilli(),
    kind = kind.name,
)

internal fun Section.toRow() = SectionRow(
    id = id,
    projectId = projectId,
    name = name,
    sortOrder = sortOrder.toLong(),
    updatedAt = updatedAt.toEpochMilli(),
    deletedAt = deletedAt?.toEpochMilli(),
)

internal fun Tag.toRow() = TagRow(
    id = id,
    name = name,
    colorHex = colorHex,
    sortOrder = sortOrder.toLong(),
    updatedAt = updatedAt.toEpochMilli(),
    deletedAt = deletedAt?.toEpochMilli(),
)

/** Attachments keep their `INSERT OR REPLACE`: no table references `attachmentRow`, so the
 *  delete-then-insert REPLACE performs cascades nowhere, and every id here is freshly minted. */
internal fun AttachmentQueries.insertRow(attachment: Attachment) {
    insertOrReplace(
        id = attachment.id,
        taskId = attachment.taskId,
        kind = attachment.kind.name,
        name = attachment.name,
        mimeType = attachment.mimeType,
        sha256 = attachment.sha256,
        sizeBytes = attachment.sizeBytes,
        url = attachment.url,
        createdAt = attachment.createdAt.toEpochMilli(),
        sortOrder = attachment.sortOrder.toLong(),
    )
}

internal fun toTask(
    id: String,
    title: String,
    notes: String?,
    priority: Long,
    projectId: String?,
    parentId: String?,
    spawnedFromId: String?,
    dueDate: Long?,
    dueTime: Long?,
    reminderTime: Long?,
    completedAt: Long?,
    createdAt: Long,
    sortOrder: Long,
    recurrence: String?,
    updatedAt: Long,
    deletedAt: Long?,
    // Last, because `SELECT *` hands the mapper the table's own column order and `3.sqm`/`4.sqm`/
    // `5.sqm` could only append these — see the note on `taskRow.sectionId`.
    sectionId: String?,
    tagIds: String?,
    reminders: String,
) = Task(
    id = id,
    title = title,
    notes = notes,
    priority = Priority.fromLevel(priority.toInt()),
    projectId = projectId,
    sectionId = sectionId,
    tagIds = TagIdsCodec.decode(tagIds),
    parentId = parentId,
    spawnedFromId = spawnedFromId,
    dueDate = dueDate?.let { LocalDate.ofEpochDay(it) },
    dueTime = dueTime?.let { LocalTime.ofSecondOfDay(it) },
    // `reminderTime` is still in the table (SQLite 3.19 on minSdk 26 has no DROP COLUMN) but is no
    // longer read: `5.sqm` converted it into `reminders`, which is the only column mapped here.
    reminders = ReminderCodec.decode(reminders),
    completedAt = completedAt?.let { Instant.ofEpochMilli(it) },
    createdAt = Instant.ofEpochMilli(createdAt),
    sortOrder = sortOrder.toInt(),
    recurrence = RecurrenceCodec.decode(recurrence),
    updatedAt = Instant.ofEpochMilli(updatedAt),
    deletedAt = deletedAt?.let { Instant.ofEpochMilli(it) },
)

internal fun toProject(
    id: String,
    name: String,
    colorHex: String,
    parentId: String?,
    sortOrder: Long,
    updatedAt: Long,
    deletedAt: Long?,
    // Last, because `6.sqm` could only append it. An unknown value reads as STANDARD.
    kind: String,
) = Project(
    id = id,
    name = name,
    colorHex = colorHex,
    parentId = parentId,
    sortOrder = sortOrder.toInt(),
    updatedAt = Instant.ofEpochMilli(updatedAt),
    deletedAt = deletedAt?.let { Instant.ofEpochMilli(it) },
    kind = ProjectKind.fromName(kind),
)

internal fun toSection(
    id: String,
    projectId: String,
    name: String,
    sortOrder: Long,
    updatedAt: Long,
    deletedAt: Long?,
) = Section(
    id = id,
    projectId = projectId,
    name = name,
    sortOrder = sortOrder.toInt(),
    updatedAt = Instant.ofEpochMilli(updatedAt),
    deletedAt = deletedAt?.let { Instant.ofEpochMilli(it) },
)

internal fun toTag(
    id: String,
    name: String,
    colorHex: String,
    sortOrder: Long,
    updatedAt: Long,
    deletedAt: Long?,
) = Tag(
    id = id,
    name = name,
    colorHex = colorHex,
    sortOrder = sortOrder.toInt(),
    updatedAt = Instant.ofEpochMilli(updatedAt),
    deletedAt = deletedAt?.let { Instant.ofEpochMilli(it) },
)

internal fun toAttachment(
    id: String,
    taskId: String,
    kind: String,
    name: String,
    mimeType: String,
    sha256: String?,
    sizeBytes: Long,
    url: String?,
    createdAt: Long,
    sortOrder: Long,
) = Attachment(
    id = id,
    taskId = taskId,
    // Falls back from the bytes rather than throwing, the rule RecurrenceCodec already follows:
    // an unrecognised kind should still render as something rather than crash the whole list.
    kind = AttachmentKind.entries.firstOrNull { it.name == kind }
        ?: if (sha256 != null) AttachmentKind.FILE else AttachmentKind.LINK,
    name = name,
    mimeType = mimeType,
    sha256 = sha256,
    sizeBytes = sizeBytes,
    url = url,
    createdAt = Instant.ofEpochMilli(createdAt),
    sortOrder = sortOrder.toInt(),
)
