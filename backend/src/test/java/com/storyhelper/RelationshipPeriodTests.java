package com.storyhelper;

import com.storyhelper.dto.ElementLinkDtos.LinkRequest;
import com.storyhelper.dto.ElementLinkDtos.LinkedElement;
import com.storyhelper.dto.ElementLinkDtos.NewLinkRequest;
import com.storyhelper.dto.EventRequest;
import com.storyhelper.dto.LocationRequest;
import com.storyhelper.dto.PeriodDtos.Bound;
import com.storyhelper.dto.PeriodDtos.BoundRequest;
import com.storyhelper.dto.PeriodDtos.BoundType;
import com.storyhelper.dto.PeriodDtos.Edge;
import com.storyhelper.dto.PeriodDtos.Period;
import com.storyhelper.dto.PeriodDtos.PeriodRequest;
import com.storyhelper.model.Character;
import com.storyhelper.model.Series;
import com.storyhelper.repository.CharacterRepository;
import com.storyhelper.repository.SeriesRepository;
import com.storyhelper.service.BookService;
import com.storyhelper.service.ChapterService;
import com.storyhelper.service.ElementLinkService;
import com.storyhelper.service.EventService;
import com.storyhelper.service.LocationService;
import com.storyhelper.service.StoryDayService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/** Relationships over time, phase 1: periods on links between elements. */
@SpringBootTest
class RelationshipPeriodTests {

    @Autowired private DatabaseClient db;
    @Autowired private SeriesRepository seriesRepository;
    @Autowired private CharacterRepository characterRepository;
    @Autowired private BookService bookService;
    @Autowired private ChapterService chapterService;
    @Autowired private StoryDayService storyDayService;
    @Autowired private LocationService locationService;
    @Autowired private EventService eventService;
    @Autowired private ElementLinkService linkService;

    /** A series with a book of two chapters (days 0 and 10–12), Bilbo, two places and a party on days 3–4. */
    private record World(Long seriesId, Long bookId, Long chapter1, Long chapter2, Long bilbo, Long bagEnd, Long rivendell,
                         Long party, String tag) {
    }

    @Test
    void aPairCanBeLinkedSeveralTimesEachForItsOwnPeriod() {
        World w = world();

        linkService.create(w.bilbo(), new NewLinkRequest(w.bagEnd(), "HOME", null, period(null, null, day(10)))).block();
        linkService.create(w.bilbo(), new NewLinkRequest(w.rivendell(), "HOME", null,
                period(null, chapter(w.chapter2(), Edge.END, 1), event(w.party(), Edge.END, 40)))).block();
        List<LinkedElement> links = linkService.create(w.bilbo(), new NewLinkRequest(w.bagEnd(), "HOME", "Back home",
                period(null, event(w.party(), Edge.START, 50), null))).block();

        // Bag End twice, in the order the links start; the timeline is the only series they share.
        assertThat(links).extracting(LinkedElement::id, link -> start(link), link -> end(link)).containsExactly(
                tuple(w.bagEnd(), null, 10), tuple(w.bagEnd(), 53, null), tuple(w.rivendell(), 13, 44));
        assertThat(links).extracting(link -> link.period().timelineSeriesId()).containsOnly(w.seriesId());
        assertThat(links).extracting(LinkedElement::sharedSeriesIds).containsOnly(List.of(w.seriesId()));

        Bound fromChapter = links.get(2).period().start();
        assertThat(fromChapter.type()).isEqualTo(BoundType.CHAPTER);
        assertThat(fromChapter.chapterId()).isEqualTo(w.chapter2());
        assertThat(fromChapter.name()).isEqualTo("Roast Mutton");
        assertThat(fromChapter.chapterNumber()).isEqualTo(2);
        assertThat(fromChapter.bookTitle()).isEqualTo("The Hobbit " + w.tag());
        assertThat(fromChapter.edge()).isEqualTo(Edge.END);
        assertThat(fromChapter.offset()).isEqualTo(1);
        assertThat(links.get(0).period().start()).isNull();

        // Each link is its own row, seen from the other end too.
        assertThat(linkService.linksOf(w.bagEnd()).block()).extracting(LinkedElement::id, LinkedElement::notes)
                .containsExactly(tuple(w.bilbo(), null), tuple(w.bilbo(), "Back home"));

        // Changing a link replaces its period; leaving the period out makes it always true.
        Long rivendellLink = links.get(2).linkId();
        List<LinkedElement> changed = linkService.update(w.rivendell(), rivendellLink, new LinkRequest("HOME", null, null)).block();
        assertThat(changed).singleElement().satisfies(link -> assertThat(link.period()).isNull());
        assertThat(count("SELECT COUNT(*) AS n FROM relationship_periods WHERE element_link_id = :id", rivendellLink)).isZero();
    }

