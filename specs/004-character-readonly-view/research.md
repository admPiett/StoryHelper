# Research Notes: Read-Only Character Detail View

## Decision 1: Use a canonical route-backed detail page

- Decision: Treat `/characters/:characterId` as the canonical read-only character detail URL.
- Rationale: A stable route supports direct navigation, browser history, same-tab mention linking, and clear not-found handling.
- Implementation implication: The character detail flow should fetch the character by ID instead of relying only on the preloaded character list.
- Alternative considered: Keep query-string-driven modal state only (`/characters?characterId=`).
- Alternative rejection reason: Query-only modal behavior is brittle for direct entry, deep linking, and missing-character handling.

## Decision 2: Keep read-only view separate from edit controls

- Decision: The read-only detail experience will not expose edit buttons, inline field editing, or relationship mutation controls.
- Rationale: The feature goal is safe inspection without accidental changes.
- Implementation implication: Existing edit flows remain available elsewhere, but the detail surface itself becomes view-only.
- Alternative considered: Reuse the current detail dialog and leave edit controls visible.
- Alternative rejection reason: That violates the core read-only requirement and weakens the feature's safety value.

## Decision 3: Reuse existing character and mention APIs where possible

- Decision: Reuse `GET /api/characters/{id}`, `GET /api/characters/{id}/references`, and `POST /api/descriptions/preview-render` for the detail experience.
- Rationale: The necessary data already exists and no new persistence behavior is required for a view-only feature.
- Implementation implication: Backend changes should be limited to shaping canonical mention link URLs and preserving existing response payloads.
- Alternative considered: Add a new specialized detail endpoint.
- Alternative rejection reason: Duplicates existing API responsibilities without materially reducing frontend complexity.

## Decision 4: Render valid mentions as in-app links and invalid mentions as plain fallback text

- Decision: Valid mentions render as clickable links to the canonical character detail route; unresolved mentions remain non-clickable fallback text.
- Rationale: This matches the specification while keeping incomplete data safe and understandable.
- Implementation implication: Mention render output must produce a link target the frontend can route within the app.
- Alternative considered: Suppress invalid mentions or show broken anchors.
- Alternative rejection reason: Both options reduce user trust and degrade readability.

## Decision 5: Support explicit loading and not-found states for direct entry

- Decision: The detail flow will include dedicated loading and not-found states when navigating directly to a character URL.
- Rationale: Route-backed detail pages need predictable feedback when data is still loading or missing.
- Implementation implication: Frontend state must distinguish between unresolved loading, successful fetch, and 404 responses.
- Alternative considered: Fall back to an empty dialog or silent failure.
- Alternative rejection reason: Silent failure makes deep links unreliable and difficult to test.
