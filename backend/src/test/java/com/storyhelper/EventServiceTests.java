package com.storyhelper;

import com.storyhelper.dto.ElementLinkDtos.NewLinkRequest;
import com.storyhelper.dto.ElementLinkDtos.LinkedElement;
import com.storyhelper.dto.EventDetailResponse;
import com.storyhelper.dto.EventDetailResponse.LinkSummary;
import com.storyhelper.dto.EventDetailResponse.RelationshipDetail;
import com.storyhelper.dto.EventRelationshipRequest;
import com.storyhelper.dto.EventRequest;
import com.storyhelper.dto.EventResponse;
import com.storyhelper.model.Book;
import com.storyhelper.model.Chapter;
import com.storyhelper.model.Character;
import com.storyhelper.model.EventRelationKind;
import com.storyhelper.model.Location;
import com.storyhelper.model.Series;
import com.storyhelper.repository.BookRepository;
import com.storyhelper.repository.ChapterRepository;
import com.storyhelper.repository.CharacterRepository;
import com.storyhelper.repository.EventQueryRepository;
import com.storyhelper.repository.LocationRepository;
import com.storyhelper.repository.SeriesRepository;
import com.storyhelper.service.ElementLinkService;
import com.storyhelper.service.EventRelationshipService;
import com.storyhelper.service.EventService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@SpringBootTest
class EventServiceTests {

    @Autowired private EventService eventService;
    @Autowired private ElementLinkService linkService;
    @Autowired private EventRelationshipService relationshipService;
    @Autowired private SeriesRepository seriesRepository;
    @Autowired private BookRepository bookRepository;
    @Autowired private ChapterRepository chapterRepository;
    @Autowired private CharacterRepository characterRepository;
    @Autowired private LocationRepository locationRepository;

    // --- CRUD and field validation ---

    @Test
    void createsAnEventInItsSeriesBooksAndChapters() {
        Fixture f = fixture();
        EventDetailResponse event = eventService.createEvent(request("Battle of the Hornburg", "Battle", "3019-03-03", "3019-03-04")
                .seriesIds(List.of(f.seriesId)).bookIds(List.of(f.bookId)).chapterIds(List.of(f.chapterId))
                .build()).block();

        assertThat(event.getName()).isEqualTo("Battle of the Hornburg");
        assertThat(event.getEndDay()).isEqualTo(day("3019-03-04"));
        assertThat(event.getTimelineSeriesId()).isEqualTo(f.seriesId);
        assertThat(event.getAssociatedSeries()).extracting(LinkSummary::getId).containsExactly(f.seriesId);
        assertThat(event.getAssociatedBooks()).extracting(LinkSummary::getId, LinkSummary::getParentId)
                .containsExactly(tuple(f.bookId, f.seriesId));
        assertThat(event.getAssociatedChapters()).extracting(LinkSummary::getId, LinkSummary::getParentId)
                .containsExactly(tuple(f.chapterId, f.bookId));
        assertThat(event.getRelationships()).isEmpty();
    }

    @Test
    void updateReplacesFieldsAndPlacesButKeepsLinks() {
        Fixture f = fixture();
        Long id = create(request("Draft", "Misc", "2000-01-01", null).seriesIds(List.of(f.seriesId)).build());
        linkService.create(id, new NewLinkRequest(f.characterId, "CAUSE", "Starts it", null)).block();
        linkService.create(f.locationId, new NewLinkRequest(id, null, null, null)).block();

        EventDetailResponse updated = eventService.updateEvent(id, request("Final", "War", "2000-02-01", "2000-03-01")
                .build()).block();

        assertThat(updated.getName()).isEqualTo("Final");
        assertThat(updated.getType()).isEqualTo("War");
        assertThat(updated.getAssociatedSeries()).extracting(LinkSummary::getId).containsExactly(timelineSeries());
        // Links are made from either end, apart from the form, so saving the form keeps them.
        assertThat(linkService.linksOf(id).block()).extracting(LinkedElement::id, LinkedElement::role, LinkedElement::notes)
                .containsExactly(tuple(f.characterId, "CAUSE", "Starts it"), tuple(f.locationId, "HAPPENS_AT", null));
    }