    @Test
    void boundsFollowTheEventOrChapterTheyreTiedTo() {
        World w = world();
        Long council = eventService.createEvent(EventRequest.builder().name("Council " + w.tag()).type("Misc")
                .seriesIds(List.of(w.seriesId())).build()).block().getId();

        linkService.create(w.bilbo(), new NewLinkRequest(w.rivendell(), "HOME", null,
                period(null, chapter(w.chapter2(), Edge.END, 1), event(w.party(), Edge.END, 40)))).block();
        storyDayService.setChapterTiming(w.chapter2(), false, 20, 25).block();
        moveParty(w, 30, 31);
        assertThat(linkService.linksOf(w.bilbo()).block()).extracting(link -> start(link), link -> end(link))
                .containsExactly(tuple(26, 71));

        // An event with no days yet leaves its bound unresolved.
        List<LinkedElement> withCouncil = linkService.create(w.bilbo(), new NewLinkRequest(w.bagEnd(), "OTHER", null,
                period(null, event(council, Edge.START, 0), day(100)))).block();
        // Links come by role before name, so Rivendell (home) is before Bag End (other).
        assertThat(withCouncil).extracting(LinkedElement::id).containsExactly(w.rivendell(), w.bagEnd());
        LinkedElement atBagEnd = withCouncil.get(1);
        assertThat(start(atBagEnd)).isNull();
        assertThat(atBagEnd.period().endsBeforeStart()).isFalse();

        // A period can't be saved ending before it starts, but one that comes to end before it starts is kept and flagged.
        expectStatus(linkService.create(w.bilbo(), new NewLinkRequest(w.bagEnd(), "HOME", null,
                        period(null, day(50), event(w.party(), Edge.END, 0)))),
                HttpStatus.BAD_REQUEST, "The period can't end before it starts: it starts on day 50 and ends on day 31");
        linkService.create(w.bilbo(), new NewLinkRequest(w.bagEnd(), "HOME", null,
                period(null, day(28), event(w.party(), Edge.END, 0)))).block();
        moveParty(w, 5, 6);
        Period flagged = linkService.linksOf(w.bilbo()).block().stream()
                .filter(link -> link.id().equals(w.bagEnd()) && "HOME".equals(link.role())).findFirst().orElseThrow().period();
        assertThat(flagged.endsBeforeStart()).isTrue();
    }

