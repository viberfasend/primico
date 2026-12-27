package de.andi1984.cadence.data

import de.andi1984.cadence.domain.backup.BackupSnapshot

/**
 * Backup snapshot and restore (merge).
 */
internal class BackupOperations(private val ctx: RepositoryContext) {

    suspend fun snapshot(): BackupSnapshot = BackupSnapshot(
        projects = ctx.projectStore.getAll(),
        sections = ctx.sectionStore.getAll(),
        tags = ctx.tagStore.getAll(),
        tasks = ctx.taskStore.getAll(),
        settings = null, // Settings are added by the app-specific BackupIo
    )

    suspend fun restore(snapshot: BackupSnapshot): Unit = ctx.write {
        ctx.backupStore.mergeAll(
            projects = snapshot.projects,
            sections = snapshot.sections,
            tags = snapshot.tags,
            tasks = snapshot.tasks,
            revivedAt = ctx.now(),
        )
        AttachmentOperations(ctx).sweepOrphanBlobs()
    }
}
