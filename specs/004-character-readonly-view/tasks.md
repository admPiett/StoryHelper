# Tasks: Read-Only Character Detail View

**Input**: Design documents from `/specs/004-character-readonly-view/`  
**Prerequisites**: plan.md (required), spec.md (required for user stories), research.md, data-model.md, contracts/, quickstart.md

**Tests**: No dedicated test-first tasks are included because the feature specification did not explicitly request TDD. Validation is captured through quickstart and regression tasks.  
**Organization**: Tasks are grouped by user story to support independent implementation and validation.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no blocking dependency)
- **[Story]**: User story label (`US1`, `US2`, `US3`)
- All tasks include concrete file paths

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Prepare shared frontend helpers and the dedicated read-only detail component entry point.

- [ ] T001 Create canonical character detail route helpers in `frontend/src/lib/characterRoutes.ts`
- [ ] T002 [P] Extract shared character display-name formatting into `frontend/src/lib/characters.ts`
- [ ] T003 [P] Create the read-only detail component scaffold in `frontend/src/components/CharacterDetailView.tsx`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Establish route-driven detail loading and shared state handling that all user stories depend on.

**CRITICAL**: No user story work should begin until this phase is complete.

- [ ] T004 Wire canonical `/characters/:characterId` route handling into `frontend/src/App.tsx` and `frontend/src/pages/CharactersPage.tsx`
- [ ] T005 Implement route-driven character detail loading state (`loading`, `ready`, `error`, `not-found`) in `frontend/src/pages/CharactersPage.tsx`
- [ ] T006 Connect the read-only detail component scaffold to page state and existing character/reference API calls in `frontend/src/pages/CharactersPage.tsx` and `frontend/src/components/CharacterDetailView.tsx`

**Checkpoint**: Route-backed character detail state is ready for story implementation.

---

## Phase 3: User Story 1 - View Character Details Without Editing (Priority: P1) 🎯 MVP

**Goal**: Users can open a character in a dedicated read-only detail view and inspect profile data without any edit affordances.

**Independent Test**: Open an existing character from the characters screen or direct route and confirm profile fields render with no edit, save, or mutation controls.

### Implementation for User Story 1

- [ ] T007 [US1] Replace the current modal-only view flow with the dedicated read-only detail surface in `frontend/src/pages/CharactersPage.tsx`
- [ ] T008 [P] [US1] Update character open actions to navigate to the canonical detail route in `frontend/src/components/CharacterCard.tsx` and `frontend/src/pages/CharactersPage.tsx`
- [ ] T009 [US1] Render read-only identity, profile, biography, and references sections in `frontend/src/components/CharacterDetailView.tsx`
- [ ] T010 [US1] Remove edit and relationship mutation controls from the read-only detail surface in `frontend/src/pages/CharactersPage.tsx` and `frontend/src/components/CharacterDetailView.tsx`

**Checkpoint**: User Story 1 is functional and independently testable.

---

## Phase 4: User Story 2 - Navigate Through Mentioned Characters (Priority: P2)

**Goal**: Users can select valid mentions from the detail page and move directly to the referenced character in the same tab.

**Independent Test**: Open a character with valid mentions, click each mention, and confirm the app opens the correct read-only character detail route in the same tab.

### Implementation for User Story 2

- [ ] T011 [US2] Update backend mention link generation to use canonical character detail URLs in `backend/src/main/java/com/storyhelper/service/MentionRenderService.java`
- [ ] T012 [P] [US2] Preserve canonical mention href rendering for read-only surfaces in `frontend/src/lib/mentionRenderer.ts`
- [ ] T013 [US2] Add same-tab router-aware navigation handling for rendered mention links in `frontend/src/components/MentionText.tsx`
- [ ] T014 [US2] Reuse canonical route navigation when opening linked characters from the detail experience in `frontend/src/pages/CharactersPage.tsx` and `frontend/src/lib/characterRoutes.ts`

**Checkpoint**: User Story 2 is functional and independently testable.

---

## Phase 5: User Story 3 - Handle Missing or Invalid Mention Targets (Priority: P3)

**Goal**: Users get predictable, non-breaking behavior when a mention target or requested character route is missing.

**Independent Test**: Open a detail page with an unresolved mention and a non-existent character route; verify mentions fall back to text and the route shows a clear not-found state with return navigation.

### Implementation for User Story 3

