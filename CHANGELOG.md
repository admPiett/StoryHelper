# Changelog

## 2026-12-20 - Mention ids, phase 2 (Feature 014)

### Changed
- **Description fields show mentions as chips.** A new editor, `MentionEditor`, replaces the plain text box in all 12 description fields, and the `|id` part of a mention is never shown.
  - Typing `{{` suggests elements as before. **Up**, **Down** and **Enter** (or **Tab**) now choose one, and **Escape** closes the list.
  - Hovering a chip shows the kind and name of the element it points at. **Clicking a chip** changes the text it shows; leaving the text empty shows the name again.
  - A chip for a deleted element is greyed and struck through. **Backspace** or **Delete** removes a whole chip.
  - A mention typed in full, `{{Name}}`, becomes a chip once the closing braces are typed, if it names one element.
  - Copying chips copies their `{{text|id}}` form, and pasting that text gives chips back.
- `MentionInput` is removed. The editor is built on TipTap, which the chapter editor already uses, with `@tiptap/extension-mention`, `@tiptap/suggestion` and `@tiptap/extensions` added.

### Validation
- Frontend: `tsc` PASS, `vitest` PASS (35 files, 120 tests), including 9 new tests for the editor, `vite build` PASS, ESLint shows only the 4 existing problems.
- Backend: unchanged from phase 1.

## 2026-12-19 - Mention ids, phase 1 (Feature 014)

### Changed
- **Mentions store the id of the element they point at**, as `{{text|id}}`. Picking a suggestion writes the chosen element's id, so two elements with the same name can each be mentioned. A mention typed by name, `{{Name}}`, gets its id when saved, found as before.
- **A mention can show its own text**, such as `{{Strider|17}}` linking to Aragorn.
- **Mentions show without braces**, as underlined links. A page looks up every element its descriptions mention in one request (`GET /api/elements/lookup`), in place of one request per description.
- Until phase 2 adds the chip editor, the description box shows the `|id` part.

### Fixed
- **Renaming an element no longer breaks the descriptions that mention it.** Mentions showing its old name change to the new one, and the descriptions can still be saved.
- **Deleting an element no longer stops descriptions that mention it from being saved.** Its mentions stay, shown greyed and struck through.
- A mention can't quietly start pointing at another element when names or series change.

### Removed
- `POST /api/descriptions/preview-render` and `MentionRenderService`, now that the browser shows mentions, and the unused `MentionSyncService`.

### Migration
- `V7__mention_ids` gives every existing mention its id. A mention with a stored row whose element still exists keeps that element, taking its current name if it was renamed. Others are found by name as before. One that names nothing becomes `{{text|0}}` and shows as gone. `element_mentions.mention_text` is widened to 400 characters.
- Element names can no longer contain `{{`, `}}` or `|` (400). Existing names are left alone.

### Validation
- Backend: `mvn test` PASS (160 tests, 0 failures), including new tests for saving, renaming, deleting, lookups, names and the migration.
- Frontend: `tsc` PASS, `vitest` PASS (35 files, 109 tests), including new tests for `MentionText` and mention parsing, `vite build` PASS, ESLint shows 4 of the 5 earlier problems (the one in `MentionText` is gone).

## 2026-12-18 - Series setting

### Added
- **A series has a setting**: free text about the world its story takes place in, such as its history, peoples, places and powers. Like descriptions, it can mention elements, and an element's **Mentioned in** list shows those mentions under **Series settings**.
- **An About page for each series** (`/series/{id}/about`) shows its description and setting, with **Edit** for its title, description and setting. It's reached from a new **About** button on the series page and on each book's header. A series with one book opens straight at that book, so this is where its description can now be read and changed.
- The New Series form has the Setting field too.
- `GET /api/series/{id}/details` and `PUT /api/series/{id}`. The `V6__series_setting.sql` migration adds the `setting` column to `series`.
- The H2 sample data gives *The Lord of the Rings* a setting.

