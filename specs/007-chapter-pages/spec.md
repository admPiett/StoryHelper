# Feature Specification: Chapter Pages

**Feature Branch**: `007-chapter-pages`  
**Created**: 2026-12-17  
**Status**: Implemented  
**Input**: User description: "I want to completely change how books and chapters are displayed/edited. Lets start with chapters. Chapters should have their own whole page(s). There should be an overview page which tells you the name, the description, the pov character(s), important events/locations and the purpose of the chapter. Then there should be a detail page that is broken down into sections for characters, events and locations which you should include details on their relationship to the chapter. There should be an outline page where the user can outline the chapter. Finally, there should be a free text page where the user can write the chapters. The outline and text of the chapters should be versionable but only when the user explicitly states they want to save something as a new version."

## Clarifications

### Session 2026-12-17

- Q: What shape should the outline take? → A: Nested bullets: an indentable list of beats (Tab/Shift+Tab to nest, drag to reorder).
- Q: Which editor for the chapter text? → A: Rich text (bold, italic, headings, lists, quotes, scene breaks, word count).
- Q: What can the user do with saved versions? → A: View, compare with the current draft, and restore.
- Decision: the overview is derived from the details page rather than entered twice. POV characters are characters whose role in the chapter is "Point of view"; important events and locations are the ones marked **Key** on the details page.
- Decision: the outline and text each keep a working draft that saves automatically while the user edits. Only **Save as new version** creates a version. Restoring a version replaces the draft and leaves the version list unchanged; the user is offered "save the current draft as a version first".
- Decision: event links reuse the existing `event_chapters` table (adding role, key flag and notes) rather than a second table, so the Events page and the chapter page always agree. Linking an event from a chapter also links it to the chapter's book and series, as event links require.
- Decision: chapters are still created from the book page (title, position, description) and then opened on their own page; editing and deleting move to the chapter page.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Chapter Overview (Priority: P1)

As a writer, I want each chapter to have its own page that shows at a glance what it is, what it's for, whose point of view it's told from, and what matters in it.

**Independent Test**: Open a chapter from its book, see its name, description, purpose, POV characters, key events and key locations; edit the title, position, description and purpose; move to the next chapter.

**Acceptance Scenarios**:

1. **Given** a book with chapters, **When** the user opens a chapter, **Then** they see its own page with a breadcrumb (series › book › chapter N of M), previous/next chapter buttons and tabs for Overview, Details, Outline and Write.
2. **Given** a chapter with a POV character and events and locations marked key, **When** the user views the overview, **Then** only those appear in the POV, Key events and Key locations panels.
3. **Given** the overview, **When** the user edits the purpose and saves, **Then** the new purpose is shown, and leaving the purpose out of an update keeps it.
4. **Given** the overview, **When** the user deletes the chapter and confirms, **Then** its outline, text and versions are deleted, later chapters move up one place, and the user returns to the book.

### User Story 2 - Chapter Details (Priority: P1)

As a writer, I want to record which characters, events and locations are in a chapter and how each features in it.

**Acceptance Scenarios**:

1. **Given** the details page, **When** the user adds a character from the series with a role, **Then** it appears in the Characters section with that role and a notes box.
2. **Given** a linked item, **When** the user changes its role, ticks **Key**, or edits its notes and leaves the box, **Then** the change is saved.
3. **Given** a character from another series, **When** the user tries to link it, **Then** it is refused.
4. **Given** an event linked to a chapter with a role and notes, **When** the event is edited on the Events page, **Then** the chapter link keeps its role and notes.
5. **Given** a linked item, **When** the user removes it, **Then** it leaves the chapter, with an Undo that restores it with its role and notes.

### User Story 3 - Outline (Priority: P2)

As a writer, I want to outline a chapter as nested beats and keep versions of the outline when I choose.

**Acceptance Scenarios**:

1. **Given** the outline page, **When** the user types a beat and presses Enter, Tab or Shift+Tab, **Then** a new beat starts, or the beat nests or un-nests with its children.
2. **Given** a beat, **When** the user presses Alt+↑/↓ or drags its handle, **Then** it moves with its children.
3. **Given** changes to the outline, **When** the user pauses typing, **Then** the draft is saved and no version is created.

### User Story 4 - Write (Priority: P2)

