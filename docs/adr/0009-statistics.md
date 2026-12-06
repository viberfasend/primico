---
title: "ADR 0009 — Statistics are derived from the tasks you still have, never stored"
sidebar:
  label: "0009 · Statistics"
  order: 9
---
**Status:** accepted · **Date:** 2026-12-06 · **Supersedes nothing.** Part of epic
[#251](https://github.com/viberfasend/primico/issues/251).

## Context

Primico can tell you what to do next. It cannot show you **what you've done**: where your
attention went, whether it went to what mattered, and when you actually get things done. The
epic adds a Statistics page and one calm, opt-in game mechanic, a weekly goal weighted by
importance.

What the data can say decides what the page may claim. Every finished row keeps its
`completedAt`, and every occurrence of a recurring task is its own row
(`CadenceRepository.setCompleted`), so a history of completions can be reconstructed from the
tasks alone. Three things cannot be: reopening a task clears `completedAt`, a deleted task is a
tombstone, and nothing records a reschedule, an original due date or time spent.

The model lives in `:core` at `domain/stats/` (`TaskStatsCalculator`, `TaskStats`), next to
`domain/reminder/`, because it depends on nothing but the domain model. `:ui` reaches it through
one extension, `CadenceUiState.statistics`, which hands over the live project and tag ids.

## Decisions

### 1. Stats are derived, never stored

`TaskStatsCalculator.compute` is a pure function of the task list, a `StatsWindow` (today, zone,
first day of week) and the live project and tag ids. Nothing it returns is written anywhere: no
table, no column, no sync, no backup field. Two devices showing the same synced tasks show the
same figures, and there is no second copy to drift.

### 2. Only completed tasks you still have count

A completion is a task with `completedAt != null` and `deletedAt == null`. A reopened task and a
deleted one leave no trace, and the page says *completed tasks you still have* rather than
pretending otherwise. Recording a completion log to fill the gap would be a new synced table
whose only job is to remember what the user chose to undo.

The day of a completion is `completedAt` in the device's zone. A completion dated after today,
which a skewed clock on the other device can produce, is dropped rather than counted into a
bucket that has not happened yet.

### 3. Subtasks are excluded

Finishing a parent stamps every open step with the same instant. Counting steps would reward one
tick with N completions, and make a long checklist look like a productive day. The parent speaks
for its steps, as it does in the Inbox and project lists.

### 4. Every occurrence of a recurring task counts, and the full list is read

Recurrence is a chain of rows (ADR 0008, decision 1). The calculator reads `state.tasks`, never
`rootTasks()` or `withoutSupersededOccurrences`: those fold a chain into one row, which is right
for a container list and wrong for "how often did I do this".

### 5. Links are repaired, not trusted

A task whose `projectId` names no live project counts under the Inbox, the same repair
`BackupCodec` and project deletion apply. A tag id no live tag answers to is dropped (ADR 0004),
and a task with two tags counts once under each. Buckets sort by count, then id, so the order is
stable from one emission to the next.

### 6. Points are weights, not a score

P1 = 4, P2 = 3, P3 = 2, P4 = 1 (`TaskStatsCalculator.pointsFor`). They exist to feed the weekly
goal ring, so finishing one P1 counts for as much as four trivial things: "importance first",
made visible. There is no running total, level or karma. Priority is the task's *current* one,
since no priority history is recorded.

### 7. Weeks follow the locale

Weeks start on `WeekFields.of(locale).firstDayOfWeek`, the same rule as the month grid (ADR
0008, decision 2). The current, partial week is included. "The last 30 days" is `today - 29 …
today`.

## Consequences

- **No schema, wire or backup change.** The model reads columns that already exist.
- **The figures can go down.** Reopening or deleting a completed task removes it from every
  chart. The page says what it counts, so this reads as honest rather than broken.
- **One new package**, `:core`'s `domain/stats/`, unit-tested on the JVM against plain `Task`
  values in `TaskStatsCalculatorTest`.
- **The weekly goal is a per-device setting** (`CadenceSettings.weeklyGoalEnabled`,
  `weeklyGoalPoints`), off by default, like theme and reminders. The points it measures come from
  synced tasks, so both devices show the same progress towards their own goals.

## Alternatives rejected

- **A completion log table.** Rejected in decision 2. It would remember completions the user
  reopened or deleted, add a synced table with its own tombstones, and buy back only history the
  user chose to undo.
- **Counting subtasks.** Rejected in decision 3. One tick on a parent would count as many
  completions as it had open steps.
- **Backlog, inbox-zero and reschedule stats.** There is no data for them: no open-count history,
  no reschedule record, no original due date. They wait until something records it, rather than
  being estimated from today's state and presented as a trend.
- **A score, levels or streaks.** The research behind the epic finds streaks valued over the
  activity and abandoned once broken. Points stay weights towards an opt-in weekly goal with no
  failure state.
