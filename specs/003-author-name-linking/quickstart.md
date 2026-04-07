# Quickstart: Author Name Linking in Descriptions

## Prerequisites

1. Backend running with development profile.
2. Frontend running locally.
3. Seed data includes multiple characters; include at least one duplicate display name case.

## User Journey Validation

### P1: Type-ahead mention insertion after `{{`

1. Open any supported description editor (series/book/chapter/character).
2. Type `{{`.
3. Verify suggestion panel appears with character names.
4. Type additional characters to filter results.
5. Select a suggestion.
6. Save description.
7. Verify saved content includes a valid structured mention mapping.

### P1 Edge: Duplicate names require disambiguation

1. Ensure at least two characters share the same display name.
2. Type `{{<duplicate name prefix>`.
3. Verify suggestions show disambiguation context and require explicit selection.
4. Save and confirm the chosen character ID is linked.

### P2: Mention rendering as links

1. Open a saved description containing valid mentions.
2. Verify each valid mention appears as a clickable HTML link.
3. Click the mention link.
4. Verify navigation opens the characters page in the linked character context.

### P2 Edge: Invalid or partial mention tokens

1. Save description containing plain text like `{{` or malformed tokens.
2. Verify malformed tokens are rendered as plain text, not links.

### P3: Character reverse references

1. Mention the same character from at least two source types (for example, series and chapter descriptions).
2. Open the referenced character view.
3. Verify references section lists both source items.
4. Remove one mention from source and save.
5. Verify removed source no longer appears in character references.

### P3 Edge: Deleted target character

1. Create mention to a character and save.
2. Delete or deactivate the referenced character.
3. Re-open source description display.
4. Verify former mention renders as non-clickable missing reference while source text remains present.

## Regression Checks

1. Existing description save/load behavior remains unchanged for content without mentions.
2. Existing character navigation remains functional for direct open paths.
3. Existing CRUD flows for series/books/chapters/characters remain unaffected.

## Execution Record (2026-04-06)

Validation was executed using automated backend and frontend suites plus targeted mention tests.

- Backend compile: PASS (`mvn clean compile`)
- Backend tests: PASS (`mvn test`, 30 tests, 0 failures)
- Frontend build: PASS (`npm run build`)
- Frontend tests: PASS (`npm run test`, 9 test files, 9 passed)

Quickstart scenario mapping:

- P1 type-ahead insertion: PASS (`CharacterMentionInput.test.tsx`)
- P1 duplicate disambiguation payload: PASS (`MentionApiTests.java`)
- P2 link rendering and navigation: PASS (`MentionRenderApiTests.java`, `CharactersMentionNavigation.test.tsx`)
- P2 invalid/malformed fallback: PASS (`mentionRenderer.test.tsx`, `MentionRenderApiTests.java`)
- P3 reverse references and removal updates: PASS (`CharacterReferenceApiTests.java`, `CharacterReferencesSection.test.tsx`)
- P3 deleted/unavailable target fallback rendering: PASS (`MentionRenderApiTests.java`, `mentionRenderer.test.tsx`)

Latency measurements (SC-001 support):

- Mention suggestion API observed in backend test run (`MentionApiTests`) at ~82 ms elapsed.
- Mention insertion flow observed in frontend automated test (`CharacterMentionInput.test.tsx`) at ~556 ms for trigger, suggestion load, and insertion.
- Both observations are below SC-001 threshold (95% under 5 seconds from `{{` to selection).