### Fixed
- A series' description is now returned by `GET /api/series` and `GET /api/series/{id}`, so it shows on the series cards and series page. It was stored but never sent.
- Mentions in a new series' description are now saved, so the elements they name list the series under **Mentioned in**.

### Validation
- Backend: `mvn test` PASS (154 tests, 0 failures), including new tests for series settings.
- Frontend: `tsc` PASS, `vitest` PASS (36 files, 106 tests), including new tests for the About page, `vite build` PASS, ESLint shows only the 5 existing problems.

## 2026-12-18 - Organizations, phase 2 (Feature 012)

### Added
- **Organizations can be linked** to characters (Member, Leader, Founder, Agent, Enemy), locations (Located at, Located within, Based at, Controls), events (Involved in, Major participant in, Caused, Founded in, Dissolved in), objects (Owns, Made, Uses, Seeks, Guards, Symbolised by) and other organizations (Part of, Parent of, Allied with, Enemy of, Rival of, Successor of, Predecessor of), each pair with Other too. Like every link, each can have notes and a period, and the **As of** picker filters them.
- An organization's page has a **Links** section for each kind, with the As of picker. Character, location, event and object pages each have an **Organizations** section.
- Sample links: Aragorn leads the Rangers of the North and is in the Fellowship (from the end of "The Shadow of the Past" until "The Departure of Boromir"), Elrond founded the Fellowship and sits on the White Council, and the Rangers are part of the Dúnedain and allied with the Army of Gondor.

### Changed
- For organization–organization links, `/api/elements/{id}/links` gives and takes the role as seen from the element in the path. *Parent of* is stored as the other organization's *Part of*, and *Predecessor of* as its *Successor of*. Changing between the two turns the link round, keeping its id, notes and period.
- *Part of* links can't form a loop (400).

### Validation
- Backend: `mvn test` PASS (150 tests, 0 failures), including new tests for organization links.
- Frontend: `tsc` PASS, `vitest` PASS (35 files, 104 tests), `vite build` PASS, ESLint shows only the 5 existing problems.

## 2026-12-18 - Organizations, phase 1 (Feature 012)

### Added
- **Organizations**, a new kind of story element for armies, governments, schools, clubs, religious orders and other groups. Each has a type (Army, Government, Religious order, School, Club, Guild, Company, Noble house, Secret society, Council, Tribe, Other) and a description that can mention other elements.
- An **Organizations** page at `/organizations`, in the sidebar, with filters for type and a search, and scoped lists from the address (`?seriesId=`, `?bookId=`, `?chapterId=`). The form has a Series list (any number, or none) and Books and Chapters lists drawn from the series ticked.
- Chapter and book **Details** pages list organizations with roles Major, Appears and Mentioned, and their overviews show key organizations.
- Organizations can be mentioned in any description.
- `GET`, `POST`, `PUT` and `DELETE` on `/api/organizations`. The `V5__organizations.sql` migration adds the `organizations` table and changes no existing table.
- The H2 sample data has five organizations in *The Lord of the Rings*.

### Validation
- Backend: `mvn test` PASS (145 tests, 0 failures), including new tests for organizations.
- Frontend: `tsc` PASS, `vitest` PASS (35 files, 103 tests), including new tests for the organization form and page, `vite build` PASS, ESLint shows only the 5 existing problems.

## 2026-12-18 - Series on new locations

### Added
- **The Create Location form has a Series list**, so a new location can be put in one or more series as it's made. The series the page is showing starts ticked. A link between a location and a character, event or object can only be given dates on a series both are in, so a location in no series couldn't have them. An existing location's series are still changed on its page.

### Validation
- Frontend: `tsc` PASS, `vitest` PASS (33 files, 98 tests), including new tests for the form, `vite build` PASS, ESLint shows only the 5 existing problems.

## 2026-12-18 - Relationships Over Time, phase 3 (Feature 011)

