---
title: Architecture decision records
description: Every decision that shaped Primico, when it was taken, and what it cost.
sidebar:
  label: Index and template
  order: 0
---

An ADR records one decision that is **expensive to reverse** or **invisible from the code**: why
there is no join table for tags, why sync pushes rows back to the server that just sent them.
The code tells you *what*; an ADR tells you *why not the obvious alternative*.

| ADR | Decision | Status | Date |
|---|---|---|---|
| [0001](0001-desktop-app-and-multi-device-sync.md) | Kotlin Multiplatform, SQLDelight, UUIDv7 ids and a desktop app built from shared `:core` and `:ui` modules | Accepted; phases 1–5 done, the synced-folder half superseded by 0002 | 2026-08-07 |
| [0002](0002-supabase-sync.md) | Sync through a server, hub and spoke, last writer wins, tombstones; the protocol still in use | Accepted; client and realtime superseded by 0005 | 2026-08-09 |
| [0003](0003-desktop-interaction-model.md) | The desktop is pointer- and keyboard-first: sidebar, two panes, drag and drop, command palette | Accepted | 2026-08-21 |
| [0004](0004-tags.md) | A tag is identity only; which tasks wear it is a packed column on the task | Accepted | 2026-08-22 |
| [0005](0005-neon-sync.md) | The sync backend moves from Supabase to Neon (Data API + Neon Auth), realtime becomes a poll | Accepted | 2026-08-25 |
| [0006](0006-task-reminders.md) | A task carries a list of reminders with several trigger kinds, packed into one column on the task | Accepted | 2026-10-25 |
| [0007](0007-outdoor-section-weather.md) | An outdoor section on Today driven by one coarse dry/raining flag from Open-Meteo, behind an opt-in per-device setting | Accepted | 2026-11-17 |
| [0008](0008-planning-surfaces.md) | Planning surfaces: month grid, recurrence renders as existing rows never projected, first day of week from locale, day cell as drop target | Accepted | 2026-11-22 |
| [0009](0009-statistics.md) | Statistics are derived from the completed tasks you still have, never stored; subtasks excluded; points are weights, not a score | Accepted | 2026-12-06 |
| [0010](0010-gift-lists.md) | A gift list is a project kind stored as a column; the recipient is a section; Find online is deep links only, no APIs or affiliate tags | Accepted | 2026-12-07 |
| [0011](0011-adaptive-shell.md) | One navigator in `:ui` for both shells: navigation intent and the two-pane threshold are shared, route storage stays per shell | Accepted | 2026-12-10 |
| [0012](0012-shopping-lists.md) | A shopping list is another project-kind value; sections flex between categories and stores, tags add the other view, and article search is deep links only | Accepted | 2026-12-21 |

```mermaid
flowchart LR
  A1["0001<br/>KMP + desktop"] --> A2["0002<br/>server sync protocol"]
  A1 --> A3["0003<br/>desktop interaction"]
  A2 --> A4["0004<br/>tags"]
  A2 --> A5["0005<br/>Neon backend"]
  A1 -. "decision 6 superseded" .-> A2
  A2 -. "decisions 6, 12 superseded" .-> A5
  A2 --> A6["0006<br/>flexible reminders"]
  A4 --> A7["0007<br/>outdoor weather section"]
  A7 --> A8["0008<br/>planning surfaces"]
  A8 --> A9["0009<br/>statistics"]
  A2 --> A10["0010<br/>gift lists"]
  A3 --> A11["0011<br/>adaptive shell"]
  A10 --> A12["0012<br/>shopping lists"]
```

## Numbers that are already spoken for

Planning notes and issues refer to ADRs that are not written yet. Since 0005 went to the Neon
move, these take the next free numbers **when the work starts**, in the order it starts — the
number is not reserved by the plan:

- the `TaskQuery` grammar and where saved views are stored ([#149](https://github.com/viberfasend/primico/issues/149));
- end-to-end encrypted sync ([#152](https://github.com/viberfasend/primico/issues/152));
- one desktop process, and launcher actions from the dock, the app menu and the jump list
  ([plan](../plans/desktop-launcher-actions.md)).

## Writing one

Copy the template below into `docs/adr/NNNN-short-slug.md` with the next free number, and open
it in the same pull request as the first code that depends on it.

- **An accepted ADR is not rewritten.** To change a decision, write a new ADR that supersedes it,
  and add one line to the old one's status pointing forward. The status line is the only part
  of an old ADR that changes.
- **An amendment** is for a narrow exception that leaves the decision standing — see
  [ADR 0002's amendment 1](0002-supabase-sync.md#amendment-1-2026-08-23-a-home-screen-widget-counts-as-somebody-looking).
- **Number the decisions** inside it (`### 1. …`), so code comments and other ADRs can cite
  "ADR 0004, decision 3".
- Write the rejected alternatives down with the reason. That section is what stops the same
  question being reopened in a year.

```md
---
title: "ADR NNNN — The decision, as a sentence"
sidebar:
  label: "NNNN · Short label"
  order: NNNN
---
**Status:** proposed | accepted | superseded by [ADR MMMM](MMMM-slug.md)
**Date:** YYYY-MM-DD
**Supersedes:** nothing | ADR MMMM decision N

## Context

What forces the decision now, and what it must not break.

## Decisions

### 1. The first decision

What we do, and why this and not the obvious alternative.

## Consequences

What gets easier, what gets harder, what we now have to keep true.

## Alternatives rejected

- **The alternative.** Why not.
```
