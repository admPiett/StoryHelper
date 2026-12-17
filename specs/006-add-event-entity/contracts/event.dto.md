# DTO Contract: Event Types

**Date**: 2026-04-17, revised 2026-12-16 (as implemented)
**Branch**: `006-add-event-entity`

Dates are ISO strings (`YYYY-MM-DD`); timestamps are ISO date-times.

## Java (backend, `com.storyhelper.dto` / `com.storyhelper.model`)

```java
// POST and PUT body. Link lists replace the current links; nulls and duplicates are ignored.
class EventRequest {
    @NotBlank String name;
    String description;
    LocalDate startDate;               // optional
    LocalDate endDate;                 // optional; >= startDate when both present
    @NotBlank String type;             // Event.TYPES
    List<Long> seriesIds, bookIds, chapterIds, characterIds, locationIds;
}

// List item
class EventResponse {
    Long id; String name; String description;
    LocalDate startDate; LocalDate endDate; String type;
    List<Long> seriesIds, bookIds, chapterIds, characterIds, locationIds;
    LocalDateTime createdAt, updatedAt;
}

class EventDetailResponse {
    Long id; String name; String description;
    LocalDate startDate; LocalDate endDate; String type;
    List<LinkSummary> associatedSeries, associatedBooks, associatedChapters, characters, locations;
    List<RelationshipDetail> relationships;   // as seen from this event
    LocalDateTime createdAt, updatedAt; Boolean isDeleted;

    static class EventSummary { Long id; String name; LocalDate startDate; LocalDate endDate; String type; }
    static class LinkSummary  { Long id; String title; Long parentId; }  // parentId: series of a book, book of a chapter
    static class RelationshipDetail { Long relationshipId; EventRelationKind kind; String label; EventSummary relatedEvent; }
}

class EventRelationshipRequest {
    @NotNull EventRelationKind kind;   // read from this event's side
    @NotNull Long targetEventId;
}

enum EventRelationKind { BEFORE, AFTER, SAME_TIME_AS, CAUSES, CAUSED_BY, PART_OF, PARENT_OF, RELATED_TO }
```

## TypeScript (frontend, `src/lib/api.ts`)

Named `StoryEvent*` so they don't shadow the browser's built-in `Event` type.

```typescript
type StoryEventType = 'War' | 'Battle' | 'Birth' | 'Death' | 'Beginning' | 'Ending' | 'Misc'
type StoryEventRelationKind =
  'BEFORE' | 'AFTER' | 'SAME_TIME_AS' | 'CAUSES' | 'CAUSED_BY' | 'PART_OF' | 'PARENT_OF' | 'RELATED_TO'

interface StoryEventSummary { id: number; name: string; startDate?: string | null; endDate?: string | null; type: StoryEventType }

interface StoryEvent extends StoryEventSummary {          // list item
  description?: string
  seriesIds: number[]; bookIds: number[]; chapterIds: number[]; characterIds: number[]; locationIds: number[]
  createdAt: string; updatedAt: string
}

interface StoryEventLink { id: number; title: string; parentId?: number }
interface StoryEventRelationship { relationshipId: number; kind: StoryEventRelationKind; label: string; relatedEvent: StoryEventSummary }

interface StoryEventDetail extends StoryEventSummary {
  description?: string
  associatedSeries: StoryEventLink[]; associatedBooks: StoryEventLink[]; associatedChapters: StoryEventLink[]
  characters: StoryEventLink[]; locations: StoryEventLink[]
  relationships: StoryEventRelationship[]
  isDeleted: boolean; createdAt: string; updatedAt: string
}

interface StoryEventRequest {
  name: string; description?: string; startDate?: string; endDate?: string; type: StoryEventType
  seriesIds: number[]; bookIds: number[]; chapterIds: number[]; characterIds: number[]; locationIds: number[]
}

interface StoryEventListParams {
  page?: number; size?: number
  seriesId?: number; bookId?: number; chapterId?: number; characterId?: number; locationId?: number
  type?: StoryEventType; search?: string
}
```
