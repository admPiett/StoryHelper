# StoryHelper

A Story Bible application to help track characters, locations, items, and plot events.

## Tech Stack

| Layer    | Technology                                  |
|----------|---------------------------------------------|
| Backend  | Java 21 · Spring Boot 3 · WebFlux · R2DBC  |
| Database | H2 (file) or PostgreSQL · R2DBC · Flyway   |
| Frontend | React 19 · TypeScript · Vite · Shadcn/UI   |
| Styling  | Tailwind CSS v4                             |

---

## Getting Started

### Backend

Requirements: **JDK 21**, **Maven 3.9+**

```bash
cd backend
mvn spring-boot:run
```

The API will be available at `http://localhost:8080/api`.

By default the data is kept in an H2 database in `backend/data`. On the first start, Flyway creates the schema and loads sample data (*The Lord of the Rings*, with three characters); see [Data model](#data-model).

**Databases made before Flyway** (before the story elements change) can't be used: the backend refuses to start with "Found non-empty schema(s) … but no schema history table". Delete the old database and start again: the `backend/data` folder for H2, or `docker compose down -v` for PostgreSQL. Both delete all the data in it.

### PostgreSQL with Docker (Persistent Data)

From the repository root, start the database:

```bash
docker compose up -d db
```

Then start the backend with the `postgres` profile:

```bash
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=postgres
```

Flyway creates the schema on the first start and applies new migrations on later ones; there's no script to run by hand. The sample data isn't loaded. The connection defaults match `docker-compose.yml`; set `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER` and `DB_PASSWORD` to use another database.

Data is persisted in the named Docker volume `storyhelper-pgdata`.

Important:

- `docker compose stop` keeps data.
- `docker compose down` keeps data.
- `docker compose down -v` deletes the `storyhelper-pgdata` volume and all database data.

Useful checks:

```bash
docker volume ls
docker volume inspect storyhelper-pgdata
```

### Frontend

Requirements: **Node 20+**

```bash
cd frontend
npm install
npm run dev
```

The UI will be available at `http://localhost:5173`.

---

## API Reference

| Method | Endpoint                                   | Description                    |
|--------|--------------------------------------------|--------------------------------|
| GET    | `/api/series`                              | List active series navigation info |
| GET    | `/api/series/{id}`                         | Get navigation info for one series, with its description |
| POST   | `/api/series`                              | Create a new series: `{ "title", "description", "setting" }`. 409 if an active series has the title |
| GET    | `/api/series/{id}/details`                 | A series with its description and setting: `{ id, title, description, setting, createdAt, updatedAt }`. 404 for a missing or deleted series |
| PUT    | `/api/series/{id}`                         | Replace a series' title, description and setting (a blank one clears it). 400 for a blank title, 409 if another active series has the title |
| GET    | `/api/books?seriesId={id}`                 | List books in a series (ordered) |
| GET    | `/api/books/{id}`                          | Get book by ID |
| POST   | `/api/books`                               | Create book (auto-creates stand-alone series when `seriesId` omitted) |
| PUT    | `/api/books/{id}`                          | Update book (title, description, `purpose`, position) |
| DELETE | `/api/books/{id}`                          | Delete book, with its chapters, outlines, text and versions |
| GET    | `/api/books/{id}/page`                     | Book page data: book, series, previous/next book, chapters (description, word counts, POV), `elements` (every character, event, location and object in the book, with its kind, type, role, key flag and notes, and an event's days), and an outline summary |
| PUT    | `/api/books/{id}/elements/{elementId}`     | Add a character, event, location or object to the book, or change how it features there (same body and roles as for chapters). Also adds it to the book's series. A character or object must already be in the book's series, and a location's name must be free in the book and its series |
| DELETE | `/api/books/{id}/elements/{elementId}`     | Take an element out of the book. Refused (409) while one of the book's chapters has it, and for a character's last book |
| *      | `/api/books/{id}/documents/outline/...`    | The book's outline: the same draft and version endpoints as a chapter's (below). Books have no text document |
| GET    | `/api/chapters?bookId={id}`                | List chapters in a book (ordered) |
| GET    | `/api/chapters/{id}`                       | Get chapter by ID |
| POST   | `/api/chapters`                            | Create chapter |
| PUT    | `/api/chapters/{id}`                       | Update chapter (title, description, `purpose`, position) |
| DELETE | `/api/chapters/{id}`                       | Delete chapter, with its outline, text and versions |
| GET    | `/api/chapters/{id}/page`                  | Chapter page data: chapter (with `prelude`, `startDay`, `endDay` and `dayZero`), book, series, previous/next chapter, `elements` (as for a book), and outline/text summaries |
| PUT    | `/api/chapters/{id}/timing`                | When the chapter happens: `{ "prelude": false, "startDay": 3, "endDay": 4 }` (replaces all three). See [Dates](#dates) |
| PUT    | `/api/chapters/{id}/elements/{elementId}`  | Add a character, event, location or object to the chapter, or change how it features there: `{ "role": "FLASHBACK", "important": true, "notes": "…" }`. Roles: characters `POV`, `MAJOR`, `MINOR`, `MENTIONED`; events `OCCURS`, `FLASHBACK`, `REFERENCED`, `FORESHADOWED`; locations `MAIN_SETTING`, `SETTING`, `MENTIONED`; objects `APPEARS`, `USED`, `MENTIONED`. Without a role, the kind's default is used (`MINOR`, `OCCURS`, `SETTING` or `APPEARS`). Characters have no key flag. Also adds the element to the chapter's book and series |
| DELETE | `/api/chapters/{id}/elements/{elementId}`  | Take an element out of the chapter |
| GET    | `/api/chapters/{id}/documents/{outline\|text}` | Working draft of the outline (JSON `[{id, text, depth}]`) or text (HTML) |
| PUT    | `/api/chapters/{id}/documents/{outline\|text}` | Save the working draft: `{ "content": "…" }`. Never creates a version |
| GET    | `/api/chapters/{id}/documents/{outline\|text}/versions` | Saved versions, newest first (without content) |
| POST   | `/api/chapters/{id}/documents/{outline\|text}/versions` | Save the content as the draft and as a new version: `{ "content": "…", "label": "First draft" }` |
| GET    | `/api/chapters/{id}/documents/{outline\|text}/versions/{versionId}` | One version, with its content |
| POST   | `/api/chapters/{id}/documents/{outline\|text}/versions/{versionId}/restore` | Replace the draft with that version |
| GET    | `/api/elements`                            | List characters, events, locations and objects together, by name: `{ id, kind, name, type, seriesIds }` (filters: `kind`, repeated or comma-separated, `seriesId`, `bookId`, `chapterId`, `search`; paged with `page`, `size`) |
| GET    | `/api/elements/{id}/links`                 | The element's links, read from its end: `[{ linkId, id, kind, name, type, role, notes, period, sharedSeriesIds }]`, by kind, then role, then name, then when each starts. `period` is left out when the link is always true; its bounds come with the day each falls on now (`resolvedDay`) |
| POST   | `/api/elements/{id}/links`                 | Link the element to another: `{ "otherId", "role", "notes", "period" }`; only `otherId` is needed (no role means the pair's default, no period means always). Two elements can be linked more than once. 400 if the kinds can't be linked, the role isn't one of the pair's, two single-series elements are in different series, or the period doesn't check out (see [Links over time](#links-over-time)). Returns the element's links |
| PUT    | `/api/elements/{id}/links/{linkId}`        | Change one of the element's links: `{ "role", "notes", "period" }`, replacing all three. Works from either end. Returns the element's links. For organization–organization links the role is given and returned as seen from the element in the path (the same link is `PART_OF` from one end and `PARENT_OF` from the other), and *Part of* links can't loop (400) |
| DELETE | `/api/elements/{id}/links/{linkId}`        | Remove one of the element's links, from either end. Returns the element's links |
| GET    | `/api/elements/{id}/references`            | Where the element is mentioned: `[{ sourceType, sourceId, sourceTitle, excerpt }]`, one per description |
| GET    | `/api/elements/lookup?ids=3,7,12`          | The elements with these ids, `[{ id, kind, name }]`, for showing mentions of them. Ids that name nothing are left out. At most 200 ids (400) |
| GET    | `/api/characters`                          | List all (optional `?search=`) |
| GET    | `/api/characters/{id}`                     | Get by ID                      |
| GET    | `/api/characters?seriesId={id}`            | List characters in a series |
| GET    | `/api/characters/by-book/{bookId}`         | List characters associated with a book |
| POST   | `/api/characters`                          | Create character               |
| PUT    | `/api/characters/{id}`                     | Update character               |
| DELETE | `/api/characters/{id}`                     | Delete character               |
| POST   | `/api/characters/{id}/relationships`       | Add relationship: `{ "targetCharacterId", "relationshipType", "period" }`; no period means always |
| PUT    | `/api/characters/relationships/{relId}`    | Change a relationship: `{ "relationshipType", "period" }`, replacing both. Returns the source character |
| DELETE | `/api/characters/relationships/{relId}`    | Remove relationship            |
| POST   | `/api/characters/{charId}/books/{bookId}` | Associate character to book |
| DELETE | `/api/characters/{charId}/books/{bookId}` | Remove character from book |
| POST   | `/api/characters/{charId}/chapters/{chapterId}` | Associate character to chapter |
| DELETE | `/api/characters/{charId}/chapters/{chapterId}` | Remove character from chapter |
| GET    | `/api/mentions/suggestions?q={text}&sourceType={type}&sourceId={id}` | Mention type-ahead: `[{ elementId, kind, name, type }]`, up to 10. With a source (`SERIES`, `BOOK`, `CHAPTER` or an element kind, and its id), elements in the source's series come first |
| POST   | `/api/descriptions/mentions/resolve`       | Check a description's mentions without saving it: `{ sourceType, sourceId, description }`. Returns `{ description, mentionCount, mentions }`, with the description as it would be stored, every mention given its id. 400 for a mention by name that names nothing, 409 for one that names several |
| GET    | `/api/locations`                           | List locations (supports `seriesId`, `bookId`, `type`, `search`) |
| GET    | `/api/locations/{id}`                      | Get location detail with containment + associations |
| POST   | `/api/locations`                           | Create location |
| PUT    | `/api/locations/{id}`                      | Update location |
| DELETE | `/api/locations/{id}`                      | Delete location (removes containment/association links) |
| GET    | `/api/locations/{id}/contained`            | List direct contained locations |
| POST   | `/api/locations/{id}/contained/{childId}`  | Add containment link, with an optional body `{ "period" }`. A location can be inside another more than once, for different periods. 400 for a cycle, whatever the periods |
| PUT    | `/api/locations/containment/{containmentId}` | Change a containment's period: `{ "period" }`; none means always |
| DELETE | `/api/locations/containment/{containmentId}` | Remove one containment link |
| DELETE | `/api/locations/{id}/contained/{childId}`  | Remove every containment link of the child in the parent |
| GET    | `/api/locations/{id}/would-create-cycle`   | Validate whether a containment link would create a cycle |
| POST   | `/api/locations/{id}/series/{seriesId}`    | Associate location to series |
| DELETE | `/api/locations/{id}/series/{seriesId}`    | Remove location from series |
| POST   | `/api/locations/{id}/books/{bookId}`       | Associate location to book |
| DELETE | `/api/locations/{id}/books/{bookId}`       | Remove location from book |
| GET    | `/api/events`                              | List events in timeline order (filters: `seriesId`, `bookId`, `chapterId`, `characterId`, `locationId`, `type`, `search`; paged with `page`, `size`) |
| GET    | `/api/events/{id}`                         | Get event detail with links and relationships |
| POST   | `/api/events`                              | Create event, with the series, books and chapters it's in (`seriesIds`, `bookIds`, `chapterIds`). Optional `startDay`/`endDay` are on the timeline of `timelineSeriesId`, a linked series (may be left out when only one is linked). Characters and locations are linked with `/api/elements/{id}/links` |
| PUT    | `/api/events/{id}`                         | Update event; the series, book and chapter lists replace the current ones. Its links to characters, locations and objects are kept |
| DELETE | `/api/events/{id}`                         | Delete event (removes its links and relationships; periods that follow it keep their days) |
| POST   | `/api/events/{id}/relationships`           | Relate to another event: `{ "kind": "CAUSED_BY", "targetEventId": 2 }` |
| DELETE | `/api/events/relationships/{relationshipId}` | Remove a relationship |
| GET    | `/api/series/{id}/calendars`               | The series' calendars (none or one for now) |
| POST   | `/api/series/{id}/calendars`               | Create the series' calendar (409 if it has one): `{ "name", "yearSuffix", "months": [{ "name", "days" }], "weekdays": ["…"], "dayZero": { "year", "month", "day" }, "dayZeroWeekday": 0 }` |
| GET/PUT/DELETE | `/api/calendars/{id}`              | Read, replace or delete a calendar. Deleting keeps every date, which shows as a day number again |
| GET    | `/api/objects`                             | List objects by name (filters: `seriesId`, `bookId`, `chapterId`, `characterId`, `category`, `search`; paged with `page`, `size`) |
| GET    | `/api/objects/{id}`                        | Get an object with its books and chapters |
| POST   | `/api/objects`                             | Create an object: `{ "seriesId", "name", "category", "description", "bookIds": [], "chapterIds": [] }`. Characters are linked with `/api/elements/{id}/links` |
| PUT    | `/api/objects/{id}`                        | Replace an object; books and chapters already linked keep their role, key flag and notes. 409 when moving it to another series while it's linked to characters |
| DELETE | `/api/objects/{id}`                        | Delete an object and its links |
| GET    | `/api/organizations`                       | List organizations by name (filters: `seriesId`, `bookId`, `chapterId`, `type`, `search`; paged with `page`, `size`) |
| GET    | `/api/organizations/{id}`                  | Get an organization with its series, books and chapters |
| POST   | `/api/organizations`                       | Create an organization: `{ "name", "type", "description", "seriesIds": [], "bookIds": [], "chapterIds": [] }`. Any number of series, or none; a chapter brings its book, and a book its series. 400 when the name is taken in one of its series or books |
| PUT    | `/api/organizations/{id}`                  | Replace an organization; the lists replace the current ones, and books and chapters already linked keep their role, key flag and notes |
| DELETE | `/api/organizations/{id}`                  | Delete an organization |

---

## Story Hierarchy

The app now uses this hierarchy:

- Series -> Books -> Chapters
- Characters belong to exactly one series
- Characters can be associated with books/chapters in that same series only
- Character relationships are allowed only within the same series
- Anything in a chapter is in its book, and anything in a book is in its series: adding a character, location, event or object to a chapter adds it to the chapter's book and series too
- A book can't be taken off a character, location, event or object while one of the book's chapters still has it, and a series can't while one of its books does

Navigation behavior:

- First page: series selection
- Main screen includes "Create Series" action
- Series with one book: navigates directly to that book page
- Series with multiple books: opens book selection page with a series-characters tab
- Book page: chapter list and book-characters tab

---

## Typical Flow

1. Open `/` and pick a series.
2. If the series has one book, the app routes directly to `/book/{id}`.
3. If the series has multiple books, choose a book from `/series/{seriesId}`.
4. The book opens at `/book/{id}`: **Overview** (description, purpose, main characters, key events, locations and objects, progress), **Details** (the book's characters, events, locations and objects, each with its role in the book), **Outline** (versioned, like a chapter's) and **Chapters** (every chapter with its description, which you can edit in place; add, reorder and delete chapters here).
5. Open a chapter to work on it at `/chapter/{id}`: **Overview** (description, purpose, POV, key events, locations and objects), **Details** (the chapter's characters, events, locations and objects, each with its role in the chapter), **Outline** (nested beats) and **Write** (the text). The outline and text save as you go; use **Save as new version** to keep a copy you can compare with or restore later.
6. Assign/remove characters at series scope, and link them to books and chapters on their Details pages.
   A series' description and **setting** (the world its story takes place in: its history, peoples, places and powers) are on its **About** page, `/series/{seriesId}/about`, from the **About** button on the series page and on each of its books.
7. Edit characters and their relationships on the characters page.

---

## Character Fields

| Field       | Required                          |
|-------------|-----------------------------------|
| firstName   | At least one of first/last name   |
| lastName    | At least one of first/last name   |
| middleName  | Optional                          |
| title       | Optional                          |
| age         | Optional                          |
| biography   | Optional                          |
| height      | Optional                          |
| weight      | Optional                          |
| gender      | Optional                          |
| eyeColor    | Optional                          |
| hairColor   | Optional                          |

Edit rules:

- Character series assignment is fixed during edit.
- To move a character to another series, create a new character in the target series.

---

## Relationships

Relationships are directional. To model "Aragorn married to Arwen" and "Arwen married to Aragorn", add two separate relationship entries — one from each character's perspective.

---

## Dates

Every date is a **day number** on its series' timeline:

- **Day 0** is the start of the series' first chapter that isn't a **prelude** (books in order, then chapters). Earlier days, such as a prologue set years before, are negative.
- When that chapter changes, because chapters or books are added, moved or deleted, or a prelude is ticked, the series is renumbered so the new first chapter is day 0. Every chapter, event and calendar moves with it, so dates read in the calendar stay the same.
- An event's days are on the timeline of one of the series it's linked to.

A series can have a **calendar** (`/series/{id}/calendar`) that shows day numbers as dates. It has:

- a week, given as named weekdays;
- months with their lengths (every year has the same months; there are no leap years);
- an optional year label, such as "TA";
- the date and weekday of day 0.

A series has at most one calendar for now. Because dates are stored as day numbers rather than in a calendar, more calendars could be added later without changing any stored date.

## Objects

Objects are the things in a story: a ring, a sword, a ship, a horse. They're at `/objects`, from the sidebar, and from **Objects** buttons on series, book and character pages.

- Each object belongs to one series and has one category: Weapon, Armor, Jewelry, Artifact, Tool, Document, Clothing, Vehicle, **Animal** or Other. Names are unique within a series.
- Characters are tied to an object with a role (Owner, Carrier, Creator, Rider/handler, Other) and notes, in the object's **Characters** links section. An object can have many owners over time. An object can only move to another series once it has no characters.
- Objects appear in books and chapters, with a role (Appears, Used, Mentioned), notes and a key flag, on each chapter's and book's **Details** page. Key objects show on the overview. An object in a chapter is in its book too.

## Organizations

Organizations are the groups in a story: armies, governments, schools, clubs, religious orders. They're at `/organizations`, from the sidebar.

- Each has one type: Army, Government, Religious order, School, Club, Guild, Company, Noble house, Secret society, Council, Tribe or Other.
- An organization can be in any number of series, or none, chosen with the Series list on its form. Its books and chapters are chosen from the series ticked; a chapter brings its book. Its name must be free in each series and book it's in, and among organizations in no series.
- Organizations appear in books and chapters, with a role (Major, Appears, Mentioned), notes and a key flag, on each chapter's and book's **Details** page. Key organizations show on the overview.
- An organization's page has **Links** sections for characters, locations, events, objects and other organizations, with the **As of** picker; each of those kinds' pages has an **Organizations** section. See [Links](#links) for the roles.

## Locations

Locations are available from:

- Global landing page (`/`) via the **Locations** button
- Series route (`/series/{seriesId}`) via **Locations**
- Book route (`/book/{bookId}`) via **Locations**

Capabilities:

- Create, edit, and delete locations with one of these types:
	- `Inn`, `House`, `Building`, `Farm`, `Town`, `City`, `Region`, `Country`, `Island`, `Mountain`, `Landmass`
- Manage containment relationships ("inside")
	- Self-links are blocked
	- Cycle-forming links are blocked with preflight feedback
- Associate locations to series and books from the detail pane
- Use scoped location lists in series/book contexts while keeping orphaned locations visible from the global view

---

## Links

Characters, locations, events, objects and organizations can be linked to each other. Each one's page has a **Links** section for each kind it can be linked to. A link made on one page shows on the other's page too, read from that end.

| Pair | Roles (read from each end) |
|---|---|
| Event – character | Involves / Takes part in, Caused by / Causes, Witnessed by / Witnesses, Death of / Dies in |
| Event – location | Happens at / Scene of |
| Object – character | Owner / Owns, Carrier / Carries, Creator / Made, Rider/handler / Rides/handles, Other |
| Character – location | Lives at / Home of, Born in / Birthplace of, Rules / Ruled by, Other |
| Object – location | Kept at / Keeps, Made at / Made here, Found at / Found here, Other |
| Object – event | Used in / Uses, Made in / Makes, Lost in / Loses, Destroyed in / Destroys, Other |
| Character – organization | Member of / Member, Leads / Leader, Founded / Founder, Agent of / Agent, Enemy of / Enemy, Other |
| Organization – location | Located at / Site of, Located within / Home to, Based at / Headquarters of, Controls / Controlled by, Other |
| Organization – event | Involved in / Involves, Major participant in / Major participant, Caused / Caused by, Founded in / Founds, Dissolved in / Dissolves, Other |
| Organization – object | Owns / Owned by, Made / Made by, Uses / Used by, Seeks / Sought by, Guards / Guarded by, Symbolised by / Symbol of, Other |
| Organization – organization | Part of / Parent of, Allied with, Enemy of, Rival of, Successor of / Predecessor of, Other |

- Each link has one role and notes. The first role listed is the default.
- Two elements that are each in one series, such as a character and an object, can only be linked when they're in the same series.
- An event or object made from a character's (or location's) list is linked to it when it's saved.
- Two elements can be linked more than once, such as Bilbo living at Bag End, then at Rivendell, then at Bag End again. Each link is its own row.
- Between two organizations, *Part of* and *Parent of* are one link read from its two ends, and so are *Successor of* and *Predecessor of*; *Allied with*, *Enemy of* and *Rival of* read the same from both. Changing a link from *Part of* to *Parent of* turns it round. An organization can't end up part of itself through a chain of *Part of* links, whatever their periods.

### Links over time

A link can have a period: when it's true. Without one it's always true. So can a character relationship (in **Manage Relationships**) and a location being inside another (in the location's containment pane). Use **Set when** on any of them to give it a **From** and an **Until**, each one of:

- the start or end of the story (left open);
- a day, as a day number or, when the series has a calendar, a date;
- the start or end of an event or chapter, plus an optional number of days before or after: "3 days after the end of chapter 12".

An end tied to an event or chapter follows it: when the event or chapter moves, so does the period. While it has no days yet, that end shows "no date yet".

- A period's days are on one series' timeline. Two things in exactly one series together use it; in several, you choose; in none, the link can't have a period. Its events must be on that timeline and its chapters in that series.
- Both ends count: a link from day 10 to day 20 is true on both days.
- A period can't be saved ending before it starts. If what it follows moves so that it does, the link shows "Ends before it starts".
- Day ends move with the series when its day 0 moves, so their dates don't change.
- Deleting an event, chapter or book that an end follows keeps the day the end fell on. If it had no day, the end becomes open and the link's notes say what it followed. (Character relationships and containment have no notes, so their end just becomes open.)
- A character can have the same relationship with another more than once, and a location can be inside another more than once, each with its own period. Containment still refuses cycles, whatever the periods.

### As of a day

Every character, location, event and object page has an **As of** picker: **All time** (the default), a day, an event or a chapter. An event or chapter means its start day. With a day chosen, the page's links, relationships (on a character's page) and containment (on a location's page) show:

- those true on that day, and those with no period, which are always true;
- under **Can't tell**, those that can't be placed: an end with no date yet, or a period on another series' timeline;
- a **Show N not true then** button for the rest.

The choice is kept in the page's address, such as `?asOf=day:12`, `?asOf=event:41` or `?asOf=chapter:30`, so it can be shared and survives a reload. For an element in several series, the picker also chooses the series whose timeline the day is on (`&asOfSeries=3`). An event or chapter with no date yet shows everything, and says so.

---

## Mentions

The descriptions of series, books, chapters, characters, locations, events, objects and organizations, and a series' setting, can mention any character, location, event, object or organization. A mention in a setting is listed under **Series settings** on the element's page.

A mention is stored as `{{text|id}}`: the id of the element it points at, and the text shown for it, such as `{{Captain Aria Vale|42}}` or `{{the captain|42}}`. The description fields never show the id: each mention is a chip.

Authoring:

- Type `{{` to open type-ahead suggestions. Each shows what it is, such as "Location · Town". Those in the description's own series come first. Up, Down and Enter (or Tab) choose one, and Escape closes the list; a click works too.
- Choosing a suggestion puts in a chip for that element. Two elements can share a name: the one chosen is the one mentioned. Hovering a chip shows the element's kind and name.
- Click a chip to change the text it shows, such as "Strider" for Aragorn. Leave the text empty to show the name again.
- Backspace or Delete next to a chip removes the whole chip.
- Copying chips copies their `{{text|id}}` form, and pasting that text gives chips back.
- A mention typed in full by name, `{{Captain Aria Vale}}`, becomes a chip as soon as the closing braces are typed, if it names one element. Otherwise it stays as text and gets its id on save. The name is looked for in the description's own series first, then everywhere. If two elements share the name at the same step, the save is refused; a name that matches nothing is refused too.
- Element names can't contain `{{`, `}}` or `|`.

Renaming and deleting:

- Renaming an element changes every mention of it that shows its old name. Mentions with their own text keep it.
- If a mentioned element is deleted, the mention stays, shown greyed and struck through with no link, and the description can still be saved. Deleting an element also deletes the mentions in its own description.

Rendering:

- Mentions render as links to the element's page, showing their text without braces. The page looks up every element its descriptions mention in one request.
- Invalid or partial tokens (for example `{{` without closing) remain plain text.

Reverse references:

- Every character, location, event and object page has a **Mentioned In** section showing where it's mentioned, grouped by what the description belongs to, with links to each.

---

## Data model

Characters, locations, events, objects and organizations are all **story elements**. Each element has:

- a row in `story_elements` with its kind, name, type, description and timestamps. Ids come from this table, so they're unique across kinds.
- a row in its kind's details table, `characters`, `locations`, `events`, `story_objects` or `organizations`, keyed by the element's id. Each details table has a fixed `kind` column, and its key points at `story_elements (id, kind)`, so the database refuses details of the wrong kind.

What elements share:

- **Places in the story.** `element_series`, `element_books` and `element_chapters` record which series, books and chapters an element is in. Book and chapter links have a role, a key flag and notes. `ElementPlacementService` keeps the rules from [Story Hierarchy](#story-hierarchy) for every kind.
- **Links between elements.** `element_links` holds links between kinds, such as an object and its owner. Only the pairs listed in `ElementLinkType` can be linked, each with its own roles. A link is stored once, from the pair's source kind, and read from both ends; a pair can be linked more than once. `ElementLinkService` keeps the rules.
- **Periods.** `relationship_periods` holds when a link, character relationship or containment is true: a timeline series and two bounds, each a day or an event or chapter with an edge and an offset. A period points at the one relationship it belongs to (`element_link_id`, `character_relationship_id` or `location_containment_id`) and is deleted with it. `PeriodService` checks, resolves and freezes them.
- **Mentions.** Descriptions hold their mentions as `{{text|id}}`. `element_mentions` indexes them: one row per mention of an element that exists, with its text and where it is. `MentionService` gives mentions typed by name their ids on save, using `MentionResolver` to find the element a name means (in the description's own series first, then everywhere). `MentionTextRepository` knows which column each kind of description is in, and renames mentions when an element is renamed. The `V7__mention_ids` migration gave existing mentions their ids.
- **Deleting.** Deleting an element deletes its `story_elements` row and the mentions in its description. The database then removes its details, places, links and relationships, and clears mentions of it.

Relationships within a kind keep their own tables: `character_relationships`, `location_containment` and `event_relationships`. Their keys point at the details tables, so they can only join two elements of that kind.

Each kind is defined once, in `ElementKind`: its label, its types, how many series it can be in, whether it must stay in at least one book, its roles in books and chapters (and the default), whether book and chapter links have a key flag, and where its names must be unique. The shared endpoints, `GET /api/elements` and `/elements/{elementId}` on chapters and books, read these rules, so they take any kind.

The frontend describes the same kinds for the screens in `frontend/src/lib/kinds.ts`: each kind's labels, icon, page, type and role labels, and what its overview card shows. The Details sections, their pickers and the overview cards of chapter and book pages are built from that list. `frontend/src/lib/links.ts` lists the same pairs as `ElementLinkType`, with how each role reads from either end; the **Links** sections on element pages are built from it.

### Adding a kind

1. Add the kind to `ElementKind`.
2. Write a migration that creates its details table, like `story_objects` in `V1__story_elements.sql`: an `element_id` primary key, a `kind` column fixed by a `DEFAULT` and a `CHECK`, and a foreign key on `(element_id, kind)` to `story_elements (id, kind)` with `ON DELETE CASCADE`. No existing table changes.
3. Add a store like `StoryObjectRepository`, which reads the element and details rows with one join and writes both, and a service for the kind's own rules. Places in the story, links and deleting come from the shared code.
4. To link it to other kinds, add the pairs to `ElementLinkType`, and to `LINK_PAIRS` in `frontend/src/lib/links.ts`.
5. Add it to the `ElementKind` type in `frontend/src/lib/api.ts`, to `MentionSourceType` in the backend, and to `KINDS` in `frontend/src/lib/kinds.ts`. The chapter and book pages then show it with no other changes, and it can be mentioned.

The kind's own list page and form are still written for it. Its page gets links and mentions from `ElementLinks` and `MentionReferences`, and its description field from `MentionEditor` and `MentionText`.

### Changing the schema

Flyway creates and changes the schema, on H2 and PostgreSQL alike.

- Migrations are in `backend/src/main/resources/db/migration`. To change the schema, add a file named `V{n}__what_it_does.sql` with the next number.
- Never edit a migration that has already been applied: Flyway refuses to start when one has changed.
- Write SQL that both databases accept, such as `BIGINT GENERATED BY DEFAULT AS IDENTITY` for ids and `TEXT` for long text.
- The sample data is a repeatable migration, `db/sample-data/R__sample_data.sql`. It's loaded on H2 and in the tests, but not with the `postgres` profile. It only inserts what's missing, and Flyway runs it again whenever it changes.
- The backend tests run the migrations on a new in-memory database for each test context.
