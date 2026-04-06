# Tasks: More Edit Controls for Series and Characters

**Feature**: 002-series-character-edit-controls  
**Branch**: `002-series-character-edit-controls`  
**Generated**: 2026-04-04  
**Plan**: [plan.md](./plan.md) | **Spec**: [spec.md](./spec.md)

---

## Overview

This task list delivers main-screen series creation, in-context character editing from required character pages, and complete character field editing (except series assignment). Work is organized into 6 phases (Setup, Foundational, US1, US2, US3, Polish) with parallel opportunities marked as **[P]**.

---

## Phase 1: Setup & Infrastructure

**Goal**: Prepare contracts, DTOs, and shared UI scaffolding for series create and character edit enhancements  
**Independent Test**: Project compiles and all new request/response contracts are represented in backend/frontend types

### Contracts & API Surface

- [x] T001 Update API contract for this feature in `specs/002-series-character-edit-controls/contracts/series-character-edit-controls.yaml` to include final request/response examples
- [x] T002 [P] Add/align series create request DTO (title, description) in `backend/src/main/java/com/storyhelper/dto/`
- [x] T003 [P] Add/align frontend type definitions for series create payload and responses in `frontend/src/lib/api.ts`

### Shared UI Foundations

- [x] T004 Create reusable series creation form component in `frontend/src/components/SeriesForm.tsx`
- [x] T005 [P] Add reusable character edit dialog wrapper for cross-page use in `frontend/src/components/CharacterEditDialog.tsx`
- [x] T006 [P] Ensure shared API error extraction is used by all new series/character flows in `frontend/src/lib/api.ts`

---

## Phase 2: Foundational Validation & Service Rules

**Goal**: Implement blocking business rules used by all stories  
**Independent Test**: Duplicate series conflict and fixed character series assignment are enforced by backend services

### Series Validation Foundation

- [x] T007 Implement case-insensitive duplicate-title check with trimmed input normalization in `backend/src/main/java/com/storyhelper/service/SeriesService.java`
- [x] T008 [P] Add repository query for normalized/case-insensitive series title lookup in `backend/src/main/java/com/storyhelper/repository/SeriesRepository.java`
- [x] T009 Return clear conflict validation message for duplicate series titles in service/controller error paths

### Character Edit Guardrails

- [x] T010 Enforce non-editable character series assignment in `backend/src/main/java/com/storyhelper/service/CharacterService.java`
- [x] T011 [P] Ensure character update flow accepts all editable fields and preserves existing validations in `backend/src/main/java/com/storyhelper/service/CharacterService.java`
- [x] T012 [P] Add/adjust backend tests for duplicate series conflict and blocked character series reassignment in `backend/src/test/java/com/storyhelper/`

**Checkpoint**: Foundational rules complete; user story work can proceed in parallel.

---

## Phase 3: User Story 1 - Create Series from Main Screen (Priority: P1) 🎯 MVP

**Goal**: Allow users to create a new series directly from the main series screen  
**Independent Test**: From `/`, create a new series with title+description and verify it appears immediately in the list

### Tests for User Story 1

- [x] T013 [P] [US1] Add backend API test for `POST /api/series` successful create in `backend/src/test/java/com/storyhelper/`
- [x] T014 [P] [US1] Add backend API test for case-insensitive duplicate title rejection in `backend/src/test/java/com/storyhelper/`

### Implementation for User Story 1

- [x] T015 [US1] Add `POST /api/series` endpoint in `backend/src/main/java/com/storyhelper/controller/SeriesController.java`
- [x] T016 [P] [US1] Implement series create method in `SeriesService.java` with title+description handling
- [x] T017 [P] [US1] Add frontend API method for creating series in `frontend/src/lib/api.ts`
- [x] T018 [US1] Integrate `SeriesForm` dialog into `frontend/src/pages/SeriesSelectionPage.tsx` with "Create Series" action
- [x] T019 [US1] Refresh series list after successful create and route readiness check in `frontend/src/pages/SeriesSelectionPage.tsx`
- [x] T020 [US1] Show success/error feedback for create-series outcomes in `frontend/src/pages/SeriesSelectionPage.tsx`

**Checkpoint**: User Story 1 is independently complete and demo-ready.

---

## Phase 4: User Story 2 - Edit Character from Character Pages (Priority: P2)

**Goal**: Expose character edit actions on all required character-focused pages  
**Independent Test**: Edit a character from each required page and confirm values persist and display immediately

### Tests for User Story 2

