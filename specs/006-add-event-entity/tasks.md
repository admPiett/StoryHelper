# Tasks: Add Event Entity

**Input**: Design documents from `/specs/006-add-event-entity/`  
**Prerequisites**: plan.md (required), spec.md (required for user stories), research.md, data-model.md, contracts/, quickstart.md

**Tests**: No dedicated test-first tasks are included because the feature specification did not explicitly request TDD. Validation is captured through quickstart and regression tasks.  
**Organization**: Tasks are grouped by user story to support independent implementation and validation.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no blocking dependency)
- **[Story]**: User story label (`US1`, `US2`, `US3`)
- All tasks include concrete file paths

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Prepare the shared schema and API surfaces that the event feature will extend.

- [x] T001 Add event, event_containment, event_series, event_books, and event_chapters DDL to `backend/src/main/resources/postgres/schema.sql`
- [x] T002 [P] Add H2-compatible event, event_containment, event_series, event_books, and event_chapters DDL to `backend/src/main/resources/schema.sql`
- [x] T003 [P] Extend shared event TypeScript interfaces and axios helpers in `frontend/src/lib/api.ts`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Establish the backend and routing foundation that all event stories require.

**CRITICAL**: No user story work should begin until this phase is complete.

- [x] T004 Create core backend event models in `backend/src/main/java/com/storyhelper/model/Event.java`, `backend/src/main/java/com/storyhelper/model/EventContainment.java`, `backend/src/main/java/com/storyhelper/model/EventSeries.java`, `backend/src/main/java/com/storyhelper/model/EventBook.java`, and `backend/src/main/java/com/storyhelper/model/EventChapter.java`
- [x] T005 [P] Create shared event request/response DTOs in `backend/src/main/java/com/storyhelper/dto/EventRequest.java`, `backend/src/main/java/com/storyhelper/dto/EventResponse.java`, `backend/src/main/java/com/storyhelper/dto/EventDetailResponse.java`, `backend/src/main/java/com/storyhelper/dto/EventContainmentResponse.java`, `backend/src/main/java/com/storyhelper/dto/EventCycleCheckResponse.java`, and `backend/src/main/java/com/storyhelper/dto/EventAssociationResponse.java`
- [x] T006 [P] Create reactive repositories for events and join tables in `backend/src/main/java/com/storyhelper/repository/EventRepository.java`, `backend/src/main/java/com/storyhelper/repository/EventContainmentRepository.java`, `backend/src/main/java/com/storyhelper/repository/EventSeriesRepository.java`, `backend/src/main/java/com/storyhelper/repository/EventBookRepository.java`, and `backend/src/main/java/com/storyhelper/repository/EventChapterRepository.java`
- [x] T007 Implement shared validation and graph helper services for containment and hierarchy checks in `backend/src/main/java/com/storyhelper/service/EventContainmentService.java` and `backend/src/main/java/com/storyhelper/service/EventAssociationValidator.java`
- [x] T008 [P] Add event-specific exception types for validation and graph failures in `backend/src/main/java/com/storyhelper/exception/EventValidationException.java` and `backend/src/main/java/com/storyhelper/exception/EventCycleException.java`
- [x] T009 Wire dedicated event routes and entry points into `frontend/src/App.tsx`, `frontend/src/pages/SeriesSelectionPage.tsx`, `frontend/src/pages/SeriesRoutePage.tsx`, and `frontend/src/pages/BookPage.tsx`

**Checkpoint**: Shared schema, repositories, validators, and route entry points are ready for story work.

---

## Phase 3: User Story 1 - Create and Manage Events (Priority: P1) 🎯 MVP

**Goal**: Users can create, list, view, edit, and delete events with date-range validation and allowed event types.

**Independent Test**: From the global event screen and a series-scoped entry point, create an event with start date only, edit it to add an end date, confirm invalid end-before-start validation, and delete it successfully.

### Implementation for User Story 1

- [x] T010 [US1] Implement core event CRUD orchestration, date validation, default sorting, and scoped listing in `backend/src/main/java/com/storyhelper/service/EventService.java`
- [x] T011 [US1] Implement event list/detail/create/update/delete endpoints in `backend/src/main/java/com/storyhelper/controller/EventController.java`
- [x] T012 [P] [US1] Build the main event management page with global and scoped list state in `frontend/src/pages/EventPage.tsx`
- [x] T013 [P] [US1] Build event create/edit/read presentation components in `frontend/src/components/EventForm.tsx`, `frontend/src/components/EventDetailView.tsx`, and `frontend/src/components/EventCard.tsx`
- [x] T014 [US1] Connect event CRUD actions, date-range error handling, and event type selection in `frontend/src/lib/api.ts` and `frontend/src/pages/EventPage.tsx`
- [x] T015 [US1] Expose dedicated event navigation from the global app shell and series/book contexts in `frontend/src/App.tsx`, `frontend/src/pages/SeriesSelectionPage.tsx`, `frontend/src/pages/SeriesRoutePage.tsx`, and `frontend/src/pages/BookPage.tsx`

