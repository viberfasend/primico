# Changelog

What changed for users in each release. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/). New sections are written by the
**Release PR** workflow from the commit messages. Releases before 4.0.0 shipped as *Cadence*.

## [4.15.2] - 2026-12-31

### Fixed

- keep typed text across rotation with rememberSaveable (#315) (ed1b086)

## [4.15.1] - 2026-12-29

### Fixed

- ride the Compose 1.14 alpha line against the transition text ghosting (#313) (0f699d6)

## [4.15.0] - 2026-12-29

No user-facing changes.

## [4.14.0] - 2026-12-29

### Added

- add a setting to repeat from the day a task is finished (#306) (8b084fd)

## [4.13.0] - 2026-12-23

### Added

- show full date for completed tasks (#295) (6ae5f6a)

### Fixed

- show selection highlight on long-press (#294) (fe65f7b)
- kaufland search URL uses filiale.kaufland.de (cb6bba8)

## [4.12.0] - 2026-12-21

### Added

- add shopping lists and article search (dd0f840)

### Fixed

- kaufda search URL, quantity-free queries, palette commands (9bbdaf5)

## [4.11.0] - 2026-12-18

### Added

- keyboard shortcut fine-tuning — new bindings, set-wide selection keys, on-label hints (dbbae30)

## [4.10.0] - 2026-12-10

### Added

- adaptive shell — one navigator, two panes on tablets and foldables (#275) (de33a7e)
- hover states and visible focus rings on every row (#274) (9a7845b)
- a tooltip on every icon-only control (#273) (161d183)
- animate reorder on the remaining lists (#272) (2c6e4fe)

## [4.9.0] - 2026-12-10

### Added

- animate reorder on the remaining lazy lists (#267) (2e0bb75)
- a desktop language setting, kept in workspace.json (#236) (#266) (37b20be)
- a sensible starting folder for the backup picker, and a cloud-mount how-to (#65) (#265) (cfcf4fb)

### Fixed

- back from Settings goes home instead of doing nothing (#270) (ef66433)
- render calendar day cells compact on narrow screens (#250) (3f93764)

## [4.8.0] - 2026-12-07

### Added

- gift lists — gift-idea projects with Find online (#261) (#264) (448bebf)
- .ics export of dated tasks for calendar apps (#164) (#249) (d7cb125)

## [4.7.0] - 2026-12-06

### Added

- Statistics page and an opt-in weekly goal (#252, #253, #254) (#257) (16e66a7)

## [4.6.0] - 2026-11-22

### Added

- implement phase 2 with repeat/nag UI, Android actions, acknowledgedAt (#248) (cf1b2a4)
- add month grid calendar view (#45) (#247) (029b60a)
- pick a date in the selection bar, Space toggles row selection (#244) (1a61865)
- add and remove tags from a task's right-click menu (#242) (225ea8d)

### Fixed

- run the last sync round with a bound on quit (#245) (8767a41)
- compile the version into the build so Settings shows it in packaged builds (#243) (821f5e2)

## [4.5.0] - 2026-11-19

### Added

- outdoor section on Today on known-dry days (#240) (#241) (fb163fc)

## [4.4.1] - 2026-11-01

### Fixed

- stop the selection bar crushing its count on a phone (#239) (8376cf9)

## [4.4.0] - 2026-11-01

### Added

- multi-select and bulk actions on every task list (#40) (#234) (ce3ac6d)

### Fixed

- re-throw cancellation in BlobStore.store, gate reclaim against concurrent adds (#233) (f5b7aeb)
- keep project names visible on narrow screens (#232) (1ad0cac)

## [4.3.0] - 2026-11-01

### Added

- flexible task reminders, phase 1 (#230) (2b58e3b)

### Fixed

- keep window shortcuts from firing behind an open modal (#228) (827768e)

## [4.2.1] - 2026-10-10

No user-facing changes.

## [4.2.0] - 2026-10-08

### Added

- show shortcut keys where the controls are (#225) (548dd31)
- agenda, project/tag and progress-ring widgets (#223) (c3c41a5)

## [4.1.0] - 2026-10-04

### Added

- order the overdue band to be read bottom-up (#222) (90e2e83)

### Fixed

- fill the sidebar groups and give each section an overview page (#220) (7b82323)

## [4.0.0] - 2026-09-14

### Breaking changes

- Cadence is Primico (d5463af)
  Release assets are `primico-*.apk` and `primico-*.deb`, so the old permanent download URLs stop resolving. The Linux package has a new name (install it, then remove the old `cadence` package). The Android APK updates a Cadence 3.x install in place.

### Added

- landing page at viberfasend.github.io/cadence (#209) (71fa4a9)

### Fixed

- phone menu, landmarks, and a demo that stops talking (#210) (7bdc99d)

## [3.0.0] - 2026-09-14

### Breaking changes

- no default Neon project, and a release-signed APK (ed9fd83)
  The release APK is signed with a new key, so an install of an earlier debug-signed build must be uninstalled once (export a backup first). Builds from source carry no sync endpoint unless `CADENCE_NEON_DATA_API_URL` and `CADENCE_NEON_AUTH_URL` are set at build time.

## [2.1.0] - 2026-09-13

### Added

- give the projects list clearer visual rhythm (2c82e76)

### Fixed

- remove real-time race in sync-debounce test (7021059)

## [2.0.0] - 2026-09-13

### Breaking changes

- cut the client over from Supabase to Neon (a41508b)
  Installs signed in against Supabase appear signed out after this update and must sign in again against Neon Auth.

### Added

- run sync on its own, and show where it stands (#81)
- carry changes over the socket as they happen (#82)
- import a Todoist CSV export into Cadence (#84)
- defer destructive deletes by an undo window (#88)
- delete every task and project from a danger zone (#90)
- collect server-side tombstones on a nightly cron job (#92)
- add the Section record and its storage half (#93)
- the UI, sync, backup and import halves (#95)
- add Glance app-widget foundation, two widgets (#135)
- the power shell — drag and drop, context menus, keyboard-complete (#139)
- Assistant voice quick capture via App Actions (#142)
- cross-cutting labels beside projects (#144)
- drop onto a tag, order the list, search by label (#145)
- keep the home screen fresh from the other devices (#176)
- add the Neon server half beside the Supabase one (#178)
- add a maintenance CLI, and take the bookkeeping table out of the Data API (#181)

### Fixed

- write default field values to the wire (#74)
- stop rewriting a row from deleting its children (#85)
- let an import restore what this device deleted (#86)
- complete an overdue task by catching its series up (#87)
- declare undo properties on their sealed base (#89)
- match Todoist due dates per section, not per project (#91)
- trim only Cadence's own pg_cron history (#97)
- write the sections an export was already reading back (#96)
- collect section tombstones on the server too (#98)
- chunk the attachment id lists under SQLite's 999-variable limit (#110)
- catch an overdue series up to the next future date (#136)
- make widget rows actually interactive, and add quick-add (#138)
- complete a task through an activity, not a callback (#140)
- nestingCandidates excludes projects that already have subprojects (#141)
- BackupCodec.decode() keeps tombstoned records (#143)
- read the task list inside the composition, not above it (#166)
- collision-free reminder request/notification ids (#167)
- make the backup temp-file swap an actual atomic rename (#168)
- recompute today at midnight instead of capturing it once (#169)
- rescue only the delete being undone, and stop displacing its snackbar (#170)
- take the settings write off the UI thread, and make it atomic (#171)
- reliable when the process is cold — snapshot first frame, no ListView, WorkManager push (#172)
- keep list item ids out of Glance's reserved range (#174)
- push a list-row toggle only after its write has committed (#175)
- fire Android alarms exactly, and stop cancelling undelivered ones (#183)
- show a task's due time once set, and give it a row of its own (#184)
- land an overdue occurrence on today or the next future date (#185)

## [1.10.0] - 2026-08-11

### Added

- sign in and sync through Supabase — ADR 0002 phase 2 (110c24c)
- deletes become tombstones and importing becomes a merge (c620b1e)

## [1.9.1] - 2026-08-09

No user-facing changes.

## [1.9.0] - 2026-08-09

### Added

- ADR 0001 phase 6 — backup format v2, merge engine, SyncTransport (b7854ac)
- ADR 0001 phase 6 — backup format v2, merge engine, SyncTransport (0219258)

### Fixed

- don't abort release installer staging when tarball is absent (cbcd70e)
- don't abort desktop installer staging when tarball is absent (d9ba2b9)
- repair AndroidSyncTransport SAF calls broken in CI (659d4eb)

## [1.8.1] - 2026-08-08

### Fixed

- bundle java.sql in jlink runtime for the deb package (b71c307)

## [1.8.0] - 2026-08-08

### Added

- ADR 0001 phase 5 — :app-desktop, first runnable desktop build (4f2f1af)

### Fixed

- desktop CI packaging steps and a Windows-only BlobStore race (9b3c8f4)

## [1.7.1] - 2026-08-08

No user-facing changes.

## [1.7.0] - 2026-08-08

### Added

- ADR 0001 phase 3 — :ui Compose Multiplatform module (4207ba9)

## [1.6.1] - 2026-08-08

### Fixed

- reminder navigation crash on app launch (d5bf9ce)

## [1.6.0] - 2026-08-08

### Added

- UUIDv7 ids, SQLDelight storage, desktop phase 2 (6571acd)

## [1.5.0] - 2026-08-08

### Added

- attachment storage backend, no UI yet (417d148)

### Fixed

- drop invalid attachments/ excludes from backup rules (4199032)

## [1.4.1] - 2026-08-08

No user-facing changes.

## [1.4.0] - 2026-08-08

### Added

- include settings in backup files (9bb2395)

## [1.3.3] - 2026-08-08

### Fixed

- backup data loss with android:allowBackup=true (13fe630)

## [1.3.2] - 2026-08-07

### Fixed

- let subtasks actually save, and show them in lists (f2e3ae0)

## [1.3.1] - 2026-08-07

No user-facing changes.

## [1.3.0] - 2026-08-07

### Added

- make storage a port and move the repository into :core (7826392)

## [1.2.5] - 2026-08-07

No user-facing changes.

## [1.2.4] - 2026-08-07

No user-facing changes.

## [1.2.3] - 2026-08-07

### Fixed

- make automatic-backup file selection recoverable (137c690)

## [1.2.2] - 2026-08-07

No user-facing changes.

## [1.2.1] - 2026-08-07

### Fixed

- keep subtask input and actions reachable when keyboard opens (9a5b39f)

## [1.2.0] - 2026-08-07

### Added

- show app version, record counts and database size (044b95d)

## [1.1.3] - 2026-08-07

### Fixed

- read the fingerprint as the last field, not after the first colon (4cef7fa)
- pin the debug signing key, so a build can update the last one (1c953d7)

## [1.1.2] - 2026-08-07

### Fixed

- link occurrences, so a repeating task is listed once (a04a349)

## [1.1.1] - 2026-08-07

### Fixed

- complete a task once, so a repeat cannot duplicate (fa42592)
- drop the stray brace that closed CadenceViewModel early (66d666b)
- remove duplicate plural string definitions (bc65c5f)

## [1.1.0] - 2026-08-06

### Added

- add string resources for project management and undo functionality (85e26b9)
- enhance search and task display with better subtask context (37ac9b5)
- add project management dialogs and menus (c8218e3)
- add undo functionality for task and project deletions with snackbar (602ba0b)
- add input validation and error handling for subtasks and projects (51b5854)
- add indexes and foreign key constraints for performance and data integrity (aa2f7ea)
- add subtasks (ac6a3ac)

### Fixed

- update ProjectsScreen to use editProject and resolve color conflicts (a251e52)

## [1.0.0] - 2026-08-05

### Added

- parse nth weekdays and spelled-out numbers (50773d9)
- export and import all data as JSON (4e17e85)
