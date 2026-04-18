# Tasks: Add Location Entity

**Input**: Design documents from `/specs/005-add-location-entity/`  
**Prerequisites**: plan.md (required), spec.md (required for user stories), research.md, data-model.md, contracts/, quickstart.md

**Tests**: No dedicated test-first tasks are included because the feature specification did not explicitly request TDD. Validation is captured through quickstart and regression tasks.  
**Organization**: Tasks are grouped by user story to support independent implementation and validation.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no blocking dependency)
- **[Story]**: User story label (`US1`, `US2`, `US3`)
- All tasks include concrete file paths

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Prepare the shared schema and API surfaces that the location feature will extend.

- [X] T001 Add location, location_containment, location_series, and location_book DDL to `backend/src/main/resources/postgres/schema.sql`
- [X] T002 [P] Add H2-compatible location, location_containment, location_series, and location_book DDL to `backend/src/main/resources/schema.sql`
- [X] T003 [P] Extend shared location TypeScript interfaces and axios helpers in `frontend/src/lib/api.ts`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Establish the backend and routing foundation that all location stories require.

**CRITICAL**: No user story work should begin until this phase is complete.

- [X] T004 Create core backend location models in `backend/src/main/java/com/storyhelper/model/Location.java`, `backend/src/main/java/com/storyhelper/model/LocationContainment.java`, `backend/src/main/java/com/storyhelper/model/LocationSeries.java`, and `backend/src/main/java/com/storyhelper/model/LocationBook.java`
- [X] T005 [P] Create shared location request/response DTOs in `backend/src/main/java/com/storyhelper/dto/LocationRequest.java`, `backend/src/main/java/com/storyhelper/dto/LocationResponse.java`, `backend/src/main/java/com/storyhelper/dto/LocationDetailResponse.java`, and `backend/src/main/java/com/storyhelper/dto/LocationAssociationResponse.java`
- [X] T006 [P] Create reactive repositories for locations and join tables in `backend/src/main/java/com/storyhelper/repository/LocationRepository.java`, `backend/src/main/java/com/storyhelper/repository/LocationContainmentRepository.java`, `backend/src/main/java/com/storyhelper/repository/LocationSeriesRepository.java`, and `backend/src/main/java/com/storyhelper/repository/LocationBookRepository.java`
- [X] T007 Implement shared validation and graph helper services for scoped uniqueness and cycle checks in `backend/src/main/java/com/storyhelper/service/LocationAssociationValidator.java` and `backend/src/main/java/com/storyhelper/service/LocationContainmentService.java`
- [X] T008 [P] Add location-specific exception types for validation and graph failures in `backend/src/main/java/com/storyhelper/exception/LocationValidationException.java` and `backend/src/main/java/com/storyhelper/exception/LocationCycleException.java`
- [X] T009 Wire dedicated location routes and entry points into `frontend/src/App.tsx`, `frontend/src/pages/SeriesRoutePage.tsx`, and `frontend/src/pages/BookPage.tsx`

**Checkpoint**: Shared schema, repositories, validators, and route entry points are ready for story work.

---

## Phase 3: User Story 1 - Create and Manage Locations (Priority: P1) 🎯 MVP

**Goal**: Users can create, list, view, edit, and delete locations with required type and scoped-name validation.

**Independent Test**: From the global locations screen and a series-scoped entry point, create a location, read it back, edit it, confirm duplicate-name validation in the same scope, and delete it successfully.

### Implementation for User Story 1

- [X] T010 [US1] Implement core location CRUD orchestration, scoped listing, and duplicate-name validation in `backend/src/main/java/com/storyhelper/service/LocationService.java`
- [X] T011 [US1] Implement location list/detail/create/update/delete endpoints in `backend/src/main/java/com/storyhelper/controller/LocationController.java`
- [X] T012 [P] [US1] Build the main location management page with global and scoped list state in `frontend/src/pages/LocationPage.tsx`
- [X] T013 [P] [US1] Build location create/edit/read presentation components in `frontend/src/components/LocationForm.tsx`, `frontend/src/components/LocationDetailView.tsx`, and `frontend/src/components/LocationCard.tsx`
- [X] T014 [US1] Connect location CRUD actions, type selection, duplicate-name error handling, and orphaned-location discovery in `frontend/src/lib/api.ts` and `frontend/src/pages/LocationPage.tsx`
- [X] T015 [US1] Expose dedicated location navigation from the global app shell and series/book contexts in `frontend/src/App.tsx`, `frontend/src/pages/SeriesSelectionPage.tsx`, `frontend/src/pages/SeriesRoutePage.tsx`, and `frontend/src/pages/BookPage.tsx`

**Checkpoint**: User Story 1 is functional and independently testable.

---

## Phase 4: User Story 2 - Define Containment Relationships Between Locations (Priority: P2)

**Goal**: Users can manage “in” containment relationships, see direct parents/children, and receive immediate feedback for self-links or cycles.

**Independent Test**: Create two or more locations, assign containment relationships, verify parent/child lists on the detail view, and confirm self-link and cycle attempts are blocked.

### Implementation for User Story 2

