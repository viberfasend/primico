package de.andi1984.cadence.data.db

import de.andi1984.cadence.domain.model.Project
import de.andi1984.cadence.domain.model.Section
import de.andi1984.cadence.domain.model.Tag
import de.andi1984.cadence.domain.model.Task
import java.time.Instant

/**
 * The merge rule itself, without a transaction of its own so a caller can put more in the same
 * one — which is exactly what sync does, advancing its cursor beside the rows the cursor
 * describes ([de.andi1984.cadence.data.sync.SyncStore.mergeAndAdvance]).
 *
 * A backup file and a pulled page are the same thing arriving by different roads, and they get
 * the same last-writer-wins rule — except for [revivedAt], which only importing passes. Sync
 * passes null and must keep passing null: reviving a row a pull delivers would undo every delete
 * the moment the other device pushed its copy back.
 */
internal fun CadenceDatabase.mergeRecords(
    projects: List<Project>,
    sections: List<Section>,
    tags: List<Tag>,
    tasks: List<Task>,
    revivedAt: Instant? = null,
) {
    for (project in projects) projectQueries.mergeRow(project, revivedAt)
    for (section in sections) sectionQueries.mergeRow(section, revivedAt)
    for (tag in tags) tagQueries.mergeRow(tag, revivedAt)
    for (task in tasks) taskQueries.mergeRow(task, revivedAt)
}

/**
 * A local write: this device's own edit, which wins whatever is stored.
 *
 * The pair is an upsert, not a replace — see the note above `updateRow` in `Task.sq` for what
 * REPLACE did to a task's checklist. The caller runs both statements in one transaction.
 */
internal fun TaskQueries.upsertRow(task: Task) {
    val row = task.toRow()
    updateRow(
        title = row.title,
        notes = row.notes,
        priority = row.priority,
        projectId = row.projectId,
        sectionId = row.sectionId,
        tagIds = row.tagIds,
        parentId = row.parentId,
        spawnedFromId = row.spawnedFromId,
        dueDate = row.dueDate,
        dueTime = row.dueTime,
        reminderTime = row.reminderTime,
        completedAt = row.completedAt,
        createdAt = row.createdAt,
        sortOrder = row.sortOrder,
        recurrence = row.recurrence,
        updatedAt = row.updatedAt,
        deletedAt = row.deletedAt,
        reminders = row.reminders,
        id = row.id,
    )
    insertIfAbsent(row)
}

/**
 * A merged write: the same upsert, with last-writer-wins moved into the UPDATE's WHERE clause,
 * so a page of a thousand rows costs no reads at all.
 *
 * [revivedAt] is importing's exception and nothing else's — a live record in a file lifts the
 * local tombstone it lands on, stamped with the import's clock. It runs first so the
 * last-writer-wins update that follows finds a row it cannot beat, and it is a no-op on a row
 * that is not tombstoned.
 */
internal fun TaskQueries.mergeRow(task: Task, revivedAt: Instant? = null) {
    val row = task.toRow()
    if (revivedAt != null && row.deletedAt == null) {
        reviveIfDeleted(
            title = row.title,
            notes = row.notes,
            priority = row.priority,
            projectId = row.projectId,
            sectionId = row.sectionId,
            tagIds = row.tagIds,
            parentId = row.parentId,
            spawnedFromId = row.spawnedFromId,
            dueDate = row.dueDate,
            dueTime = row.dueTime,
            reminderTime = row.reminderTime,
            completedAt = row.completedAt,
            createdAt = row.createdAt,
            sortOrder = row.sortOrder,
            recurrence = row.recurrence,
            revivedAt = revivedAt.toEpochMilli(),
            reminders = row.reminders,
            id = row.id,
        )
    }
    updateIfOlder(
        title = row.title,
        notes = row.notes,
        priority = row.priority,
        projectId = row.projectId,
        sectionId = row.sectionId,
        tagIds = row.tagIds,
        parentId = row.parentId,
        spawnedFromId = row.spawnedFromId,
        dueDate = row.dueDate,
        dueTime = row.dueTime,
        reminderTime = row.reminderTime,
        completedAt = row.completedAt,
        createdAt = row.createdAt,
        sortOrder = row.sortOrder,
        recurrence = row.recurrence,
        updatedAt = row.updatedAt,
        deletedAt = row.deletedAt,
        reminders = row.reminders,
        id = row.id,
    )
    insertIfAbsent(row)
}

