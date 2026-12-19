# Feature Specification: Organizations

**Feature Branch**: `012-organizations`  
**Created**: 2026-12-18  
**Status**: Built  
**Input**: User description: "I want to add the concept of organizations. This will include armies, clubs, schools, governments, religious orders, etc. The relationship types are: Characters: Member, Leader, Founder. Locations: Located within, Located at. Events: Involved with, Major participant of. Object: Owner of, Creator of, User of, Seeker of. Organization: Subset of, Parent of, Allied With, Enemy of. Add any other relationships you think are relevant"

## Clarifications

### Session 2026-12-18

- Q: How many series can an organization be in? → A: Any number, including none, like locations and events. A church or a kingdom can appear in several series.
- Q: Which relationships beyond those asked for? → A: All of those suggested:
  - characters can be an organization's agent or enemy;
  - an organization can be based at or control a location;
  - an organization can be founded or dissolved in an event, or cause one;
  - an organization can be a rival, successor or predecessor of another;
  - an organization can guard an object or have one as its symbol.

  Every pair also gets an Other role, as the existing pairs have.
- Decision: an organization is a new **kind** of story element, as feature 010 planned for. It gets one detail table and its own service and screens. Its links to series, books, chapters and other elements, its mentions, its periods and the "As of" picker come from the shared code.
- Decision: every relationship an organization has, including with another organization, is a **link** in `element_links`. Links get periods (feature 011), so "a member from day 10 until the Battle of Pelennor" and "allied with Rohan until the end of chapter 30" need nothing new.

## Summary

An **organization** is a group in the story: an army, a government, a school, a religious order, a club, a guild, a noble house. It has a name, a type and a description. It can be in any number of series, books and chapters, as a location can. It's linked to the characters in it, the places it's at, the events it takes part in, the objects it owns or seeks, and other organizations. Each of those links can have a period.

## The organization kind

- **Types**: Army, Government, Religious order, School, Club, Guild, Company, Noble house, Secret society, Council, Tribe, Other. As with objects, they're stored as codes (`ARMY`, `GOVERNMENT`, `RELIGIOUS_ORDER`, `SCHOOL`, `CLUB`, `GUILD`, `COMPANY`, `NOBLE_HOUSE`, `SECRET_SOCIETY`, `COUNCIL`, `TRIBE`, `OTHER`) and shown as labels.
- **Series**: any number, including none.
- **Books**: any number, including none.
- **Roles in a book or chapter**: Major, Appears, Mentioned; Appears by default. Book and chapter links have the key flag, as locations, events and objects do.
- **Names**: unique within each of its series and books, and among organizations in no series and no book, as for locations.
- An organization has no fields of its own beyond the shared name, type and description. The `organizations` detail table is where they'd go later.

## Relationships

Each pair is stored once, in one direction (from the first kind named), and read from both ends. The labels show how each role reads on each page.

### Characters

| Role | On the character's page | On the organization's page |
|---|---|---|
| `MEMBER` (default) | Member of | Member |
| `LEADER` | Leads | Leader |
| `FOUNDER` | Founded | Founder |
| `AGENT` | Agent of | Agent |
| `ENEMY` | Enemy of | Enemy |
| `OTHER` | Other | Other |

Stored as `CHARACTER_ORGANIZATION`, from the character. An agent works for the organization without being a member: a spy, an envoy, a mercenary.

### Locations

| Role | On the organization's page | On the location's page |
|---|---|---|
| `LOCATED_AT` (default) | Located at | Site of |
| `LOCATED_WITHIN` | Located within | Home to |
| `BASED_AT` | Based at | Headquarters of |
| `CONTROLS` | Controls | Controlled by |
| `OTHER` | Other | Other |

Stored as `ORGANIZATION_LOCATION`. *Located at* is a particular place; *located within* is the wider region it's found in.

### Events

| Role | On the organization's page | On the event's page |
|---|---|---|
| `INVOLVED` (default) | Involved in | Involves |
| `MAJOR_PARTICIPANT` | Major participant in | Major participant |
| `CAUSED` | Caused | Caused by |
| `FOUNDED_IN` | Founded in | Founds |
| `DISSOLVED_IN` | Dissolved in | Dissolves |
| `OTHER` | Other | Other |

