---
title: Manage shopping lists and find items online
description: Group purchases by category or store, then open kaufda and online-shop searches for an item in the browser.
sidebar:
  order: 10
---

A **shopping list** is a project whose kind is **Shopping list**. Every task is an item to buy;
checking it off marks it as purchased. Sections can group the items by category **or** by store,
and tags can add the other view ([ADR 0012](../adr/0012-shopping-lists.md)).

## Choose category-first or store-first

Create or edit a project and choose **Shopping list** as its kind. Then use one of these
arrangements:

| Arrangement | Sections | Tags on the items |
|---|---|---|
| Category-first | *Food*, *Household*, *Drugstore* | `@REWE`, `@dm` |
| Store-first | *REWE*, *dm* | `@Food`, `@Household` |

Add sections from the project's menu and file items under them. Add tags from the item's detail
screen or the desktop row menu. There is no separate mode to switch: the section names decide which
arrangement a list uses, and both arrangements use the existing sync and backup format.

## Search for an item

1. Open an item in a shopping list.
2. Below **Attachments**, **Find items online** shows what will be searched for: the title without
   a leading quantity, so *2x Milch* searches for *Milch*.
3. Tap a site. Its search page opens in your browser.

On the desktop, the same sites are in the item's right-click menu under **Find items online**, and
in the command palette (`Ctrl`/`Cmd`+`K`) as **Find online: …** while a shopping item is open or
selected.
The first version always shows the same catalog; a per-device site picker is not part of this
slice.

| Group | Sites |
|---|---|
| Offers & brochures | kaufda |
| Online shops | REWE, Kaufland, Lidl, dm, Rossmann |

The catalog and its URL templates live in
[`ShoppingSearchSites.kt`](../../ui/src/jvmShared/kotlin/de/andi1984/cadence/ui/shopping/ShoppingSearchSites.kt).

## Understand the shop limits

- **kaufda** searches current brochure offers, which are regional and set by kaufda. Short,
  common terms work best; a query with no matching offer can open kaufda's assistant page instead
  of a result list. Edit the item title to a shorter generic term and try again.
- **REWE** searches its delivery/pickup shop. A postcode, selected market and delivery area can
  change the results.
- **Kaufland** searches the online marketplace, not every product in a local store.
- **Lidl** searches the Lidl online shop, not the complete local grocery assortment.
- **dm** and **Rossmann** search their online assortments; choose a market on the site for local
  availability.

:::note
Primico never fetches a price or product result. Nothing leaves the device until you tap a site,
and no affiliate or tracking parameter is added. Prices, availability and the result page itself
belong to the site and your browser session.
:::

## Check it worked

For an item called *Kaffee & Tee*, REWE opens a search whose address contains
`search=Kaffee%20%26%20Tee`. For *2x Müsli*, kaufda opens
`https://www.kaufda.de/search?query=M%C3%BCsli`. On a device with no browser, Primico shows **No browser
found** instead.