    @Test
    void rejectsAnEndDateBeforeTheStartDate() {
        expectStatus(eventService.createEvent(request("Backwards", "War", "2000-05-01", "2000-04-30").build()),
                HttpStatus.BAD_REQUEST, "The end day can't be before the start day");
    }

    @Test
    void rejectsAnUnknownType() {
        expectStatus(eventService.createEvent(request("Odd", "Picnic", "2000-01-01", null).build()),
                HttpStatus.BAD_REQUEST, "Type must be one of");
    }

    // --- Story hierarchy ---

    @Test
    void aBookBringsItsSeries() {
        Fixture f = fixture();
        EventDetailResponse event = eventService.createEvent(request("Book only", "Misc", null, null)
                .bookIds(List.of(f.bookId)).build()).block();

        assertThat(event.getAssociatedSeries()).extracting(LinkSummary::getId).containsExactly(f.seriesId);
        assertThat(event.getAssociatedBooks()).extracting(LinkSummary::getId).containsExactly(f.bookId);
    }

    @Test
    void aChapterBringsItsBookAndSeries() {
        Fixture f = fixture();
        EventDetailResponse event = eventService.createEvent(request("Chapter only", "Misc", null, null)
                .chapterIds(List.of(f.chapterId)).build()).block();

        assertThat(event.getAssociatedSeries()).extracting(LinkSummary::getId).containsExactly(f.seriesId);
        assertThat(event.getAssociatedBooks()).extracting(LinkSummary::getId).containsExactly(f.bookId);
        assertThat(event.getAssociatedChapters()).extracting(LinkSummary::getId).containsExactly(f.chapterId);
    }

    @Test
    void aDatedEventsTimelineCanBeASeriesItGetsFromItsChapter() {
        Fixture f = fixture();
        EventDetailResponse event = eventService.createEvent(EventRequest.builder().name("Dated chapter only").type("Misc")
                .startDay(day("2000-01-01")).chapterIds(List.of(f.chapterId)).build()).block();

        assertThat(event.getTimelineSeriesId()).isEqualTo(f.seriesId);
    }

    @Test
    void linksToMissingRecordsAreRejected() {
        expectStatus(eventService.createEvent(request("Ghost", "Misc", "2000-01-01", null)
                        .bookIds(List.of(Long.MAX_VALUE)).build()),
                HttpStatus.BAD_REQUEST, "Book not found");
    }

    // --- Listing ---

    @Test
    void listsInTimelineOrderAndFiltersByLinkTypeAndSearch() {
        Fixture f = fixture();
        String tag = UUID.randomUUID().toString().substring(0, 8);
        Long late = create(request("Late " + tag, "Ending", "3020-01-01", null).seriesIds(List.of(f.seriesId)).build());
        Long early = create(request("Early " + tag, "Beginning", "1000-01-01", null).seriesIds(List.of(f.seriesId)).build());
        Long withCharacter = create(request("Middle " + tag, "Battle", "2000-01-01", null)
                .seriesIds(List.of(f.seriesId)).build());
        linkService.create(f.characterId, new NewLinkRequest(withCharacter, null, null, null)).block();

        assertThat(list(new EventQueryRepository.Filter(f.seriesId, null, null, null, null, null, null)))
                .extracting(EventResponse::getId).containsExactly(early, withCharacter, late);
        assertThat(list(new EventQueryRepository.Filter(null, null, null, f.characterId, null, null, null)))
                .extracting(EventResponse::getId).containsExactly(withCharacter);
        assertThat(list(new EventQueryRepository.Filter(f.seriesId, null, null, null, null, "Ending", null)))
                .extracting(EventResponse::getId).containsExactly(late);
        assertThat(list(new EventQueryRepository.Filter(null, null, null, null, null, null, "early " + tag)))
                .extracting(EventResponse::getId).containsExactly(early);

        EventResponse item = list(new EventQueryRepository.Filter(null, null, null, f.characterId, null, null, null)).get(0);
        assertThat(item.getSeriesIds()).containsExactly(f.seriesId);
        assertThat(item.getCharacterIds()).containsExactly(f.characterId);
    }

