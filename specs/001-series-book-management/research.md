# Research Notes: Series and Book Management

## Decision 1: Contiguous ordering enforcement

- Decision: Enforce contiguous positive integers for both book order within a series and chapter order within a book.
- Rationale: The specification explicitly requires contiguous ordering after clarification; validation-first avoids silent reorder surprises.
- Implementation implication: Service-level validation will reject creates/updates that produce gaps or duplicates and return clear validation errors.
- Alternative considered: Auto-resequence on updates.
- Alternative rejection reason: Auto-resequence can unintentionally shift many records and produce non-obvious side effects.

## Decision 2: Soft delete series behavior

- Decision: Series will support soft delete via `is_deleted` flag and timestamp metadata.
- Rationale: Clarification requires soft delete and default exclusion from list views.
- Implementation implication: All read paths for selectable series must filter deleted records; downstream book/chapter/association data remains intact for possible restore paths.
- Alternative considered: Hard delete with cascading removal.
- Alternative rejection reason: Contradicts clarified requirement and increases accidental data loss risk.

## Decision 3: Navigation metadata endpoint strategy

- Decision: Series detail/list responses include computed navigation metadata:
  - `bookCount`
  - `defaultBookId` when `bookCount == 1`
  - `nextStep` enum (`BOOK_DIRECT`, `BOOK_SELECT`)
- Rationale: Frontend can route correctly without extra requests and preserves simple client logic.
- Alternative considered: Client computes by fetching books after selecting series.
- Alternative rejection reason: Adds latency and complexity for a core P1 flow.

## Decision 4: Character reassignment rule

- Decision: Character series reassignment is blocked while any relationships, book associations, or chapter associations exist.
- Rationale: Explicit clarification and strongest integrity guarantee.
- Implementation implication: Update operation checks association counts and relationship counts before allowing series change.
- Alternative considered: Auto-remove invalid links on reassignment.
- Alternative rejection reason: Hidden destructive behavior and potential user confusion.

## Decision 5: Stand-alone series auto-creation

- Decision: When creating a new lone book without selecting an existing series, auto-create a stand-alone series with the same title.
- Rationale: Explicit clarification and smoother authoring flow.
- Implementation implication: Book creation API must support a mode that creates series+book transactionally.
- Alternative considered: Force series selection before book creation.
- Alternative rejection reason: Conflicts with clarified behavior and adds friction.