### Added
- **As of** on every character, location, event and object page: **All time**, a day (a day number, or a date when the series has a calendar), or the start of an event or chapter. With a day chosen, links, relationships and containment show those true then (and those always true), those it can't tell under **Can't tell** (an end with no date yet, or a period on another series' timeline), and a **Show N not true then** button for the rest.
- The choice is kept in the page's address (`?asOf=day:12`, `?asOf=event:41`, `?asOf=chapter:30`, with `&asOfSeries=3` for an element in several series), so it can be shared and survives a reload.
- A character's page lists its relationships with when each is true.

### Validation
- Backend unchanged since phase 2: `mvn test` PASS (137 tests, 0 failures).
- Frontend: `tsc` PASS, `vitest` PASS (32 files, 96 tests), including new tests for the as-of address, sorting periods by a day, the picker on an element page and containment as of a day, `vite build` PASS, ESLint shows only the 5 existing problems.

## 2026-12-18 - Relationships Over Time, phase 2 (Feature 011)

### Added
- **Character relationships can have a period.** In **Manage Relationships**, each relationship is its own row with when it's true and **Set when**, using the same editor as links: "Bilbo is guardian of Frodo, from the end of “Party” (day 4) until day 30".
- **A location's place inside another can have a period.** In the location's containment pane, each contained location and each location it's inside shows when that's true, with **Set when**.
- **A location can be inside another more than once**, each time with its own period, and a character can have the same relationship with another more than once. Containment still refuses cycles, whatever the periods.

### Changed
- `POST /api/characters/{id}/relationships` takes an optional `period`, and `PUT /api/characters/relationships/{id}` changes a relationship's type and period. Each relationship has its `period` (left out when always true) and `sharedSeriesIds`.
- `POST /api/locations/{id}/contained/{childId}` takes an optional body `{ period }`, and `PUT` and `DELETE` on `/api/locations/containment/{containmentId}` change or remove one containment. A location's `parentLocations` and `containedLocations` each have `containmentId`, `period` and `sharedSeriesIds`. `DELETE /api/locations/{id}/contained/{childId}` now removes every containment of the pair.
- Relationships are listed by the other character's name, then type, then when each starts; containment by name, then when each starts.
- Deleting an event or chapter that a relationship's or containment's bound follows keeps the day it fell on. If it had no day, the bound becomes open (these have no notes to say what it followed).

### Upgrading
- The backend migrates existing databases itself (`V4__relationship_and_containment_periods.sql`): existing relationships and containment have no period.

### Validation
- Backend: `mvn test` PASS (137 tests, 0 failures), including new tests for relationship and containment periods, repeated containment, cycles, deleting what a bound follows, and the new endpoints.
- Frontend: `tsc` PASS, `vitest` PASS (30 files, 87 tests), including new tests for the relationship manager and the containment pane, `vite build` PASS, ESLint shows only the 5 existing problems.

## 2026-12-18 - Relationships Over Time, phase 1 (Feature 011)

### Added
- **Links can have a period**: when they're true. Each link on an element's page has **Set when**, with a **From** and an **Until**. Each is the start or end of the story, a day (a day number, or a date when the series has a calendar), or the start or end of an event or chapter plus an optional number of days before or after. The link shows its period as a sentence with the days it falls on now: "From 2 days after the end of “Party” (day 6) until day 10".
- An end tied to an event or chapter follows it when it moves, and shows "no date yet" while it has no days. A link whose end comes to fall before its start is flagged "Ends before it starts".
- **Two elements can be linked more than once**, each link with its own period: Bilbo can live at Bag End, then at Rivendell, then at Bag End again.

### Changed
- Links have ids. `POST /api/elements/{id}/links` creates one (`{ otherId, role, notes, period }`), and `PUT` and `DELETE` on `/api/elements/{id}/links/{linkId}` change or remove one. They replace `PUT` and `DELETE` on `/api/elements/{id}/links/{otherId}`. Each link in `GET /api/elements/{id}/links` has its `linkId`, its `period` (left out when always true) and `sharedSeriesIds`, the series its period can be on.
- Renumbering a series (when its day 0 moves) moves the day ends of periods too.
- Deleting an event, chapter or book that a period's end follows keeps the day it fell on. If it had no day, the end becomes open and the link's notes say what it followed.

### Upgrading
- The backend migrates existing databases itself (`V3__relationship_periods.sql`): existing links keep their roles and notes, get ids, and have no period.

### Validation
- Backend: `mvn test` PASS (134 tests, 0 failures), including new tests for repeated links, bounds that follow events and chapters, the timeline rules, renumbering, deleting what a bound follows, the link endpoints, and migrating a database that has links.
- Frontend: `tsc` PASS, `vitest` PASS (28 files, 83 tests), including new tests for period sentences, repeated links and the period editor, `vite build` PASS, ESLint shows only the 5 existing problems.

## 2026-12-18 - Story Elements, phase 3 (Feature 010)

### Added
- **More kinds can be linked**: a character to a location (Lives at, Born in, Rules, Other), an object to a location (Kept at, Made at, Found at, Other) and an object to an event (Used in, Made in, Lost in, Destroyed in, Other). These join event–character, event–location and object–character.
- **Every character, location, event and object page has Links sections**, one for each kind it can be linked to, where links are added, given a role and notes, and removed. A link shows on both elements' pages, and each role reads the right way from either end: "Lives at" on the character's page is "Home of" on the location's.
- Link endpoints for every kind: `GET /api/elements/{id}/links`, and `PUT` and `DELETE` on `/api/elements/{id}/links/{otherId}`, which work from either end.
- **Mentions can name any character, location, event or object**, and the descriptions of locations, events and objects can contain mentions too. A name is looked for in the description's own series first, then everywhere; when two elements share it at the same step, the save is refused with a message asking to rename one.
- Mention suggestions show what each one is, such as "Location · Town", and list those in the description's own series first.
- **Every element's page has a Mentioned In section**, with links to each series, book, chapter or element that mentions it: `GET /api/elements/{id}/references`.
- Locations open from the address: `/locations?location={id}`, which is where mention and link links to a location go.

### Changed
- **Event links have roles**: an event's characters take part in it, cause it, witness it or die in it, and its location is where it happens. Existing event links become "Involves" (characters) and "Happens at" (locations) when the backend starts.
- **Links are edited only in Links sections.** The event form no longer has character and location lists, and the object form no longer has a characters section. An event or object made from a character's (or location's) list is linked to it when it's saved; an object made from a character's list is linked as owned by them.
- API changes:
  - `POST`/`PUT /api/events` no longer take `characterIds` and `locationIds`, and the event detail no longer has `characters` and `locations`. Saving an event keeps its links. The event list still has `characterIds` and `locationIds`.
  - `POST`/`PUT /api/objects` no longer take `characters`, and the object detail no longer has `characters`. Moving an object to another series is refused (409) while it's linked to characters.
  - `GET /api/characters/{id}/references` is replaced by `GET /api/elements/{id}/references`, whose items have the source's type, id, title and an excerpt.
  - Mention suggestions take the description's `sourceType` and `sourceId`, and answer `{ elementId, kind, name, type }`. Resolved mentions and rendered segments carry `elementId` and `kind` in place of `characterId`.
