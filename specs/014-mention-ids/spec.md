# Feature Specification: Mention Ids

**Feature Branch**: `014-mention-ids`  
**Created**: 2026-12-19  
**Status**: Built  
**Input**: User description: "write up the spec for storing ids in mentions", following a review of how mentions work.

## Clarifications

### Session 2026-12-19

- Q: How should the description box show a mention's id while you edit? → A: It doesn't. The plain text box is replaced by an editor that shows each mention as a **chip** and keeps the id out of sight.
- Q: Can a mention show text other than the element's name, such as "Strider" linking to Aragorn? → A: Yes. The text before the id is what's shown. Text that is the element's name changes when the element is renamed. Other text, like "Strider", is kept as written.
- Q: What happens to a mention of an element that has been deleted? → A: It stays in the text and is shown greyed and struck through, with no link. The description can still be saved.
- Decision: descriptions stay plain text in the database, with each mention written as `{{text|id}}`. Search, exports and anything else that reads the columns keep working, and no table changes shape.
- Decision: `{{Name}}` with no id is still accepted when saving. The server finds the element by name, as it does today, and writes the id in. After this feature, saved text always has ids.

## Summary

Today a mention is only a name: `{{Frodo Baggins}}`. The app finds the element each time the description is saved or shown. That causes these problems:

- **Renaming** an element leaves every mention of it pointing at nothing. Each of those descriptions then can't be saved until the mention is fixed by hand.
- **Deleting** an element does the same.
- A mention can quietly **point at a different element** when another element takes the name, or when elements move between series.
- Picking one of two same-named elements from the suggestion list **can't be saved**, even though the list shows which one is which.

After this feature a mention carries the id of the element it points at. The writer still sees only names, as chips in the editor and as links on the page.

## How a mention is written

- A mention is `{{text|id}}`, for example `{{Frodo Baggins|42}}` or `{{Strider|17}}`.
  - **id** is the element's id. It is the digits after the last `|`.
  - **text** is everything before that `|`, trimmed. It's what the page shows.
- `{{|42}}`, with no text, gets the element's current name when saved.
- `{{Frodo Baggins}}`, with no `|id`, is a mention **by name**. Saving finds the element and writes the id in (see Saving).
- `|0` marks a mention whose element is gone and was never known, such as one already broken before this feature (see Existing text). No element has id 0.
- Element names can't contain `{{`, `}}` or `|`. Creating an element, or renaming one, with any of them is refused (400, "A name can't contain {{, }} or |"). Names that already contain them are left alone.
- Mention text can be up to 400 characters, the same as a name.

## Writing mentions: the chip editor

A new `MentionEditor` replaces `MentionInput` everywhere a description is written. That is 12 places: the series form (description and setting), the book and chapter forms, the book overview and chapters pages, the chapter overview, and the character, location, event, object and organization forms. It takes the same props, and its value is still the text as stored, so forms don't change how they save.

- **Plain text with chips.** Only text, line breaks and mention chips. No bold, headings or lists: descriptions stay plain text.
- **Suggestions.** Typing `{{` opens the suggestion list, as today. It lists elements whose names contain what follows, the description's own series first, each with its kind and type ("Location · Town").
  - Up, Down and Enter pick a suggestion, and Escape closes the list. Today's list only takes clicks.
  - Picking one puts a chip for that element in place of what was typed.
