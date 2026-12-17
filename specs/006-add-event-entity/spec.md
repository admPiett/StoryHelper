# Feature Specification: Add Event Entity

**Feature Branch**: `006-add-event-entity`  
**Created**: 2026-04-17  
**Status**: Draft  
**Input**: User description: "handle event type - add a new type called event. It is very similar to location but with a slightly different structure. An event consists of a name, description, date and type. Event types inclue the following: War, Battle, Birth, Death, Beginning, Ending, Misc. An event can contain multiple events and itself be contained by multiple other events. An event can be tied to a chapter, book, and/or series."

## Clarifications

### Session 2026-04-17

- Q: Should series, book, and chapter associations on an event be validated for cross-hierarchy consistency (e.g., must a chapter association also require the event to be linked to that chapter's book and series)? → A: Yes — enforce strict hierarchy consistency: a chapter link requires the event to also be linked to that chapter's parent book and that book's parent series; a book link requires the event to be linked to that book's parent series.
- Q: Should event date be a single point-in-time date, or should events support a duration with start and end dates? → A: Required start date plus optional end date — point-in-time events use start date only; duration events (e.g., War, Battle) can additionally specify an end date; end date must be equal to or later than start date when present.
- Q: What is the default ordering for event lists? → A: Sort by start date ascending (chronological timeline order).
- Q: When a parent event is deleted, what happens to its contained child events? → A: Child events become independent orphans — only the containment links are removed, not the child events themselves (default consistent with location behavior).

### Session 2026-12-16

- Revised scope: "An event is associated with a series/book/chapter (it can be associated with all three). It can also be associated with characters, locations and other events. It can be related to other events by relationships like: Causes, Caused By, Part Of, Parent Of, etc."
- Q: How should event-to-event relationship types work? → A: A fixed list of paired types, each shown with its opposite on the other event: Causes / Caused by, Part of / Parent of, Precedes / Follows, plus the symmetric Related to. Loops are refused for the directed types. This replaces the plain "contains" relationship (Part of / Parent of covers it).
- Q: Should an event's link to a character or location record a role? → A: No, a plain link.
- Implementation decision: an event's series/book/chapter/character/location links are saved together with the event (create/update) rather than through per-link endpoints, so the hierarchy rule is checked against the full set in one step.

### Session 2026-12-17

- Revised: "For events, start and end dates are not required. Events should be able to be ordered (before, after, at same time as)." Both dates are now optional (supersedes the 2026-04-17 "required start date" answer).
- Ordering relationships: Before / After (replacing Precedes / Follows) and the symmetric At the same time as. Together with the dates they decide the timeline order (supersedes the 2026-04-17 "sort by start date" answer).
- Decision: ordering relationships must agree with the dates and with each other. Refused: a Before/After loop, a later date ordered before an earlier one (directly or through undated events), Before between events that are at the same time, and At the same time as between dated events whose date ranges don't overlap. Changing an event's dates is refused on the same grounds.
- Decision: an event with only an end date is placed by that date. Events at the same time take one place in the order, counted from their earliest start; an undated event borrows the latest date before it (or the earliest after it); events with nothing to place them go last.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Create and Manage Events (Priority: P1)

As a writer, I want to create, edit, view, and delete events so I can track key timeline moments across my story world.

**Why this priority**: Event CRUD is the foundation for all other event behavior. Without this, containment and associations have no usable value.

**Independent Test**: Create an event with required fields, edit its details, view it in event lists and detail view, and delete it while confirming the event is removed from normal views.

**Acceptance Scenarios**:

1. **Given** a user is on the event management screen, **When** they create an event with a valid name, date, and allowed type, **Then** the new event is saved and appears in the list and detail view.
2. **Given** an existing event, **When** a user updates its name, description, date, or type, **Then** the updated values are shown in list and detail views.
3. **Given** an existing event, **When** a user deletes it, **Then** the event is no longer returned in active event lists.

---

### User Story 2 - Relate Events to Each Other (Priority: P2)

*(Revised 2026-12-16; previously "Manage Event Containment".)*

As a writer, I want to record how events relate (what caused what, what is part of what, what came first) so I can follow cause and effect and nested arcs through my story.

**Why this priority**: Relationships give the timeline structure once events exist.

**Independent Test**: Relate two events from either side, check that each event shows the relationship with the right label, and confirm self-relationships, duplicates and loops are refused.

**Acceptance Scenarios**:

1. **Given** two existing events, **When** a user records that A causes B, **Then** A shows "Causes B" and B shows "Caused by A".
2. **Given** two existing events, **When** a user records the relationship from either side (e.g. "B is caused by A"), **Then** the result is the same as recording it from the other side.
3. **Given** an event, **When** a user relates it to itself, **Then** the action is refused with a clear message.
4. **Given** a chain A causes B causes C, **When** a user records that C causes A, **Then** the action is refused because it would create a loop.
5. **Given** an existing relationship, **When** a user records it again, **Then** the action is refused as a duplicate.

---

### User Story 3 - Associate Events to Story Context (Priority: P3)

As a writer, I want to tie events to series, books, and chapters so event timelines can be filtered and reviewed in the right narrative context.

**Why this priority**: Context associations improve discoverability and organization but depend on core event creation and containment behavior.

**Independent Test**: Associate an event to a series, book, and chapter, verify those links in event detail, and confirm scoped event views only show events linked to the selected context.

**Acceptance Scenarios**:

1. **Given** an existing event and valid series/book/chapter records, **When** a user adds associations, **Then** those associations appear on the event detail screen.
2. **Given** associated events, **When** a user views events in a specific series, book, or chapter context, **Then** only matching associated events are shown for that context.
3. **Given** an event associated to one or more contexts, **When** a user removes one association, **Then** only that association is removed and other event data remains intact.

### Edge Cases

- What happens when a user tries to create or update an event with an unsupported type value?
- What happens when a user submits a blank event name or an invalid/missing event date?
- How does the system behave when containment removal is requested for a relationship that does not exist?
- What happens when a user attempts to associate an event to a non-existent series, book, or chapter?
- What happens to containment and context associations when a parent event is deleted?

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001** *(revised)*: System MUST allow users to create events with name, optional description, optional start date, optional end date, and type.
- **FR-002**: System MUST allow users to view event lists and individual event details.
- **FR-003**: System MUST allow users to update event name, description, start date, end date, and type.
- **FR-004**: System MUST allow users to delete events and exclude deleted events from active lists.
- **FR-005**: System MUST restrict event type values to: War, Battle, Birth, Death, Beginning, Ending, Misc.
- **FR-006**: System MUST validate that event name is not blank.
- **FR-007** *(revised)*: System MUST store event dates as valid calendar date values when given; when both are provided, the end date MUST be equal to or later than the start date.
- **FR-008** *(revised)*: System MUST allow relationships between events of these kinds, each paired with its opposite: Before / After, Causes / Caused by, Part of / Parent of; plus At the same time as and Related to, which read the same from both sides.
- **FR-009** *(revised)*: System MUST store each relationship once and show it from both events with the matching label, whichever side it was recorded from.
- **FR-010** *(revised)*: System MUST reject relationships between an event and itself, and duplicates of an existing relationship.
- **FR-011** *(revised)*: System MUST reject a Causes or Part of relationship that would create a loop of that kind, and any Before/After or At the same time as relationship, or date change, that would contradict the timeline (see Session 2026-12-17).
- **FR-012** *(revised)*: System MUST support removing a relationship without deleting either event.
- **FR-013**: System MUST allow an event to be associated to zero or more series.
- **FR-014**: System MUST allow an event to be associated to zero or more books.
- **FR-015**: System MUST allow an event to be associated to zero or more chapters.
- **FR-016**: System MUST validate that referenced series, books, and chapters exist before creating associations. When associating an event to a chapter, the system MUST also verify the event is associated to that chapter's parent book and that book's parent series; when associating an event to a book, the system MUST also verify the event is associated to that book's parent series.
- **FR-017**: System MUST support scoped event listing by series, book, and chapter association context.
- **FR-018**: System MUST include direct parent events, direct child events, and context associations in event detail responses.
- **FR-019**: System MUST remove event containment links and event context associations when an event is deleted.
- **FR-020**: System MUST keep timestamps for event creation and last update.
- **FR-021** *(revised)*: System MUST return event lists in timeline order: following Before/After and At the same time as relationships, otherwise by date, with undated and unplaced events last.
- **FR-022** *(added 2026-12-16)*: System MUST allow an event to be linked to zero or more characters and zero or more locations, without a role.
- **FR-023** *(added 2026-12-16)*: System MUST support listing events by character and by location, and combining these with the series/book/chapter, type and search filters.
- **FR-024** *(added 2026-12-16)*: System MUST remove an event's relationships when the event is deleted, leaving the related events in place.

### Key Entities *(include if feature involves data)*

- **Event**: Represents a story occurrence with attributes name, optional description, optional start and end dates, type, lifecycle status, and audit timestamps.
- **EventRelationship** *(replaces EventContainment)*: A typed relationship between two events, stored once in its forward direction (Before, At the same time as, Causes, Part of, Related to), with rules forbidding self-links, duplicates and loops.
- **EventCharacterAssociation**, **EventLocationAssociation**: Links between an event and a character or a location.
- **EventSeriesAssociation**: Represents a link between an event and a series context.
- **EventBookAssociation**: Represents a link between an event and a book context.
- **EventChapterAssociation**: Represents a link between an event and a chapter context.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 95% of users can create a valid event in under 60 seconds during usability validation.
- **SC-002**: 100% of self-containment and cycle-forming containment attempts are rejected in acceptance testing.
- **SC-003**: 95% of event list/filter actions return expected results for global and scoped views in under 2 seconds.
- **SC-004**: 100% of deleted events are absent from active event lists while unrelated events remain visible.
- **SC-005**: At least 90% of users can correctly associate an event to a chapter, book, or series on first attempt.

## Assumptions

- Existing series, book, and chapter data models and APIs are available for event association validation.
- Events have an optional start date and an optional end date, both as user-entered calendar dates without time-of-day precision. End date must be ≥ start date when both are present.
- Event containment behavior follows the same high-level relationship management model used for locations.
- Global event views include unassociated events, while scoped views show only events associated to the selected context.