- Deleting an element deletes the mentions in its own description.

### Fixed
- A new character's biography mentions are now saved when the character is created, not only when it's next updated.

### Validation
- Backend: `mvn test` PASS (128 tests, 0 failures), including new tests for linking every pair from either end, the links that are refused, the order mentions are looked up in, mentions in every kind's description, and the links and references endpoints.
- Frontend: `tsc` PASS, `vitest` PASS (27 files, 75 tests), including new tests for role labels from either end, the Links section, the location page's address and the Mentioned In section, `vite build` PASS, ESLint shows only the 5 existing problems.

## 2026-12-17 - Story Elements, phase 2 (Feature 010)

### Added
- `GET /api/elements`: characters, events, locations and objects in one list, sorted by name, each with its kind, type and series. Filters: `kind` (repeat it, or separate kinds with commas), `seriesId`, `bookId`, `chapterId` and `search`; paged with `page` and `size`. The pickers on chapter and book Details pages use it.
- A frontend kind registry, `frontend/src/lib/kinds.ts`. The Details sections, their pickers and the overview cards of chapter and book pages are built from it, so a new kind needs no changes to those pages.

### Changed
- **One pair of link endpoints for every kind**: `PUT` and `DELETE` on `/api/chapters/{id}/elements/{elementId}` and `/api/books/{id}/elements/{elementId}`. They replace the per-kind endpoints (`/characters/{id}`, `/events/{id}`, `/locations/{id}` and `/objects/{id}` under a chapter or book), which are gone. The body is unchanged: `{ role, important, notes }`. An unknown id answers 404 "Element not found with id: …".
- Chapter and book page responses have one `elements` list, sorted by kind, in place of `characters`, `events`, `locations` and `objects`. Each item has its `kind` and `type`, and events have their days.
- That a character must stay in at least one book is now part of the character kind (`BookRule.KEEPS_ONE` in `ElementKind`), so the shared endpoint keeps the rule.
- On chapter and book pages:
  - Event cards on the overview show the event's type too: "Happens here · Battle · Day 3".
  - The event picker on the Details page shows each event's type instead of its days.
  - Key objects no longer come first in the Details page's Objects section: every section is in role order, then by name. Events still come by day first; events on the same day are now in role order before name.
