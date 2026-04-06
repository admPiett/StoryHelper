# Feature Specification: Series and Book Management

**Feature Branch**: `001-series-book-management`  
**Created**: 2026-04-04  
**Status**: Draft  
**Input**: User description: "Introduce books concepts - I want to be able to work on several books or series at once. A book has a title, description and consists of a set of chapters that each have their own title, description and order number. A series is a set of books and also has a title. Books should have an order number within the series. All books must belong to a series. A book can go into a stand-alone series where it is the only member and where the series has the same title as the lone book in it. Characters belong to series but can be associated both with various books in that series and chapters in those books. The first page that load should be a screen to select a series. If the series has multiple books, it should then go to a screen that lets you select a book in that series or go to tab to see the characters in that series. Once a book is selected it should load a selection of chapters or again a tab where you can see the characters associated with that book. If a series only has a single book, selecting it should bring you directly to the book page. Characters can only be associated with a single series and can only have relationships with other characters in that series."

## Clarifications

### Session 2026-04-04

- Q: Should creating a new lone book auto-create a stand-alone series with the same title? -> A: Yes, auto-create by default.
- Q: What should happen when deleting a series with books, chapters, and character associations? -> A: Soft delete the series.
- Q: Should book/chapter order numbers be contiguous or only unique? -> A: Contiguous ordering is required.
- Q: Can a character belong to a series without any book/chapter links? -> A: No, each character must be linked to at least one book.
- Q: If reassigning a character to a different series, how are existing links handled? -> A: Reassignment is blocked while associations/relationships exist.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Select and Navigate Story Context (Priority: P1)

As a writer, I want to choose a series first and then navigate to the correct next screen (book selection or directly into a single-book series) so I can quickly enter the relevant story context.

**Why this priority**: Series-first navigation is the entry point for all other work and prevents editing content in the wrong story world.

**Independent Test**: Create one series with a single book and one series with multiple books; confirm the first page always shows series selection, then confirm navigation differs by series size.

**Acceptance Scenarios**:

1. **Given** multiple available series, **When** the user opens the app, **Then** the first screen shows a list of series to choose from.
2. **Given** a selected series with exactly one book, **When** the user selects that series, **Then** the app opens that book's page directly.
3. **Given** a selected series with two or more books, **When** the user selects that series, **Then** the app opens a book selection screen with a series-characters tab.

---

### User Story 2 - Organize Books and Chapters (Priority: P2)

As a writer, I want to structure each series into ordered books and each book into ordered chapters so my story bible mirrors reading/writing order.

**Why this priority**: Ordered structure is core to planning and tracking narrative progression.

**Independent Test**: Create a series, add multiple books with order values, select one book, add chapters with order values, and verify ordered display.

**Acceptance Scenarios**:

1. **Given** an existing series, **When** the user creates books with order numbers, **Then** each book is stored under that series and displayed in order.
2. **Given** an existing book, **When** the user creates chapters with order numbers, **Then** each chapter is stored under that book and displayed in order.
3. **Given** a stand-alone book use case, **When** the user creates a lone book, **Then** the system supports it by placing the book in a single-book series with matching title.

---

### User Story 3 - Scope Characters to Series, Books, and Chapters (Priority: P3)

As a writer, I want characters constrained to one series while still linking them to specific books and chapters in that series so references stay consistent and searchable.

**Why this priority**: Character consistency across a shared world is essential and prevents accidental cross-series contamination.

**Independent Test**: Assign characters to a series, then associate them with books and chapters in that series; verify that cross-series associations and relationships are rejected.

**Acceptance Scenarios**:

1. **Given** a character assigned to series A, **When** the user associates that character with a book or chapter in series A, **Then** the association is allowed.
2. **Given** a character assigned to series A, **When** the user attempts association with a book or chapter in series B, **Then** the system blocks the action.
3. **Given** two characters in different series, **When** the user attempts to create a relationship between them, **Then** the system blocks the relationship.

---

### User Story 4 - View Character Tabs by Scope (Priority: P3)

As a writer, I want character views at both series and book levels so I can see broad cast membership and focused per-book participation.

**Why this priority**: Scoped views improve discoverability and reduce context switching while writing.

**Independent Test**: In a multi-book series, open the series page and confirm series-character tab; open a book and confirm book-character tab with only associated characters.

**Acceptance Scenarios**:

