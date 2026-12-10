---
title: Back up to a cloud drive
description: Put Primico's backup file in Google Drive, OneDrive, Dropbox or any other cloud folder by mounting it locally — and the caveats of keeping it there.
sidebar:
  order: 10
---

The desktop's file chooser sees the local filesystem and nothing else. There is no Drive API in
Primico and none is planned — the project's local-first stance is the whole answer — so the
chooser lists no cloud providers at all, while Android's system picker lists every one your phone
has. A cloud drive is therefore reached the way every other desktop program reaches one: **mount
it locally, and pick a file inside the mounted folder**
([#65](https://github.com/viberfasend/primico/issues/65)).

That is the supported path, and it is enough for what a backup file is — the escape hatch, not the
sync. Getting your tasks onto a second machine is [sync](../concepts/sync.md), which needs no
file at all; a backup file is for handing the data to something that is not Primico, and for
getting it back.

## Prerequisites

- Primico on the desktop. On a phone, nothing here applies: **Settings → Data → Export backup**
  already opens the system picker, which lists your cloud providers itself.
- A cloud account, with a client that puts its folder in your local filesystem — the OS's own
  mount, or `rclone` on a machine the vendor's client does not support.
- The path of that folder, which is the only thing this guide needs from the cloud.

## 1. Mount or sync the folder locally

| Client | Where the folder appears |
|---|---|
| Google Drive for desktop | Windows: a drive letter, usually `G:\My Drive`. macOS: `~/Library/CloudStorage/GoogleDrive-<account>/My Drive`. Google ships no Linux client. |
| OneDrive | Windows: `%USERPROFILE%\OneDrive`. macOS: `~/Library/CloudStorage/OneDrive-<account>`. |
| Dropbox | `~/Dropbox`, unless you moved it. |
| `rclone` (any provider, Linux included) | wherever you mount it: `rclone mount gdrive: ~/gdrive` |
| Nextcloud, Syncthing, a network share | the synced folder, or the mount point, itself |

For `rclone`, mount with a write cache — `rclone mount --vfs-cache-mode writes gdrive: ~/gdrive`.
Primico writes a backup by writing `<name>.json.tmp` and renaming it into place
([`DesktopBackupIo`](../../app-desktop/src/main/kotlin/de/andi1984/cadence/desktop/data/DesktopBackupIo.kt)),
and a mount that cannot rename atomically makes the export fail with *The backup could not be
written*. With a write cache the rename happens in the local cache and the upload follows.

A Drive folder on Linux that is only browsable in a browser is **not** enough: the chooser needs a
path in the filesystem.

## 2. Export into the mounted folder

1. **Settings → Data → Export backup**. The chooser offers
   `primico-backup-<date>.json`; keep the date in the name.
2. Open the mounted folder — `~/Google Drive` / `G:\My Drive` / `~/gdrive` — and save there.
3. The line under the button says *Exported 12 tasks and 3 projects.*

The desktop remembers the folder you picked: the next export opens there instead of in your home
folder — which is where it opens until there is one to remember — and an export folder that has
since gone away (an unmounted drive, a cloud folder somebody deleted) falls back to the home
folder rather than to an empty window. **Export calendar**, the `.ics` export, shares that folder.

## 3. Import from it too

**Settings → Data → Import backup** opens in the folder you last imported from, which is
deliberately a *separate* memory from the export folder: an export folder is a bad default for an
import. Pick one or several `.json` files and confirm.

Importing **merges**; nothing here is deleted and where a task exists on both sides the newer
version wins ([Backup format](../reference/backup-format.md#merge-on-import)). Importing the same
file twice therefore changes nothing.

## Check it worked

- The cloud client shows the file as uploaded — Drive's *Recent*, or `rclone lsf gdrive:` — and its
  size matches the file in the folder. A backup is text: a few hundred tasks are tens of
  kilobytes.
- **Settings → Data → Import backup** on the same device reports the same counts and changes
  nothing. That round trip is the cheapest proof that the file is complete.
- The file opens in an editor and starts with `{"format":"cadence.backup","version":2,…}`.

## Caveats

A mounted cloud folder is a folder that a program you do not control is also writing to. Four
things go wrong, in descending order of likelihood:

- **A folder that is not fully downloaded.** Cloud clients that stream files on demand (Drive's
  stream mode, OneDrive's Files On-Demand) show a file that is not on the disk. Primico reads it
  and the client fetches it, which can be slow and can fail while offline; some clients refuse the
  read outright. If an import answers *That file could not be read*, download the file first, or
  keep the backup folder set to "always keep on this device".
- **Two devices writing one `backup.json`.** They overwrite each other, and the client resolves it
  the only way it can: keep both copies and rename one (`backup (conflicted copy).json`). No
  program can merge that, which is why sync stopped being a file (ADR 0002, and
  [why not sync through a shared file](../concepts/local-first.md#why-not-sync-through-a-shared-file)).
  Name each device's export after the device — `primico-backup-laptop-2026-11-02.json` — and the
  conflict never happens.
- **A client that catches the file mid-write.** The write goes to `<name>.json.tmp` and is renamed,
  so the file a client uploads is either the old one or the new one, never half of each — but a
  client watching the folder can still upload the `.tmp` file as a stray file of its own, and it
  disappears when the rename lands. It is safe to delete; it is never a backup.
- **Continuously syncing is not backing up.** A sync client mirrors the folder: delete, corrupt or
  encrypt the file on one device and the cloud follows within seconds. Export to the mounted
  folder **periodically** — weekly, or before anything you would hate to redo — and keep the dated
  names, so the folder holds a series of snapshots rather than one file that is always the newest.

Two more rules for the same reason:

- **Never point a sync client at the app's own data directory** (`~/.local/share/primico`,
  `~/Library/Application Support/Primico`, `%APPDATA%\Primico` —
  [Where files live](../reference/configuration.md#where-files-live)). `cadence.db` is a live
  SQLite database with its write-ahead log, not a backup format, and a client copying it while the
  app writes can hand you a database that does not open. The JSON export is the thing to sync.
- **The file is your whole task list, in plain text.** Putting it in a cloud folder hands its
  security to that account: whatever can read your Drive can read every task, note and project
  name you have.

## Related

- [Backup file format](../reference/backup-format.md) — every field, and what an import merges
- [Sync](../concepts/sync.md) — the way tasks actually reach a second device
- [Why not sync through a shared file?](../concepts/local-first.md#why-not-sync-through-a-shared-file)
- [Import your tasks from Todoist](import-from-todoist.md) — the other way a backup file arrives