- `isDeleted` is gone from the location and event responses, and so is the location pane's "Deleted" badge. Nothing has been hidden instead of deleted since phase 1.

### Validation
- Backend: `mvn test` PASS (123 tests, 0 failures), including new tests for adding and removing every kind through the shared endpoints, the elements list and its filters, and the API's messages.
- Frontend: `tsc` PASS, `vitest` PASS (24 files, 66 tests), including new tests for the kind registry and for adding an element from its kind's section, `vite build` PASS, ESLint shows only the 5 existing problems.

## 2026-12-17 - Story Elements, phase 1 (Feature 010)

### Changed
- **Characters, locations, events and objects are now story elements.** Each has a row in a shared `story_elements` table (kind, name, type, description) and a row in its kind's details table. Ids are now unique across kinds. Series, book and chapter links for every kind are in `element_series`, `element_books` and `element_chapters`, and links between kinds (an event's characters and locations, an object's characters) are in `element_links`. The API and the frontend are unchanged.
- **The same placement rules for every kind**: anything in a chapter is in its book, and anything in a book is in its series. A book can't be removed while one of its chapters still has the element, nor a series while one of its books has it (409).
  - Adding a character or a location to a chapter now adds it to the chapter's book too.
  - Adding a location to a book, anywhere, now adds it to the book's series too, checking its name there. Adding a location to a series checks its name too.
  - The event form now fills in missing books and series instead of refusing them, and the series an event's days are counted on can be one it gets that way.
  - A character or location can't be taken out of a book while one of the book's chapters still has it.
  - The 409 names every chapter or book in the way, and says "chapters" or "books" when there's more than one.
- Deleting an event now deletes it: before, it was hidden. Deleting any element removes its links, places and relationships, and clears mentions of it.
- A chapter's or book's page now answers 404 when given another kind's id, such as a location's id as a character.
- **Flyway creates and changes the schema**, on H2 and PostgreSQL alike, from `backend/src/main/resources/db/migration`. The sample data is a repeatable migration loaded on H2 only. `schema.sql`, `data.sql` and the `postgres` folder's schema and data scripts are gone, and so are the unused `start_date`/`end_date` event columns.
- PostgreSQL setup is now `docker compose up -d db`, then starting the backend with the `postgres` profile.

### Upgrading
- **Delete your existing database before starting**: the backend refuses a database made before Flyway. Delete `backend/data` for H2, or run `docker compose down -v` for PostgreSQL. Both delete all the data in it.

