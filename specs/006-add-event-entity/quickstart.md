# Quick Start Guide: Event Entity Implementation

**Date**: 2026-04-17  
**Branch**: `006-add-event-entity`  
**Status**: Planning complete — ready for implementation

---

## 1. Feature Overview

Implement an Event entity for StoryHelper. Events represent story timeline occurrences:

- Fields: name (required), optional description, required start date, optional end date, type (War / Battle / Birth / Death / Beginning / Ending / Misc)
- Many-to-many self-referencing containment (acyclic graph, no self-links)
- Associations to series, books, and chapters with strict hierarchy enforcement
- Context-aware scoped listing; global view includes unassociated events

**Three user stories** (implement in order):
1. **P1 – CRUD**: Create, list, view, edit, delete events
2. **P2 – Containment**: Manage parent/child containment with cycle preflight
3. **P3 – Associations**: Link events to series, books, and chapters with hierarchy validation

---

## 2. Running the Project

### Backend

```bash
cd backend
mvn spring-boot:run
# API at http://localhost:8080/api
```

### Frontend

```bash
cd frontend
npm install
npm run dev
# UI at http://localhost:5173
```

---

## 3. Schema Changes Required

Add to both `backend/src/main/resources/schema.sql` (H2) and `backend/src/main/resources/postgres/schema.sql` (PostgreSQL):

```sql
CREATE TABLE IF NOT EXISTS events (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(255) NOT NULL,
    description TEXT,
    start_date  DATE NOT NULL,
    end_date    DATE,
    type        VARCHAR(50) NOT NULL,
    is_deleted  BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_at  TIMESTAMP,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_event_name_not_blank CHECK (BTRIM(name) <> ''),
    CONSTRAINT ck_event_type CHECK (type IN ('War','Battle','Birth','Death','Beginning','Ending','Misc')),
    CONSTRAINT ck_event_date_range CHECK (end_date IS NULL OR end_date >= start_date)
);

CREATE TABLE IF NOT EXISTS event_containment (
    id               BIGSERIAL PRIMARY KEY,
    parent_event_id  BIGINT NOT NULL,
    child_event_id   BIGINT NOT NULL,
    created_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_ec_parent FOREIGN KEY (parent_event_id) REFERENCES events(id) ON DELETE CASCADE,
    CONSTRAINT fk_ec_child  FOREIGN KEY (child_event_id)  REFERENCES events(id) ON DELETE CASCADE,
    CONSTRAINT uk_event_containment UNIQUE (parent_event_id, child_event_id),
    CONSTRAINT ck_event_no_self_contain CHECK (parent_event_id <> child_event_id)
);

CREATE TABLE IF NOT EXISTS event_series (
    id         BIGSERIAL PRIMARY KEY,
    event_id   BIGINT NOT NULL,
    series_id  BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_es_event  FOREIGN KEY (event_id)  REFERENCES events(id) ON DELETE CASCADE,
    CONSTRAINT fk_es_series FOREIGN KEY (series_id) REFERENCES series(id) ON DELETE CASCADE,
    CONSTRAINT uk_event_series UNIQUE (event_id, series_id)
);

CREATE TABLE IF NOT EXISTS event_books (
    id         BIGSERIAL PRIMARY KEY,
    event_id   BIGINT NOT NULL,
    book_id    BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_eb_event FOREIGN KEY (event_id) REFERENCES events(id) ON DELETE CASCADE,
    CONSTRAINT fk_eb_book  FOREIGN KEY (book_id)  REFERENCES books(id) ON DELETE CASCADE,
    CONSTRAINT uk_event_books UNIQUE (event_id, book_id)
);

CREATE TABLE IF NOT EXISTS event_chapters (
    id          BIGSERIAL PRIMARY KEY,
    event_id    BIGINT NOT NULL,
    chapter_id  BIGINT NOT NULL,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_ech_event   FOREIGN KEY (event_id)   REFERENCES events(id)   ON DELETE CASCADE,
    CONSTRAINT fk_ech_chapter FOREIGN KEY (chapter_id) REFERENCES chapters(id) ON DELETE CASCADE,
    CONSTRAINT uk_event_chapters UNIQUE (event_id, chapter_id)
);

-- Indexes
CREATE INDEX IF NOT EXISTS idx_events_deleted    ON events(is_deleted);
CREATE INDEX IF NOT EXISTS idx_events_type       ON events(type);
CREATE INDEX IF NOT EXISTS idx_events_start_date ON events(start_date);
CREATE INDEX IF NOT EXISTS idx_event_containment_parent  ON event_containment(parent_event_id);
CREATE INDEX IF NOT EXISTS idx_event_containment_child   ON event_containment(child_event_id);
CREATE INDEX IF NOT EXISTS idx_event_series_event        ON event_series(event_id);
CREATE INDEX IF NOT EXISTS idx_event_series_series       ON event_series(series_id);
CREATE INDEX IF NOT EXISTS idx_event_books_event         ON event_books(event_id);
CREATE INDEX IF NOT EXISTS idx_event_books_book          ON event_books(book_id);
CREATE INDEX IF NOT EXISTS idx_event_chapters_event      ON event_chapters(event_id);
CREATE INDEX IF NOT EXISTS idx_event_chapters_chapter    ON event_chapters(chapter_id);
```

