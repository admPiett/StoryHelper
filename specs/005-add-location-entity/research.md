# Research Findings: Add Location Entity

**Date**: 2026-04-15  
**Branch**: `005-add-location-entity`  
**Phase**: Phase 0 - Research & Unknowns Resolution

## Overview

Research conducted to resolve technical unknowns and validate architectural decisions for Location entity implementation. All findings inform the design artifacts in Phase 1.

---

## R1: Cycle Detection Algorithm for Acyclic Graph Validation

### Decision

Use **Depth-First Search (DFS)** with recursive backtracking for cycle detection in the location containment graph.

### Rationale

- DFS is O(V+E) with early exit on cycle detection, matching project scale expectations (~100s-1000s of locations per author)
- Simpler implementation in service layer than topological sort
- Can be performed client-side for UX feedback and server-side as authoritative validation
- BFS alternative (topological sort via Kahn's algorithm) is unnecessary complexity for this use case

### Alternatives Considered

- **Topological Sort (Kahn's algorithm)**: Overkill for validation; used when ordering is needed
- **Graph coloring (white/gray/black)**: Equivalent to iterative DFS; choose recursive DFS for clarity

### Implementation

- Java service: `LocationContainmentService.isAcyclic(parentId, childId)` uses recursive DFS
- Call sequence: Find all ancestors of `parentId` (lineage); if `childId` is in that set, reject the link
- Frontend: Use API endpoint `/api/locations/{id}/would-create-cycle?targetId={targetId}` for real-time validation before form submission

### Related Requirements

- FR-013: Reject self-links (base case: `parentId == childId`)
- FR-014: Reject cycles (DFS detects all transitive cycles)

---

## R2: Pagination and Performance for Large Containment Hierarchies

### Decision

Implement **two-tier pagination**: list endpoints paginate by location (default 20 per page), containment detail endpoints paginate by sub-locations (default 50 per page).

### Rationale

- Spec SC-003 requires "all locations directly contained within it listed without additional navigation"—but "directly" is key
- Only show **direct** children (not transitive descendants) to avoid performance cliffs with deep hierarchies
- Paginate if >50 direct children (uncommon but possible for large world hierarchies, e.g., "Europe contains 20+ countries, each with 10+ regions)
- Lazy-load grandchild details on demand (disclosure triangles in UI)

### Alternatives Considered

- **No pagination for containment lists**: Breaks UX with 100+ direct children; violates SC-003
- **Transitive containment list (all descendants)**: Reasonable but requires recursive query; 2-tier approach simpler for Phase 1

### Implementation

- REST: `GET /api/locations/{id}/contained?page=0&size=50` returns paginated direct children
- Database: Index on `location_containment(parent_id)` for efficient child lookup
- Frontend: LocationDetailView loads first page automatically; show "Load More" button if `hasMore=true`

### Related Requirements

- SC-003: Must display contained locations without additional navigation
- Edge case: Large sub-location lists

---

## R3: Location Name Uniqueness Enforcement Strategy

### Decision

Implement **scoped name uniqueness at application level** (database constraint + ORM validation) per series/book scope as clarified in spec.

### Rationale

- Spec clarification C2: Names unique within book/series scope; may repeat across scopes
- Database unique constraint on `(name, series_id, book_id)` is insufficient (cannot express "unique within either series OR book, or unassociated")
- Recommend: Application-level check in `LocationAssociationValidator` before INSERT/UPDATE
- Database check via trigger as secondary safety net

### Alternatives Considered

- **Global unique constraint on name**: Too restrictive (breaks multi-series reuse)
- **No uniqueness enforcement**: Risk of user confusion; not acceptable
- **Database-only enforcement**: Complex; application-level clearer for maintenance

### Implementation

- Service: `LocationAssociationValidator.validateNameUniqueness(name, seriesId, bookId, excludeLocationId)` 
- Query: Find locations with matching name, intersect with associated series/books, exclude self
- Error: Return 409 Conflict with message: "Location name 'City' already exists in Series 'My Series'"
- Test: Unit tests for single series, single book, multiple series/books, no association cases

### Related Requirements

- FR-003a: Name unique within single book or series scope
- FR-003b: Allows duplicates across scopes
- Acceptance scenario P1.7: Reject duplicate names in same scope

---

## R4: Frontend Component Reusability: LocationForm Pattern

### Decision

Derive `LocationForm.tsx` and `LocationDetailView.tsx` from existing `CharacterForm.tsx` and `CharacterDetailView.tsx` patterns; reuse shadcn form components and validation framework.

### Rationale

- Existing form components (SeriesForm, BookForm, CharacterForm) follow consistent pattern:
  - React Hook Form for state management
  - shadcn Form and Input/Textarea/Select components
  - Consistent error handling and loading states
- Reuse reduces cognitive load and accelerates development
- Ensures visual/behavioral consistency across app entities

### Alternatives Considered

- **Greenfield component design**: Higher risk of divergent UX/patterns
- **Form builder library**: Too heavy for current project scope

### Implementation

- Base structure: `LocationForm.tsx` wraps React Hook Form + shadcn components
- Fields: name (required), description (optional), type (required select with 11 options), seriesId/bookId (optional multi-select)
- Containment picker: Separate `LocationContainmentManager.tsx` component (similar to `RelationshipManager.tsx` for character relationships)
- Validation: Real-time type validation, name uniqueness check via API on blur, containment validation on change

### Related Requirements

- FR-011: Dedicated location screen for CRUD
- FR-012: Manage containment relationships from location screen
- SC-001: User completes location CRUD in <2 minutes

---

## R5: Database Schema: LocationContainment Join Table Design

### Decision

Design LocationContainment as explicit join table with `(id, parent_location_id, child_location_id, created_at, updated_at)` for flexibility and audit trail.

### Rationale

- Self-referencing many-to-many on `Location` via explicit junction table (not a direct foreign key from Location to itself)
- Explicit table allows cascade delete handling, soft deletes, and audit timestamps
- Supports potential future features (e.g., containment weight, certainty level for uncertain hierarchies)
- Indexes on `(parent_location_id, created_at)` and `(child_location_id, created_at)` for efficient traversal

### Alternatives Considered

- **Direct self-referencing FK**: `Location.parent_location_id` simpler but limits to tree hierarchy (cannot express multi-parent containment)
- **Materialized path (path column on Location)**: Over-engineered for current scope; revisit if deep hierarchy queries become hot

### Implementation

- Create table: Location (id, name, description, type, series_id, book_id, is_deleted, deleted_at, created_at, updated_at)
- Create table: LocationContainment (id, parent_location_id FK→Location, child_location_id FK→Location, created_at, updated_at)
- Enforced constraints: Cycle prevention in application (DFS check before insert); no self-links
- Soft deletes on both tables; physical delete only on hard retention policy or admin action

### Related Requirements

- FR-007: Many-to-many self-referencing containment
- FR-008: Display direct children when viewing location
- FR-013/14: Validate graph integrity (self-links, cycles)

---

## R6: Series/Book Association Strategy

### Decision

Use explicit join tables `LocationSeries` and `LocationBook` (many-to-many) for flexibility and independent filtering.

### Rationale

- Spec clarification C5: Locations can be orphaned (no association), or associated with series and/or books independently
- Many-to-many allows location reuse across multiple series/books (e.g., "Inn at Crossroads" appears in Series A and Series B)
- Separate tables allow independent filtering and scoping (FR-011a: filter locations by series/book context)
- Simpler than union/polymorphic association pattern

### Alternatives Considered

- **Single hierarchy (Series > Books > Locations)**: Too restrictive; breaks cross-series reuse and orphaned locations
- **Denormalized location.series_id / location.book_id foreign keys**: Breaks many-to-many requirement

### Implementation

- Create table: LocationSeries (id, location_id FK→Location, series_id FK→Series, created_at, updated_at)
- Create table: LocationBook (id, location_id FK→Location, book_id FK→Book, created_at, updated_at)
- Helper queries: `LocationRepository.findBySeriesId(seriesId)` returns all locations in series (scoped list)
- Cascade: Soft delete series/book does not affect location; delete location removes its associations

### Related Requirements

- FR-009: Optionally associate location with series
- FR-010: Optionally associate location with book
- FR-010a/b: Orphaned locations remain visible globally
- FR-011a: Filter location list by series/book context

---

## R7: REST API Endpoint Design

### Decision

REST API follows standard resource patterns with filtering and nested relationships:

```
GET    /api/locations                        # List all locations (paginated, optional filters)
GET    /api/locations?seriesId={id}          # Filter by series (context-aware scoping)
GET    /api/locations/{id}                   # Read single location with full details
POST   /api/locations                        # Create location
PUT    /api/locations/{id}                   # Update location (name, description, type)
DELETE /api/locations/{id}                   # Delete location
GET    /api/locations/{id}/contained         # List locations directly in this location
POST   /api/locations/{id}/contained/{childId}   # Add containment relationship
DELETE /api/locations/{id}/contained/{childId}   # Remove containment relationship
POST   /api/locations/{id}/series/{seriesId}     # Associate location with series
DELETE /api/locations/{id}/series/{seriesId}     # Remove series association
POST   /api/locations/{id}/books/{bookId}        # Associate location with book
DELETE /api/locations/{id}/books/{bookId}        # Remove book association
```

### Rationale

- Nested resources (`/contained`, `/series`, `/books`) express relationships clearly
- GET `/api/locations/{id}` returns full `LocationDetailDTO` with all relationships to avoid N+1 queries
- Filter query params for context-aware scoping (FR-11a: show only series-associated locations when accessed from series context)

### Implementation

- Controllers: `LocationController`, `LocationContainmentController`, `LocationAssociationController`
- DTOs: `LocationDTO` (basic), `LocationDetailDTO` (with relationships), `LocationContainmentDTO`
- Error responses: 400 Bad Request for validation errors (name conflict, cycle detected, self-link), 404 Not Found, 409 Conflict for uniqueness violations

### Related Requirements

- FR-006: View location details
- FR-012: Manage containment from location screen
- FR-009/10a/b: Manage series/book associations

---

## R8: Client-Side Cycle Detection and Validation UI

### Decision

Implement client-side **pre-flight cycle detection** via `locationService.wouldCreateCycle(parentId, childId)` API call, with real-time visual feedback in `LocationContainmentManager.tsx`.

### Rationale

- Prevent accidental cycles with immediate feedback (UX improvement, per SC-002)
- API validates all writes (authoritative check); client-side is for UX only
- Disable "Add Relationship" button if cycle would result; show inline error message
- Pagination of potential parent options to avoid overwhelming dropdowns (max 100 candidates shown initially)

### Implementation

- Service method: `locationService.ts` → `wouldCreateCycle(parentId, childId)` → calls `GET /api/locations/{parentId}/would-create-cycle?childId={childId}`
- UI: `LocationContainmentManager.tsx` debounces parent selection (500ms), calls above, updates button/message state
- Feedback: Red error text "This would create a cycle. Choose a different location." or "Location is already contained here."

### Related Requirements

- SC-002: Assign/remove relationships without leaving screen
- FR-013/14: Validate self-links and cycles (server-side enforcement)

---

## Summary: No Remaining "NEEDS CLARIFICATION" Items

All research topics have been resolved with specific technical decisions documented above. The design is ready for Phase 1 artifact generation (data-model.md, contracts/, quickstart.md).

### Key Decisions Made

1. **DFS cycle detection** for acyclic graph validation
2. **2-tier pagination** (locations + direct children) for performance
3. **Application-level name uniqueness** enforcement (database trigger as safety net)
4. **Component reuse** from existing form patterns (CharacterForm, etc.)
5. **Explicit LocationContainment join table** with soft deletes
6. **Separate LocationSeries/LocationBook join tables** for independence
7. **RESTful nested resource design** for relationships
8. **Client-side pre-flight validation** with server authority

All decisions align with spec requirements and project architecture.