    @Test
    void aPeriodIsOnOneSeriesTimeline() {
        World w = world();
        Long other = series();
        Long otherBook = bookService.createBook(other, "Elsewhere " + w.tag(), null, 1).block().getId();
        Long otherChapter = chapterService.createChapter(otherBook, "Far Away", null, 1).block().getId();
        Long both = locationService.createLocation(LocationRequest.builder().name("Crossroads " + w.tag()).type("Town")
                .seriesIds(List.of(w.seriesId(), other)).build()).block().getId();
        Long fair = eventService.createEvent(EventRequest.builder().name("Fair " + w.tag()).type("Misc")
                .seriesIds(List.of(w.seriesId(), other)).build()).block().getId();
        Long elsewhere = locationService.createLocation(LocationRequest.builder().name("Elsewhere " + w.tag()).type("Town")
                .seriesIds(List.of(other)).build()).block().getId();
        Long otherFeast = eventService.createEvent(EventRequest.builder().name("Feast " + w.tag()).type("Misc")
                .seriesIds(List.of(other)).startDay(1).build()).block().getId();
        // An undated event in two series has no timeline yet (with one series, that series would be its timeline).
        Long third = series();
        Long undatedElsewhere = eventService.createEvent(EventRequest.builder().name("Rumour " + w.tag()).type("Misc")
                .seriesIds(List.of(other, third)).build()).block().getId();

        // Two elements in two series together: the timeline must be chosen.
        expectStatus(linkService.create(fair, new NewLinkRequest(both, null, null, period(null, day(1), null))),
                HttpStatus.BAD_REQUEST, "are in more than one series together: choose which series' timeline the period is on");
        List<LinkedElement> chosen = linkService.create(fair, new NewLinkRequest(both, null, null, period(other, day(1), null))).block();
        assertThat(chosen.get(0).period().timelineSeriesId()).isEqualTo(other);
        assertThat(chosen.get(0).sharedSeriesIds()).containsExactlyInAnyOrder(w.seriesId(), other);

        expectStatus(linkService.create(w.bilbo(), new NewLinkRequest(elsewhere, null, null, period(null, day(1), null))),
                HttpStatus.BAD_REQUEST, "aren't in a series together, so there's no timeline for their period");
        expectStatus(linkService.create(w.bilbo(), new NewLinkRequest(both, null, null, period(other, day(1), null))),
                HttpStatus.BAD_REQUEST, "aren't both in that series");
        expectStatus(linkService.create(w.bilbo(), new NewLinkRequest(w.bagEnd(), null, null, period(null, event(otherFeast, null, 0), null))),
                HttpStatus.BAD_REQUEST, "\"Feast " + w.tag() + "\"'s days are on another series' timeline");
        expectStatus(linkService.create(w.bilbo(), new NewLinkRequest(w.bagEnd(), null, null, period(null, event(undatedElsewhere, null, 0), null))),
                HttpStatus.BAD_REQUEST, "isn't in the series the period's timeline belongs to");
        expectStatus(linkService.create(w.bilbo(), new NewLinkRequest(w.bagEnd(), null, null, period(null, chapter(otherChapter, null, 0), null))),
                HttpStatus.BAD_REQUEST, "Chapter 1, \"Far Away\", is in another series");

        // Incomplete or impossible bounds.
        expectStatus(linkService.create(w.bilbo(), new NewLinkRequest(w.bagEnd(), null, null,
                        period(null, new BoundRequest(BoundType.DAY, null, null, null, null, null), null))),
                HttpStatus.BAD_REQUEST, "Give the day the period starts on");
        expectStatus(linkService.create(w.bilbo(), new NewLinkRequest(w.bagEnd(), null, null,
                        period(null, null, new BoundRequest(BoundType.EVENT, null, null, null, null, null)))),
                HttpStatus.BAD_REQUEST, "Choose the event the period's end follows");
        expectStatus(linkService.create(w.bilbo(), new NewLinkRequest(w.bagEnd(), null, null,
                        period(null, new BoundRequest(null, 3, null, null, null, null), null))),
                HttpStatus.BAD_REQUEST, "Say what the period's start is");
        expectStatus(linkService.create(w.bilbo(), new NewLinkRequest(w.bagEnd(), null, null, period(null, event(Long.MAX_VALUE, null, 0), null))),
                HttpStatus.NOT_FOUND, "Event not found with id: " + Long.MAX_VALUE);
        expectStatus(linkService.create(w.bilbo(), new NewLinkRequest(w.bagEnd(), null, null, period(null, day(20_000_000), null))),
                HttpStatus.BAD_REQUEST, "The day must be between");

        // No bounds means always, whatever else is sent.
        List<LinkedElement> always = linkService.create(w.bilbo(), new NewLinkRequest(w.bagEnd(), null, null, period(w.seriesId(), null, null))).block();
        assertThat(always).singleElement().satisfies(link -> assertThat(link.period()).isNull());
    }

    @Test
    void dayBoundsMoveWithTheSeriesWhenDayZeroMoves() {
        World w = world();
        linkService.create(w.bilbo(), new NewLinkRequest(w.bagEnd(), "HOME", null,
                period(null, day(5), chapter(w.chapter2(), Edge.END, 0)))).block();

        // Chapter 1 becomes a prelude, so chapter 2 (day 10) becomes day 0 and every day moves back by 10.
        storyDayService.setChapterTiming(w.chapter1(), true, 0, null).block();

        LinkedElement link = linkService.linksOf(w.bilbo()).block().get(0);
        assertThat(link.period().start().day()).isEqualTo(-5);
        assertThat(start(link)).isEqualTo(-5);
        assertThat(end(link)).isEqualTo(2);
    }

