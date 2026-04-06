# Implementation Plan: Series and Book Management

**Branch**: `001-series-book-management` | **Date**: 2026-04-04 | **Spec**: [spec.md](./spec.md)
**Input**: Feature specification from `/specs/001-series-book-management/spec.md`

## Summary

Introduce hierarchical story organization with series, books, and chapters; enforce strict series scoping for characters and relationships; and implement series-first navigation in the frontend with conditional routing for single-book versus multi-book series. The backend will extend the existing WebFlux + R2DBC domain model with new entities and associations, while preserving the current character capability and adding cross-series validation and soft-delete behavior for series.

## Technical Context

**Language/Version**: Java 21 (backend), TypeScript 5.x (frontend)
**Primary Dependencies**: Spring Boot WebFlux, Spring Data R2DBC, PostgreSQL/H2 drivers, React 19, Vite, react-router-dom, react-hook-form, zod, shadcn/ui
**Storage**: PostgreSQL (primary) and H2 (dev) via R2DBC
**Testing**: JUnit/Spring Boot tests (backend), Vitest + React Testing Library (frontend), API integration checks
**Target Platform**: Web application (browser frontend + server backend)
**Project Type**: Web application (frontend + backend)
**Performance Goals**: Main navigation actions complete within 500ms server-side median under local development load
**Constraints**: Strict same-series validation for character links and relationships; contiguous ordering for books/chapters; soft-delete for series
**Scale/Scope**: Small-to-medium writing projects (dozens of series, hundreds of books, thousands of chapters/associations)

## Constitution Check

The current constitution file is still placeholder text and defines no enforceable gates.

Gate Result (pre-Phase 0): PASS with no enforceable constraints.
Gate Result (post-Phase 1): PASS with no constitution violations.

## Project Structure

### Documentation (this feature)

```text
specs/001-series-book-management/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   └── series-books-chapters.yaml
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
│   ├── data.sql
│   └── postgres/
│       ├── schema.sql
│       └── data.sql
└── src/test/java/com/storyhelper/

frontend/
├── src/
│   ├── components/
│   ├── lib/
│   └── pages/
└── src/App.tsx
```

**Structure Decision**: Use existing web-app split and extend current domain and UI flows. No new top-level projects are introduced.

## Phase 0: Research and Decisions

1. Decide persistence pattern for contiguous ordering enforcement (validation-only vs auto-resequence).
2. Decide soft-delete strategy for series and child visibility (explicit filtered queries).
3. Decide API shape for series-first navigation (single endpoint with computed next-step metadata).
4. Decide character reassignment policy implementation and error semantics.

Output: [research.md](./research.md)

## Phase 1: Design and Contracts

1. Define data model additions and relationship constraints for Series, Book, Chapter, CharacterBook, CharacterChapter.
2. Define API contracts for series selection/navigation, books, chapters, and character associations.
3. Define quickstart validation flow covering P1 and critical scope constraints.
4. Prepare migration impact notes for H2/Postgres schemas.

Outputs:
- [data-model.md](./data-model.md)
- [contracts/series-books-chapters.yaml](./contracts/series-books-chapters.yaml)
- [quickstart.md](./quickstart.md)

## Phase 2 Preview (for /speckit.tasks)

1. Backend foundation: schema updates, models, repositories, service validations, controllers.
2. Frontend foundation: route shell updates, series selection pages, book/chapter selectors.
3. Story implementation by priority:
   - P1: series-first selection and routing behavior
   - P2: book/chapter CRUD and contiguous order handling
   - P3: scoped character associations and relationship restrictions

## Complexity Tracking

No constitution violations detected and no exceptional complexity justification required at planning stage.
