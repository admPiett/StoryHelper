# Feature Specification: More Edit Controls for Series and Characters

**Feature Branch**: `002-series-character-edit-controls`  
**Created**: 2026-04-04  
**Status**: Draft  
**Input**: User description: "More edit controls - I want an option on the main screen that allows the creation of new series. I should also be able to edit characters from the character pages. When creating/editing a character I should be able to alter all the fields of the characters table."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Create Series from Main Screen (Priority: P1)

As a writer, I want to create a new series directly from the main series screen so I can begin organizing books and chapters without leaving the primary workflow.

**Why this priority**: This is the first entry point for new content. Without it, users cannot start new story structures quickly from the place they naturally begin.

**Independent Test**: From the main screen, create a new series with required information and confirm it appears in the series list immediately and can be selected for navigation.

**Acceptance Scenarios**:

1. **Given** I am on the main series screen, **When** I choose "Create Series" and submit valid details, **Then** the new series is created and visible in the main list.
2. **Given** I submit an invalid or incomplete series form, **When** validation runs, **Then** I receive clear feedback and no new series is created.

---

### User Story 2 - Edit Character from Character Pages (Priority: P2)

As a writer, I want to edit an existing character directly from character-focused pages so I can maintain character details in context while reviewing cast information.

**Why this priority**: Character maintenance is a frequent task. Providing edit controls where users view characters reduces friction and context switching.

**Independent Test**: Open a character from a character page, edit one or more values, save, and verify the updated values are shown immediately on the same page and persist after refresh.

**Acceptance Scenarios**:

1. **Given** I am viewing a character on a character page, **When** I choose "Edit" and save valid changes, **Then** the character details update successfully.
2. **Given** an update fails validation, **When** I submit invalid changes, **Then** I see a specific validation error and existing saved data remains unchanged.

---

### User Story 3 - Full Character Field Editing (Priority: P3)

As a writer, I want character create and edit forms to support every field in the character record so I can keep complete profile information in one place.

**Why this priority**: Completeness of character data is core to the product value, but this depends on having access to creation/editing surfaces first.

**Independent Test**: Create a character with all available fields populated, then edit each field, save, and confirm all field-level changes are persisted and displayed accurately.

**Acceptance Scenarios**:

1. **Given** I open character create or edit, **When** I view the form, **Then** every character field is available for input or modification.
2. **Given** I save updates across multiple fields, **When** the operation succeeds, **Then** all modified values are retained and reflected in character views.

### Edge Cases

- Creating a series with a duplicate title (case-insensitive): system blocks creation and explains the conflict.
- Creating a series with leading/trailing whitespace in title: system normalizes input and validates consistently.
- Editing a character that was deleted or moved out of scope by another user/session: system shows a not-available message and prevents overwrite.
- Submitting character updates with all name fields blank (if naming rule requires at least one): system blocks save with a clear requirement message.
- Clearing optional character fields during edit: system allows removal of optional values without affecting required fields.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: System MUST provide a visible "Create Series" action on the main series screen.
- **FR-002**: System MUST allow users to enter series title and description and submit series creation from the main screen.
- **FR-003**: System MUST validate series creation input before saving and return clear, field-relevant error messages when invalid.
- **FR-004**: System MUST display newly created series in the main series list immediately after successful creation.
- **FR-005**: System MUST provide an "Edit Character" action on the series characters tab, book characters tab, and standalone characters page.
- **FR-006**: System MUST allow editing of all character record fields except series assignment.
- **FR-007**: System MUST allow creation of new characters with all fields available in the character record.
- **FR-008**: System MUST preserve unchanged character fields when only a subset of fields is edited.
- **FR-009**: System MUST provide user-visible success feedback for successful series creation and character create/edit actions.
- **FR-010**: System MUST provide user-visible error feedback for failed series creation and character create/edit actions.
- **FR-011**: System MUST persist character changes so updated values are available after page reload.
- **FR-012**: System MUST prevent invalid updates from overwriting existing character data.
- **FR-013**: System MUST treat duplicate series titles as conflicts using case-insensitive comparison.
- **FR-014**: System MUST keep a character's series assignment fixed during edit operations.

### Key Entities *(include if feature involves data)*

- **Series**: A top-level story container shown on the main screen; includes identifying information used for selection and navigation.
- **Character**: A person/profile record linked to story context, containing all editable profile fields used in create/edit workflows.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 95% of users can create a new series from the main screen in under 60 seconds on first attempt.
- **SC-002**: 95% of valid character edit submissions complete successfully without retry.
- **SC-003**: 100% of character fields defined in the data model are available in both character create and character edit forms.
- **SC-004**: At least 90% of failed create/edit attempts present an actionable error message that users can resolve without leaving the page.

## Assumptions

- The existing permission model allows current users to create series and edit characters.
- "Main screen" refers to the primary series selection screen currently used as the app entry point.
- Current character data rules remain in effect (for example, any existing required-name constraints).
- Existing character pages remain the primary place users review and maintain character details.
- Series creation includes title and description in this feature scope.