**Checkpoint**: User Story 1 is functional and independently testable.

---

## Phase 4: User Story 2 - Manage Event Containment (Priority: P2)

**Goal**: Users can manage event containment relationships, see direct parent/child events, and receive immediate feedback for self-links or cycles.

**Independent Test**: Create two or more events, assign containment relationships, verify parent/child lists on the detail view, and confirm self-link and cycle attempts are blocked while deleted parent events leave child events intact.

### Implementation for User Story 2

- [x] T016 [US2] Implement containment persistence queries and direct parent/child lookups in `backend/src/main/java/com/storyhelper/repository/EventContainmentRepository.java` and `backend/src/main/java/com/storyhelper/repository/EventRepository.java`
- [x] T017 [US2] Implement containment add/remove logic, self-link rejection, cycle detection, and orphan-warning assembly in `backend/src/main/java/com/storyhelper/service/EventContainmentService.java` and `backend/src/main/java/com/storyhelper/service/EventService.java`
- [x] T018 [US2] Implement containment endpoints and detail payload enrichment in `backend/src/main/java/com/storyhelper/controller/EventController.java` and `backend/src/main/java/com/storyhelper/dto/EventDetailResponse.java`
- [x] T019 [P] [US2] Build the event containment manager with pre-flight validation and selection UX in `frontend/src/components/EventContainmentManager.tsx` and `frontend/src/lib/api.ts`
- [x] T020 [US2] Render event parent/child containment sections and delete warnings in `frontend/src/components/EventDetailView.tsx` and `frontend/src/pages/EventPage.tsx`

**Checkpoint**: User Story 2 is functional and independently testable.

---

## Phase 5: User Story 3 - Associate Events with Series, Books, and Chapters (Priority: P3)

**Goal**: Users can associate events with series, books, and chapters, see those associations on the detail screen, and work with scoped event lists that respect hierarchy rules.

**Independent Test**: Create an event, associate it with an existing series, then a book in that series, then a chapter in that book; verify all three associations are shown, confirm scoped views only show associated events, and confirm book/chapter association attempts fail until the required parent associations exist.

### Implementation for User Story 3

- [x] T021 [US3] Implement series/book/chapter association queries and scoped event retrieval in `backend/src/main/java/com/storyhelper/repository/EventSeriesRepository.java`, `backend/src/main/java/com/storyhelper/repository/EventBookRepository.java`, `backend/src/main/java/com/storyhelper/repository/EventChapterRepository.java`, and `backend/src/main/java/com/storyhelper/repository/EventRepository.java`
- [x] T022 [US3] Implement hierarchy-aware association orchestration across series/book/chapter links in `backend/src/main/java/com/storyhelper/service/EventService.java` and `backend/src/main/java/com/storyhelper/service/EventAssociationValidator.java`
- [x] T023 [US3] Implement series/book/chapter association endpoints and association-aware detail responses in `backend/src/main/java/com/storyhelper/controller/EventController.java` and `backend/src/main/java/com/storyhelper/dto/EventDetailResponse.java`
- [x] T024 [P] [US3] Build series/book/chapter association picker controls and mutation flows in `frontend/src/components/EventContextPicker.tsx` and `frontend/src/lib/api.ts`
- [x] T025 [US3] Connect series-scoped, book-scoped, and chapter-scoped event filtering to `frontend/src/pages/EventPage.tsx`, `frontend/src/pages/SeriesRoutePage.tsx`, and `frontend/src/pages/BookPage.tsx`

**Checkpoint**: User Story 3 is functional and independently testable.

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: Finalize documentation, validation, and regression coverage across all stories.

- [x] T026 [P] Update user-facing event workflow documentation in `README.md` and `CHANGELOG.md`
- [x] T027 Run quickstart validation for CRUD, containment, and association flows in `specs/006-add-event-entity/quickstart.md`
- [x] T028 [P] Run backend/frontend regression commands from `backend/pom.xml` and `frontend/package.json`, then record results in `specs/006-add-event-entity/quickstart.md`

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 (Setup)**: Starts immediately.
- **Phase 2 (Foundational)**: Depends on Phase 1 and blocks all user-story work.
- **Phase 3 (US1)**: Depends on Phase 2 and delivers the MVP event management flow.
- **Phase 4 (US2)**: Depends on Phase 2 and the shared event CRUD/detail surfaces from US1.
- **Phase 5 (US3)**: Depends on Phase 2 and integrates with the event page and detail payload established in US1.
- **Phase 6 (Polish)**: Depends on completion of the desired user stories.

### User Story Dependencies

