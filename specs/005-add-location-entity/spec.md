# Feature Specification: Add Location Entity

**Feature Branch**: `005-add-location-entity`  
**Created**: 2026-04-15  
**Status**: Draft  
**Input**: User description: "Add location entity - I want to create new entity called location. A location can have a name, a description and a type. The allowed types are: Inn, House, Building, Farm, Town, City, Region, Country, Island, Mountain, Landmass. A location has a 'in' relationship with other locations. A location can be in multiple other locations and a location can have multiple locations that are 'in' it. A location can be associated with a series and/or a book. There should be a screen to add/edit/read/delete a location as well decide what other locations it is in. When viewing a location, all of the locations that are in it should be listed."

## Clarifications

### Session 2026-04-15

- Q: Should containment links allow self-links/cycles? → A: Block self-links and any cycle creation (enforce acyclic graph).
- Q: How should location names be unique? → A: Names must be unique only within the same book/series association scope.
- Q: How should the location list be filtered/scoped? → A: When viewing locations, scope the list to locations associated with the current series/book context.
- Q: What happens when deleting a location with containment relationships? → A: Deleting a location removes it but leaves its "in" relationships broken (orphaned); users must manually clean up references.
- Q: How should orphaned locations (not associated with any series/book) be treated? → A: Orphaned locations remain visible and searchable globally; any user can link them to their series/book.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Create and Manage Locations (Priority: P1)

As a story author, I want to create locations with a name, description, and type so that I can build up the geography of my fictional world.

**Why this priority**: Core CRUD capability. Without the ability to create and store locations, no other location features are possible.

**Independent Test**: Can be fully tested by creating a location with each allowed type, reading it back, editing it, and deleting it — without any association or relationship features needed.

**Acceptance Scenarios**:

1. **Given** I am on the locations screen within a series context, **When** I view the location list, **Then** only locations associated with that series are displayed.
2. **Given** an existing location, **When** I open it and update any field, **Then** the changes are saved and reflected immediately.
3. **Given** an existing location within a series context, **When** I choose to delete it, **Then** it is removed from the system (or its association with the current series is removed, depending on scope).
4. **Given** I try to save a location without a name, **When** I submit, **Then** a validation error is shown and the location is not saved.
5. **Given** I am creating a location, **When** I open the type selector, **Then** the available types are exactly: Inn, House, Building, Farm, Town, City, Region, Country, Island, Mountain, Landmass.
6. **Given** I have two locations with the same name in different series, **When** I view each series individually, **Then** I see the appropriate location for each series.
7. **Given** I try to create a location with a name that already exists in the same series/book scope, **When** I submit, **Then** a validation error prevents the save.

---

### User Story 2 - Define Containment Relationships Between Locations (Priority: P2)

As a story author, I want to indicate that one location is "in" another (e.g., an Inn is in a Town, a Town is in a Region) so that I can model the spatial structure of my world.

**Why this priority**: Relationships are the distinguishing feature of this entity. Once core CRUD exists, the "in" relationship is the next most valuable capability.

**Independent Test**: Can be fully tested by creating two locations and linking one as being contained in the other, then viewing both to confirm the relationship is reflected on each side.

**Acceptance Scenarios**:

1. **Given** an existing location, **When** I assign it to one or more other locations using the "in" relationship and save, **Then** those relationships are persisted.
2. **Given** a location that contains other locations, **When** I view that location, **Then** a list of all locations "in" it is displayed.
3. **Given** a location, **When** I view it, **Then** the locations it is "in" are also shown.
4. **Given** I remove a containment relationship, **When** I view the affected locations, **Then** neither location lists the other under that relationship.
5. **Given** I assign Location A as being "in" Location B and also "in" Location C, **When** I view Location A, **Then** both Location B and Location C appear as containing locations.

---

### User Story 3 - Associate Locations with a Series or Book (Priority: P3)

As a story author, I want to associate a location with one or more series and/or books so that I can track which parts of my world appear in each work.

**Why this priority**: Useful organisational context, but the location entity and its relationships have standalone value.

**Independent Test**: Can be fully tested by creating a location and linking it to an existing series and/or book, then verifying the associations appear correctly on the location.

**Acceptance Scenarios**:

1. **Given** an existing location and an existing series, **When** I associate the location with the series and save, **Then** the association is visible on the location.
2. **Given** an existing location and an existing book, **When** I associate the location with the book and save, **Then** the association is visible on the location.
3. **Given** a location associated with both a series and a book, **When** I view the location, **Then** both associations are displayed.
4. **Given** a location has a series association, **When** I remove that association, **Then** it no longer appears on the location.

