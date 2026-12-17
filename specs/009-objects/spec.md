# Feature Specification: Objects

**Feature Branch**: `009-objects`  
**Created**: 2026-12-17  
**Status**: Implemented  
**Input**: User description: "Create a new data type for objects - for example the one ring, the sword sting. Animals should also be considered objects but in their own category. An object can be associated with multiple characters, books and chapters but contained in one series (for now)."

## Clarifications

### Session 2026-12-17

- Q: How are objects categorised? → A: A fixed list, one category per object: Weapon, Armor, Jewelry, Artifact, Tool, Document, Clothing, Vehicle, Animal, Other.
- Q: How are characters tied to an object? → A: With a role (Owner, Carrier, Creator, Rider/Handler, Other) and notes. An object can have many owners over time.
- Q: Where do objects show up? → A: On their own Objects page, and on chapter and book Details pages with a role, notes and a key flag. Key objects show on the overview.
- Decision: an object belongs to exactly one series (a column on the object, not a link table). Its characters, books and chapters must be in that series.
- Decision: an object in a chapter is in the chapter's book too, as with events. A book can't drop an object while one of its chapters has it.
- Decision: names are unique within a series, ignoring case.
- Decision: deleting an object deletes it and all its links outright (no soft delete).
- Decision: a character has at most one role per object. Notes cover the rest, such as "made it, then gave it away".

## Requirements

- **FR-001**: Create, edit and delete objects with a name, a category, a description and a series.
- **FR-002**: Tie an object to any of its series' characters, each with a role and notes.
- **FR-003**: Put an object in books and chapters of its series. A chapter brings its book.
- **FR-004**: Chapter and book Details pages list their objects, each with a role (Appears, Used, Mentioned), notes and a key flag. Key objects show on the overview.
- **FR-005**: The Objects page lists objects by name and filters by series, book, chapter, character, category and text.
- **FR-006**: Objects of a deleted series are hidden.

## Not in Scope

- Objects shared between series (the series is a column, so this would need a migration).
- Ownership dates or a history timeline: notes describe when and how.
- Links between objects and events or locations.