### Validation
- Backend: `mvn test` PASS (120 tests, 0 failures), including new tests for kind integrity, the placement rules for every kind, deletes, and the Flyway setup.
- Started by hand on a new H2 database (schema and sample data created) and a new PostgreSQL 18 database (schema created).
- Frontend: `tsc` PASS, `vitest` PASS (23 files, 59 tests), `vite build` PASS, ESLint shows only the 5 existing problems.

## 2026-12-17 - Objects (Feature 009)

### Added
- **Objects**: things in the story such as a ring, a sword or a horse, each in one series, with a name, a description and one category (Weapon, Armor, Jewelry, Artifact, Tool, Document, Clothing, Vehicle, Animal, Other). Animals are objects in their own category.
- An Objects page at `/objects`: cards with owners and counts, a detail pane, and filters by category and text. It's in the sidebar and has buttons on series, book and character pages, which open it filtered to that series, book or character.
- Characters are tied to an object with a role (Owner, Carrier, Creator, Rider/handler, Other) and notes. An object can have several owners.
- Objects can be put in books and chapters, from the object's form or from the **Objects** section of a chapter's or book's Details page, with a role (Appears, Used, Mentioned), notes and a key flag. Key objects show on the overview. An object in a chapter is in that chapter's book too, and the book can't drop it while the chapter has it.
- Database schema (Postgres + H2): new `story_objects`, `object_characters`, `object_books` and `object_chapters`.

### Validation
- Backend: `mvn test` PASS (102 tests, 0 failures).
- Frontend: `tsc` PASS, `vitest` PASS (23 files, 59 tests), `vite build` PASS, ESLint shows only the 5 existing problems.

## 2026-12-17 - Story Dates and Calendars (Feature 008)

### Added
- Relative dates: every date is a day number, with day 0 at the series' first chapter that isn't a prelude. Earlier days are negative.
- Chapters can be marked as a **prelude** and given a start and end day, from a new **When** card on the chapter overview. The book's Chapters page shows each chapter's days.
- Custom calendars per series at `/series/{id}/calendar`: weekday names, months with their lengths, a year label, and the date and weekday of day 0. Start from an Earth-style template or from scratch. Days then show as dates ("Treeday 3 Thaw 100 SR · Day 12") and can be entered either as dates or as day numbers.
- Calendar buttons on the series and book pages.

### Changed
- **Event dates are now day numbers** on the timeline of one of the event's linked series (chosen in the form when it has more than one). An event needs a series link before it can be dated. The old real-world `start_date`/`end_date` columns are left in the database but no longer used, and existing values are not converted.
- Adding, moving or deleting chapters or books, or marking a prelude, renumbers the series' days when the first non-prelude chapter changes, keeping day 0 on it. Calendar dates stay the same.
- Database schema (Postgres + H2): `is_prelude`, `start_day`, `end_day` on `chapters`; `start_day`, `end_day`, `timeline_series_id` on `events`; new `calendars`, `calendar_months` and `calendar_weekdays`.

### Validation
- Backend: `mvn test` PASS (96 tests, 0 failures).
- Frontend: `tsc` PASS, `vitest` PASS (21 files, 55 tests), `vite build` PASS, ESLint shows only the 5 existing problems.
- Vitest must be run from a path with an upper-case drive letter (`C:\...`). From `c:\...` every test file fails with "Cannot read properties of undefined (reading 'config')".

## 2026-12-17 - Book Pages (Feature 007)

### Added
- Each book has its own pages at `/book/{id}`, with previous/next book buttons, Locations and Events buttons, and four tabs:
  - **Overview**: description, purpose, main characters (point of view or major), key events and locations, and outline and chapter progress.
  - **Details**: the book's characters, events and locations, each with a role in the book and notes; events and locations can be marked key. New characters can be created here.
  - **Outline**: a nested bullet outline for the book, versioned the same way as a chapter's.
  - **Chapters**: every chapter in order with its description (edit it in place), point-of-view characters and word count; add, reorder and delete chapters.