- [ ] T015 [US3] Add a dedicated not-found detail state with return navigation in `frontend/src/pages/CharactersPage.tsx` and `frontend/src/components/CharacterDetailView.tsx`
- [ ] T016 [P] [US3] Render unresolved mentions as non-clickable fallback text with read-only detail styling in `frontend/src/lib/mentionRenderer.ts` and `frontend/src/components/MentionText.tsx`
- [ ] T017 [US3] Prevent redundant history entries when a mention targets the currently viewed character in `frontend/src/components/MentionText.tsx` and `frontend/src/pages/CharactersPage.tsx`
- [ ] T018 [P] [US3] Handle direct-route character/reference fetch failures without breaking the page in `frontend/src/pages/CharactersPage.tsx` and `frontend/src/lib/api.ts`

**Checkpoint**: User Story 3 is functional and independently testable.

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: Finalize documentation and capture end-to-end validation results.

- [ ] T019 [P] Update user-facing documentation for read-only character detail navigation in `README.md` and `CHANGELOG.md`
- [ ] T020 Record quickstart validation outcomes for direct route entry, same-tab mention navigation, and missing-target fallback in `specs/004-character-readonly-view/quickstart.md`
- [ ] T021 [P] Run frontend and backend regression validation using `frontend/package.json` and `backend/pom.xml`, then record outcomes in `specs/004-character-readonly-view/quickstart.md`

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 (Setup)**: Starts immediately.
- **Phase 2 (Foundational)**: Depends on Phase 1 and blocks all user-story work.
- **Phase 3 (US1)**: Depends on Phase 2.
- **Phase 4 (US2)**: Depends on Phase 2 and the read-only detail surface from US1.
- **Phase 5 (US3)**: Depends on Phase 2 and integrates with the route and mention behavior delivered in US1 and US2.
- **Phase 6 (Polish)**: Depends on completion of the desired user stories.

### User Story Dependencies

- **US1 (P1)**: Starts after foundational work and delivers the MVP read-only detail experience.
- **US2 (P2)**: Builds on the canonical detail route and mention rendering, but remains independently testable once implemented.
- **US3 (P3)**: Builds on route-backed detail loading and mention navigation, but remains independently testable once implemented.

### Within Each User Story

- Shared route/state plumbing before story-specific UI behavior.
- Backend URL shaping before frontend mention navigation wiring.
- Detail-state failure handling before final quickstart validation.
- Complete each story checkpoint before moving to the next priority.

### Parallel Opportunities

- Phase 1 tasks `T002` and `T003` can run in parallel after `T001` starts.
- Phase 3 tasks `T008` and `T009` can run in parallel after foundational work completes.
- Phase 4 tasks `T011` and `T012` can run in parallel before `T013` consumes the rendered links.
- Phase 5 tasks `T016` and `T018` can run in parallel while `T015` defines the missing-state UI.
- Phase 6 tasks `T019` and `T021` can run in parallel before `T020` consolidates the validation record.

---

## Parallel Example: User Story 2

```bash
Task: "T011 Update backend mention link generation to use canonical character detail URLs"
Task: "T012 Preserve canonical mention href rendering for read-only surfaces"
```

## Parallel Example: User Story 3

```bash
Task: "T016 Render unresolved mentions as non-clickable fallback text"
Task: "T018 Handle direct-route character/reference fetch failures without breaking the page"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Phase 1: Setup.
2. Complete Phase 2: Foundational.
3. Complete Phase 3: User Story 1.
4. Validate the read-only detail experience from both list-entry and direct-route entry.

### Incremental Delivery

1. Deliver US1 to establish the route-backed read-only character detail page.
2. Add US2 to enable mention-link navigation between character detail views.
3. Add US3 to harden invalid-target and missing-route behavior.
4. Finish with documentation and regression validation.

### Parallel Team Strategy

1. One developer handles route/state refactoring in `frontend/src/pages/CharactersPage.tsx`.
2. One developer handles the extracted read-only presentation in `frontend/src/components/CharacterDetailView.tsx`.
3. One developer handles mention-link URL shaping and navigation behavior across `backend/src/main/java/com/storyhelper/service/MentionRenderService.java`, `frontend/src/lib/mentionRenderer.ts`, and `frontend/src/components/MentionText.tsx`.

---

## Notes

- Tasks stay within the existing frontend/backend architecture and do not introduce a new top-level service.
- The canonical route for this feature is `/characters/:characterId`.
- Validation results should be written back into `specs/004-character-readonly-view/quickstart.md` as work completes.