- [X] T016 [US2] Implement containment persistence queries and direct parent/child lookups in `backend/src/main/java/com/storyhelper/repository/LocationContainmentRepository.java` and `backend/src/main/java/com/storyhelper/repository/LocationRepository.java`
- [X] T017 [US2] Implement containment add/remove logic, self-link rejection, cycle detection, and delete-warning assembly in `backend/src/main/java/com/storyhelper/service/LocationContainmentService.java` and `backend/src/main/java/com/storyhelper/service/LocationService.java`
- [X] T018 [US2] Implement containment endpoints and detail payload enrichment in `backend/src/main/java/com/storyhelper/controller/LocationController.java` and `backend/src/main/java/com/storyhelper/dto/LocationDetailResponse.java`
- [X] T019 [P] [US2] Build the containment manager with pre-flight validation and selection UX in `frontend/src/components/LocationContainmentManager.tsx` and `frontend/src/lib/api.ts`
- [X] T020 [US2] Render parent/child containment sections and delete warnings in `frontend/src/components/LocationDetailView.tsx` and `frontend/src/pages/LocationPage.tsx`

**Checkpoint**: User Story 2 is functional and independently testable.

---

## Phase 5: User Story 3 - Associate Locations with a Series or Book (Priority: P3)

**Goal**: Users can associate locations with series and books, see those associations on the detail screen, and work with scoped location lists from series/book contexts.

**Independent Test**: Create a location, associate it with an existing series and book, verify both associations are shown, confirm scoped views only show associated locations, and confirm orphaned locations still appear in the global view.

### Implementation for User Story 3

- [X] T021 [US3] Implement series/book association queries and scoped location retrieval in `backend/src/main/java/com/storyhelper/repository/LocationSeriesRepository.java`, `backend/src/main/java/com/storyhelper/repository/LocationBookRepository.java`, and `backend/src/main/java/com/storyhelper/repository/LocationRepository.java`
- [X] T022 [US3] Implement association orchestration and scoped-name validation across series/book links in `backend/src/main/java/com/storyhelper/service/LocationService.java` and `backend/src/main/java/com/storyhelper/service/LocationAssociationValidator.java`
- [X] T023 [US3] Implement series/book association endpoints and association-aware detail responses in `backend/src/main/java/com/storyhelper/controller/LocationController.java` and `backend/src/main/java/com/storyhelper/dto/LocationDetailResponse.java`
- [X] T024 [P] [US3] Build series/book association picker controls and mutation flows in `frontend/src/components/LocationSeriesBookPicker.tsx` and `frontend/src/lib/api.ts`
- [X] T025 [US3] Connect series-scoped, book-scoped, and global location filtering to `frontend/src/pages/LocationPage.tsx`, `frontend/src/pages/SeriesRoutePage.tsx`, and `frontend/src/pages/BookPage.tsx`

**Checkpoint**: User Story 3 is functional and independently testable.

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: Finalize documentation, validation, and regression coverage across all stories.

- [X] T026 [P] Update user-facing location workflow documentation in `README.md` and `CHANGELOG.md`
- [X] T027 Run quickstart validation for CRUD, containment, and association flows in `specs/005-add-location-entity/quickstart.md`
- [X] T028 [P] Run backend/frontend regression commands from `backend/pom.xml` and `frontend/package.json`, then record results in `specs/005-add-location-entity/quickstart.md`

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 (Setup)**: Starts immediately.
- **Phase 2 (Foundational)**: Depends on Phase 1 and blocks all user-story work.
- **Phase 3 (US1)**: Depends on Phase 2 and delivers the MVP location management flow.
- **Phase 4 (US2)**: Depends on Phase 2 and the shared location CRUD/detail surfaces from US1.
- **Phase 5 (US3)**: Depends on Phase 2 and integrates with the location page and detail payload established in US1.
- **Phase 6 (Polish)**: Depends on completion of the desired user stories.

### User Story Dependencies

- **US1 (P1)**: Starts after foundational work and delivers the first usable location experience.
- **US2 (P2)**: Requires stored locations to exist, but remains independently testable once containment management is implemented.
- **US3 (P3)**: Reuses the location management surface from US1, but remains independently testable once association flows are implemented.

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
Task: "T012 Build the main location management page with global and scoped list state"
Task: "T013 Build location create/edit/read presentation components"
```

## Parallel Example: User Story 2

```bash
Task: "T017 Implement containment add/remove logic, self-link rejection, cycle detection, and delete-warning assembly"
Task: "T019 Build the containment manager with pre-flight validation and selection UX"
```

## Parallel Example: User Story 3

```bash
Task: "T022 Implement association orchestration and scoped-name validation across series/book links"
Task: "T024 Build series/book association picker controls and mutation flows"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Phase 1: Setup.
2. Complete Phase 2: Foundational.
3. Complete Phase 3: User Story 1.
4. Validate global and series-scoped location CRUD before adding relationships.

### Incremental Delivery

1. Deliver US1 to establish the location entity, routes, CRUD APIs, and page shell.
2. Add US2 to enable containment graph management and relationship rendering.
3. Add US3 to finish series/book association flows and scoped filtering.
4. Finish with documentation updates and regression validation.

### Parallel Team Strategy

1. One developer handles backend schema, models, repositories, and services in `backend/src/main/java/com/storyhelper/`.
2. One developer handles the location page and presentational React components in `frontend/src/pages/LocationPage.tsx` and `frontend/src/components/`.
3. One developer handles route entry points and shared API wiring in `frontend/src/lib/api.ts`, `frontend/src/App.tsx`, `frontend/src/pages/SeriesRoutePage.tsx`, and `frontend/src/pages/BookPage.tsx`.

---

## Notes

- Tasks stay within the existing Spring Boot controller/service/repository layout and the existing `frontend/src/lib/api.ts` axios client.
- The global location screen and series/book scoped entry points are both in scope for this feature.
- Orphaned locations remain globally visible even when scoped series/book views are filtered.
- Validation results should be written back into `specs/005-add-location-entity/quickstart.md` as implementation completes.
