package com.storyhelper;

import com.storyhelper.dto.CharacterResponse;
import com.storyhelper.dto.CharacterResponse.RelationshipDetail;
import com.storyhelper.dto.ContainmentRequest;
import com.storyhelper.dto.EventRequest;
import com.storyhelper.dto.LocationContainmentResponse;
import com.storyhelper.dto.LocationDetailResponse.LocationSummary;
import com.storyhelper.dto.LocationRequest;
import com.storyhelper.dto.PeriodDtos.Bound;
import com.storyhelper.dto.PeriodDtos.BoundRequest;
import com.storyhelper.dto.PeriodDtos.BoundType;
import com.storyhelper.dto.PeriodDtos.Edge;
import com.storyhelper.dto.PeriodDtos.Period;
import com.storyhelper.dto.PeriodDtos.PeriodRequest;
import com.storyhelper.dto.RelationshipChangeRequest;
import com.storyhelper.dto.RelationshipRequest;
import com.storyhelper.exception.LocationCycleException;
import com.storyhelper.model.Character;
import com.storyhelper.model.Series;
import com.storyhelper.repository.CharacterRepository;
import com.storyhelper.repository.SeriesRepository;
import com.storyhelper.service.BookService;
import com.storyhelper.service.ChapterService;
import com.storyhelper.service.CharacterService;
import com.storyhelper.service.EventService;
import com.storyhelper.service.LocationService;
import com.storyhelper.service.StoryDayService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/** Relationships over time, phase 2: periods on character relationships and location containment. */
@SpringBootTest
@AutoConfigureWebTestClient
class RelationshipAndContainmentPeriodTests {

    @Autowired private WebTestClient webTestClient;
    @Autowired private DatabaseClient db;
    @Autowired private SeriesRepository seriesRepository;
    @Autowired private CharacterRepository characterRepository;
    @Autowired private CharacterService characterService;
    @Autowired private BookService bookService;
    @Autowired private ChapterService chapterService;
    @Autowired private StoryDayService storyDayService;
    @Autowired private LocationService locationService;
    @Autowired private EventService eventService;

    /** A series with a chapter on days 10–12, Bilbo and Frodo, the Shire and Bag End, and a party on days 3–4. */
    private record World(Long seriesId, Long chapter, Long bilbo, Long frodo, Long shire, Long bagEnd, Long party, String tag) {
    }

    @Test
    void characterRelationshipsHavePeriods() {
        World w = world();

        characterService.addRelationship(w.bilbo(), relationship(w.frodo(), "guardian of", period(event(w.party(), Edge.END, 1), null))).block();
        CharacterResponse bilbo = characterService.addRelationship(w.bilbo(), relationship(w.frodo(), "guardian of",
                period(day(-20), chapter(w.chapter(), Edge.START, 0)))).block();

        // The same relationship twice, in the order they start, each on the series' timeline.
        assertThat(bilbo.getRelationships()).extracting(RelationshipDetail::getRelationshipType, rel -> start(rel.getPeriod()), rel -> end(rel.getPeriod()))
                .containsExactly(tuple("guardian of", -20, 10), tuple("guardian of", 5, null));
        assertThat(bilbo.getRelationships()).extracting(RelationshipDetail::getSharedSeriesIds).containsOnly(List.of(w.seriesId()));
        assertThat(bilbo.getRelationships()).extracting(rel -> rel.getPeriod().timelineSeriesId()).containsOnly(w.seriesId());

        // Changing one replaces its type and period; no period means always.
        Long first = bilbo.getRelationships().get(0).getRelationshipId();
        CharacterResponse changed = characterService.updateRelationship(first, new RelationshipChangeRequest(" uncle of ", null)).block();
        RelationshipDetail uncle = changed.getRelationships().stream()
                .filter(rel -> rel.getRelationshipId().equals(first)).findFirst().orElseThrow();
        assertThat(uncle.getRelationshipType()).isEqualTo("uncle of");
        assertThat(uncle.getPeriod()).isNull();
        assertThat(count("SELECT COUNT(*) AS n FROM relationship_periods WHERE character_relationship_id = :id", first)).isZero();

        expectStatus(characterService.updateRelationship(first, new RelationshipChangeRequest("uncle of", period(day(9), day(2)))),
                HttpStatus.BAD_REQUEST, "The period can't end before it starts: it starts on day 9 and ends on day 2");
        expectStatus(characterService.updateRelationship(Long.MAX_VALUE, new RelationshipChangeRequest("uncle of", null)),
                HttpStatus.NOT_FOUND, "Relationship not found with id: " + Long.MAX_VALUE);

        // A bound following a deleted event keeps its day; one that never had a day becomes open.
        Long council = eventService.createEvent(EventRequest.builder().name("Council " + w.tag()).type("Misc")
                .seriesIds(List.of(w.seriesId())).build()).block().getId();
        characterService.updateRelationship(first, new RelationshipChangeRequest("uncle of",
                period(event(council, Edge.START, 0), day(30)))).block();
        eventService.deleteEvent(w.party()).block();
        eventService.deleteEvent(council).block();
        List<RelationshipDetail> afterDeletes = characterService.getCharacterById(w.bilbo()).block().getRelationships();
        Period frozen = afterDeletes.stream().filter(rel -> rel.getRelationshipType().equals("guardian of")
                && rel.getPeriod().end() == null).findFirst().orElseThrow().getPeriod();
        assertThat(frozen.start()).extracting(Bound::type, Bound::day).containsExactly(BoundType.DAY, 5);
        Period opened = afterDeletes.stream().filter(rel -> rel.getRelationshipId().equals(first)).findFirst().orElseThrow().getPeriod();
        assertThat(opened.start()).isNull();
        assertThat(end(opened)).isEqualTo(30);

        // Removing a relationship takes its period with it.
        characterService.removeRelationship(first).block();
        assertThat(count("SELECT COUNT(*) AS n FROM relationship_periods WHERE character_relationship_id = :id", first)).isZero();
    }