- **US1 (P1)**: Starts after foundational work and delivers the first usable event experience.
- **US2 (P2)**: Requires stored events to exist, but remains independently testable once containment management is implemented.
- **US3 (P3)**: Reuses the event management surface from US1, but remains independently testable once context-association flows are implemented.

### Within Each User Story

- Backend orchestration before UI wiring.
- Shared detail payloads before page-level rendering.
- Validation and mutation handling before final navigation and UX polish.
- Complete each story checkpoint before moving to the next priority.

### Parallel Opportunities

- Phase 1 tasks `T002` and `T003` can run in parallel after `T001` starts.
- Phase 2 tasks `T005`, `T006`, `T008`, and `T009` can run in parallel after the schema shape is clear.
- Phase 3 tasks `T012` and `T013` can run in parallel after `T010` and `T011` define the CRUD contract.
- Phase 4 task `T019` can run in parallel with the backend containment work in `T017` and `T018` once repository queries exist.
- Phase 5 task `T024` can run in parallel with backend association work in `T022` and `T023` once repository queries exist.
- Phase 6 tasks `T026` and `T028` can run in parallel before `T027` consolidates the validation record.

---

## Parallel Example: User Story 1

```bash
Task: "T012 Build the main event management page with global and scoped list state"
Task: "T013 Build event create/edit/read presentation components"
```

## Parallel Example: User Story 2

```bash
Task: "T017 Implement containment add/remove logic, self-link rejection, cycle detection, and orphan-warning assembly"
Task: "T019 Build the event containment manager with pre-flight validation and selection UX"
```

## Parallel Example: User Story 3

```bash
Task: "T022 Implement hierarchy-aware association orchestration across series/book/chapter links"
Task: "T024 Build series/book/chapter association picker controls and mutation flows"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Phase 1: Setup.
2. Complete Phase 2: Foundational.
3. Complete Phase 3: User Story 1.
4. Validate global and series-scoped event CRUD before adding relationships.

### Incremental Delivery

1. Deliver US1 to establish the event entity, routes, CRUD APIs, and page shell.
2. Add US2 to enable containment graph management and relationship rendering.
3. Add US3 to finish series/book/chapter association flows and scoped filtering.
4. Finish with documentation updates and regression validation.

### Parallel Team Strategy

1. One developer handles backend schema, models, repositories, and services in `backend/src/main/java/com/storyhelper/`.
2. One developer handles the event page and presentational React components in `frontend/src/pages/EventPage.tsx` and `frontend/src/components/`.
3. One developer handles route entry points and shared API wiring in `frontend/src/lib/api.ts`, `frontend/src/App.tsx`, `frontend/src/pages/SeriesRoutePage.tsx`, and `frontend/src/pages/BookPage.tsx`.

---

## Notes

- Tasks stay within the existing Spring Boot controller/service/repository layout and the existing `frontend/src/lib/api.ts` axios client.
- Event lists default to timeline order (dates plus Before/After and At the same time as; revised 2026-12-17).
- Chapter associations must be added only after the required book and series associations exist.
- Validation results should be written back into `specs/006-add-event-entity/quickstart.md` as implementation completes.

---

## Implementation Notes (2026-12-16)

All tasks are complete, with these changes from the plan (see spec.md, Session 2026-12-16):

- **Containment → typed relationships.** US2 became "Relate Events to Each Other". `event_containment`, `EventContainmentService` and `EventContainmentManager` were replaced by `event_relationships`, `EventRelationshipService` and `EventRelationshipManager.tsx`. Part of / Parent of covers containment. There is no cycle-preflight endpoint; the add call reports loops.
- **Character and location links added** (`event_characters`, `event_locations`), with list filters `characterId` and `locationId`.
- **Links saved with the event.** Per-link association endpoints and `EventContextPicker.tsx` were replaced by link lists on create/update and `EventLinksPicker.tsx` in the form. The picker only offers a book under a ticked series and a chapter under a ticked book.
- **Fewer classes.** One `EventLinkRepository` (keyed by `EventLink`) serves all five link tables instead of one entity and repository each. Errors use `ResponseStatusException` rather than the planned `EventValidationException` / `EventCycleException`, and `GlobalExceptionHandler` now returns every such error as `{ "message": … }`.
- **Paging in SQL.** `EventQueryRepository` filters and paginates in the database, and a page's links load with one query per link table.
- **Tests added** although not requested: `EventServiceTests`, `EventApiTests`, `EventForm.test.tsx`, `EventRelationshipManager.test.tsx`, `EventPage.test.tsx`, `events.test.ts`.
- **Entry points**: "Events" in the navigation panel (which replaced the per-page header buttons planned in T009/T015), plus Events buttons on the series and book pages.

T027 (quickstart walk-through) was covered by an HTTP smoke test against a running backend: create with links, relate from both sides, loop refusal, hierarchy refusal, validation messages, scoped listing in timeline order, and delete. quickstart.md still describes the April design.
