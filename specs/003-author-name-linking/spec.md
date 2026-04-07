# Feature Specification: Author Name Linking in Descriptions

**Feature Branch**: `003-author-name-linking`  
**Created**: 2026-04-05  
**Status**: Draft  
**Input**: User description: "author name linking - I want to have the ability that when writing a description for series, book, chapter or character I can link to another character by their name. This should be done when I type '{{' then there name followed by '}}'. This should be an html link that opens the characters page. Also, when created, characters should have references back to the item where they are mentioned. When I type '{{' I should have a type ahead lookup of character names."

## Clarifications

### Session 2026-04-05

- Q: How should duplicate character names be handled during mention insertion? -> A: Require explicit disambiguation in type-ahead and selection.
- Q: How should mention identity be stored and resolved over time? -> A: Resolve to character ID at insert/save time.
- Q: How should mentions behave when a linked character is deleted? -> A: Render as non-clickable missing references while preserving source text and reference metadata.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Insert Character Mentions While Writing (Priority: P1)

As a writer, I want to type `{{` and quickly find character names so I can insert mentions without leaving the description editor.

**Why this priority**: Mention entry is the core authoring interaction and is required before links and back-references can provide value.

**Independent Test**: Open any supported description field, type `{{`, select a suggested character, and save; confirm the saved text includes a valid linked character mention.

**Acceptance Scenarios**:

1. **Given** a description editor for series, book, chapter, or character, **When** the user types `{{`, **Then** a type-ahead list of character names appears.
2. **Given** a visible type-ahead list, **When** the user selects a character name, **Then** the editor inserts a completed mention token for that character.
3. **Given** no character names match the typed text after `{{`, **When** the user continues typing, **Then** the system shows an empty-state message and does not insert invalid mentions.

---

### User Story 2 - Render Mentions as Character Links (Priority: P2)

As a reader/editor, I want saved character mentions to render as links so I can jump directly to character information.

**Why this priority**: Link rendering turns mentions into navigable references and provides immediate value in reading and editing workflows.

**Independent Test**: Save a description containing one or more valid mention tokens and open the view mode; verify each mention renders as a clickable HTML link that opens the characters page.

**Acceptance Scenarios**:

1. **Given** a saved description with valid mention tokens, **When** the description is displayed, **Then** each mention renders as an HTML anchor link.
2. **Given** a rendered mention link, **When** the user clicks the link, **Then** the characters page opens focused on the linked character context.
3. **Given** plain text that resembles mention syntax but is invalid, **When** the description is displayed, **Then** that text remains plain text and is not rendered as a link.

---

### User Story 3 - Track Where Characters Are Mentioned (Priority: P3)

As a writer, I want each character to show where they are mentioned so I can understand cross-references across series, books, chapters, and other characters.

**Why this priority**: Back-references support editing quality and consistency checks once mention creation and link rendering are in place.

**Independent Test**: Create mentions to a character from at least two different item types, open that character view, and confirm it lists all mention sources.

**Acceptance Scenarios**:

1. **Given** descriptions in different entities mention the same character, **When** that character record is viewed, **Then** a references section lists all source items where the character is mentioned.
2. **Given** a mention is removed from a source description and saved, **When** the character record is viewed, **Then** the removed source no longer appears in references.

### Edge Cases

- Mention syntax with extra spaces (for example `{{  Name  }}`) is normalized and resolved consistently.
- Multiple mentions to the same character in one description produce one source reference entry, not duplicates.
- Mentions to deleted or unavailable characters are displayed as non-clickable text with clear fallback labeling.
- Partial mention input (for example only `{{`) is not converted into a link when saving.
- Special characters and punctuation in character names are handled by lookup and matching rules.
- Deleted-character mentions remain visible in source descriptions and are marked as missing references rather than silently removed.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: System MUST support character mention syntax in description fields for series, books, chapters, and characters.
- **FR-002**: System MUST trigger character type-ahead suggestions when users type `{{` in supported description fields.
- **FR-003**: System MUST filter type-ahead results by the text typed after `{{` using character names.
- **FR-004**: System MUST allow users to select a suggestion and insert a completed mention token into the description.
- **FR-005**: System MUST preserve valid mention tokens when descriptions are saved and reloaded.
- **FR-006**: System MUST render valid mention tokens as HTML links in description display views.
- **FR-007**: System MUST open the characters page when a mention link is activated.
- **FR-008**: System MUST associate each valid mention with the specific referenced character record.
- **FR-009**: System MUST maintain character back-references to all source entities where that character is mentioned.
- **FR-010**: System MUST update back-references when source descriptions are edited, including removing stale references.
- **FR-011**: System MUST show character reference sources grouped or labeled by source type (series, book, chapter, character).
- **FR-012**: System MUST prevent invalid or unresolved mention tokens from rendering as links.
- **FR-013**: System MUST provide clear empty-state behavior when type-ahead has no matching characters.
- **FR-014**: System MUST handle multiple mentions in the same description and across multiple descriptions.
- **FR-015**: System MUST require explicit user selection when multiple characters share the same display name to ensure unambiguous linking.
- **FR-016**: System MUST resolve and persist each valid mention to an immutable character identifier at insert/save time.
- **FR-017**: System MUST continue rendering links and back-references correctly after character display-name changes.
- **FR-018**: System MUST render mentions to deleted or unavailable linked characters as non-clickable missing references.
- **FR-019**: System MUST preserve source mention text and mention-source metadata when a linked character becomes unavailable.

### Key Entities *(include if feature involves data)*

- **Character Mention**: A structured reference from a description to a specific character, stored using character identity.
- **Mention Source**: The entity containing the description where a mention appears (series, book, chapter, or character).
- **Character Reference Index**: A derived mapping that links a character to all mention sources where it appears.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 95% of mention insertions are completed in under 5 seconds from typing `{{` to selection.
- **SC-002**: 100% of valid saved mentions render as clickable character links in display mode.
- **SC-003**: 100% of clicked mention links navigate users to the characters page.
- **SC-004**: 100% of character reference lists accurately reflect current mentions after create, update, and delete operations on source descriptions.

## Assumptions

- The characters page already exists and can accept navigation context for a selected character.
- Description editors for series, book, chapter, and character are within current feature scope.
- Mention matching is based on character display names and internal character identity, not raw free text alone.
- Existing access controls for reading descriptions and characters remain unchanged.