    @Test
    void aLocationCanBeInsideAnotherSeveralTimesEachForItsOwnPeriod() {
        World w = world();
        Long hobbiton = location("Hobbiton " + w.tag(), w.seriesId());

        LocationContainmentResponse later = locationService.addContainedLocation(w.shire(), w.bagEnd(),
                new ContainmentRequest(period(day(20), null))).block();
        assertThat(later.getPeriod().start().resolvedDay()).isEqualTo(20);
        assertThat(later.getSharedSeriesIds()).containsExactly(w.seriesId());
        locationService.addContainedLocation(w.shire(), w.bagEnd(), new ContainmentRequest(period(null, chapter(w.chapter(), Edge.END, 0)))).block();
        locationService.addContainedLocation(w.shire(), hobbiton, null).block();

        // Each containment is its own row, with its id and period, by name and then by when it starts.
        List<LocationSummary> children = locationService.getLocationDetail(w.shire()).block().getContainedLocations();
        assertThat(children).extracting(LocationSummary::getId, summary -> start(summary.getPeriod()), summary -> end(summary.getPeriod()))
                .containsExactly(tuple(w.bagEnd(), null, 12), tuple(w.bagEnd(), 20, null), tuple(hobbiton, null, null));
        assertThat(children).extracting(LocationSummary::getContainmentId).doesNotHaveDuplicates().doesNotContainNull();
        assertThat(locationService.getLocationDetail(w.bagEnd()).block().getParentLocations())
                .extracting(LocationSummary::getId, LocationSummary::getContainmentId)
                .containsExactly(tuple(w.shire(), children.get(0).getContainmentId()), tuple(w.shire(), later.getId()));
        assertThat(locationService.getContainedLocations(w.shire(), 0, 20).block().getContent())
                .extracting(LocationSummary::getContainmentId).containsExactlyElementsOf(children.stream().map(LocationSummary::getContainmentId).toList());

        // Cycles are refused whatever the periods.
        StepVerifier.create(locationService.addContainedLocation(w.bagEnd(), w.shire(), new ContainmentRequest(period(day(100), null))))
                .expectError(LocationCycleException.class)
                .verify();

        // Changing a containment replaces its period; a period has to check out.
        LocationContainmentResponse always = locationService.updateContainment(later.getId(), new ContainmentRequest(null)).block();
        assertThat(always.getPeriod()).isNull();
        expectStatus(locationService.updateContainment(later.getId(), new ContainmentRequest(period(day(9), day(2)))),
                HttpStatus.BAD_REQUEST, "The period can't end before it starts");
        expectStatus(locationService.updateContainment(Long.MAX_VALUE, null), HttpStatus.NOT_FOUND, "Containment not found with id: " + Long.MAX_VALUE);

        // A bound following a deleted chapter keeps its day.
        chapterService.deleteChapter(w.chapter()).block();
        assertThat(locationService.getLocationDetail(w.shire()).block().getContainedLocations().stream()
                .filter(summary -> summary.getContainmentId().equals(children.get(0).getContainmentId()))
                .findFirst().orElseThrow().getPeriod().end())
                .extracting(Bound::type, Bound::day).containsExactly(BoundType.DAY, 12);

        // Removing one containment leaves the other.
        locationService.removeContainment(later.getId()).block();
        assertThat(locationService.getLocationDetail(w.bagEnd()).block().getParentLocations()).hasSize(1);
        assertThat(count("SELECT COUNT(*) AS n FROM relationship_periods WHERE location_containment_id = :id", later.getId())).isZero();
        expectStatus(locationService.removeContainment(later.getId()), HttpStatus.NOT_FOUND, "Containment not found");
    }