    @Test
    void paginatesInTheDatabase() {
        Fixture f = fixture();
        for (int day = 1; day <= 3; day++) {
            create(request("Day " + day, "Misc", "2000-01-0" + day, null).seriesIds(List.of(f.seriesId)).build());
        }
        var filter = new EventQueryRepository.Filter(f.seriesId, null, null, null, null, null, null);

        var second = eventService.getEvents(1, 2, filter).block();
        assertThat(second.getTotalElements()).isEqualTo(3);
        assertThat(second.getTotalPages()).isEqualTo(2);
        assertThat(second.getContent()).extracting(EventResponse::getName).containsExactly("Day 3");
        assertThat(second.getHasNext()).isFalse();
        assertThat(second.getHasPrevious()).isTrue();
    }

    // --- Timeline: optional dates, Before/After, At the same time as ---

    @Test
    void anEventNeedsNoDates() {
        Long id = create(request("Undated " + UUID.randomUUID(), "Misc", null, null).build());
        var detail = eventService.getEventDetail(id).block();
        assertThat(detail.getStartDay()).isNull();
        assertThat(detail.getEndDay()).isNull();
    }

    @Test
    void undatedEventsArePlacedByTheirRelationships() {
        Fixture f = fixture();
        List<Long> series = List.of(f.seriesId);
        Long first = create(request("First", "Beginning", "1000-01-01", null).seriesIds(series).build());
        Long middle = create(request("Middle", "Battle", "2000-01-01", null).seriesIds(series).build());
        Long last = create(request("Last", "Ending", "3000-01-01", null).seriesIds(series).build());
        Long afterFirst = create(request("After first", "Misc", null, null).seriesIds(series).build());
        Long withMiddle = create(request("With middle", "Misc", null, null).seriesIds(series).build());
        Long beforeLast = create(request("Before last", "Misc", null, null).seriesIds(series).build());
        Long unplaced = create(request("Unplaced", "Misc", null, null).seriesIds(series).build());

        relate(afterFirst, EventRelationKind.AFTER, first);
        relate(withMiddle, EventRelationKind.SAME_TIME_AS, middle);
        relate(beforeLast, EventRelationKind.BEFORE, last);

        assertThat(list(new EventQueryRepository.Filter(f.seriesId, null, null, null, null, null, null)))
                .extracting(EventResponse::getId)
                .containsExactly(first, afterFirst, middle, withMiddle, beforeLast, last, unplaced);
        assertThat(relationships(middle)).extracting(RelationshipDetail::getLabel).containsExactly("At the same time as");
        assertThat(relationships(first)).extracting(RelationshipDetail::getLabel).containsExactly("Before");
    }

    @Test
    void contradictoryOrderingIsRefused() {
        Long early = create(request("Early", "Misc", "1990-01-01", null).build());
        Long late = create(request("Late", "Misc", "2000-01-01", null).build());
        Long undated = create(request("Undated", "Misc", null, null).build());
        Long other = create(request("Other", "Misc", null, null).build());

        // Directly against the dates, and through an undated event.
        expectStatus(relationshipService.addRelationship(late, rel(EventRelationKind.BEFORE, early)),
                HttpStatus.BAD_REQUEST, "starts later");
        relate(late, EventRelationKind.BEFORE, undated);
        expectStatus(relationshipService.addRelationship(undated, rel(EventRelationKind.BEFORE, early)),
                HttpStatus.BAD_REQUEST, "\"Late\" (day " + day("2000-01-01") + ") would have to come before \"Early\"");
        // A loop of undated events.
        relate(undated, EventRelationKind.BEFORE, other);
        expectStatus(relationshipService.addRelationship(other, rel(EventRelationKind.BEFORE, undated)),
                HttpStatus.BAD_REQUEST, "loop");
        // Before and at the same time can't both hold.
        expectStatus(relationshipService.addRelationship(other, rel(EventRelationKind.SAME_TIME_AS, undated)),
                HttpStatus.BAD_REQUEST, "they happen at the same time");
        // Dated events can only be at the same time if their dates overlap.
        expectStatus(relationshipService.addRelationship(early, rel(EventRelationKind.SAME_TIME_AS, late)),
                HttpStatus.BAD_REQUEST, "don't overlap");
        Long overlapping = create(request("Overlapping", "Misc", "1989-06-01", "1990-02-01").build());
        relate(early, EventRelationKind.SAME_TIME_AS, overlapping);
    }

