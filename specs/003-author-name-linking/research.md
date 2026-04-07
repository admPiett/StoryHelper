# Research Notes: Author Name Linking in Descriptions

## Decision 1: Mention identity persistence

- Decision: Persist mentions using immutable character IDs resolved at insert/save time, while preserving display text for author readability.
- Rationale: ID-based references remain valid through character renames and avoid repeated ambiguous name resolution at render time.
- Implementation implication: Mention parsing produces structured mention records with source entity context and target character ID.
- Alternative considered: Resolve by name at render time.
- Alternative rejection reason: Name collisions and renames create unstable links and inconsistent reverse references.

## Decision 2: Duplicate display-name disambiguation

- Decision: Require explicit user selection in type-ahead whenever multiple matching characters share a display name.
- Rationale: Prevents accidental linking to the wrong character and keeps reverse-reference integrity high.
- Implementation implication: Type-ahead results must provide enough context (for example, additional label metadata) to distinguish candidates.
- Alternative considered: Auto-select first match.
- Alternative rejection reason: Non-deterministic/hidden link targets are high-risk for authoring mistakes.

## Decision 3: Deleted-character mention behavior

- Decision: Keep source mention text and metadata, but render deleted/unavailable targets as non-clickable missing references.
- Rationale: Preserves author intent/history and avoids silent destructive edits to source descriptions.
- Implementation implication: Render layer must detect unavailable targets and apply fallback presentation without navigation links.
- Alternative considered: Remove mentions automatically.
- Alternative rejection reason: Data loss and lack of auditability for prior references.

## Decision 4: Reverse-reference maintenance

- Decision: Recompute/update mention-source mappings on every description save, replacing stale mappings for that source.
- Rationale: Deterministic synchronization avoids drift and simplifies mental model for authors and tests.
- Implementation implication: Save operation includes parse step and source-scoped upsert/replace for mention mappings.
- Alternative considered: Incremental diff-only updates.
- Alternative rejection reason: More complex edge handling without clear value for current scale.

## Decision 5: Mention syntax scope and normalization

- Decision: Activate mention lookup only after `{{` trigger and normalize whitespace inside tokens before resolution.
- Rationale: Matches user expectation and increases tolerance for natural typing patterns.
- Implementation implication: Parser treats `{{  Name  }}` as equivalent to `{{Name}}` for resolution, while preserving author text for display where needed.
- Alternative considered: Strict no-whitespace token matching.
- Alternative rejection reason: Poor authoring ergonomics and unnecessary invalid mentions.

## Validation Note (2026-04-06): SC-001 Latency Evidence

- Backend mention suggestion endpoint behavior observed in `MentionApiTests` completed in approximately 82 ms in the full suite run.
- Frontend insertion workflow (`{{` trigger -> suggestion render -> selected insertion) observed in `CharacterMentionInput.test.tsx` completed in approximately 556 ms.
- These measured observations are well under SC-001 threshold (95% of insertions under 5 seconds).
