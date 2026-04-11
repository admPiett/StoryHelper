# Data Model: Read-Only Character Detail View

## Entity: Character (existing)

- Purpose: The primary record displayed on the read-only detail page.
- Relevant fields:
  - `id`
  - `seriesId`
  - `title`
  - `firstName`
  - `middleName`
  - `lastName`
  - `age`
  - `biography`
  - `height`
  - `weight`
  - `gender`
  - `eyeColor`
  - `hairColor`
  - `relationships`
- Constraints in this feature:
  - The detail view is display-only and must not mutate character fields.
  - The record must be retrievable directly by `id` for route-based navigation.

## Entity: Character Mention (existing)

- Purpose: Represents a mention occurrence associated with a source record and optionally linked to a target character.
- Relevant fields:
  - `sourceType`
  - `sourceId`
  - `targetCharacterId`
  - `mentionText`
  - `startOffset`
  - `endOffset`
- Constraints in this feature:
  - A mention with a valid `targetCharacterId` is rendered as a hyperlink.
  - A mention without a valid target remains visible as non-clickable text.

## Entity: Character Reference Item (existing view model)

- Purpose: Represents sources that mention the currently viewed character.
- Relevant fields:
  - `sourceType`
  - `sourceId`
  - `sourceTitle`
  - `excerpt`
- Constraints in this feature:
  - Reference items are displayed read-only.
  - Empty reference collections show an explicit empty state.

## View Model: Character Detail View State

- Purpose: Represents frontend state for route-backed character detail rendering.
- Fields:
  - `characterId` (from route)
  - `status` (`loading`, `ready`, `not-found`, `error`)
  - `character` (resolved Character when `ready`)
  - `referenceItems` (resolved reference list)
- Transitions:
  - `loading -> ready` when character fetch succeeds
  - `loading -> not-found` when backend returns 404
  - `loading -> error` when a non-404 request failure occurs
  - `ready -> loading` when navigating to another linked character

## View Model: Rendered Mention Segment (existing)

- Purpose: Describes how source text should be rendered on the read-only detail page.
- Fields:
  - `type` (`TEXT`, `MENTION_LINK`, `MENTION_MISSING`)
  - `text`
  - `characterId`
  - `href`
- Constraints in this feature:
  - `MENTION_LINK.href` should target the canonical detail route for the referenced character.
  - `MENTION_MISSING` must remain readable without interactive behavior.

## Validation Rules Summary

- Direct navigation to a non-existent character ID must resolve to `not-found` state.
- Mention hyperlinks must preserve same-tab navigation semantics.
- Read-only detail rendering must not expose edit or relationship mutation controls.
- Existing authorization rules continue to gate whether character data can be retrieved.
