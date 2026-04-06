# Quickstart: More Edit Controls for Series and Characters

## Prerequisites

1. Backend running on local development profile.
2. Frontend running locally.
3. Existing seed data loaded with at least one series/book/character.

## User Journey Validation

### P1: Create Series from Main Screen

1. Open the main series screen.
2. Click the create-series action.
3. Enter:
   - Title: `Chronicles of Ember`
   - Description: `Standalone fantasy saga`
4. Submit.
5. Verify:
   - Success feedback is shown.
   - New series appears in the main list without manual refresh.

### P1 Edge: Duplicate Series Title (Case-insensitive)

1. Attempt to create another series with title `chronicles of ember`.
2. Verify:
   - Creation is blocked.
   - Error explains duplicate title conflict.

### P2: Edit Character from Required Character Pages

1. Open character from series characters tab and choose edit.
2. Update a subset of fields (for example biography and eye color), save.
3. Repeat from book characters tab and standalone characters page.
4. Verify for each location:
   - Success feedback appears.
   - Updated values appear immediately.
   - Data remains updated after refresh.

### P3: Full Character Field Coverage

1. Open character create/edit form.
2. Confirm all expected character profile fields are visible and modifiable.
3. Save with all fields populated.
4. Verify all values persist and display correctly.

### P3 Constraint: Series Assignment Locked During Edit

1. Open edit for an existing character.
2. Verify series assignment is not editable.
3. Save other field changes successfully.

## Regression Checks

1. Series selection navigation behavior remains unchanged for existing series.
2. Existing book/chapter and character association workflows continue to function.
3. Validation errors remain user-actionable across all updated forms.
