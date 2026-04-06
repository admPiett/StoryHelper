# Implementation Plan: More Edit Controls for Series and Characters

**Branch**: `002-series-character-edit-controls` | **Date**: 2026-04-04 | **Spec**: [spec.md](./spec.md)
**Input**: Feature specification from `/specs/002-series-character-edit-controls/spec.md`

## Summary

Add direct series creation from the main series screen and expand character maintenance so users can edit characters in all character-focused views with full-field coverage (except series reassignment). The work will extend existing series and character flows in backend and frontend, strengthen validation/feedback around duplicate series title conflicts, and ensure consistency across series, book, and standalone character surfaces.

## Technical Context

**Language/Version**: Java 21 (backend), TypeScript 5.x (frontend)  
**Primary Dependencies**: Spring Boot WebFlux, Spring Data R2DBC, PostgreSQL/H2 drivers, React 19, Vite, react-router-dom, react-hook-form, zod, shadcn/ui, sonner  
**Storage**: PostgreSQL (primary) and H2 (dev/test) via R2DBC  
**Testing**: JUnit/Spring Boot tests (backend), current frontend build validation plus targeted frontend tests where environment allows  
**Target Platform**: Web application (browser frontend + server backend)  
**Project Type**: Web application (frontend + backend)  
**Performance Goals**: Maintain existing interactive create/edit workflows with no regression to user-observed response speed on normal local datasets  
**Constraints**: Duplicate series title conflicts are case-insensitive; character series assignment remains fixed during edit; all character fields except seriesId are editable  
**Scale/Scope**: Incremental enhancement of existing screens and APIs for writer-facing CRUD workflows

## Constitution Check

The current constitution file under `.specify/memory/constitution.md` contains placeholders only and defines no enforceable gates.

Gate Result (pre-Phase 0): PASS with no enforceable constraints.  
Gate Result (post-Phase 1): PASS with no constitution violations.

## Project Structure

### Documentation (this feature)

```text
specs/002-series-character-edit-controls/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   └── series-character-edit-controls.yaml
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
└── src/App.tsx
```

**Structure Decision**: Keep the existing frontend/backend split, extending established series and character modules without introducing new top-level applications.

## Phase 0: Research and Decisions

1. Decide series-creation entry point behavior and conflict semantics from main screen.
2. Decide character edit surface consistency rules across series/book/standalone pages.
3. Decide full-field character form strategy that preserves existing validation rules.
4. Decide backend validation and error response handling for case-insensitive duplicate series titles.

Output: [research.md](./research.md)

## Phase 1: Design and Contracts

1. Define data model impact for series uniqueness behavior and character edit scope boundaries.
2. Define API contract updates for series creation and character update consistency.
3. Define quickstart checks for P1/P2/P3 user journeys and edge cases.
4. Define frontend interaction contract for error/success feedback in create/edit flows.

Outputs:
- [data-model.md](./data-model.md)
- [contracts/series-character-edit-controls.yaml](./contracts/series-character-edit-controls.yaml)
- [quickstart.md](./quickstart.md)

## Phase 2 Preview (for /speckit.tasks)

1. Backend: series create validation (case-insensitive title conflict), character update scope enforcement, API/controller updates, and tests.
2. Frontend: main-screen create-series action/form, character edit actions on all required pages, full-field character form reuse/update.
3. Validation and UX: consistent toast/error messaging and success feedback across new and existing flows.
4. Regression checks: preserve current navigation and existing character/book/chapter behaviors.

## Complexity Tracking

No constitution violations detected and no exceptional complexity justification required at planning stage.
