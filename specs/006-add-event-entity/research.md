# Research Findings: Add Event Entity

**Date**: 2026-04-17  
**Branch**: `006-add-event-entity`  
**Phase**: Phase 0 - Research & Unknowns Resolution

## Overview

All design unknowns resolved via clarification questions (spec session 2026-04-17) and by direct analogy with the Location feature (feature 005), which is structurally identical. All decisions below record what was chosen, why, and what alternatives were considered.

---

## R1: Cycle Detection Algorithm for Acyclic Containment Graph

### Decision

Reuse the **Depth-First Search (DFS)** approach from `LocationContainmentService` as `EventContainmentService`.

### Rationale

- DFS is O(V+E) with early exit on cycle detection; adequate for story-scale event graphs.
- Already validated in production for Location. No additional research needed.
- Self-link guard is a base case: `parentId == childId`.

### Implementation

- `EventContainmentService.validateLink(parentId, childId)`: self-link check first, then existing-link check, then DFS cycle check.
- `EventContainmentService.wouldCreateCycle(parentId, childId)`: returns boolean for preflight API endpoint (client-side feedback before save).
- Recurses via `EventContainmentRepository.findByParentEventId()` with a `visited` set to guard infinite loops.

### Related Requirements

FR-010, FR-011, FR-012.

---

## R2: Date Model — Start Date + Optional End Date

### Decision

Store two separate fields: required `start_date` (`DATE`), optional `end_date` (`DATE`). Validate `end_date >= start_date` when both are present.

### Rationale

- Selected via clarification Q2. Point-in-time events (Birth, Death) use only `start_date`; duration events (War, Battle) optionally record `end_date`.
- `DATE` type (not `TIMESTAMP`) is appropriate: spec confirmed no time-of-day precision required.
- Separate columns enable SQL range queries and index-based sorting by `start_date`.

### Alternatives Considered

- Single `date` column: Cannot represent durations.
- Single `date` + separate `duration` integer: Unintuitive for writer UX.
- Mandatory `end_date`: Too strict for point-in-time events.

### Implementation

- Schema: `start_date DATE NOT NULL`, `end_date DATE` (nullable).
- Validation in `EventService`: reject if `end_date < start_date`.
- Frontend: two date pickers; end date picker only activates after start date is set; shows validation error if end < start.

### Related Requirements

FR-001, FR-003, FR-007.

---

## R3: Default Sort Order — Start Date Ascending

### Decision

Sort all event list queries by `start_date ASC` by default.

### Rationale

- Selected via clarification Q3. Chronological order is the natural reading order for a story timeline.
- Consistent with how chapter `order_number` ASC and book `order_number` ASC are used elsewhere in the project.
- Secondary sort by `id ASC` breaks ties for events sharing the same start date.

### Implementation

- All repository list queries use `ORDER BY start_date ASC, id ASC`.
- Frontend list renders in received order with no client-side re-sort.

### Related Requirements

FR-021, FR-002.

---

## R4: Association Hierarchy Enforcement — Chapter → Book → Series

### Decision

Enforce strict hierarchy consistency in `EventAssociationValidator`:
- Adding a **chapter association** requires the event to already be associated with that chapter's parent book and that book's parent series.
- Adding a **book association** requires the event to already be associated with that book's parent series.
- **Series associations** have no upward constraint.

### Rationale

- Selected via clarification Q1. Prevents cross-context inconsistencies (e.g., event tied to Chapter 3 of Book 2 without being tied to Book 2 or its series).
- Mirrors the constraint model used for `character_relationships` (same-series enforcement) but at the association level rather than DB constraint.

### Alternatives Considered

- Independent associations (no hierarchy check): Simpler, but leads to data that is misleading (chapter association with no book association).
- DB-level foreign key chain: Not expressible as a FK constraint; must be application-level.

### Implementation

- `EventAssociationValidator.validateChapterAssociation(eventId, chapterId)`:
  1. Load chapter → get `bookId`.
  2. Verify event has a book association for `bookId`.
  3. Load book → get `seriesId`.
  4. Verify event has a series association for `seriesId`.
- `EventAssociationValidator.validateBookAssociation(eventId, bookId)`:
  1. Load book → get `seriesId`.
  2. Verify event has a series association for `seriesId`.
- Returns `400 Bad Request` with message describing which ancestor association is missing.
- Frontend `EventContextPicker`: guides user to add series first, then book, then chapter using the same scroll-select-add pattern from `LocationSeriesBookPicker`.

### Related Requirements

FR-016.

---

## R5: Delete Behavior — Orphan Child Events

### Decision

When an event is deleted: remove all its containment links (as both parent and child) and all its context associations. Child events are **not** deleted — they become orphans.

### Rationale

- Selected via clarification Q4. Prevents accidental cascade loss (a "War" event being deleted should not remove individual "Battle" events).
- Consistent with Location's delete behavior.
- Delete confirmation dialog will show count of orphaned containment links for user awareness.

### Alternatives Considered

- Cascade delete child events: Too destructive; risks data loss.

### Implementation

- `EventService.deleteEvent(id)`: delete containment links (both directions) → delete all association links → soft-delete event.
- Uses same `findByParentEventId` + `findByChildEventId` pattern as Location.

### Related Requirements

FR-019.

---

## R6: Frontend Component Reuse from Location Pattern

### Decision

Derive all Event frontend components by mirroring the Location feature, with the following key differences:

| Component | Location Equivalent | Event-Specific Change |
|---|---|---|
| `EventForm.tsx` | `LocationForm.tsx` | Adds start/end date pickers; no scope defaults |
| `EventCard.tsx` | `LocationCard.tsx` | Shows date range instead of type badge |
| `EventDetailView.tsx` | `LocationDetailView.tsx` | Contains `EventContextPicker` with chapter section |
| `EventContainmentManager.tsx` | `LocationContainmentManager.tsx` | Identical structure |
| `EventContextPicker.tsx` | `LocationSeriesBookPicker.tsx` | Adds third section: Chapters; enforces hierarchy order |

### Rationale

- Location components were already validated; reusing the pattern reduces risk and accelerates delivery.
- `EventContextPicker` is the only meaningfully new component, adding the chapter association tier.

### Related Requirements

FR-002, FR-013–FR-016, FR-017, FR-018.