    @Test
    void newDatesMustAgreeWithTheRelationships() {
        Long first = create(request("First", "Misc", "2000-01-01", null).build());
        Long second = create(request("Second", "Misc", "2001-01-01", null).build());
        relate(first, EventRelationKind.BEFORE, second);

        expectStatus(eventService.updateEvent(first, request("First", "Misc", "2002-01-01", null).build()),
                HttpStatus.BAD_REQUEST, "starts later");
        assertThat(eventService.getEventDetail(first).block().getStartDay()).isEqualTo(day("2000-01-01"));

        // Dropping the dates is always fine.
        eventService.updateEvent(second, request("Second", "Misc", null, null).build()).block();
        assertThat(eventService.getEventDetail(second).block().getStartDay()).isNull();
    }

    // --- Relationships ---

    @Test
    void aRelationshipShowsItsOppositeOnTheOtherEvent() {
        Long cause = create(request("Sauron returns", "Beginning", "3000-01-01", null).build());
        Long effect = create(request("War of the Ring", "War", "3018-01-01", null).build());

        // Added from the effect's side: "War of the Ring is caused by Sauron returns".
        relate(effect, EventRelationKind.CAUSED_BY, cause);

        assertThat(relationships(effect)).extracting(RelationshipDetail::getKind, d -> d.getRelatedEvent().getId())
                .containsExactly(tuple(EventRelationKind.CAUSED_BY, cause));
        assertThat(relationships(cause)).extracting(RelationshipDetail::getLabel, d -> d.getRelatedEvent().getId())
                .containsExactly(tuple("Causes", effect));
    }

    @Test
    void partOfAndParentOfArePairs() {
        Long war = create(request("War", "War", "3018-01-01", null).build());
        Long battle = create(request("Battle", "Battle", "3019-03-03", null).build());

        relate(war, EventRelationKind.PARENT_OF, battle);

        assertThat(relationships(battle)).extracting(RelationshipDetail::getKind).containsExactly(EventRelationKind.PART_OF);
    }

    @Test
    void relatedToIsTheSameFromBothSidesAndCannotBeAddedTwice() {
        Long a = create(request("A", "Misc", "2000-01-01", null).build());
        Long b = create(request("B", "Misc", "2000-01-02", null).build());

        relate(b, EventRelationKind.RELATED_TO, a);
        assertThat(relationships(a)).extracting(RelationshipDetail::getKind).containsExactly(EventRelationKind.RELATED_TO);

        expectStatus(relationshipService.addRelationship(a, rel(EventRelationKind.RELATED_TO, b)),
                HttpStatus.CONFLICT, "already related to");
    }

    @Test
    void directedRelationshipsCannotFormALoop() {
        Long a = create(request("A", "Misc", "2000-01-01", null).build());
        Long b = create(request("B", "Misc", "2000-01-02", null).build());
        Long c = create(request("C", "Misc", "2000-01-03", null).build());
        relate(a, EventRelationKind.CAUSES, b);
        relate(b, EventRelationKind.CAUSES, c);

        // C causes A would close A → B → C → A.
        expectStatus(relationshipService.addRelationship(c, rel(EventRelationKind.CAUSES, a)),
                HttpStatus.BAD_REQUEST, "loop of \"Causes\"");
        // The same loop expressed from the other side.
        expectStatus(relationshipService.addRelationship(a, rel(EventRelationKind.CAUSED_BY, c)),
                HttpStatus.BAD_REQUEST, "loop");
        // Loops are checked per type: a different type between the same events is fine.
        relate(c, EventRelationKind.PART_OF, a);
    }

    @Test
    void anEventCannotRelateToItself() {
        Long a = create(request("Solo", "Misc", "2000-01-01", null).build());
        expectStatus(relationshipService.addRelationship(a, rel(EventRelationKind.RELATED_TO, a)),
                HttpStatus.BAD_REQUEST, "itself");
    }

    // --- Delete ---

