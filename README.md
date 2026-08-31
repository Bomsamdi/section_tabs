# section_tabs

A tab bar bound to the sections of a `LazyColumn`. Scroll the list and the tab
follows; tap a tab and the list goes there.

```kotlin
val tabs = rememberSectionTabsState()

Column {
    SectionTabRow(tabs)

    LazyColumn(state = tabs.listState) {
        tabs.sectionedItems(this) {
            section("Starters") {
                item { Header("Starters") }
                items(starters) { Dish(it) }
            }
            section("Mains") { ... }
            aside { item { Footer() } }
        }
    }
}
```

## Why

Compose gives you `TabRow` and it gives you `LazyColumn`, and they know nothing
about each other — `Tabs.kt` in Material3 contains no reference to a list or a
scroll position, and `stickyHeader` pins a header without telling anyone which
section it belongs to. Everything in between is left to the app, and it is
fiddlier than it looks:

- **Which section is the scroll "in"?** Not the first visible item — that flips
  the tab as a section's first pixel appears, which is twitchy. A trigger line a
  third of the way down the viewport flips it once the section has arrived.
- **Content padding moves that line.** A list padded by the status bar reports
  `viewportStartOffset = -546`, so a trigger measured from zero lands 546 pixels
  too low — more than an item, which puts the tab two sections ahead of what is
  on screen. This library got that wrong first and the test suite now pins it.
- **The two halves fight.** Tapping a far tab starts a scroll that passes through
  every section on the way, and a naive `derivedStateOf` walks the tab bar
  through all of them before landing. It looks broken. So a tap holds the tab it
  asked for until its scroll finishes.
- **The end of the list has no room left.** Scrolled to the bottom, the last
  section's items can be nowhere near the trigger line, so the tab springs back
  to the previous section. The bottom always belongs to the last section.

## The decision is a pure function

`SectionResolver.activeSection` takes ranges, visible items and a viewport, and
returns a section. No `LazyListState`, no composition, no clock — so the awkward
cases are tested rather than eyeballed: a section taller than the screen, a gap
between items, an item belonging to no section, the very top, the very bottom,
and content padding.

```kotlin
SectionResolver.activeSection(
    sections = listOf(SectionRange(0, 4), SectionRange(4, 7)),
    visible = listOf(VisibleItem(index = 3, offset = -100, size = 300)),
    viewportStart = -546,   // negative with content padding
    viewportEnd = 2446,
    triggerFraction = 0.33f,
    atEnd = false,
)
```

## Ranges are counted, not declared

`sectionedItems` wraps the `LazyListScope` and counts what each section declares,
so nothing has to be kept in sync by hand. Adding a row to a section cannot
desynchronise the tabs — which is the failure mode of every API that asks the
caller for item counts.

`aside { }` is for items that belong to no section: a footer, a legal notice. The
resolver knows they are nobody's, and does not pick a tab for them.

## The state

```kotlin
tabs.listState        // give this to your LazyColumn
tabs.titles           // in declaration order
tabs.activeSection    // -1 until the list has laid out
tabs.requestSection(2)          // from onClick
tabs.scrollToSection(2)         // from a coroutine
```

`activeSection` is a `derivedStateOf`, so whatever reads it recomposes only when
the answer changes — not on every scroll frame.

`SectionTabRow` is a one-line Material3 tab bar for the common case, and
entirely optional: the two properties above are all you need for your own.

## What it will not do

- **Only vertical lists.** `LazyRow` would work the same way, and does not have
  the problem: horizontal section navigation is not a thing anyone asks for.
- **No nesting.** Sections are flat. Sections inside sections need a different
  resolver and a different tab bar, and nobody has asked.
- **It does not pin your headers.** Use `stickyHeader` inside a section if you
  want that; the two are independent.

## The demo

`:demo` is a restaurant menu — the case this exists for.

```sh
./gradlew :demo:installDebug
./gradlew :tabs:testDebugUnitTest
```

## License

MIT.
