# Research Notes: More Edit Controls for Series and Characters

## Decision 1: Main-screen series creation flow

- Decision: Add a primary create action directly on the series selection screen with title and description inputs.
- Rationale: This is the feature's highest-priority user journey and removes unnecessary navigation steps.
- Implementation implication: Series page supports modal/form submission with immediate list refresh on success.
- Alternative considered: Redirect users to a separate administration page for series creation.
- Alternative rejection reason: Adds friction and conflicts with explicit requirement for main-screen creation.

## Decision 2: Duplicate series title conflict rule

- Decision: Enforce case-insensitive duplicate-title conflict at validation boundary.
- Rationale: Clarified requirement expects duplicate prevention regardless of casing differences.
- Implementation implication: Series create validation compares normalized title values and returns conflict error when matched.
- Alternative considered: Case-sensitive duplicate checks only.
- Alternative rejection reason: Produces ambiguous duplicates and inconsistent user expectations.

## Decision 3: Character edit surface coverage

- Decision: Expose edit action consistently on required surfaces: series characters tab, book characters tab, and standalone characters page.
- Rationale: Users requested in-context editing from character pages; consistency reduces discoverability gaps.
- Implementation implication: Each page includes an edit trigger and shared update behavior.
- Alternative considered: Allow edit only on standalone characters page.
- Alternative rejection reason: Fails clarified scope and forces context switching.

## Decision 4: Character field edit scope

- Decision: Allow editing all character fields except series assignment.
- Rationale: Requirement requests full field control while clarification explicitly fixes series assignment during edit.
- Implementation implication: Character create/edit form exposes full profile attributes, but seriesId is not editable in edit mode.
- Alternative considered: Allow conditional series reassignment when no associations exist.
- Alternative rejection reason: Clarification selected fixed series assignment and avoids cross-scope integrity complexity.

## Decision 5: Validation feedback strategy

- Decision: Reuse existing user-visible toast/error mechanisms and pass backend validation messages through the frontend.
- Rationale: Preserves UX consistency and ensures actionable errors for SC-004.
- Implementation implication: API errors propagate meaningful messages for duplicate titles and invalid character updates.
- Alternative considered: Generic failure messages only.
- Alternative rejection reason: Reduces clarity and directly conflicts with measurable success criteria for actionable feedback.