As a writer, I want to write the chapter in a word-processor-style editor and save versions of it when I choose.

**Acceptance Scenarios**:

1. **Given** the write page, **When** the user types and formats text, **Then** the draft saves automatically and the word count updates.
2. **Given** the write or outline page, **When** the user chooses **Save as new version** with an optional label, **Then** a numbered version is saved and listed newest first.
3. **Given** a saved version, **When** the user views, compares or restores it, **Then** they can read it, see words or lines added and removed since that version, or replace the draft with it after confirming.

### Edge Cases

- A long chapter (hundreds of KB of text) must save; request bodies up to 16 MB are accepted.
- Leaving the page or closing the tab with unsaved changes: a pending save is sent on leaving, and the browser warns before closing the tab.
- A save that fails shows an error beside the editor and keeps the text.
- An outline that isn't a list of `{text, depth}` items, deeper than 8 levels or longer than 2,000 items is refused.
- Deleted events and locations drop off the chapter pages.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Each chapter MUST have its own page with Overview, Details, Outline and Write tabs, and previous/next chapter navigation.
- **FR-002**: Chapters MUST have an optional purpose.
- **FR-003**: The overview MUST show name, description, purpose, POV characters, key events and key locations, plus outline and text word counts, last-saved time and version counts.
- **FR-004**: Characters MUST be linkable to a chapter with a role (Point of view, Major, Minor, Mentioned) and notes; only characters from the chapter's series.
- **FR-005**: Events MUST be linkable with a role (Happens here, Flashback, Referenced, Foreshadowed), a key flag and notes.
- **FR-006**: Locations MUST be linkable with a role (Main setting, Setting, Mentioned), a key flag and notes.
- **FR-007**: The outline MUST be a nested list of beats, editable from the keyboard and by dragging.
- **FR-008**: The text MUST be edited in a rich-text editor with headings, lists, quotes, scene breaks and a word count.
- **FR-009**: The outline and text MUST each save a working draft automatically, and MUST create a version only when the user explicitly saves one.
- **FR-010**: Versions MUST be numbered per chapter and document, may carry a label, and MUST be viewable, comparable with the current draft, and restorable.
- **FR-011**: Deleting a chapter MUST delete its drafts, versions and links.

### Key Entities

- **Chapter**: gains `purpose`.
- **Character–chapter link** (`character_chapters`): gains `role`, `notes`.
- **Event–chapter link** (`event_chapters`): gains `role`, `important`, `notes`.
- **Location–chapter link** (`location_chapters`, new): `role`, `important`, `notes`.
- **Chapter document** (`chapter_documents`, new): one working draft per chapter and kind (`OUTLINE` as JSON `[{id, text, depth}]`, `TEXT` as HTML), with a word count.
- **Chapter version** (`chapter_versions`, new): numbered snapshot of a chapter document, with optional label and word count.

## Success Criteria *(mandatory)*

- **SC-001**: A writer can go from the book page to a chapter's overview in one click and between its tabs without reloading.
- **SC-002**: No version is ever created without the writer choosing **Save as new version**.
- **SC-003**: Edits survive leaving the page: anything typed is saved within about a second of pausing, or on leaving.

## Not in Scope

- Chapters in the navigation panel.
- Deleting or renaming individual versions.
- Comments, suggestions, or collaborative editing of the text.

## Book Pages (follow-up)

**Input**: "now do the same for books. There should be a chapters page that shows the chapters and the description field."

- Decision: books get the same four-tab layout, with **Chapters** in place of **Write**. A book's text is its chapters, so there is no separate book text document.
- Decision: the book **Outline** is versioned exactly like a chapter's (draft saves as you go; versions only on **Save as new version**).
- Decision: **Chapters** lists every chapter with its description, edited in place, along with POV characters and word counts. Chapters are created, reordered and deleted here.
- Decision: book links reuse `character_books`, `event_books` and `location_books` (adding role, key flag and notes), so the character, event and location pages stay in agreement. Existing rules still hold: a character stays in at least one book, an event linked to a book is linked to its series, and a location's name is unique within a book.
- Decision: an event can't be removed from a book while one of that book's chapters still has it.
- Decision: the overview's "Main characters" are those whose role in the book is Point of view or Major.
