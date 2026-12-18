# Feature Specification: Relationships Over Time

**Feature Branch**: `011-timed-relationships`  
**Created**: 2026-12-18  
**Status**: Done (phases 1–3)  
**Input**: User description: "I want to allow relationships between entities to exist only for some period of time. For example, a character might live at a location but then move to another location. Here is the tricky part - I want to be able to define that time period in multiple different ways. I want to be able to set the dates directly on the relationship itself, either relative or absolute timing. I also want to be able to have it be determinded my the date of another entity - for example an event or a chapter."

## Clarifications

### Session 2026-12-18

- Q: Which relationships can have a period? → A: Links between kinds (lives at, owns, takes part in…), character relationships, and location containment.
- Q: Can the same two things be related more than once, for different periods? → A: Yes. Bilbo can live at Bag End, then at Rivendell, then at Bag End again.
- Q: When a period's start or end is tied to an event or chapter, how precise is it? → A: The start or the end of that event or chapter, plus an optional offset in days: "3 days after the end of chapter 12".
- Q: What uses the periods first? → A: Each relationship shows its period, and element pages get an "as of" picker that shows their relationships as they stood on a chosen day.
- Decision: "relative" and "absolute" dates are the two forms from feature 008. A day number ("day 12") and a calendar date ("3 Solmath 1418") are two ways of writing the same stored day, as for events.

## Summary

A relationship can have a **period**: a start and an end, each optional. Without a period, a relationship is true for the whole story, as it is today. Each end of a period, its **bound**, is one of:

| Bound | Example | Stored as |
|---|---|---|
| Open | "from the start of the story", "to the end of the story" | nothing |
| A day | "from day 12", "until 3 Solmath 1418" | a day number on a series' timeline |
| An event | "from the end of the Battle of Five Armies", "until 2 days before the start of the Council" | the event, which end of it, and an offset in days |
| A chapter | "from the start of chapter 3", "until 1 day after the end of 'Flight to the Ford'" | the chapter, which end of it, and an offset in days |

A bound tied to an event or chapter **follows it**: when the event or chapter moves, so does the relationship's period.

## How periods work

### Days and timelines

- Days are counted on one series' timeline, as in feature 008. A period has a **timeline series**, and all its bounds are on it.
  - A period between elements that share exactly one series uses that series. When they share several, the writer chooses; when they share none, the period can't have bounds that are days, events or chapters.
  - An event bound needs an event whose days are on the period's timeline (or an undated event linked to that series). A chapter bound needs a chapter in that series.
- Day bounds are renumbered with the rest of the series when its day 0 moves, as chapters and events are, so their calendar dates don't change.

### Resolving a bound

A bound **resolves** to a day:

- A day bound is its day.
- An event or chapter bound is that event's or chapter's start or end day, plus the offset. An event or chapter with only one day uses it for both ends. One with no days yet leaves the bound **unresolved**: the period shows "from the end of the Council (no date yet)" and is treated as unknown.

Both bounds are inclusive: a relationship from day 10 to day 20 is true on days 10 and 20. "Moved from Bag End to Rivendell on day 10" can be written as one period ending on day 10 and the next starting on day 10.

### Rules

- When both bounds resolve, the end can't be before the start (400). If an event or chapter later moves so that it is, the period is kept and shown with a warning: "Ends before it starts".
- Several relationships between the same two things are allowed, with the same or different roles. Overlaps are allowed; nothing checks that a character has only one home at a time.
- When an event or chapter that a bound follows is deleted, the bound keeps the day it resolved to and becomes a day bound. If it had no day, the bound becomes open, and the relationship's notes get a line saying which event or chapter it followed. This applies however the chapter goes: deleting the chapter, its book or its series.
- Location containment still refuses cycles, whatever the periods.

## What changes for each kind of relationship

### Links between kinds (`element_links`)

- A link gets its own id, and the pair is no longer unique.
- Endpoints address a link by its id:
  - `GET /api/elements/{id}/links` returns each link with its id and its period (bounds, as stored and as resolved).
  - `POST /api/elements/{id}/links` creates a link: `{ otherId, role, notes, period }`.
  - `PUT /api/element-links/{linkId}` and `DELETE /api/element-links/{linkId}` change or remove one.
  - `PUT` and `DELETE` on `/api/elements/{id}/links/{otherId}` are removed.
- In the Links sections, a pair linked several times shows each link as its own row, ordered by when it starts. Each row has a period editor.

### Character relationships

- They already have ids and can already repeat. They get a period on the series' timeline (both characters are in the same series).
- The relationship manager shows and edits each relationship's period.

### Location containment

- A containment gets a period, and the parent and child pair is no longer unique.
- A location's detail lists its parents and children with their periods.

## The period editor

- Two rows, **From** and **Until**, each with a choice: *Start of story* / *End of story* (open), *Day*, *Event* or *Chapter*.
  - *Day* uses the existing day input: a day number, or a date when the series has a calendar.
  - *Event* and *Chapter* pick one from the timeline series, choose *start* or *end*, and take an optional offset in days, written as "3 days after" or "2 days before".
- Under the editor, the period reads as a sentence with resolved days: "From the end of the Battle of Five Armies (day 41) until 3 days after the end of chapter 12 (day 97)".
- When the timeline must be chosen, a series picker comes first.

## "As of" on element pages

- Every character, location, event and object page gets an **As of** picker: *All time* (the default, as today), a day, an event or a chapter. An event or chapter means its start day.
- With a day chosen, the page's links, relationships and containment show:
  - those true on that day;
  - those with no period, which are always true;
  - those that can't be placed under **Can't tell**: an unresolved bound, or a period on another series' timeline;
  - a count of those hidden because they aren't true then, with a way to show them.
