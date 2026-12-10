---
title: "ADR 0011 — One navigator in :ui; route storage stays in each shell"
sidebar:
  label: "0011 · Adaptive shell"
  order: 11
---
**Status:** accepted · **Date:** 2026-12-10 · **Supersedes nothing.** Moves the navigator of
[ADR 0003, decision 7](0003-desktop-interaction-model.md#7-two-panes-are-one-navigator-at-two-widths)
into `:ui`; issue [#48](https://github.com/viberfasend/primico/issues/48).

## Context

The desktop's navigator — back stack, forward stack, the detail pane's occupant, and what a resize
does to an open detail — lived in `:app-desktop`, and the 1000dp two-pane rule in
`CadenceDesktopApp`. Android drives `androidx.navigation.compose` and could reach neither, so a
tablet and an unfolded foldable ran the phone layout. The interesting decision, what crossing the
threshold does to an open detail, is already ADR 0003's; this one records only where it lives now.

## Decisions

### 1. Navigation intent is shared, route storage is not

`ui/nav/CadenceNavigator` holds the stacks, the pane and the resize rule, and `Route` is the shared
vocabulary. The desktop drives it **whole** — it has no navigation library — and its
`Navigation.kt` shrank to the binding that reports the width beside the sidebar. Android drives it
**pane-only**: `NavHost` keeps every destination, the system back gesture and the state it
restores, and the navigator is the source of truth for the detail pane and nothing else
(`openInPane`, `closePane`, `paneOwnsBack`, `onHostedWidthChanged`). Back closes the pane first
on both — on Android through a `BackHandler` enabled exactly while the pane holds something — and
the NavHost answers otherwise. `CadenceNavigatorTest` pins that split, so the two can never
disagree about what "back" means. It is the split the app already uses for `SettingsStore` and the
platform ports: the rule is shared, the machine is not.

### 2. One threshold: the expanded width class, 840dp

`WindowWidthClass` in `:ui` classifies the width the two panes would share — beside the sidebar on
the desktop, the window on Android — with Material's breakpoints, and `Expanded` (840dp and up)
draws list and detail. Both shells ask it; neither holds a number. This lowers the desktop's old
1000dp, which was measured against nothing in particular: at 840dp the list keeps 42% (~350dp) and
the detail ~490dp, each about a phone's width, which is what the screens were designed for. The
width is measured from the layout, not read from `androidx.window`, so `:ui` takes no
Android-only dependency; hinge postures (`WindowLayoutInfo`) are deliberately out of scope. The
bottom bar and the FAB stay on a tablet.

## Consequences

- The navigator's state survives an Activity being recreated (`CadenceNavigator.Saver`), because a
  rotated tablet is precisely the resize the pane rule exists for.
- A detail the app was *started* on — a reminder, a widget row — has nothing beneath it in the
  NavHost and stays a destination when the window widens, rather than leaving an empty list.
- The calendar's day agenda (#148), a saved view's results (#149) and a web build get a second pane
  from here instead of each inventing one.

## Alternatives rejected

- **Replace `NavHost` on Android with the navigator.** It would also own the system back gesture,
  predictive back and saved state — a rewrite of what works, for no user-visible gain.
- **Keep two thresholds**, 1000dp on the desktop and the Material class on Android. Two numbers
  for one rule is exactly the drift #48 exists to stop.
- **A navigation rail on tablets.** A second layout to keep for a bottom bar that still fits.