- **A chip** shows its text. Hovering, or focusing it, shows the element's kind and name, such as "Character: Aragorn II Elessar" for a chip that reads "Strider".
- **Own text.** Clicking a chip lets you change its text. Clearing the text puts the element's name back. `{{` and `}}` are dropped from what you type.
- **Removing.** Backspace or Delete next to a chip removes the whole chip.
- **Gone chips.** A chip for a deleted element is greyed and struck through, and its hover text says "Deleted". It can be removed, or left as it is.
- **Typing by hand.** Typing `{{Name}}` in full turns it into a chip when typing the closing `}}`, if the name matches exactly one element (the description's own series first). Otherwise it stays as text, and saving reports it as today (400 for no match, 409 for several).
- **Copy and paste.** Copying chips copies their `{{text|id}}` form. Pasting text with mentions in it turns them into chips.
- **Accessibility.** The editor is a labelled, multi-line text box. A screen reader reads each chip as its text. The suggestion list is a list box whose current choice is announced.
- Built with TipTap, which the chapter text editor already uses. It adds `@tiptap/extension-mention` and `@tiptap/suggestion`, matching the installed 3.x version, and uses the placeholder from `@tiptap/extensions`.

## Saving

Each kind's service saves its text through `MentionService`, as today. The service now also rewrites the text before it's stored:

- A mention **with an id** of an element that exists is kept as written. Empty text is filled in with the element's name. Any element can be mentioned, in any series.
- A mention **with an id that names no element** (deleted, or `|0`) is kept in the text and saved without complaint. It gets no row in `element_mentions`.
- A mention **by name** is found as today: the description's own series first, then every element.
  - No match is 400. Several matches at the same step is 409. Both use today's messages.
  - When exactly one matches, the mention is rewritten as `{{text|id}}`, keeping the text as typed.
- The stored text and the response always have ids. On create, the element is saved first, so its series are known when names are looked up. Its text is then updated with the ids.
- `element_mentions` gets one row per mention of an element that exists, with the mention's text and its position in the stored text.

## Renaming

When an element's name changes, every description that mentions it is updated in the same transaction:

- `element_mentions` lists those descriptions. In each one, mentions of the element whose text is the old name (ignoring case and extra spaces) get the new name. Other text, like "Strider", is kept.
- Each description's `element_mentions` rows are rebuilt, because positions move when the name's length changes.
- Those descriptions keep their `updated_at`, because the writer didn't change them.
- A character's name is its full name, so changing its title, first, middle or last name counts as a rename.
- Every kind updates names through `StoryElementRepository.update`. `MentionService.renamed(elementId, oldName, newName)` is called from there, or from each kind's update, when the name changed.
- Reading and writing each kind of text goes through one small map from source type to column:

| Source type | Column |
|---|---|
| `SERIES` | `series.description` |
| `SERIES_SETTING` | `series.setting` |
| `BOOK` | `books.description` |
| `CHAPTER` | `chapters.description` |
| `CHARACTER`, `LOCATION`, `EVENT`, `OBJECT`, `ORGANIZATION` | `story_elements.description` |

## Deleting

- Deleting an element leaves the text that mentions it alone. The database already clears `element_mentions.target_element_id`.
- On the page, its mentions show their text greyed and struck through, with no link. In the editor, they're gone chips. The description saves as normal.

## Showing mentions

`MentionText` reads mentions in the browser and builds the page from React elements:

- Text stays as text. A mention of an element that exists becomes a `<Link>` to its page, showing the mention's text **without braces**. A mention of an element that's gone shows its text in the gone style.
- A mention by name (only possible in text saved outside the app) shows as missing, as today.
- It needs each element's kind (for the link) and whether it still exists. It gets them from `GET /api/elements/lookup?ids=…`.
  - Lookups started at the same moment are sent as one request, so a page of 50 character cards makes one request, not 50.
  - Answers are kept for the session. Deleting an element removes it from what's kept.
- No HTML string, no `dangerouslySetInnerHTML`, and no click handler to catch links.
- The parsing rules live in `lib/mentions.ts` (`parseMentions`) and match the server's. The editor and `MentionText` both use them.
- **Mentioned In** on each element page is unchanged. Its `mentionText` is now the mention's text, such as "Strider".

## Existing text

A Java Flyway migration, `V7__mention_ids`, rewrites every description once, on H2 and on Postgres:

1. For each mention by name, it looks for a stored `element_mentions` row for the same description, at the same position, with the same text, whose element still exists. If one is found, the mention gets that element's id.
   - If the element's current name isn't the mention's text, the element must have been renamed since: before this feature, a mention had to match a name. The text becomes the current name.
2. Otherwise it finds the element by name, as today: the description's own series first, then every element. Exactly one match gives the id, and the text is kept.
3. Otherwise the mention becomes `{{text|0}}`. It shows as gone, and the description can be saved again.

Then it rebuilds every `element_mentions` row from the new text, drops rows whose element is gone, and widens `mention_text` to 400 characters. The test that lists migrations gains "mention ids" after "series setting". The sample data has no mentions, so it needs no change.

## API

- **Text fields** (series description and setting, and book, chapter and element descriptions) take mentions in either form. They're always returned with ids.
- **New** `GET /api/elements/lookup?ids=3,7,12` returns `[{ id, kind, name }]` for the elements that exist. Ids that name nothing are left out. At most 200 ids per request.
- `POST /api/descriptions/mentions/resolve` also returns the text with ids filled in, as `description`, and each item gains `text`. Forms use it to check mentions before saving, as the series form does now.
- **Removed**: `POST /api/descriptions/preview-render`, with `MentionRenderService`, now that the browser shows mentions.
- **Unchanged**: `GET /api/mentions/suggestions` and `GET /api/elements/{id}/references`.

## Storage

- No table changes shape. `V7__mention_ids` rewrites text, rebuilds `element_mentions`, and widens `element_mentions.mention_text` to `VARCHAR(400)`.
- Element names gain the check against `{{`, `}}` and `|` in the services, not in the database, so existing names keep working.

## Phases

### Phase 1: ids in the text

- The `{{text|id}}` format in `MentionParser` and `parseMentions`, and the saving rules in `MentionService`.
- Renames update mentions. Mentions of deleted elements are kept and save without errors. The name check.
- `V7__mention_ids`.
- `GET /api/elements/lookup`, and `MentionText` built from React elements with batched lookups, no braces and the gone style.
- Removing `preview-render`, `MentionRenderService` and the unused `MentionSyncService`.
- Until phase 2, `MentionInput` inserts `{{Name|id}}` when a suggestion is picked, so ids show in the text box for a while.
- Tests:
  - save rules for each form of mention;
  - a rename updates other descriptions but keeps own text;
  - a deleted element's mention saves;
  - the migration's three steps;
  - lookup;
  - `MentionText` links, the gone style and batching.

### Phase 2: the chip editor

- `MentionEditor`, used in all 12 places, with suggestions, keyboard choice, own text, gone chips, copy and paste, and hand-typed mentions.
- Removing `MentionInput`.
- Tests:
  - text to editor and back, including line breaks, gone chips and own text;
  - picking a suggestion with the mouse and with the keyboard;
  - updating the forms' tests, which find the description by its label.

## Requirements

- **FR-001**: A saved mention records the id of the element it points at.
- **FR-002**: Renaming an element keeps every mention of it pointing at it. Mentions showing its old name show the new one, and mentions with their own text keep it.
- **FR-003**: Deleting an element never stops a description that mentions it from being saved. Its mentions show as gone.
- **FR-004**: Picking an element from the suggestions mentions that element, even when another element has the same name.
- **FR-005**: A mention can show its own text in place of the element's name.
- **FR-006**: The writer never sees an id. The editor shows chips, and pages show links without braces.
- **FR-007**: Mentions written by name are still accepted when saving and get their ids then.
- **FR-008**: Existing descriptions are moved to the new form once, without losing any mention that pointed at an element.
- **FR-009**: Showing the descriptions on a page takes one lookup request, however many descriptions it has.

## Not in Scope

- **Aliases** stored on the element, so that typing `{{Strider}}` finds Aragorn by itself. Own text covers showing "Strider". Searching by alias could come later.
- Mentions in **chapter text**, the rich text written on the chapter's Write page.
- Mentions of series, books or chapters. Mentions still point only at story elements.
- Formatting in descriptions, such as bold or lists.
- Updating a description that is open in the editor while the element it mentions is renamed somewhere else. When it's saved, the old name is kept as the mention's own text.

## As built

### Phase 1

- `MentionParser` reads `{{text|id}}`, taking the id after the last `|`. `MentionService.resolveMentions` gives a description as it would be stored, with its mentions. `replaceSourceMentions` stores that text and gives it back, and each kind's service puts it on the object it returns, so responses have the ids.
- `MentionTextRepository` holds the map from source type to column and rebuilds a description's rows. Its `renamed` is called from `StoryElementRepository.update`, which every kind uses, when the name changes. The name check is in `StoryElementRepository.insert` and `update`.
- `V7__mention_ids` is in `backend/src/main/java/db/migration`. It keeps its own copy of the parsing and matching rules, so later changes to the app don't change what it does. Its test runs the rewrite in a transaction that it rolls back.
- **Changed from the spec:** in `POST /api/descriptions/mentions/resolve`, each item keeps its `mentionText` field, which is now the mention's text, in place of a new `text` field.
- `MentionText` no longer takes `sourceType` and `sourceId`: showing a mention doesn't depend on whose description it is. Mention links are now underlined. Before, they looked like plain text.
- Lookups are kept in `lib/elementLookup.ts`. The API layer sends a `storyhelper:data-deleted` window event after any delete, and the lookups are forgotten then. That way, tests that mock the API don't need to know about it.
- A mention written by name and shown without being saved, which only text saved outside the app can have, shows as written, braces and all, marked "Not found".
- Not yet checked: the migration on Postgres. Its column change uses `ALTER COLUMN … SET DATA TYPE`, which H2 and Postgres both accept.

### Phase 2

- `MentionEditor` uses TipTap's StarterKit with every mark and block but paragraphs and line breaks turned off, plus `Mention` and `Placeholder`. Each line of the text is a paragraph. `lib/mentionDoc.ts` turns text into the editor's document. The editor's text comes back from `getText`, with each chip written by its `renderText` as `{{text|id}}`.
- The suggestion list is drawn by the editor below the field, as before, not as a floating menu. A custom matcher finds the last `{{` before the cursor with no `}}` after it, as the old text box did. Suggestions are fetched when the query changes.
- Chips are a React node view, `MentionChip`. It looks up its element through the same batched lookups as `MentionText`. A click on a chip reaches the editor through a React context, `ChipEditContext`, and opens a small form under the field for the chip's text.
- **A mention typed in full** is found with the existing `POST /api/descriptions/mentions/resolve`, so it follows the same rules as saving.
- **Labels:** the field's `<label htmlFor>` can't point at an editable `div`. The editor finds the label, names itself with `aria-labelledby`, and puts the cursor in the field when the label is clicked. So the forms didn't change.
- **Tests:** jsdom has no layout, so `src/test/proseMirrorShims.ts`, loaded for every test, provides what ProseMirror asks for. user-event types into the DOM, and ProseMirror redraws under it, losing characters. So `src/test/editorInput.ts` types and pastes the way ProseMirror takes input: `typeInto` and `pasteInto`. Keys such as Enter, arrows and Backspace still go through user-event.
- `getMentionTriggerContext` and `replaceMentionQuery` went with `MentionInput`.