    @Test
    void relationshipAndContainmentEndpoints() {
        World w = world();

        // A character relationship with a period, then changed.
        Long relationshipId = webTestClient.post().uri("/api/characters/{id}/relationships", w.bilbo())
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("targetCharacterId", w.frodo(), "relationshipType", "cousin of",
                        "period", Map.of("start", Map.of("type", "DAY", "day", 7))))
                .exchange()
                .expectStatus().isCreated()
                .expectBody(CharacterResponse.class).returnResult().getResponseBody()
                .getRelationships().get(0).getRelationshipId();
        webTestClient.put().uri("/api/characters/relationships/{id}", relationshipId)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("relationshipType", "heir of",
                        "period", Map.of("end", Map.of("type", "EVENT", "eventId", w.party()))))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.relationships[0].relationshipType").isEqualTo("heir of")
                .jsonPath("$.relationships[0].period.start").doesNotExist()
                .jsonPath("$.relationships[0].period.end.type").isEqualTo("EVENT")
                .jsonPath("$.relationships[0].period.end.edge").isEqualTo("END")
                .jsonPath("$.relationships[0].period.end.resolvedDay").isEqualTo(4)
                .jsonPath("$.relationships[0].sharedSeriesIds[0]").isEqualTo(w.seriesId().intValue());
        webTestClient.put().uri("/api/characters/relationships/{id}", relationshipId)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("relationshipType", " "))
                .exchange()
                .expectStatus().isBadRequest();

        // A containment with no body, one with a period, and one changed and removed by id.
        webTestClient.post().uri("/api/locations/{id}/contained/{childId}", w.shire(), w.bagEnd())
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.period").doesNotExist();
        Long containmentId = webTestClient.post().uri("/api/locations/{id}/contained/{childId}", w.shire(), w.bagEnd())
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("period", Map.of("start", Map.of("type", "DAY", "day", 3))))
                .exchange()
                .expectStatus().isCreated()
                .expectBody(LocationContainmentResponse.class).returnResult().getResponseBody().getId();
        webTestClient.put().uri("/api/locations/containment/{id}", containmentId)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("period", Map.of("start", Map.of("type", "DAY", "day", 5), "end", Map.of("type", "DAY", "day", 8))))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.period.start.resolvedDay").isEqualTo(5)
                .jsonPath("$.period.end.resolvedDay").isEqualTo(8);
        webTestClient.get().uri("/api/locations/{id}", w.bagEnd())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.parentLocations.length()").isEqualTo(2)
                .jsonPath("$.parentLocations[1].containmentId").isEqualTo(containmentId.intValue())
                .jsonPath("$.parentLocations[1].period.start.day").isEqualTo(5)
                .jsonPath("$.parentLocations[0].period").doesNotExist();
        webTestClient.delete().uri("/api/locations/containment/{id}", containmentId)
                .exchange()
                .expectStatus().isNoContent();
        webTestClient.delete().uri("/api/locations/containment/{id}", containmentId)
                .exchange()
                .expectStatus().isNotFound();
        assertThat(locationService.getLocationDetail(w.bagEnd()).block().getParentLocations()).hasSize(1);
    }

    // --- Fixtures ---

    private World world() {
        String tag = UUID.randomUUID().toString().substring(0, 8);
        Long seriesId = series();
        Long bookId = bookService.createBook(seriesId, "The Hobbit " + tag, null, 1).block().getId();
        chapterService.createChapter(bookId, "An Unexpected Party", null, 1).block();
        Long chapter = chapterService.createChapter(bookId, "Roast Mutton", null, 2).block().getId();
        storyDayService.setChapterTiming(chapter, false, 10, 12).block();
        Long bilbo = characterRepository.save(Character.builder().seriesId(seriesId).firstName("Bilbo").build()).block().getId();
        Long frodo = characterRepository.save(Character.builder().seriesId(seriesId).firstName("Frodo").build()).block().getId();
        Long shire = location("Shire " + tag, seriesId);
        Long bagEnd = location("Bag End " + tag, seriesId);
        Long party = eventService.createEvent(EventRequest.builder().name("Party " + tag).type("Misc")
                .seriesIds(List.of(seriesId)).startDay(3).endDay(4).build()).block().getId();
        return new World(seriesId, chapter, bilbo, frodo, shire, bagEnd, party, tag);
    }

    private Long location(String name, Long seriesId) {
        return locationService.createLocation(LocationRequest.builder().name(name).type("Place")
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

    private static RelationshipRequest relationship(Long targetId, String type, PeriodRequest period) {
        return RelationshipRequest.builder().targetCharacterId(targetId).relationshipType(type).period(period).build();
    }

    private static PeriodRequest period(BoundRequest start, BoundRequest end) {
        return new PeriodRequest(null, start, end);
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

    private static Integer start(Period period) {
        return period == null || period.start() == null ? null : period.start().resolvedDay();
    }

    private static Integer end(Period period) {
        return period == null || period.end() == null ? null : period.end().resolvedDay();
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
