---
title: "ADR 0010 — A gift list is a project kind; recipients are sections; Find online is deep links only"
sidebar:
  label: "0010 · Gift lists"
  order: 10
---
**Status:** accepted · **Date:** 2026-12-07 · **Supersedes nothing.** Part of epic
[#261](https://github.com/viberfasend/primico/issues/261); the kind is
[#262](https://github.com/viberfasend/primico/issues/262), Find online
[#263](https://github.com/viberfasend/primico/issues/263).

## Context

People already keep gift ideas in Primico — a project called *Weihnachten 2026*, a task per idea.
What the app does not know is that this project is different: its tasks are things to buy, its
headings are the people they are for, and the next step for every idea is "where is it cheapest?".
The epic lets a project say so, and gives each idea a **Find online** action that opens
price-comparison and deal searches (idealo, Geizhals, billiger.de, mydealz, Amazon, Google
Shopping) in the browser.

Three questions decide the shape: how a project says it is a gift list, where the recipient lives,
and how far "find online" goes. The answers must not break the published contracts — the backup
file and the sync wire — or an older install reading either.

## Decisions

### 1. The kind is a real column on the project

`Project.kind: ProjectKind` (`STANDARD`, `GIFTS`), stored as `projectRow.kind` (schema 7, `6.sqm`),
synced as `projects.kind` (`neon/migrations/0004_project_kind.sql`) and written to the backup file
as an optional `kind` key without a `version` bump. The user marks the project explicitly in the
project editor (Standard | Gift list).

It is stored by enum *name*, and every reader — `toProject`, `BackupCodec`, `RemoteRecords` — goes
through `ProjectKind.fromName`, which reads anything it does not recognise as `STANDARD`. A later
kind therefore degrades to an ordinary project on an older install instead of failing a merge, a
pull page or an import. For the same reason the Postgres column is plain `text` with no check.

A subproject has its own kind; nesting does not inherit it. A gift list nested under *Family* is
a gift list, and *Decorations* nested under a gift list need not be one.

Because `SyncJson.encodeDefaults` is on, every new client sends `kind`. The migration has to land
on the server **before** such a client ships, exactly as `0003` did for reminders; an old client
omits the column and the upsert leaves the stored value alone.

### 2. The recipient is a section, one per person

A gift list uses one section per person ("Anna", "Max"). Sections already sync, back up, reorder,
take drops and group the list, so there is no new task column and no new table. The UI only
changes its words in a gift list — "Section (person)" in the row menu, the picker and the section
dialog, a person icon, and an empty-list hint suggesting one section per person.

### 3. Find online is deep links only

The app opens a plain search URL — the idea's title, percent-encoded — in the user's browser.
It never fetches a price or a result page, nothing leaves the device until the user picks a site,
and no link carries an affiliate tag. This is the only option that fits an open-source,
no-analytics client, and the research behind it (2026-12-07):

- idealo's only API is for merchants. Geizhals, Amazon (PA-API 5 → Creators API) and eBay Browse
  all need partner or affiliate credentials, which cannot be embedded in a client whose source is
  public.
- mydealz/Pepper has no API, its `robots.txt` disallows `/search`, and its keyword RSS needs a
  login. Scraping it would be both fragile and against the site's stated wishes.

The site catalogue, its URL templates and the per-device settings for which sites appear are
[#263](https://github.com/viberfasend/primico/issues/263)'s.

## Consequences

- Schema 7, a Neon migration and a wire field — for one enum — is the most expensive part of the
  feature, and it is paid once: a future kind is a new enum constant, not a new column.
- `CadenceUiState.isGiftList(projectId)` is the single gate every gift-only surface reads.
- Two devices changing the kind concurrently resolve last-writer-wins over the project row, like
  any other project field.
- "Bought" is "done": the header's *N of M bought* counts the project's own completed root tasks.
  There is no separate "bought" state, no budget and no price field.

## Alternatives rejected

- **Infer the kind from the name or a tag** (`@gifts`, "Geschenke"). Fragile across languages,
  and a tag describes tasks, not the project that holds them.
- **A per-device setting listing gift projects.** It would not travel to the other device, and
  the phone and the desktop would disagree about the same list.
- **A `recipient` column on the task.** A second grouping beside sections, which already do this
  job, and one more field in the wire and the file.
- **Fetching prices or results.** Needs credentials an open client cannot hold, scrapes sites
  that ask not to be scraped, and sends the user's gift ideas somewhere without them asking.
- **Affiliate tags on the links.** Income from people's shopping, which the app's no-analytics
  stance rules out.
