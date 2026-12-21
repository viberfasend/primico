---
title: "ADR 0012 — A shopping list is a project kind; sections flex between categories and stores; article search is deep links only"
sidebar:
  label: "0012 · Shopping lists"
  order: 12
---
**Status:** accepted · **Date:** 2026-12-21 · **Supersedes nothing.** Tracked in
[#279](https://github.com/viberfasend/primico/issues/279).

## Context

People already keep shopping lists in Primico — a project called *Groceries*, a task per item.
They want two ways to file those items: by category (*Food*, *Household*, *Drugstore*) or by
store (*REWE*, *dm*). They also want to look up an item's current offers without leaving the app
for every search.

ADR 0010 already paid for a `Project.kind` column whose readers tolerate unknown values. A new
kind must reuse that contract rather than add another schema migration. The grouping and search
questions must likewise preserve local-first use, backup, sync and the no-analytics stance.

## Decisions

### 1. `SHOPPING` is another value of the existing project kind

`ProjectKind.SHOPPING` travels through the existing `projectRow.kind`, `projects.kind` and
optional backup `kind` fields. There is no schema, backup-version, sync-wire or Neon migration.
Every reader continues through `ProjectKind.fromName`, so an older install reads the unknown value
as `STANDARD` instead of failing.

`CadenceUiState.isShoppingList(projectId)` gates shopping-only surfaces. A subproject has its own
kind. Completing a root task means the item was purchased; `shoppingProgress` counts the same
root-task done/total shape as gift progress, not subtasks or subprojects.

### 2. Sections flex between categories and stores; tags supply the other view

A shopping list has no stored grouping-mode field. Its sections can mean either categories or
stores, and the UI uses the neutral wording **category or store**:

- Category-first: sections *Food*, *Household*, *Drugstore*; tags `@REWE`, `@dm` add the store.
- Store-first: sections *REWE*, *dm*; tags `@Food`, `@Household` add the category.

A task has one section and any number of tags, so both arrangements already sync, back up, reorder
and accept drops. A stored mode would add a column and still would not give both views at once.

### 3. Article search opens plain deep links and fetches nothing

The first catalog contains kaufda, REWE, Kaufland, Lidl, dm and Rossmann. The query is the task
title without a leading quantity (`shoppingSearchQuery`: *2x Milch* and *500 g Mehl* search for
*Milch* and *Mehl*; *Vollmilch 1,5 %* stays whole), and the card shows it before the tap. A tap opens the site's public search page in the browser; Primico never fetches a
result, price or product record and adds no affiliate or tracking parameter. The initial catalog
is fixed rather than a new per-device setting.

Research on 2026-12-21 found no suitable official public product API for this open client.
Third-party scrapers exist, but they add cost, fragile anti-bot dependencies and site-term issues
without improving the local-first list itself.

| Site | Public URL shape | Scope and limitation found in research |
|---|---|---|
| kaufda | `https://www.kaufda.de/search?query={q}` | Current brochure offers, regionalised by the site. A query with no matching offer can land on kaufda's assistant page instead of a result list. The `/Angebote/{slug}` pages were rejected: they are a fixed, case-sensitive set of category pages, and most titles (`milch`, `Käse`, `Haferflocken-zart`) 404 there. |
| REWE | `https://shop.rewe.de/productList?search={q}` | Online delivery/pickup assortment; postcode, market and delivery area affect results. |
| Kaufland | `https://filiale.kaufland.de/suche.html?q={q}` | Online marketplace search, not a complete local-store grocery catalogue. |
| Lidl | `https://www.lidl.de/de/search?query={q}` | Lidl online-shop search, not the full local grocery assortment. |
| dm | `https://www.dm.de/search?query={q}&searchType=product` | Product search; the site lets the user choose a market for availability. |
| Rossmann | `https://www.rossmann.de/de/suche?text={q}` | Online assortment; market availability is chosen on the site. |

Every site takes the query as a UTF-8, percent-encoded parameter with `%20` for spaces. Tests pin
the encoding and the quantity rule, and reject tracking parameters.

REWE, Kaufland and Rossmann refused automated page reading during research; their public URL shapes were
confirmed from indexed public search URLs. Actual results always belong to the user's browser
session and selected market.

## Consequences

- A future project kind remains an enum constant, not a migration. Older readers degrade it to a
  standard project as they already do for newer kinds.
- Users can choose category-first or store-first per list by naming sections, and can still use
  tags for the complementary view. The app does not enforce either vocabulary.
- Search links can change or disappear when shops redesign their sites. The catalog is isolated in
  `ShoppingSearchSites.kt` so a template can be updated without touching the UI.
- kaufda cannot guarantee a result for every exact product title. The card shows the query before
  the tap; the how-to recommends a shorter generic term when nothing is found.
- No live price, availability, barcode or basket integration is implied. Those need a separate
  decision about official APIs, credentials, network privacy and terms of use.

## Alternatives rejected

- **A `category` and `store` column on every task.** Two new published fields and migrations for
  groupings that sections and tags already provide.
- **A required category-versus-store mode on the project.** More state to sync and edit, while
  preventing the useful complementary tag view.
- **Scraping kaufda or shop pages.** Fragile, potentially against site wishes, and unnecessary for
  a link the user explicitly asks to open.
- **Embedding third-party scraper credentials.** An open-source local-first client cannot hold
  paid partner credentials safely, and the app has no analytics or affiliate relationship.
- **Silent price fetching.** It would send item titles somewhere without an explicit tap and could
  make a local list depend on regional sessions and anti-bot responses.
