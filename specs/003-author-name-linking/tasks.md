# Tasks: Author Name Linking in Descriptions

**Input**: Design documents from `/specs/003-author-name-linking/`  
**Prerequisites**: plan.md (required), spec.md (required for user stories), research.md, data-model.md, contracts/, quickstart.md

**Tests**: Include backend and frontend tests because this feature has parser behavior, rendering rules, and reference integrity constraints.  
**Organization**: Tasks are grouped by user story to support independent implementation and validation.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no blocking dependency)
- **[Story]**: User story label (`US1`, `US2`, `US3`)
- All tasks include concrete file paths

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Prepare schema scaffolding, shared DTOs, and frontend utility entry points.

- [X] T001 Add mention table DDL to PostgreSQL schema in `backend/src/main/resources/postgres/schema.sql`
- [X] T002 [P] Add mention table DDL to H2 schema in `backend/src/main/resources/schema.sql`
- [X] T003 [P] Create `CharacterMention.java` model in `backend/src/main/java/com/storyhelper/model/CharacterMention.java`
- [X] T004 [P] Add mention API and view types to frontend API module in `frontend/src/lib/api.ts`
- [X] T005 Create mention parser utility skeleton in `backend/src/main/java/com/storyhelper/service/MentionParser.java`
- [X] T006 Create frontend mention helper module for editor token handling in `frontend/src/lib/mentions.ts`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Implement shared backend persistence/services and baseline frontend rendering helpers that all stories depend on.

**CRITICAL**: No user story work starts before this phase is complete.

- [X] T007 Create `CharacterMentionRepository.java` with source and target lookup methods in `backend/src/main/java/com/storyhelper/repository/CharacterMentionRepository.java`
- [X] T008 [P] Create source type enum and mention DTOs in `backend/src/main/java/com/storyhelper/dto/` (`MentionSourceType.java`, `MentionSuggestionResponse.java`, `RenderedMentionSegmentResponse.java`, `CharacterReferenceResponse.java`)
- [X] T009 Implement mention resolution service (ID-based identity + replace-on-save sync) in `backend/src/main/java/com/storyhelper/service/MentionService.java`
- [X] T010 [P] Implement duplicate-name disambiguation support query methods in `backend/src/main/java/com/storyhelper/repository/CharacterRepository.java`
- [X] T011 Implement render-segment generation (TEXT, MENTION_LINK, MENTION_MISSING) in `backend/src/main/java/com/storyhelper/service/MentionRenderService.java`
- [X] T012 Implement source-scoped mention synchronization hook service in `backend/src/main/java/com/storyhelper/service/MentionSyncService.java`
- [X] T013 [P] Add frontend renderer utility for mention segments in `frontend/src/lib/mentionRenderer.ts`
- [X] T014 Add shared backend exception mapping for ambiguous mentions and unresolved tokens in `backend/src/main/java/com/storyhelper/controller/GlobalExceptionHandler.java`

**Checkpoint**: Mention persistence, resolution, and render foundations complete.

---

## Phase 3: User Story 1 - Insert Character Mentions While Writing (Priority: P1) 🎯 MVP

**Goal**: Writers can type `{{` in supported description editors, get type-ahead suggestions, and insert unambiguous mentions.

**Independent Test**: In one description editor, typing `{{` shows suggestions; selecting one inserts a valid mention and saving stores a mapped target character ID.

### Tests for User Story 1

- [X] T015 [P] [US1] Add parser unit tests for token normalization and partial-token handling in `backend/src/test/java/com/storyhelper/MentionParserTests.java`
- [X] T016 [P] [US1] Add API test for `GET /api/mentions/suggestions` filtering and duplicate disambiguation payload in `backend/src/test/java/com/storyhelper/MentionApiTests.java`
- [X] T017 [P] [US1] Add frontend component test for type-ahead opening on `{{` and selecting suggestion in `frontend/src/components/CharacterMentionInput.test.tsx`

### Implementation for User Story 1

