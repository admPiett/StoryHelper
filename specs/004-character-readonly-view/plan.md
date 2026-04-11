# Implementation Plan: Read-Only Character Detail View

**Branch**: `004-character-readonly-view` | **Date**: 2026-04-07 | **Spec**: [spec.md](./spec.md)
**Input**: Feature specification from `/specs/004-character-readonly-view/spec.md`

**Note**: This template is filled in by the `/speckit.plan` command. See `.specify/templates/plan-template.md` for the execution workflow.

## Summary

Add a route-backed, read-only character detail experience that displays character profile information without edit affordances, supports direct navigation to `/characters/:characterId`, and renders valid mentions as in-app hyperlinks to other characters' detail pages while preserving graceful fallback for unresolved mentions.

## Technical Context

<!--
  ACTION REQUIRED: Replace the content in this section with the technical details
  for the project. The structure here is presented in advisory capacity to guide
  the iteration process.
-->

**Language/Version**: Java 21 (backend), TypeScript 5.x (frontend)  
**Primary Dependencies**: Spring Boot WebFlux, Spring Data R2DBC, React 19, React Router, Axios, existing UI component stack  
**Storage**: PostgreSQL (primary) and H2 (dev/test) via R2DBC  
**Testing**: JUnit with Spring Boot WebTestClient (backend), Vitest + React Testing Library (frontend)  
**Target Platform**: Web application (browser frontend + server backend)
**Project Type**: Web application  
**Performance Goals**: Character detail pages and mention navigation should feel immediate in normal local datasets, with no visible regression to existing character list/detail flows  
**Constraints**: Read-only detail view must not expose mutation controls; direct route access must support loading and not-found states; existing authorization behavior must remain unchanged  
**Scale/Scope**: One existing character domain with route-backed detail display, reverse references, and mention-link navigation across current description content

## Constitution Check

The constitution at `.specify/memory/constitution.md` still contains placeholders and does not define enforceable gates.

Gate Result (pre-Phase 0): PASS with no enforceable constraints.  
Gate Result (post-Phase 1): PASS with no constitution violations.

## Project Structure

### Documentation (this feature)

```text
specs/004-character-readonly-view/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   └── character-readonly-view.yaml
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
│   ├── application.yml
│   ├── schema.sql
│   └── data.sql
└── src/test/java/com/storyhelper/

frontend/
├── src/
│   ├── components/
│   ├── lib/
│   ├── pages/
│   └── test/
└── package.json
```

**Structure Decision**: Extend the existing frontend/backend application in place. The main implementation seams are the frontend character page and mention rendering utilities, plus the existing backend character and mention endpoints.

## Phase 0: Research and Decisions

1. Define the canonical navigation model for read-only character details and deep-link behavior.
2. Define how read-only detail surfaces separate from existing edit and relationship-management controls.
3. Confirm which existing backend APIs can be reused without introducing new persistence or mutation behavior.
4. Define fallback handling for unresolved mentions and direct navigation to missing characters.

Output: [research.md](./research.md)

## Phase 1: Design and Contracts

1. Document the route-backed character detail view state and how it transitions through loading, ready, not-found, and error states.
2. Define the display contract for character detail payloads, reverse references, and rendered mention segments.
3. Define quickstart validation for direct route entry, read-only rendering, same-tab mention navigation, and missing-target behavior.
4. Capture the canonical mention href contract for navigation to `/characters/:characterId`.

Outputs:
- [data-model.md](./data-model.md)
- [contracts/character-readonly-view.yaml](./contracts/character-readonly-view.yaml)
- [quickstart.md](./quickstart.md)

## Phase 2 Preview (for /speckit.tasks)

1. Frontend: extract or build a dedicated read-only character detail surface, support direct route fetching, and remove mutation controls from the read-only experience.
2. Frontend: update mention rendering/navigation to target the canonical character detail route and preserve same-tab behavior.
3. Backend: ensure mention preview links resolve to canonical character detail URLs and confirm existing character detail/reference endpoints satisfy the feature.
4. Validation and tests: add route-entry, not-found, and mention-navigation coverage while preserving current character CRUD behavior.

## Complexity Tracking

No constitution violations detected and no exceptional complexity justification required at planning stage.
