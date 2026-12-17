# API Contract: Event Endpoints

**Date**: 2026-04-17, revised 2026-12-16 (as implemented)
**Branch**: `006-add-event-entity`
**Base URL**: `/api/events`

All errors return `{ "message": "<reason>" }` with the status shown.

---

### GET /api/events

Active events in timeline order: Before/After and At the same time as relationships first, then date, then id; undated events with nothing to place them come last. See `data-model.md`, "Timeline".

| Param | Type | Description |
|-------|------|-------------|
| `page` | int | 0-based, default 0 |
| `size` | int | Default 20, max 100 |
| `seriesId`, `bookId`, `chapterId`, `characterId`, `locationId` | long | Only events linked to this record |
| `type` | string | One of the event types |
| `search` | string | Case-insensitive match on name or description |

All filters are optional and combine. **Response**: `200` — `PaginatedResponse<EventResponse>`.

---

### GET /api/events/{id}

**Response**: `200` — `EventDetailResponse`. **Errors**: `404` if missing or deleted.

---

### POST /api/events

**Body**: `EventRequest`, including the link lists. **Response**: `201` — `EventDetailResponse`.

**Errors** (`400`): blank name, end date before start date, unknown type, a linked record that doesn't exist, a book whose series isn't linked, a chapter whose book isn't linked.

---

### PUT /api/events/{id}

**Body**: `EventRequest`. The link lists **replace** the event's current links. **Response**: `200` — `EventDetailResponse`.

**Errors**: `404`, plus the `400`s above.

---

### DELETE /api/events/{id}

Soft delete. Removes the event's links and relationships; related events are kept. **Response**: `204`. **Errors**: `404`.

---

### POST /api/events/{id}/relationships

Relate this event to another. The kind is read from this event's side: `{ "kind": "CAUSED_BY", "targetEventId": 2 }` means event 2 causes this event.

**Body**: `EventRelationshipRequest`. **Response**: `201` — this event's `EventDetailResponse`.

**Errors**: `404` if either event is missing; `400` for a relationship to itself or one that would create a loop (`That would create a loop of "Causes" relationships`); `409` if it already exists.

---

### DELETE /api/events/relationships/{relationshipId}

**Response**: `204`. **Errors**: `404`.

---

## Removed from the 2026-04-17 draft

- `GET/POST/DELETE /api/events/{id}/contained…` and `GET /api/events/{id}/would-create-cycle`: replaced by typed relationships. Part of / Parent of covers containment, and loops are reported when a relationship is added.
- `POST/DELETE /api/events/{id}/series|books|chapters/{…}`: links are saved with the event via POST/PUT, so the hierarchy rule is checked against the full set at once.