/** The project half of the same pair — see [upsertRow]. */
internal fun ProjectQueries.upsertRow(project: Project) {
    val row = project.toRow()
    updateRow(
        name = row.name,
        colorHex = row.colorHex,
        parentId = row.parentId,
        sortOrder = row.sortOrder,
        updatedAt = row.updatedAt,
        deletedAt = row.deletedAt,
        kind = row.kind,
        id = row.id,
    )
    insertIfAbsent(row)
}

/** The project half of the merge, [revivedAt] included — see [TaskQueries.mergeRow]. */
internal fun ProjectQueries.mergeRow(project: Project, revivedAt: Instant? = null) {
    val row = project.toRow()
    if (revivedAt != null && row.deletedAt == null) {
        reviveIfDeleted(
            name = row.name,
            colorHex = row.colorHex,
            parentId = row.parentId,
            sortOrder = row.sortOrder,
            revivedAt = revivedAt.toEpochMilli(),
            kind = row.kind,
            id = row.id,
        )
    }
    updateIfOlder(
        name = row.name,
        colorHex = row.colorHex,
        parentId = row.parentId,
        sortOrder = row.sortOrder,
        updatedAt = row.updatedAt,
        deletedAt = row.deletedAt,
        kind = row.kind,
        id = row.id,
    )
    insertIfAbsent(row)
}

/** The section half of the same pair — see [upsertRow]. */
internal fun SectionQueries.upsertRow(section: Section) {
    val row = section.toRow()
    updateRow(
        projectId = row.projectId,
        name = row.name,
        sortOrder = row.sortOrder,
        updatedAt = row.updatedAt,
        deletedAt = row.deletedAt,
        id = row.id,
    )
    insertIfAbsent(row)
}

/** The section half of the merge, [revivedAt] included — see [TaskQueries.mergeRow]. */
internal fun SectionQueries.mergeRow(section: Section, revivedAt: Instant? = null) {
    val row = section.toRow()
    if (revivedAt != null && row.deletedAt == null) {
        reviveIfDeleted(
            projectId = row.projectId,
            name = row.name,
            sortOrder = row.sortOrder,
            revivedAt = revivedAt.toEpochMilli(),
            id = row.id,
        )
    }
    updateIfOlder(
        projectId = row.projectId,
        name = row.name,
        sortOrder = row.sortOrder,
        updatedAt = row.updatedAt,
        deletedAt = row.deletedAt,
        id = row.id,
    )
    insertIfAbsent(row)
}

/** The tag half of the same pair — see [upsertRow]. */
internal fun TagQueries.upsertRow(tag: Tag) {
    val row = tag.toRow()
    updateRow(
        name = row.name,
        colorHex = row.colorHex,
        sortOrder = row.sortOrder,
        updatedAt = row.updatedAt,
        deletedAt = row.deletedAt,
        id = row.id,
    )
    insertIfAbsent(row)
}

/** The tag half of the merge, [revivedAt] included — see [TaskQueries.mergeRow]. */
internal fun TagQueries.mergeRow(tag: Tag, revivedAt: Instant? = null) {
    val row = tag.toRow()
    if (revivedAt != null && row.deletedAt == null) {
        reviveIfDeleted(
            name = row.name,
            colorHex = row.colorHex,
            sortOrder = row.sortOrder,
            revivedAt = revivedAt.toEpochMilli(),
            id = row.id,
        )
    }
    updateIfOlder(
        name = row.name,
        colorHex = row.colorHex,
        sortOrder = row.sortOrder,
        updatedAt = row.updatedAt,
        deletedAt = row.deletedAt,
        id = row.id,
    )
    insertIfAbsent(row)
}
