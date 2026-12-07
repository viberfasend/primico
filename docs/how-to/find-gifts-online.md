---
title: Keep a gift list and find gifts online
description: Turn a project into a gift list, file ideas by person, and open price-comparison and deal searches for an idea in the browser.
sidebar:
  order: 9
---

A **gift list** is a project marked as one — *Weihnachten 2026*, *Birthdays*. Every task in it is
a gift idea, every section is a person, and every idea offers **Find online**: buttons that open
a price-comparison, deal or shop search for that idea in your browser
([#261](https://github.com/viberfasend/primico/issues/261)).

## Prerequisites

- A project whose kind is **Gift list**. You choose the kind in the project editor; the picker and
  the stored kind arrive with [#262](https://github.com/viberfasend/primico/issues/262). Everything
  below shows only in a gift list, and an ordinary project looks exactly as it always did.

## File ideas by person

Add one section per person (*Max*, *Oma*) and file each idea under the person it is for. A
section already syncs and is already in the backup file, so a gift list needs no new field for
the recipient.

## Search for an idea

1. Open the idea. Below the attachments, the **Find online** card shows what will be searched
   for — *Searches for “Lego Technic”* — and a chip per site, grouped as **Price comparison** and
   **Deals & shops**.
2. Tap a site. Its search page opens in your browser.

On the desktop the same sites are in the row's right-click menu under **Find online**, and in the
command palette (`Ctrl`/`Cmd`+`K`) as **Find online: idealo** and so on, for the task that is open
or under the keyboard cursor.

The search words are the title **without a trailing recipient**: *Lego Technic für Max* searches
for *Lego Technic*, because a shop knows nothing about Max. A recipient is `für`/`fuer` (or `for`)
followed by one or two capitalised words at the very end of the title. A lower-case word after it
is left alone, so *Case for iPhone 15* stays whole. If the guess is wrong, edit the title — the
card always shows the query before you tap. The words come from
[`QuickAddLexicon.giftFor`](../../core/src/jvmShared/kotlin/de/andi1984/cadence/domain/parse/QuickAddLexicon.kt),
so a new language adds them there.

:::note
Primico never fetches a price or a result. It opens the site's own search URL in the browser,
nothing leaves the device until you tap, and **no affiliate or tracking parameter** is added.
None of these sites offers an API an open-source app could use without embedding partner
credentials, so plain links are the whole design.
:::

## Choose which sites appear

Settings → **Gift search** has a chip per site. The choice is per device and is not synced.

Until you tap a chip, the app shows the defaults for its language:

| App language | Sites on by default |
|---|---|
| German | idealo, Geizhals, billiger.de, mydealz, Amazon.de, Google Shopping (`google.de`) |
| Any other | idealo UK, Skinflint, hotukdeals, Amazon.co.uk, Google Shopping (`google.com`) |

CHECK24 and eBay are in the catalog but off by default. **Use the defaults for my language** puts
the setting back to "defaults", so a later language switch picks the new language's sites. With
every chip off, the card says so and points back here.

The catalog — ids, groups and URL templates — is
[`GiftSearchSites`](../../ui/src/jvmShared/kotlin/de/andi1984/cadence/ui/gifts/GiftSearchSites.kt),
and the setting is `giftSearchSites` in the [per-device settings](../reference/configuration.md#per-device-settings).

## Check it worked

Tap a chip on an idea called *Kaffee & Tee für Oma*: the browser opens the site's search for
*Kaffee & Tee*, and the address bar shows the query percent-encoded (`Kaffee%20%26%20Tee`) with
nothing else appended. On a device with no browser the app shows *No browser found* instead.
