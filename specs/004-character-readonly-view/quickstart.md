# Quickstart: Read-Only Character Detail View

## Prerequisites

1. Backend running locally.
2. Frontend running locally.
3. Seed data includes at least two characters, with one biography containing a valid character mention.

## User Journey Validation

### P1: Open a character in read-only detail mode

1. Open the characters screen.
2. Select a character to view details.
3. Verify the app opens a read-only detail view for that character.
4. Verify identity and profile fields are visible.
5. Verify there are no edit buttons, save actions, or inline editable controls in the read-only view.

### P1 Edge: Direct navigation to character detail URL

1. Navigate directly to `/characters/<existing-id>`.
2. Verify the character detail view loads correctly without requiring prior list interaction.
3. Refresh the browser on that route.
4. Verify the same character detail view still loads correctly.

### P2: Navigate through linked mentions

1. Open a character whose biography contains a valid mention.
2. Verify the valid mention is rendered as a hyperlink.
3. Select the mention.
4. Verify the app replaces the current detail view in the same tab with the referenced character's read-only detail view.

### P2 Edge: Invalid or unresolved mentions

1. Open a character whose biography contains an unresolved mention.
2. Verify the unresolved mention is displayed as text, not as a broken link.
3. Verify the rest of the detail page remains usable.

### P3: Missing character route

1. Navigate directly to `/characters/999999` or another non-existent ID.
2. Verify the app shows a clear not-found state.
3. Verify the user has a way to return to the characters listing or previous context.

## Regression Checks

1. Existing character creation and edit workflows still function from their current entry points.
2. Existing mention rendering outside the read-only detail flow still works.
3. Existing references loading for a viewed character still works.
4. Existing characters listing and search behavior remain unchanged.
