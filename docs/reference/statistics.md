---
title: Statistics
description: What each chart on the Statistics screen counts, over which window, and what it deliberately leaves out.
sidebar:
  order: 11
---

The Statistics screen shows **completed tasks you still have**. Every number is derived on the
device from the task list already there, each time the screen is opened: nothing is recorded for
it, nothing extra syncs, and there is no analytics. The decision and its limits are
[ADR 0009](../adr/0009-statistics.md); the epic is
https://github.com/viberfasend/primico/issues/251.

Where to find it: the **Statistics** row on the Projects screen on Android, next to Tags; the
**Statistics** row in the desktop sidebar under Calendar, the command palette, or Primary +
`Shift` + `S` ([Keyboard and mouse](keyboard-shortcuts.md#navigation)).

## What counts as a completion

One rule feeds every chart. It lives in `TaskStatsCalculator`
([`domain/stats/`](../../core/src/jvmShared/kotlin/de/andi1984/cadence/domain/stats/)).

| Rule | Why |
|---|---|
| A task with `completedAt` set and no `deletedAt` | Reopening a task clears `completedAt`, and a deleted task is a tombstone — neither can be counted |
| Top-level tasks only — `parentId` is null | Finishing a parent stamps its open steps with the same instant; counting them would turn one tick into many |
| The day is `completedAt` in the device's time zone | A task finished at 00:30 belongs to the day it was finished on, wherever you are |
| A completion dated after today is ignored | A skewed clock on another device must not fill a future bucket |
| Each finished occurrence of a recurring task counts once | Occurrences are separate rows ([Data model](data-model.md)) |
| The priority is the task's **current** one | No priority history is recorded |

"Last 30 days" means today and the 29 days before it. A week starts on the first day of the week
for the app's language — Monday in German, Sunday in US English — and the current, partial week is
included.

## The cards

Top to bottom on a phone. From 720dp of content width (the desktop at its usual size) the cards
sit in two columns: the goal and the importance mix on the left, rhythm and where it went on the
right.

| Card | Window | What it shows |
|---|---|---|
| Weekly goal | this week | Points earned against your goal, as a ring, and how many tasks were finished. Only shown when the goal is switched on (below). |
| Importance mix | the last 8 weeks, oldest first | One stacked bar per week: P1 at the bottom, then P2, P3, P4. The legend spells out P1…P4, and the line underneath gives this week's counts and the priority most weeks were mostly made of. |
| Rhythm | the last 30 days | Completions per weekday, starting on the language's first day. The strongest day is drawn in the primary colour, the others in its lighter container. |
| Where it went | the last 30 days | Projects: the top five, then **Other** for the rest. A task in a deleted project, or in none, counts under **Inbox**. Tags: the top five. A task with two tags counts once under each, so tags have no Other row; a deleted tag is dropped. |

With no completions in either window the screen shows "Nothing to count yet" instead of empty
charts.

## The weekly goal

Off by default, and per device — it lives in the device's settings, not in the synced data
([Configuration](configuration.md)). The points it counts come from the synced tasks, so two
devices with the same goal show the same ring.

| Priority | Points |
|---|---|
| P1 | 4 |
| P2 | 3 |
| P3 | 2 |
| P4 | 1 |

The goal is set in Settings → Goals, from 1 to 500 points a week (20 by default). Below the goal
the ring is partly filled; at or past it the ring is full and says "Goal reached. Nicely done."
There is no failure state, no reset and no notification.

## Accessibility

- Priority is never colour alone: the importance mix carries a P1…P4 legend.
- Every chart is one element for a screen reader, announcing the same sentence printed under it
  ("Most done on Tuesday: 9."). Each row of Where it went announces its name and count.
- Axis labels shrink to fit rather than wrap, and the type scales with the system font size.

## What is not counted

There is no reschedule history, no original due date and no time spent in the data, so no chart
claims any of them: no on-time rate, no backlog trend, no inbox-zero streak. A completion that was
reopened, or a task that was deleted, is gone from every chart.