Stored as `ORGANIZATION_EVENT`.

### Objects

| Role | On the organization's page | On the object's page |
|---|---|---|
| `OWNER` (default) | Owns | Owned by |
| `CREATOR` | Made | Made by |
| `USER` | Uses | Used by |
| `SEEKER` | Seeks | Sought by |
| `GUARDIAN` | Guards | Guarded by |
| `SYMBOL` | Symbolised by | Symbol of |
| `OTHER` | Other | Other |

Stored as `ORGANIZATION_OBJECT`.

### Other organizations

| Role | Reads | Stored |
|---|---|---|
| `PART_OF` (default) | Part of | as itself |
| `PARENT_OF` | Parent of | as `PART_OF`, with the two ends swapped |
| `ALLY` | Allied with | as itself; reads the same from both ends |
| `ENEMY` | Enemy of | as itself; reads the same from both ends |
| `RIVAL` | Rival of | as itself; reads the same from both ends |
| `SUCCESSOR_OF` | Successor of | as itself |
| `PREDECESSOR_OF` | Predecessor of | as `SUCCESSOR_OF`, with the two ends swapped |
| `OTHER` | Other | as itself |

Stored as `ORGANIZATION_ORGANIZATION`. This is the first pair where both ends are the same kind, so which end a link is stored from depends on its role:

- In the API, an organization–organization link's role is given and returned **as seen from the element in the path**. On the Rangers' page, "The Rangers are part of the Dúnedain" is `PART_OF`. On the Dúnedain's page, the same link reads `PARENT_OF`.
- `PART_OF` and `SUCCESSOR_OF` are stored from the part and from the successor. `PARENT_OF` and `PREDECESSOR_OF` are only ever read, or sent, from the other end. Changing a link from *Part of* to *Parent of* swaps its stored ends.
- **Part of can't loop**: an organization can't end up part of itself through a chain of *Part of* links (400), whatever their periods, as for location containment.
- An organization can't be linked to itself, as for every link.

### Rules shared with other links

These come from the shared link code and need nothing new:

- **Series**: two elements that are each in exactly one series must share it. Organizations can be in any number, so they can be linked to anything.
- **Repeats**: the same two elements can be linked more than once, with the same or different roles.
- **Notes**: each link can have notes.
- **Periods**: each link can have a period. As with every link, a period needs a series both ends are in.
- **As of**: the picker on every element page filters these links too, including on the organization's own page.

## Screens

- **Organizations page** (`/organizations`, and `/organizations?organization={id}` for one), reached from the navigation panel. It works like the objects page:
  - a list with filters for series, book and type, and a search;
  - a detail view with the description, series, books and chapters, the As of picker, and Links sections (characters, locations, events, objects, organizations);
  - Mentioned In, and a form to create or edit.
- **The form** has name, type, description and a Series list. The page's series starts ticked, as on the location form. Books and chapters are added from the detail view, or from a chapter's or book's page.
- **Other pages** get the new pair's Links section from the shared code: characters, locations, events and objects each get an **Organizations** section.
- **Chapter and book pages** list organizations with the other kinds, and their overviews can highlight key organizations. These come from the kind registry.
- **Mentions**: descriptions can mention organizations, and an organization's description can mention any element.

## API

- `GET /api/organizations`: list by name. Filters: `seriesId`, `bookId`, `chapterId`, `type`, `search`. Paged with `page` and `size`.
- `GET /api/organizations/{id}`: an organization with its series, books and chapters.
- `POST /api/organizations`: create from `{ "name", "type", "description", "seriesIds": [], "bookIds": [] }`.
- `PUT /api/organizations/{id}`: replace one. Books and chapters already linked keep their role, key flag and notes.
- `DELETE /api/organizations/{id}`: delete one, with its links and their periods.
- Links use the existing endpoints: `GET`, `POST`, `PUT` and `DELETE` under `/api/elements/{id}/links`. `LinkedElement` gets the role as seen from the element, which for organization–organization links may differ from the stored role.
- Chapters and books use the existing `/api/chapters/{id}/elements/{elementId}` and `/api/books/{id}/elements/{elementId}`. Mentions use the existing mention endpoints, with `ORGANIZATION` as a source type.

