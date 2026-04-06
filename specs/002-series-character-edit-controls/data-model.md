# Data Model: More Edit Controls for Series and Characters

## Entity: Series (existing, behavior refinement)

- Purpose: Top-level story grouping shown on the main screen.
- Relevant fields in this feature:
  - `id` (primary key)
  - `title` (required)
  - `description` (optional)
  - existing lifecycle fields (`is_deleted`, timestamps)
- New/updated constraints:
  - Series title conflict detection for creation is case-insensitive.
  - Title normalization (trimmed input) is applied before duplicate validation.
- Relationships:
  - One-to-many with Book
  - One-to-many with Character

## Entity: Character (existing, edit scope refinement)

- Purpose: Character profile used across series/book/standalone character pages.
- Editable fields in this feature:
  - `first_name`
  - `middle_name`
  - `last_name`
  - `title`
  - `age`
  - `biography`
  - `height`
  - `weight`
  - `gender`
  - `eye_color`
  - `hair_color`
- Non-editable field during edit:
  - `series_id` (fixed assignment in edit flow)
- Relationships:
  - Belongs to one Series (`series_id`)
  - Existing associations/relationships unchanged

## View Model: Series Main Screen Item

- Purpose: Render selectable series and include newly created series without page reload.
- Required values:
  - `seriesId`
  - `title`
  - existing navigation metadata used by current flow

## View Model: Character Edit Payload

- Purpose: Update existing characters from all required character pages with identical field coverage.
- Required behavior:
  - Include all editable character fields
  - Exclude or ignore `seriesId` during edit
  - Preserve unspecified values by using current partial/full update behavior defined by existing API contract

## Validation Rules Summary

- Series creation rejects case-insensitive duplicate titles.
- Series creation requires valid title input and supports description.
- Character edit enforces existing name/field validations and rejects invalid payloads.
- Character edit cannot change `series_id`.