---

### Edge Cases

- Attempting to create a self-link (Location A in Location A) must be blocked with a validation error.
- Attempting to create any cyclic path (e.g., A in B, B in C, C in A) must be blocked with a validation error.
- When a location is deleted, any containment relationships where that location was a parent or child become orphaned (broken references); the system MUST handle this gracefully without cascading deletion.
- How does the system handle a location with a very large number of sub-locations?
- How does the system behave when a location is associated with a book that belongs to an unassociated series (or no series)?

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The system MUST allow users to create a location with a name, description, and type.
- **FR-002**: The system MUST restrict location type to exactly one of: Inn, House, Building, Farm, Town, City, Region, Country, Island, Mountain, Landmass.
- **FR-003**: The system MUST require a name for every location; description is optional.
- **FR-003a**: The system MUST enforce that within a single book or series, location names are unique (no two locations with the same name in the same scope).
- **FR-003b**: The system MUST allow the same location name to appear in different books or series.
- **FR-004**: The system MUST allow users to edit an existing location's name, description, and type.
- **FR-005**: The system MUST allow users to delete a location.
- **FR-005a**: When a location is deleted, any containment relationships involving that location MUST be removed (orphaned); the system MUST not cascade-delete other locations.
- **FR-005b**: The system SHOULD provide user feedback or warnings if a location has active containment relationships before deletion.
- **FR-006**: The system MUST allow users to view a location's details including: name, description, type, the locations it is "in", and the locations that are "in" it.
- **FR-007**: The system MUST allow a location to be associated with zero or more other locations via an "in" containment relationship (many-to-many, self-referencing).
- **FR-008**: When viewing a location, the system MUST display all locations that are directly "in" that location.
- **FR-009**: The system MUST allow a location to be optionally associated with one or more series.
- **FR-010**: The system MUST allow a location to be optionally associated with one or more books.
- **FR-010a**: Locations with no series or book association (orphaned) MUST remain visible and searchable globally.
- **FR-010b**: Any user MUST be able to create a location without initially associating it with a series/book and add associations later.
- **FR-011**: The system MUST provide a dedicated screen for creating, viewing, editing, and deleting locations.
- **FR-011a**: When a user accesses the locations screen from within a series or book context, the location list MUST be filtered to show only locations associated with that series/book.
- **FR-011b**: The system MUST allow navigation to locations from both the global location management screen and from within specific series/book contexts.
- **FR-012**: The system MUST allow users to manage containment relationships ("in") from the location screen.
- **FR-013**: The system MUST reject containment self-links (a location cannot be "in" itself).
- **FR-014**: The system MUST reject containment updates that introduce cycles in the containment graph.

### Key Entities

- **Location**: A named place in the fictional world. Attributes: name (required), description (optional), type (required, fixed list of 11 values). Has a many-to-many self-referencing "in" relationship with other Locations. Can be optionally associated with Series and Books.
- **Location Containment**: Represents the relationship that one Location is spatially "in" another Location (many-to-many, self-referencing on Location).
- **Series** *(existing)*: A collection of books. A location may be associated with zero or more series.
- **Book** *(existing)*: A single written work. A location may be associated with zero or more books.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: A user can create, view, edit, and delete a location in under 2 minutes using the location screen.
- **SC-002**: A user can assign and remove containment relationships between locations without navigating away from the location screen.
- **SC-003**: When viewing a location, all locations directly contained within it are listed without additional navigation.
- **SC-004**: All 11 allowed location types are selectable when creating or editing a location, and no other type values can be submitted.
- **SC-005**: Series and book associations can be added or removed from the location screen in a single interaction.

## Assumptions

- Description is optional; name and type are required.
- Location names must be unique within a book or series scope, but may repeat across different scopes.
- When accessing locations through a series or book context, the location list shows only locations associated with that scope (filtered view).
- Locations can be created without any series/book association (orphaned state) and remain discoverable globally.
- Deleting a location breaks its containment relationships but does not cascade-delete or affect other locations.
- Circular containment relationships and self-links are invalid and must be blocked.
- Deleting a location removes its containment relationships but does not cascade-delete other locations.
- The Series and Book entities already exist in the system; this feature adds association links between Location and those entities.
- Book and series associations are independent — a location can be linked to a book without being linked to that book's series.
- The location screen is accessible from the main navigation, consistent with how existing entities (e.g., characters) are accessed.