    @Test
    void boundsKeepTheirDaysWhenWhatTheyFollowIsDeleted() {
        World w = world();
        Long council = eventService.createEvent(EventRequest.builder().name("Council " + w.tag()).type("Misc")
                .seriesIds(List.of(w.seriesId())).build()).block().getId();
        Long book2 = bookService.createBook(w.seriesId(), "Lord of the Rings " + w.tag(), null, 2).block().getId();
        Long chapter3 = chapterService.createChapter(book2, "Long-expected Party", null, 1).block().getId();
        storyDayService.setChapterTiming(chapter3, false, 20, 22).block();

        linkService.create(w.bilbo(), new NewLinkRequest(w.bagEnd(), "HOME", null,
                period(null, event(w.party(), Edge.END, 2), chapter(w.chapter2(), Edge.START, 0)))).block();
        linkService.create(w.bilbo(), new NewLinkRequest(w.rivendell(), "HOME", "Retires there",
                period(null, event(council, Edge.START, 0), chapter(chapter3, Edge.END, 0)))).block();

        eventService.deleteEvent(w.party()).block();
        eventService.deleteEvent(council).block();
        chapterService.deleteChapter(w.chapter2()).block();
        bookService.deleteBook(book2).block();

        List<LinkedElement> links = linkService.linksOf(w.bilbo()).block();
        LinkedElement bagEnd = links.get(0);
        assertThat(bagEnd.period().start()).extracting(Bound::type, Bound::day, Bound::resolvedDay).containsExactly(BoundType.DAY, 6, 6);
        assertThat(bagEnd.period().end()).extracting(Bound::type, Bound::day).containsExactly(BoundType.DAY, 10);

        // The council never had a day, so that bound becomes open and the notes say what it followed.
        LinkedElement rivendell = links.get(1);
        assertThat(rivendell.period().start()).isNull();
        assertThat(rivendell.period().end()).extracting(Bound::type, Bound::day).containsExactly(BoundType.DAY, 22);
        assertThat(rivendell.notes()).isEqualTo("Retires there\nIts start followed the event \"Council " + w.tag()
                + "\", which was deleted before it had a day.");

        // Deleting an element takes its links' periods with it.
        Long linkId = bagEnd.linkId();
        locationService.deleteLocation(w.bagEnd()).block();
        assertThat(count("SELECT COUNT(*) AS n FROM relationship_periods WHERE element_link_id = :id", linkId)).isZero();
    }

    // --- Fixtures ---

    private World world() {
        String tag = UUID.randomUUID().toString().substring(0, 8);
        Long seriesId = series();
        Long bookId = bookService.createBook(seriesId, "The Hobbit " + tag, null, 1).block().getId();
        Long chapter1 = chapterService.createChapter(bookId, "An Unexpected Party", null, 1).block().getId();
        Long chapter2 = chapterService.createChapter(bookId, "Roast Mutton", null, 2).block().getId();
        storyDayService.setChapterTiming(chapter2, false, 10, 12).block();
        Long bilbo = characterRepository.save(Character.builder().seriesId(seriesId).firstName("Bilbo").build()).block().getId();
        Long bagEnd = location("Bag End " + tag, seriesId);
        Long rivendell = location("Rivendell " + tag, seriesId);
        Long party = eventService.createEvent(partyRequest(seriesId, tag, 3, 4)).block().getId();
        return new World(seriesId, bookId, chapter1, chapter2, bilbo, bagEnd, rivendell, party, tag);
    }

    private void moveParty(World w, int startDay, int endDay) {
        eventService.updateEvent(w.party(), partyRequest(w.seriesId(), w.tag(), startDay, endDay)).block();
    }

    private static EventRequest partyRequest(Long seriesId, String tag, int startDay, int endDay) {
        return EventRequest.builder().name("Party " + tag).type("Misc").seriesIds(List.of(seriesId))
                .startDay(startDay).endDay(endDay).build();
    }

    private Long location(String name, Long seriesId) {
        return locationService.createLocation(LocationRequest.builder().name(name).type("House")
                .seriesIds(List.of(seriesId)).build()).block().getId();
    }

    private Long series() {
        LocalDateTime now = LocalDateTime.now();
        Series series = new Series();
        series.setTitle("Periods " + UUID.randomUUID());
        series.setIsDeleted(false);
        series.setCreatedAt(now);
        series.setUpdatedAt(now);
        return seriesRepository.save(series).block().getId();
    }

    private static PeriodRequest period(Long timeline, BoundRequest start, BoundRequest end) {
        return new PeriodRequest(timeline, start, end);
    }

    private static BoundRequest day(int day) {
        return new BoundRequest(BoundType.DAY, day, null, null, null, null);
    }

    private static BoundRequest event(Long eventId, Edge edge, int offset) {
        return new BoundRequest(BoundType.EVENT, null, eventId, null, edge, offset);
    }

    private static BoundRequest chapter(Long chapterId, Edge edge, int offset) {
        return new BoundRequest(BoundType.CHAPTER, null, null, chapterId, edge, offset);
    }

    private static Integer start(LinkedElement link) {
        return link.period() == null || link.period().start() == null ? null : link.period().start().resolvedDay();
    }

    private static Integer end(LinkedElement link) {
        return link.period() == null || link.period().end() == null ? null : link.period().end().resolvedDay();
    }

    private long count(String query, Long id) {
        return db.sql(query).bind("id", id).map(row -> row.get("n", Long.class)).one().block();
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