- Book `purpose` field.

### Changed
- The old book page (chapter list and book characters tabs) is replaced. Editing a character and their relationships is done on the characters page.
- A character's last book can't be removed from the book page; an event can't leave a book while one of its chapters has it.
- Editing a location's books keeps the role and notes stored on its book links.
- Outline and text endpoints are shared: `/api/{chapters|books}/{id}/documents/...`. Chapter URLs are unchanged; an unknown document now returns "No such document".
- Database schema (Postgres + H2): `books.purpose`; `role`/`notes` on `character_books`; `role`/`important`/`notes` on `event_books` and `location_books`; new `book_documents` and `book_versions`.

### Validation
- Backend: `mvn test` PASS (88 tests, 0 failures).
- Frontend: `tsc` PASS, `vitest` PASS (20 files, 54 tests), `vite build` PASS, ESLint shows only the 5 existing problems.

## 2026-12-17 - Chapter Pages (Feature 007)

### Added
- Each chapter has its own pages at `/chapter/{id}`, with previous/next chapter buttons and four tabs:
  - **Overview**: description, purpose, point-of-view characters, key events and locations, and outline/text progress.
  - **Details**: the chapter's characters, events and locations, each with a role in the chapter and notes; events and locations can be marked key.
  - **Outline**: nested bullet outline (Enter, Tab/Shift+Tab, Alt+↑/↓, drag to reorder).
  - **Write**: rich-text editor with headings, lists, quotes, scene breaks and a word count.
- The outline and text save as a working draft while you edit. Versions are created only with **Save as new version** (optional label); any version can be read, compared word by word with the current draft, or restored.
- Chapter `purpose` field.

### Changed
- The book page opens chapters on their own pages instead of editing them in a dialog; a new chapter opens its page once created.
- Editing an event's links keeps the role and notes stored on its chapter links.
- Request bodies up to 16 MB are accepted (was 256 KB), so long chapters can be saved whole.
- Database schema (Postgres + H2): `chapters.purpose`; `role`/`notes` on `character_chapters`; `role`/`important`/`notes` on `event_chapters`; new `location_chapters`, `chapter_documents` and `chapter_versions`. Existing H2 databases pick up the new columns on startup.

## 2026-12-16 - Add Event Entity (Feature 006)

### Added
- Events with name, type (War, Battle, Birth, Death, Beginning, Ending, Misc), optional start and end dates, and description, managed at `/events`.
- Links from an event to series, books, chapters, characters and locations. A book needs its series linked, and a chapter its book.
- Relationships between events: Before / After, At the same time as, Causes / Caused by, Part of / Parent of, and Related to. Each is stored once and shown with the opposite label on the other event. Loops of Causes or Part of are refused.
- Timeline order from dates plus Before / After and At the same time as, so undated events can be placed. Ordering that contradicts the dates or itself is refused, whether it comes from a new relationship or a date change.
- Event lists filtered by any combination of series, book, chapter, character, location, type and search, in timeline order and paginated in the database.
- "Events" in the navigation panel, and Events buttons on series and book pages that open the list scoped to them.

### Changed
- Database schema (Postgres + H2) now includes `events`, `event_relationships`, `event_series`, `event_books`, `event_chapters`, `event_characters` and `event_locations`.
- API errors now always include a `message`: the reason of any `ResponseStatusException`, and every field message for request validation failures. Before, most errors returned Spring's default body, which the UI couldn't show.

### Validation
- Backend: `mvn test` PASS (62 tests, 0 failures).
- Frontend: `npm run build` PASS, `npm run test` PASS (15 files, 34 tests).

## 2026-04-15 - Add Location Entity (Feature 005)

### Added
- Location backend model, DTO, repository, service, and controller layers.
- Location CRUD APIs and frontend location management UI (`/locations`).
- Containment APIs for add/remove/list and cycle preflight validation.
- Containment manager UI with inline validation and direct parent/child management.
- Series/book association APIs and location detail association controls.
- Scoped location navigation from global, series, and book contexts.