- [X] T018 [US1] Implement `GET /api/mentions/suggestions` endpoint in `backend/src/main/java/com/storyhelper/controller/MentionController.java`
- [X] T019 [P] [US1] Implement `POST /api/descriptions/mentions/resolve` endpoint in `backend/src/main/java/com/storyhelper/controller/MentionController.java`
- [X] T020 [US1] Create reusable mention-enabled textarea component with suggestion popover in `frontend/src/components/CharacterMentionInput.tsx`
- [X] T021 [P] [US1] Integrate mention-enabled input into series description editor in `frontend/src/components/SeriesForm.tsx`
- [X] T022 [P] [US1] Integrate mention-enabled input into book description editor in `frontend/src/components/BookForm.tsx`
- [X] T023 [P] [US1] Integrate mention-enabled input into chapter description editor in `frontend/src/components/ChapterForm.tsx`
- [X] T024 [US1] Integrate mention-enabled input into character biography editor in `frontend/src/components/CharacterForm.tsx`
- [X] T025 [US1] Wire save-time resolve call and ambiguity error handling into form submit flows in `frontend/src/lib/api.ts` and affected form components

**Checkpoint**: Mention insertion with type-ahead and explicit disambiguation works in all supported editors.

---

## Phase 4: User Story 2 - Render Mentions as Character Links (Priority: P2)

**Goal**: Saved valid mentions display as clickable HTML links to character context; invalid/stale mentions remain plain or missing references.

**Independent Test**: A saved description containing valid mentions renders links; clicking opens character context; malformed mention text remains plain text.

### Tests for User Story 2

- [X] T026 [P] [US2] Add backend API test for preview render segments including `MENTION_LINK` and `MENTION_MISSING` in `backend/src/test/java/com/storyhelper/MentionRenderApiTests.java`
- [X] T027 [P] [US2] Add frontend rendering test for link generation and plain-text fallback in `frontend/src/lib/mentionRenderer.test.tsx`
- [X] T028 [P] [US2] Add page-level test verifying mention click navigates to characters route in `frontend/src/pages/CharactersMentionNavigation.test.tsx`

### Implementation for User Story 2

- [X] T029 [US2] Implement `POST /api/descriptions/preview-render` endpoint in `backend/src/main/java/com/storyhelper/controller/MentionController.java`
- [X] T030 [US2] Implement HTML-safe rendering for mention links and missing references in `frontend/src/lib/mentionRenderer.ts`
- [X] T031 [P] [US2] Render mention segments in series display surfaces in `frontend/src/pages/SeriesSelectionPage.tsx` and `frontend/src/pages/SeriesRoutePage.tsx`
- [X] T032 [P] [US2] Render mention segments in book/chapter display surfaces in `frontend/src/pages/BookSelectionPage.tsx` and `frontend/src/pages/BookPage.tsx`
- [X] T033 [US2] Render mention segments in character display surfaces in `frontend/src/pages/CharactersPage.tsx` and `frontend/src/components/CharacterCard.tsx`
- [X] T034 [US2] Add navigation context support for mention links into characters page route handling in `frontend/src/App.tsx` and `frontend/src/pages/CharactersPage.tsx`

**Checkpoint**: Mention rendering and character-link navigation are functional and resilient to malformed tokens.

---

## Phase 5: User Story 3 - Track Where Characters Are Mentioned (Priority: P3)

**Goal**: Character pages show up-to-date reverse references to all mention sources across entity types.

**Independent Test**: Mention character from multiple sources, verify character references list all sources, remove one mention, verify list updates.

### Tests for User Story 3

- [X] T035 [P] [US3] Add backend service test for source-scoped replace-on-save synchronization in `backend/src/test/java/com/storyhelper/MentionSyncServiceTests.java`
- [X] T036 [P] [US3] Add backend API test for `GET /api/characters/{id}/references` correctness across source types in `backend/src/test/java/com/storyhelper/CharacterReferenceApiTests.java`
- [X] T037 [P] [US3] Add frontend test for references section update after edit/remove mention in `frontend/src/pages/CharacterReferencesSection.test.tsx`
- [X] T038 [P] [US3] Add rename-stability integration test verifying links and references remain correct after character name change in `backend/src/test/java/com/storyhelper/MentionRenameStabilityTests.java` and `frontend/src/pages/CharacterMentionRenameStability.test.tsx`

### Implementation for User Story 3

