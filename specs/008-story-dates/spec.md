# Feature Specification: Story Dates and Calendars

**Feature Branch**: `008-story-dates`  
**Created**: 2026-12-17  
**Status**: Implemented  
**Input**: User description: "I want to introduce the concept of dates. There are going to be two forms: absolute and relative. Relative dates will start at 0 at the first non prelude chapter and just count the days from there. Absolute will allow the creation of a custom date system - this system should have the concept of a week, a day of the week, months and years."

## Clarifications

### Session 2026-12-17

- Q: What carries dates? → A: Chapters and events. Event dates move to the new system.
- Q: How do relative and absolute dates relate? → A: Linked by an anchor: the calendar pins day 0 to a date, and every day number also reads as a date (and back).
- Q: What does a calendar belong to? → A: One per series for now; a series might have several calendar systems in future.
- Q: How are preludes marked and counted? → A: A prelude flag on the chapter. Day 0 is the series' first non-prelude chapter, and preludes can sit at negative days.
- Decision: dates are stored as day numbers on the series' timeline, not in any calendar. A calendar is a way of reading day numbers, so further calendars can be added without migrating stored dates.
- Decision: day numbers are stored as shown. When the first non-prelude chapter changes, the series is renumbered so it is day 0 again. Chapters, events on the series' timeline, and each calendar's day 0 (date and weekday) all move together, so calendar dates don't change. A first chapter with no day yet is given day 0.
- Decision: an event's days are on the timeline of one of its linked series. With one series linked it is used automatically; with several the writer chooses; with none the event can't be dated.
- Decision: calendars have no leap years: every year has the same months. Years are whole numbers, and year 0 and negative years exist.
- Decision: real-world event dates from before this feature are not converted. The columns stay in the database unused.

## Requirements

- **FR-001**: A chapter can be marked as a prelude and given a start day and an optional end day (end ≥ start).
- **FR-002**: The series' first chapter that isn't a prelude always starts on day 0. Its start can't be edited while it is.
- **FR-003**: Adding, moving or deleting chapters or books, or changing a prelude flag, keeps FR-002 true without changing any calendar date.
- **FR-004**: An event can have a start and/or end day on the timeline of a series it's linked to.
- **FR-005**: A series can have one calendar: 1–50 weekday names, 1–100 months of 1–1000 days, an optional year label, and the date and weekday of day 0.
- **FR-006**: With a calendar, days show as dates with their weekday and can be entered as dates. Without one they show and are entered as day numbers.
- **FR-007**: Deleting a calendar keeps every stored day.

## Not in Scope

- Leap years, intercalary days, or months that vary between years.
- More than one calendar per series (storage allows it; the API refuses a second).
- Times of day.