## Storage

- A new migration adds `organizations (element_id, kind)`, pinned to `ORGANIZATION`, with the `(element_id, kind)` foreign key to `story_elements`, like `story_objects`. No existing table changes.
- Link roles are checked by the service, from `ElementLinkType`, so the new pairs need no table changes either.
- The H2 sample data gets a few organizations to try things with, such as:
  - the Fellowship of the Ring (founded in the Council of Elrond);
  - the Rangers of the North, part of the Dúnedain;
  - the White Council;
  - Gondor's army.

## Phases

### Phase 1: the organization kind

- The migration, `ElementKind.ORGANIZATION`, its store, service, controller and tests.
- The Organizations page, form and navigation entry.
- Chapters, books and mentions, through the kind registry and `MentionSourceType`.
- Sample data for organizations, with no links yet.

### Phase 2: relationships

- The five pairs in `ElementLinkType` and `lib/links.ts`, with their roles and labels.
- Roles seen from the element for organization–organization links, and the *Part of* cycle check.
- The Organizations sections on character, location, event and object pages, and the Links sections on the organization's page.
- Sample links, some with periods.

## Requirements

- **FR-001**: An organization has a name, one of the listed types, and an optional description.
- **FR-002**: An organization can be in any number of series, books and chapters, with the roles and key flag listed.
- **FR-003**: Organizations can be linked to characters, locations, events, objects and other organizations, with the roles listed for each pair.
- **FR-004**: Every link an organization has can have notes and a period, and is filtered by the As of picker.
- **FR-005**: An organization–organization link reads correctly from both ends. *Part of* and *Parent of* are one link, and so are *Successor of* and *Predecessor of*.
- **FR-006**: *Part of* links can't form a cycle.
- **FR-007**: Organizations can be mentioned in any description, and their descriptions can mention any element.
- **FR-008**: Adding organizations adds one table and changes no existing table.

## Not in Scope

- Fields of an organization's own, such as a motto, colours or size. The detail table is where they'd go.
- Ranks or titles within an organization beyond the link roles. A link's notes can say "captain of the Guard".
- Checking that an organization has one leader at a time, or that Allied with and Enemy of don't overlap. Like other links, overlaps are allowed.
- Other new kinds, such as cultures or species.

## As built

### Phase 1

- `V5__organizations.sql` adds `organizations`; `ElementKind.ORGANIZATION` and `MentionSourceType.ORGANIZATION` are added. `OrganizationRepository`, `OrganizationService` and `OrganizationController` follow the objects code, with `ElementPlacementService` for series, books and chapters.
- A name must be free in each of the organization's series and books, and among organizations in no series (400). A missing or deleted series, or a missing book or chapter, is 404.
- `POST` and `PUT` also take `chapterIds`, as objects do.
- **Changed from the spec:** the form has Books and Chapters lists as well as the Series list, drawn from the series ticked, as the objects form does. Leaving a series leaves its books and chapters, and a chapter brings its book.
- The organization page has no Links sections or As of picker yet: with no link pairs, they'd be empty. They come in phase 2.
- The list has filters for type and search; series, book and chapter scopes come from the address, as on the objects page.

### Phase 2

- `ElementLinkType` has the five pairs. A same-kind pair can list reversed roles (`PARENT_OF` → `PART_OF`, `PREDECESSOR_OF` → `SUCCESSOR_OF`) and a role that can't loop (`PART_OF`). `ElementLinkService` stores a link from the end its role needs, reads its role from the viewing end, and swaps the stored ends when an update changes direction (`ElementLinkRepository.swapEnds`).
- The loop check follows *Part of* links upward from the would-be parent, leaving out the link being changed, so turning a link round is allowed.
- The loop message names both: `"Army" can't be part of "Company": "Company" is already part of "Army"`.
- In `lib/links.ts`, the organization–organization roles read the same from both ends, because the backend already gives them as seen from the page's element.
- Links are sorted by the role's place in the pair's list, as for other pairs, so *Allied with* comes before *Successor of*.