    @Test
    void deletingTheEventRemovesItsRelationshipsButNotTheRelatedEvents() {
        Fixture f = fixture();
        Long war = create(request("War " + UUID.randomUUID(), "War", "3018-01-01", null).seriesIds(List.of(f.seriesId)).build());
        Long battle = create(request("Battle", "Battle", "3019-03-03", null).seriesIds(List.of(f.seriesId)).build());
        relate(war, EventRelationKind.PARENT_OF, battle);

        eventService.deleteEvent(war).block();

        expectStatus(eventService.getEventDetail(war), HttpStatus.NOT_FOUND, "Event not found");
        assertThat(relationships(battle)).isEmpty();
        assertThat(list(new EventQueryRepository.Filter(f.seriesId, null, null, null, null, null, null)))
                .extracting(EventResponse::getId).containsExactly(battle);
    }

    // --- Helpers ---

    private record Fixture(Long seriesId, Long bookId, Long chapterId, Long characterId, Long locationId) {
    }

    private Fixture fixture() {
        LocalDateTime now = LocalDateTime.now();
        Series series = new Series();
        series.setTitle("Event series " + UUID.randomUUID());
        series.setIsDeleted(false);
        series.setCreatedAt(now);
        series.setUpdatedAt(now);
        Long seriesId = seriesRepository.save(series).block().getId();

        Book book = new Book();
        book.setSeriesId(seriesId);
        book.setTitle("The Two Towers");
        book.setOrderNumber(1);
        book.setCreatedAt(now);
        book.setUpdatedAt(now);
        Long bookId = bookRepository.save(book).block().getId();

        Chapter chapter = new Chapter();
        chapter.setBookId(bookId);
        chapter.setTitle("Helm's Deep");
        chapter.setOrderNumber(1);
        chapter.setCreatedAt(now);
        chapter.setUpdatedAt(now);
        Long chapterId = chapterRepository.save(chapter).block().getId();

        Long characterId = characterRepository.save(Character.builder()
                .seriesId(seriesId).title("King").firstName("Théoden").build()).block().getId();

        Long locationId = locationRepository.save(Location.builder()
                .name("Hornburg " + UUID.randomUUID()).type("Building")
                .createdAt(now).updatedAt(now).build()).block().getId();

        return new Fixture(seriesId, bookId, chapterId, characterId, locationId);
    }

    /** Dates in the tests are written as ISO dates for readability and stored as day numbers. */
    private static Integer day(String isoDate) {
        return isoDate == null ? null : Math.toIntExact(LocalDate.parse(isoDate).toEpochDay());
    }

    /** Dated events need a series whose timeline their days are on; tests can name their own. */
    private EventRequest.EventRequestBuilder request(String name, String type, String start, String end) {
        EventRequest.EventRequestBuilder builder = EventRequest.builder()
                .name(name)
                .type(type)
                .startDay(day(start))
                .endDay(day(end));
        if (start != null || end != null) {
            builder.seriesIds(List.of(timelineSeries()));
        }
        return builder;
    }

    private Long timelineSeriesId;

    private Long timelineSeries() {
        if (timelineSeriesId == null) {
            timelineSeriesId = fixture().seriesId;
        }
        return timelineSeriesId;
    }

    private Long create(EventRequest request) {
        return eventService.createEvent(request).block().getId();
    }

    private static EventRelationshipRequest rel(EventRelationKind kind, Long targetId) {
        return EventRelationshipRequest.builder().kind(kind).targetEventId(targetId).build();
    }

    private void relate(Long eventId, EventRelationKind kind, Long targetId) {
        relationshipService.addRelationship(eventId, rel(kind, targetId)).block();
    }

    private List<RelationshipDetail> relationships(Long eventId) {
        return eventService.getEventDetail(eventId).block().getRelationships();
    }

    private List<EventResponse> list(EventQueryRepository.Filter filter) {
        return eventService.getEvents(0, 100, filter).block().getContent();
    }

    private static void expectStatus(Mono<?> call, HttpStatus status, String messagePart) {
        StepVerifier.create(call)
                .expectErrorSatisfies(error -> {
                    assertThat(error).isInstanceOf(ResponseStatusException.class);
                    ResponseStatusException rse = (ResponseStatusException) error;
                    assertThat(rse.getStatusCode()).isEqualTo(status);
                    assertThat(rse.getReason()).contains(messagePart);
                })
                .verify();
    }
}