### Changed
- Database schema (Postgres + H2) now includes:
  - `locations`
  - `location_containment`
  - `location_series`
  - `location_books`
- Location delete flow now removes containment and association links before deletion.

### Validation
- Backend: `mvn test` PASS (30 tests, 0 failures).
- Frontend: `npm run build` PASS, `npm run test` PASS (9 files, 13 tests).

## 2026-04-06 - Author Name Linking (Feature 003)

### Added
- Mention authoring support in series, book, chapter, and character description fields using `{{...}}` syntax.
- Mention type-ahead suggestions endpoint and frontend mention input component.
- Mention resolution and preview-render APIs for save-time validation and display rendering.
- Persisted mention mapping model/table (`character_mentions`) with source-scoped synchronization.
- Character references endpoint and character-page references panel grouped by source type.
- Automated tests for mention parsing, APIs, rendering, reverse references, and rename-stability.

### Changed
- Description update flows now refresh mention mappings for series, books, chapters, and character biographies.
- Mention rendering now supports explicit missing-reference fallback for unavailable/deleted targets.
- Character route handling now supports mention-link context (`/characters/:characterId` and query-based context).

### Validation
- Backend: `mvn clean compile` PASS, `mvn test` PASS (30 tests, 0 failures).
- Frontend: `npm run build` PASS, `npm run test` PASS (9 test files, 9 passed).
- SC-001 latency evidence captured in feature quickstart/research notes.

## 2026-04-04 - More Edit Controls (Feature 002)

### Added
- Main-screen series creation flow with title and description input.
- Backend `POST /api/series` endpoint and request DTO for direct series creation.
- Reusable frontend `SeriesForm` and `CharacterEditDialog` components.
- Character edit controls on:
  - Series characters tab
  - Book characters tab
  - Standalone characters page
- Backend/API tests for:
  - Series creation success
  - Case-insensitive duplicate series title conflict
  - Full character profile update persistence
  - Locked character series assignment on edit

### Changed
- Series title validation now rejects duplicates case-insensitively using normalized title checks.
- Character edit flow now enforces fixed series assignment (`seriesId` cannot be changed during edit).
- Series selection page now supports create-series action and immediate list refresh after create.
- Character create flow on standalone page now supports explicit series selection.

### Notes
- Existing build warnings related to axios node-adapter externalization and large frontend chunk size remain non-fatal.

## 2026-04-04 - Series/Books/Chapters Feature

### Added
- Series domain with soft-delete behavior and navigation metadata (`bookCount`, `defaultBookId`, `nextStep`).
- Book and chapter domains with ordered hierarchy and contiguous order validation.
- Character scoping by series, plus character-book and character-chapter associations.
- Same-series relationship enforcement for character relationships.
- Backend REST APIs for series, books, chapters, scoped character listing, and association management.
- Frontend series-first routing flow:
  - `/` series selection
  - `/series/:seriesId` route resolution for direct-book vs book-selection
  - `/book/:bookId` book page with chapter and character tabs
- Frontend CRUD UI for books and chapters (create/edit/delete dialogs).
- Frontend character assignment flows at series and book scope.
- Backend integration and service tests for ordering, scoping, cascading deletes, navigation behavior, and performance.

### Performance
- Added load/performance test for `/api/series` with dataset:
  - 100 series
  - 1000 books
  - 10,000 chapters
  - 500 characters
- Verified median latency under target threshold (< 500 ms).

### Changed
- Updated database schemas (Postgres + H2) to include series/books/chapters/association tables and required indexes.
- Added cascade constraints in H2 schema to align behavior with Postgres for delete cascades.
- Updated seed data to include series/books/chapters and character associations.
- Updated README with hierarchy and API flow details.

### Notes
- Frontend unit/integration test tooling setup is currently blocked by npm registry/lockfile dependency issues in this environment.