---

## 4. Key Implementation Patterns to Follow

All backend and frontend patterns for this feature mirror the Location feature (feature 005). Before implementing any layer, read the corresponding Location file for the exact structure to replicate.

| What to build | Mirror from |
|---|---|
| `Event.java`, `EventContainment.java` | `Location.java`, `LocationContainment.java` |
| `EventRepository.java` | `LocationRepository.java` |
| `EventContainmentService.java` | `LocationContainmentService.java` |
| `EventAssociationValidator.java` | `LocationAssociationValidator.java` + add chapter tier |
| `EventService.java` | `LocationService.java` + add chapter association methods |
| `EventController.java` | `LocationController.java` + add chapter endpoints |
| `EventPage.tsx` | `LocationPage.tsx` |
| `EventForm.tsx` | `LocationForm.tsx` + replace type select, add date pickers |
| `EventCard.tsx` | `LocationCard.tsx` + replace type badge with date range |
| `EventDetailView.tsx` | `LocationDetailView.tsx` |
| `EventContainmentManager.tsx` | `LocationContainmentManager.tsx` (identical structure) |
| `EventContextPicker.tsx` | `LocationSeriesBookPicker.tsx` + add chapter section |

---

## 5. Validation Checklist Before Each Phase

### After Schema Changes
- [ ] Backend compiles: `mvn -q -DskipTests compile`

### After US1 (CRUD)
- [ ] Create event with start date only → success
- [ ] Create event with start + end date → success
- [ ] Create event with end date < start date → 400 error
- [ ] Create event with blank name → 400 error
- [ ] Create event with invalid type → 400 error
- [ ] Delete event → no longer in active list
- [ ] Frontend build passes: `npm run build`

### After US2 (Containment)
- [ ] Add containment A→B → shows in both detail views
- [ ] Try to add B→A when A→B exists → cycle rejected
- [ ] Self-link attempt → rejected
- [ ] Remove containment → B still exists as orphan

### After US3 (Associations)
- [ ] Add series → succeeds
- [ ] Add book without series association → 400 error
- [ ] Add chapter without book/series → 400 error
- [ ] Remove one association → other associations intact
- [ ] Scoped /events?chapterId=X shows only chapter-associated events

---

## 6. Regression Results

_To be recorded after implementation:_

- Backend compile: `mvn -q -DskipTests compile` — PENDING
- Backend tests: `mvn test` — PENDING
- Frontend build: `npm run build` — PENDING
- Frontend tests: `npm run test` — PENDING
