# Implementation Plan: Author Name Linking in Descriptions

**Branch**: `003-author-name-linking` | **Date**: 2026-04-05 | **Spec**: [spec.md](./spec.md)
**Input**: Feature specification from `/specs/003-author-name-linking/spec.md`

## Summary

Add structured character mentions inside description fields using `{{...}}` authoring syntax with type-ahead lookup, render valid mentions as HTML links to the characters page, and maintain reverse references on each character to all series/book/chapter/character descriptions that mention them. Mentions will resolve to immutable character IDs at insert/save time, require explicit disambiguation for duplicate names, and remain as non-clickable missing references when linked characters are deleted.

## Technical Context

**Language/Version**: Java 21 (backend), TypeScript 5.x (frontend)  
**Primary Dependencies**: Spring Boot WebFlux, Spring Data R2DBC, PostgreSQL/H2 drivers, React 19, Vite, react-hook-form, existing UI component stack  
**Storage**: PostgreSQL (primary) and H2 (dev/test) via R2DBC  
**Testing**: JUnit/Spring Boot tests (backend), Vitest + React Testing Library (frontend), targeted integration tests for mention rendering and reverse references  
**Target Platform**: Web application (browser frontend + server backend)  
**Project Type**: Web application (frontend + backend)  
**Performance Goals**: Type-ahead suggestions appear quickly enough for interactive writing (target <=300ms median at local-scale datasets) and no visible regression to existing description save/load flows  
**Constraints**: Mention identity must persist via character ID; duplicate display names require explicit selection; deleted-character mentions must remain as non-clickable missing references with preserved source metadata  
**Scale/Scope**: Mention support across four description domains (series, book, chapter, character) with thousands of descriptions and characters per workspace

## Constitution Check

The constitution at `.specify/memory/constitution.md` still contains placeholders and does not define enforceable gates.

Gate Result (pre-Phase 0): PASS with no enforceable constraints.  
Gate Result (post-Phase 1): PASS with no constitution violations.

## Project Structure

### Documentation (this feature)

```text
specs/003-author-name-linking/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   └── mention-linking.yaml
└── tasks.md
```

### Source Code (repository root)

```text
backend/
├── src/main/java/com/storyhelper/
│   ├── controller/
│   ├── dto/
│   ├── model/
│   ├── repository/
│   └── service/
├── src/main/resources/
│   ├── schema.sql
│   └── postgres/schema.sql
└── src/test/java/com/storyhelper/

frontend/
├── src/
│   ├── components/
│   ├── lib/
│   └── pages/
└── src/test/
```

**Structure Decision**: Extend the existing backend/frontend architecture and description editing surfaces in place; no new top-level services or applications are introduced.

## Phase 0: Research and Decisions

1. Define mention token lifecycle and parsing strategy from editor input through persisted structured references.
2. Define duplicate-name disambiguation behavior in type-ahead and insertion flow.
3. Define deleted-character mention behavior preserving author text and metadata while preventing broken navigation.
4. Define reverse-reference synchronization behavior during create/update/delete of descriptions and characters.

Output: [research.md](./research.md)

## Phase 1: Design and Contracts

1. Define mention-related data model additions for persisted mention identity and source mapping.
2. Define API contracts for type-ahead search, mention extraction/persistence, rendered description retrieval, and character reverse references.
3. Define quickstart validation for `{{` authoring UX, link rendering, and reverse-reference accuracy.
4. Update agent context with newly introduced mention-linking feature focus.

Outputs:
- [data-model.md](./data-model.md)
- [contracts/mention-linking.yaml](./contracts/mention-linking.yaml)
- [quickstart.md](./quickstart.md)

## Phase 2 Preview (for /speckit.tasks)

1. Backend: mention parsing/service layer, mention-source persistence, reverse-reference queries, and deleted-character fallback behavior.
2. Frontend: type-ahead mention insertion in supported editors, rendered HTML link behavior, and character reference list UI.
3. Validation and tests: contract/integration tests for disambiguation, ID-stable links across renames, and deleted-character missing-reference rendering.
4. Regression checks: existing description editing and character navigation continue to work.

## Complexity Tracking

No constitution violations detected and no exceptional complexity justification required at planning stage.