1. **Given** a multi-book series, **When** the user opens the series page, **Then** a tab shows characters in that series.
2. **Given** a selected book, **When** the user opens that book page, **Then** a tab shows characters associated with that book.

### Edge Cases

- Series has zero books: selecting the series shows an empty-state prompt to create the first book.
- Missing or duplicate order positions for books in a series or chapters in a book: system prevents save and requests contiguous ordering.
- A chapter exists but no characters are associated: chapter remains valid and character tab shows empty state.
- Deleting a series marks it inactive and hides it from default views without physically removing child records.
- Converting a stand-alone series into multi-book by adding a second book preserves existing book/chapter/character associations.
- Reassigning a character with existing relationships or book/chapter links is blocked until those links are removed.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: System MUST support creating, updating, listing, and deleting series with a required title and optional description.
- **FR-002**: System MUST require every book to belong to exactly one series.
- **FR-003**: System MUST support creating, updating, listing, and deleting books with title, optional description, and required order number within the parent series.
- **FR-004**: System MUST enforce contiguous positive book order numbers within the same series.
- **FR-005**: System MUST support creating, updating, listing, and deleting chapters with title, optional description, and required order number within the parent book.
- **FR-006**: System MUST enforce contiguous positive chapter order numbers within the same book.
- **FR-007**: System MUST support a stand-alone series pattern where a series may contain exactly one book and share the same title as that lone book, and MUST auto-create this stand-alone series when a lone book is created outside an existing series.
- **FR-008**: System MUST present series selection as the first screen after application load.
- **FR-009**: System MUST navigate directly to the single book page when a selected series contains exactly one book.
- **FR-010**: System MUST navigate to a book selection screen when a selected series contains multiple books.
- **FR-011**: System MUST provide a series-level characters tab from the series context.
- **FR-012**: System MUST provide a book-level characters tab from the selected book context.
- **FR-013**: System MUST require each character to belong to exactly one series.
- **FR-014**: System MUST allow associating a character with one or more books in the same series as the character.
- **FR-015**: System MUST allow associating a character with one or more chapters whose books are in the same series as the character.
- **FR-016**: System MUST prevent associating characters to books or chapters outside their series.
- **FR-017**: System MUST prevent relationships between characters that do not belong to the same series.
- **FR-018**: System MUST preserve existing character-series ownership when assigning or removing book/chapter associations.
- **FR-019**: System MUST require every character to be associated with at least one book in its series.
- **FR-020**: System MUST block changing a character's series while the character has any relationships, book associations, or chapter associations.
- **FR-021**: System MUST display books ordered by book order number and chapters ordered by chapter order number.
- **FR-022**: System MUST provide clear validation feedback when contiguous ordering or cross-series rules are violated.
- **FR-023**: System MUST soft-delete series rather than hard-delete them and MUST exclude soft-deleted series from default list views.

### Key Entities *(include if feature involves data)*

- **Series**: Story grouping with title and optional description; parent of books and owner scope for characters.
- **Book**: Work unit within a series with title, optional description, and order number unique within its series.
- **Chapter**: Subdivision of a book with title, optional description, and order number unique within its book.
- **Character**: Existing entity now scoped to exactly one series.
- **Character-Book Association**: Link between a character and a book, valid only when both are in the same series.
- **Character-Chapter Association**: Link between a character and a chapter, valid only when the chapter's book is in the character's series.
- **Character Relationship**: Existing directional relationship between two characters, now constrained to same-series pairs only.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 95% of users can select a series and reach the correct next screen (book picker or direct book page) in under 10 seconds.
- **SC-002**: 100% of attempted cross-series character associations are blocked with clear validation messaging.
- **SC-003**: 100% of attempted cross-series character relationships are blocked.
- **SC-004**: 95% of users can create a new series, add at least one book, and add at least one chapter in under 5 minutes without assistance.
- **SC-005**: In usability testing, at least 90% of users correctly identify where to view series-level characters and book-level characters on first attempt.

## Assumptions

- Existing character management remains available and is extended with series ownership and scoped associations.
- This feature covers data model and user flows for selection, organization, and association; deeper analytics/reporting is out of scope.
- Users can create and manage multiple series in one account/workspace.
- Deletion behavior follows existing product data-safety conventions, with user-visible confirmation before destructive actions.
- Existing relationship types remain unchanged; only series-scope validation is added.
