# Data Model: Author Name Linking in Descriptions

## Entity: MentionTargetCharacter (existing Character)

- Purpose: The character record referenced by a mention token.
- Relevant fields:
  - `id` (immutable identifier used for mention linkage)
  - existing display fields (`first_name`, `middle_name`, `last_name`, `title`)
  - existing lifecycle/deletion fields and status
- Constraints in this feature:
  - Mention linkage is based on `id`, not mutable display name.

## Entity: MentionSource (existing domain entities)

- Purpose: The content record containing a description where mentions can appear.
- Source types:
  - Series
  - Book
  - Chapter
  - Character
- Required attributes for source mapping:
  - `sourceType` enum (`SERIES`, `BOOK`, `CHAPTER`, `CHARACTER`)
  - `sourceId` (identifier for the source record)
  - `description` text (author-entered content)

## Entity: CharacterMention (new logical entity)

- Purpose: Represents one parsed mention occurrence inside a source description.
- Fields:
  - `id` (primary key)
  - `sourceType` (enum)
  - `sourceId` (long)
  - `targetCharacterId` (long, FK -> Character.id)
  - `mentionText` (string; normalized display text used in source)
  - `startOffset` (int, optional for future highlighting)
  - `endOffset` (int, optional for future highlighting)
  - `createdAt` (timestamp)
  - `updatedAt` (timestamp)
- Constraints:
  - Unique tuple for same occurrence: (`sourceType`, `sourceId`, `targetCharacterId`, `startOffset`, `endOffset`) or equivalent dedupe strategy.
  - Mentions resolve to existing character IDs at save time.

## View Model: MentionSuggestion

- Purpose: Type-ahead payload after `{{` trigger.
- Fields:
  - `characterId`
  - `displayName`
  - `disambiguationLabel` (for duplicate names)

## View Model: RenderedMentionSegment

- Purpose: Description rendering output distinguishing plain text from mentions.
- Fields:
  - `type` (`TEXT`, `MENTION_LINK`, `MENTION_MISSING`)
  - `text`
  - `characterId` (for mention segments)
  - `href` (for clickable links only)

## View Model: CharacterReferenceItem

- Purpose: Reverse references shown on a character page.
- Fields:
  - `sourceType`
  - `sourceId`
  - `sourceTitle`
  - `excerpt` (optional)
  - `isMissingTarget` (false for active character view references; retained for diagnostics as needed)

## State/Sync Rules

- On source description save:
  - Parse mention syntax.
  - Resolve mention candidates to character IDs.
  - Validate ambiguity rules (explicit disambiguation required).
  - Replace existing mention mappings for that source with newly resolved mappings.
- On character rename:
  - Mention linkage remains valid because target is ID-based.
- On character delete/unavailable:
  - Mention mappings and source text remain; render as non-clickable missing reference.

## Validation Rules Summary

- Mention creation requires explicit character selection for duplicate display names.
- Invalid or partial mention tokens are stored as plain text and not as CharacterMention mappings.
- Reverse-reference list for a character is derived from CharacterMention rows targeting that character ID.