- [X] T039 [US3] Implement `GET /api/characters/{characterId}/references` endpoint in `backend/src/main/java/com/storyhelper/controller/CharacterController.java`
- [X] T040 [US3] Hook mention sync into series description update flow in `backend/src/main/java/com/storyhelper/service/SeriesService.java`
- [X] T041 [P] [US3] Hook mention sync into book/chapter description update flows in `backend/src/main/java/com/storyhelper/service/BookService.java` and `backend/src/main/java/com/storyhelper/service/ChapterService.java`
- [X] T042 [P] [US3] Hook mention sync into character biography update flow in `backend/src/main/java/com/storyhelper/service/CharacterService.java`
- [X] T043 [US3] Add character references panel UI and grouping by source type in `frontend/src/pages/CharactersPage.tsx`
- [X] T044 [US3] Implement stale target handling (deleted character -> non-clickable missing reference) in `backend/src/main/java/com/storyhelper/service/MentionRenderService.java` and `frontend/src/lib/mentionRenderer.ts`

**Checkpoint**: Character reverse references are accurate after create/update/delete cycles.

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: Finalize docs, quality checks, and regression validation.

- [X] T045 [P] Add/update API examples in `specs/003-author-name-linking/contracts/mention-linking.yaml`
- [X] T046 [P] Update user-facing docs for mention syntax and missing-reference behavior in `README.md`
- [X] T047 [P] Run backend build and tests (`mvn clean compile`, `mvn test`) and capture outcomes
- [X] T048 [P] Run frontend build and tests (`npm run build`, `npm run test`) and capture outcomes
- [X] T049 Run quickstart validation steps in `specs/003-author-name-linking/quickstart.md`
- [X] T050 [P] Measure and document mention insertion latency against SC-001 target using quickstart scenario timings in `specs/003-author-name-linking/quickstart.md` and `specs/003-author-name-linking/research.md`
- [X] T051 [P] Update changelog entry for feature 003 in `CHANGELOG.md`

---

## Dependencies & Execution Order

### Phase Dependencies

- Phase 1 (Setup): starts immediately
- Phase 2 (Foundational): depends on Phase 1 and blocks all user-story implementation
- Phase 3 (US1): depends on Phase 2
- Phase 4 (US2): depends on Phase 2; can proceed in parallel with late US1 tasks where no file conflicts
- Phase 5 (US3): depends on Phase 2 and partial US1/US2 outputs for integrated UX
- Phase 6 (Polish): depends on completion of desired user stories

### User Story Dependencies

- US1 (P1): no dependency on other stories after foundational phase
- US2 (P2): independent story; consumes mention rendering APIs and can validate separately once implemented
- US3 (P3): relies on mention persistence and source updates from US1; still independently testable once those hooks exist

### Within Each User Story

- Contract/service tests should be written before implementation and fail first
- Endpoints before frontend integration
- Backend sync logic before reverse-reference UI assertions
- Complete story checkpoint validation before moving on

### Parallel Opportunities

- Schema/model and DTO tasks marked [P]
- Endpoint-specific tests marked [P]
- Multi-surface frontend integrations marked [P] where files do not overlap
- Polish validation commands marked [P]

---

## Parallel Example: User Story 1

```bash
# Tests in parallel
Task: "T015 parser unit tests"
Task: "T016 suggestions API tests"
Task: "T017 mention input component tests"

# UI integrations in parallel after mention input component exists
Task: "T021 integrate in series form"
Task: "T022 integrate in book form"
Task: "T023 integrate in chapter form"
```

---

## Implementation Strategy

### MVP First (US1)

1. Complete Setup + Foundational
2. Deliver US1 mention insertion with disambiguation in all supported editors
3. Validate with US1 independent tests before expanding scope

### Incremental Delivery

1. Add US2 mention rendering and navigation
2. Add US3 reverse references and stale-target behavior
3. Run full quickstart and regression suite

### Parallel Team Strategy

1. Team completes phases 1-2 together
2. Split by stories: one engineer on backend API/sync, one on frontend insertion/rendering, one on references UI and tests
3. Rejoin for polish and release validation

---

## Notes

- Mention identity is ID-based by design; display text is preserved for author readability.
- Deleted target behavior is non-destructive: keep source text + metadata, render as missing reference.
- Duplicate names are resolved only via explicit user selection.