- The choice is kept in the page's address (`?asOf=day:12`, `?asOf=chapter:30`, `?asOf=event:41`), so it can be shared and survives a reload.
- For an element in several series, the picker also chooses the series whose timeline the day is on.

## Storage

- A `relationship_periods` table holds periods: `timeline_series_id` and, for each bound, its type (`DAY`, `EVENT`, `CHAPTER`), day, event or chapter id, edge (`START` or `END`) and offset.
- `element_links`, `character_relationships` and `location_containment` each get an optional `period_id`. A relationship without one is true for the whole story.
- Event and chapter ids in bounds are foreign keys. The services that delete events, chapters, books and series turn the bounds that follow them into day or open bounds first, as described under Rules.
- Resolving is done in the backend, so every response that returns a period also returns its resolved days.

## Phases

### Phase 1: periods on links between kinds (done)

- The `relationship_periods` table, bounds, resolving, renumbering and the deletion rules.
- `element_links` gets ids and repeats, and the new link endpoints.
- The period editor and period sentences in the Links sections.
- Events and objects made from a character's or location's list still link to it, with no period.

As built:

- A period row points at its link (`relationship_periods.element_link_id`, deleted with the link) rather than the link pointing at it, so deleting a link or an element can't leave periods behind. Phase 2 adds the same kind of column for character relationships and location containment.
- Endpoints keep the element in the path: `POST /api/elements/{id}/links`, and `PUT` and `DELETE` on `/api/elements/{id}/links/{linkId}`, each returning the element's links. A link id that isn't one of the element's links answers 404.
- Each link in the list has `sharedSeriesIds`, the series both ends are in, so the editor knows the timelines it can offer.
- A bound sent without an edge follows the start for a period's start and the end for its end. An event or chapter with one day uses it for both ends.
- An undated event in exactly one series already has that series as its timeline (feature 008), so it can be followed there. An undated event in several series can be followed on any of them.
- A bound whose event or chapter disappears without being frozen (which shouldn't happen) reads as open.
- Links are listed by kind, role, name, and then by when each starts.

### Phase 2: character relationships and location containment (done)

- Periods on both, repeats in containment, and the editor in the relationship manager and the location containment pane.

As built:

- `relationship_periods` gets `character_relationship_id` and `location_containment_id`, like `element_link_id`, and a check that each period belongs to exactly one relationship (`V4__relationship_and_containment_periods.sql`). `location_containment` loses its unique parent and child pair.
- Character relationships: `POST /api/characters/{id}/relationships` takes an optional `period`, and `PUT /api/characters/relationships/{id}` changes a relationship's type and period (`{ relationshipType, period }`), returning the source character. Each relationship has its `period` and `sharedSeriesIds`, and they're listed by the other character's name, then type, then when each starts.
- Containment: `POST /api/locations/{id}/contained/{childId}` takes an optional body `{ period }`. `PUT` and `DELETE` on `/api/locations/containment/{containmentId}` change or remove one containment. `DELETE /api/locations/{id}/contained/{childId}` stays and removes every containment of the pair. A location's parents and contained locations each have `containmentId`, `period` and `sharedSeriesIds`, listed by name, then when each starts.
- Character relationships and containment have no notes, so when an event or chapter their bound follows is deleted before it had a day, the bound just becomes open.
- The period sentence, warning, **Set when** button and editor are one component, `PeriodLine`, shared by links, relationships and containment. The containment pane offers locations already inside, since a pair can repeat.

### Phase 3: "as of" on element pages (done)

- The As of picker, the filtering and the Can't tell group, and the page address.

As built:

- It's all in the frontend: periods already come with their resolved days and timeline, so `statusAsOf` and `splitAsOf` (in `lib/periods.ts`) sort each list into true then, can't tell and not true then. An end that hasn't resolved can't be placed, unless the other end already rules the day out.
- The address keeps `asOf` as described, plus `asOfSeries` for an element in several series; anything that can't be read means all time. The picker writes the address in place (no new history entry for every keystroke).
- An event or chapter is looked up among the timeline's events and chapters, the same lists the period editor offers (up to 100 events). One with no date yet, or not on that timeline, shows everything and says why.
- A character's page now lists its relationships, read-only, with their periods, so As of has them to filter; they're still changed in Manage Relationships, which always shows them all. Event-to-event relationships (before, after, causes) have no periods and aren't filtered.
- `AsOfSection` puts the picker above the sections it filters on each page; `AsOfList` shows a list's three groups.

## Requirements

- **FR-001**: Links between kinds, character relationships and location containment can each have a period with an optional start and an optional end.
- **FR-002**: Each bound is open, a day, or the start or end of an event or chapter plus an offset in days.
- **FR-003**: A day can be entered and shown as a day number or, when the series has a calendar, as a date.
- **FR-004**: A bound tied to an event or chapter follows it when it moves.
- **FR-005**: All of a period's bounds are on one series' timeline.
- **FR-006**: The same two things can be related several times, with different periods.
- **FR-007**: A period whose bounds resolve can't end before it starts when saved.
- **FR-008**: Deleting an event or chapter that bounds follow keeps their resolved days.
- **FR-009**: Day bounds keep their calendar dates when the series is renumbered.
- **FR-010**: An element page can show its relationships as of a chosen day, event or chapter.

## Not in Scope

- Periods on an element's place in a series, book or chapter, and on event relationships (before, after, same time), which are already about time.
- Bounds tied to a book, or to another relationship's period ("until he moves to Rivendell").
- Checks that periods don't overlap, such as one home at a time.
- Chapter pages showing what's true on their days. "As of a chapter" on element pages covers this first.
- Times of day.