- [x] T021 [P] [US2] Add frontend test: series-characters tab exposes functional Edit action
- [x] T022 [P] [US2] Add frontend test: book-characters tab exposes functional Edit action
- [x] T023 [P] [US2] Add frontend test: standalone characters page exposes functional Edit action

### Implementation for User Story 2

- [x] T024 [US2] Wire `CharacterEditDialog` into `frontend/src/pages/BookSelectionPage.tsx` series-characters tab
- [x] T025 [P] [US2] Wire `CharacterEditDialog` into `frontend/src/pages/BookPage.tsx` book-characters tab
- [x] T026 [P] [US2] Wire `CharacterEditDialog` into `frontend/src/pages/CharactersPage.tsx`
- [x] T027 [US2] Ensure all three pages refresh in-place after save and preserve active context/tab
- [x] T028 [US2] Ensure edit failures show actionable validation messages on each page

**Checkpoint**: User Story 2 is independently complete and testable on all required pages.

---

## Phase 5: User Story 3 - Full Character Field Editing (Priority: P3)

**Goal**: Ensure create/edit character forms support all character-table profile fields except series assignment in edit mode  
**Independent Test**: Create/edit character using every profile field and verify persistence and display

### Tests for User Story 3

- [x] T029 [P] [US3] Add frontend form test for full field visibility and submit payload mapping in `frontend/src/components/CharacterForm.tsx`
- [x] T030 [P] [US3] Add backend API test verifying all editable character fields persist on update
- [x] T031 [P] [US3] Add backend API test verifying series assignment cannot change through edit endpoint

### Implementation for User Story 3

- [x] T032 [US3] Audit and complete `CharacterForm` field coverage in `frontend/src/components/CharacterForm.tsx`
- [x] T033 [P] [US3] Ensure create flow supports full field payload in `frontend/src/pages/CharactersPage.tsx` and related form usage
- [x] T034 [P] [US3] Ensure edit flow sends all editable fields but does not expose series assignment in UI
- [x] T035 [US3] Align backend update handling for nullable optional fields in `CharacterService.java`
- [x] T036 [US3] Verify response DTOs return all profile fields consistently in `backend/src/main/java/com/storyhelper/dto/CharacterResponse.java`

**Checkpoint**: User Story 3 is complete; all character profile fields are fully manageable as specified.

---

## Phase 6: Polish & Cross-Cutting Concerns

**Goal**: Finalize reliability, docs, and validation consistency across stories  
**Independent Test**: All three user stories pass independent tests and quickstart walkthrough

### Validation, UX, and Regression

- [x] T037 Audit error message clarity for series creation and character edit paths in backend + frontend
- [x] T038 [P] Add/confirm success toasts and actionable validation feedback for all new interactions
- [x] T039 [P] Run quickstart validation from `specs/002-series-character-edit-controls/quickstart.md`

### Build, Tests, and Documentation

- [x] T040 Run backend compile and tests: `mvn clean compile` and `mvn test`
- [x] T041 [P] Run frontend build and available tests in `frontend/`
- [x] T042 [P] Update `README.md` with series-create and character-edit workflow notes
- [x] T043 [P] Update `CHANGELOG.md` with feature summary for 002

---

## Dependency Graph

```text
Phase 1 (Setup) → Phase 2 (Foundational) → Phase 3 (US1) → Phase 6 (Polish)
                                          → Phase 4 (US2) ↗
                                          → Phase 5 (US3) ↗
```

**Critical Blocker**: Phase 2 must complete before user-story implementation can be considered valid because business rules are shared by all stories.  
**Parallel Path**: After Phase 2, US2 and US3 can be implemented in parallel while US1 is stabilized.

---

## Parallel Execution Examples

### Backend Parallel Set (after T007)

- T008 SeriesRepository query updates
- T011 CharacterService field handling
- T012 Backend tests for foundational rules

### Frontend Parallel Set (after T005)

- T024 Series tab edit integration
- T025 Book tab edit integration
- T026 Standalone page edit integration

---

## Independent Test Criteria by Story

| Story | Independent Test | Success Condition |
|-------|------------------|------------------|
| US1 | Create series from main screen | New series appears immediately; duplicate title conflict is blocked case-insensitively |
| US2 | Edit from each required character page | Edit action available and saves from all three required pages |
| US3 | Full character-field create/edit | All profile fields editable/persisted except series assignment during edit |

---

## Implementation Strategy

**MVP First**: Complete Phases 1–3 to deliver immediate value with main-screen series creation.  
**Incremental Delivery**: Add Phase 4 for in-context character editing across required pages.  
**Completion**: Add Phase 5 full-field parity and Phase 6 polish for release readiness.
