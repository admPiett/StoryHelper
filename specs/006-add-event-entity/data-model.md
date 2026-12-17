# Data Model: Add Event Entity

**Date**: 2026-04-17, revised 2026-12-16 (typed relationships replace containment; character and location links added)
**Branch**: `006-add-event-entity`
**Phase**: Phase 1 - Design (as implemented)

DDL lives in `backend/src/main/resources/schema.sql` (H2) and `backend/src/main/resources/postgres/schema.sql` (Postgres). The two differ only in dialect: `BIGINT AUTO_INCREMENT` / `CLOB` / `TRIM` versus `BIGSERIAL` / `TEXT` / `BTRIM`.

---

## Entities

### Event (`events`)

| Column | Type | Nullable | Constraints |
|--------|------|----------|-------------|
| `id` | BIGSERIAL | No | Primary key |
| `name` | VARCHAR(255) | No | `TRIM(name) <> ''` |
| `description` | TEXT | Yes | |
| `start_date` | DATE | Yes | |
| `end_date` | DATE | Yes | `end_date IS NULL OR end_date >= start_date` |
| `type` | VARCHAR(50) | No | IN ('War','Battle','Birth','Death','Beginning','Ending','Misc') |
| `is_deleted` | BOOLEAN | No | DEFAULT FALSE |
| `deleted_at` | TIMESTAMP | Yes | Set on soft delete |
| `created_at` | TIMESTAMP | No | DEFAULT CURRENT_TIMESTAMP |
| `updated_at` | TIMESTAMP | No | DEFAULT CURRENT_TIMESTAMP |

**Indexes**: `(is_deleted, start_date, id)`; `(type)`.

---

### EventRelationship (`event_relationships`)

Replaces `EventContainment`. Each relationship is stored **once, in its forward direction**; the opposite is derived when it is read from the other event.

| Column | Type | Nullable | Constraints |
|--------|------|----------|-------------|
| `id` | BIGSERIAL | No | Primary key |
| `source_event_id` | BIGINT | No | FK → events(id) ON DELETE CASCADE |
| `target_event_id` | BIGINT | No | FK → events(id) ON DELETE CASCADE |
| `relationship_type` | VARCHAR(20) | No | IN ('BEFORE','SAME_TIME','CAUSES','PART_OF','RELATED_TO') |
| `created_at` | TIMESTAMP | No | DEFAULT CURRENT_TIMESTAMP |

**Constraints**: `UNIQUE (source_event_id, target_event_id, relationship_type)`; `CHECK (source_event_id <> target_event_id)`.

**Indexes**: `(source_event_id, relationship_type)` for loop detection; `(target_event_id)`.

#### Relationship kinds (as seen from one event)

| Kind (API) | Label | Stored as |
|------------|-------|-----------|
| `BEFORE` | Before | this → other, `BEFORE` |
| `AFTER` | After | other → this, `BEFORE` |
| `SAME_TIME_AS` | At the same time as | lower id → higher id, `SAME_TIME` (symmetric) |
| `CAUSES` | Causes | this → other, `CAUSES` |
| `CAUSED_BY` | Caused by | other → this, `CAUSES` |
| `PART_OF` | Part of | this → other, `PART_OF` |
| `PARENT_OF` | Parent of | other → this, `PART_OF` |
| `RELATED_TO` | Related to | lower id → higher id, `RELATED_TO` (symmetric) |

**Application-enforced**: no loops within `CAUSES` or `PART_OF`. Adding source → target is refused when target already reaches source along the same type (depth-first search in `EventRelationshipService`). Loops are checked per type, so "A causes B" and "B part of A" can coexist.

#### Timeline (`BEFORE`, `SAME_TIME` and dates)

`Timeline` (service package) builds the order of all active events from their dates and their `BEFORE` / `SAME_TIME` relationships:

1. Events at the same time are grouped (union–find) and take one place. Two dated events may only be at the same time if their ranges overlap; a group counts from its earliest start. An event's date is its start date, or its end date when only that is set.
2. `BEFORE` links the groups. Refused: a loop, `BEFORE` inside a group, and any chain that puts a later date before an earlier one, even through undated events.
3. The order is a topological sort with ties broken by date, then lowest id. An undated group borrows the latest date before it, or failing that the earliest date after it; groups with no date to go by come last. Within a group, dated members come first.

Adding a `BEFORE`/`SAME_TIME` relationship or changing an event's dates rebuilds the timeline with the change in place and refuses it (400) if it reports a conflict.

---

### Link tables

Five tables share one shape: `(event_id, <target>_id, created_at)`, with a composite primary key and `ON DELETE CASCADE` on both foreign keys. They are read and written through one repository, `EventLinkRepository`, keyed by the `EventLink` enum.

| Table | Target column | References | Rule |
|-------|---------------|------------|------|
| `event_series` | `series_id` | series(id) | |
| `event_books` | `book_id` | books(id) | The book's series must also be linked |
| `event_chapters` | `chapter_id` | chapters(id) | The chapter's book must also be linked (and so its series) |
| `event_characters` | `character_id` | characters(id) | |
| `event_locations` | `location_id` | locations(id) | Location must not be deleted |

Each table has an index on its target column for scoped listing.

---

## Key Queries

Event lists are filtered in SQL by `EventQueryRepository`, which returns the matching ids. Every filter is optional and they combine:

```sql
SELECT e.id FROM events e
WHERE e.is_deleted = FALSE
  AND e.id IN (SELECT event_id FROM event_books WHERE book_id = :bookId)            -- per link filter
  AND e.type = :type
  AND (LOWER(e.name) LIKE :search OR LOWER(COALESCE(e.description, '')) LIKE :search)
```

The service then orders them by the timeline of *all* events (an undated event may be placed through events outside the filter), pages the result in memory and loads only that page's rows.

A page's links are loaded with one query per link table (`WHERE event_id IN (:pageEventIds)`), not one per event.

---

## Validation Rules

| Rule | Enforced by | Error |
|------|-------------|-------|
| Name not blank | DTO validation, service, DB check | 400 |
| Type in allowed set | Service, DB check | 400 |
| End date ≥ start date (when both set) | Service, DB check | 400 |
| Linked records exist | Service | 400 |
| Book needs its series linked; chapter needs its book linked | Service | 400 |
| No relationship to itself | Service, DB check | 400 |
| No duplicate relationship | Service, DB unique key | 409 |
| No loop of Causes or Part of | Service (DFS) | 400 |
| Before/After, At the same time as and dates agree | Service (`Timeline`) | 400 |

All errors return `{ "message": "…" }`.

---

## State Transitions

```
Created → Active → Soft-deleted
```

On soft delete, the event's link rows and relationship rows are deleted, and `is_deleted`/`deleted_at` are set. Related events stay as they are. Deleted events are excluded from lists, detail and relationship targets.
