package com.storyhelper;

import com.storyhelper.dto.BookPageResponse;
import com.storyhelper.dto.ChapterLinkRequest;
import com.storyhelper.dto.CharacterRequest;
import com.storyhelper.dto.EventRelationshipRequest;
import com.storyhelper.dto.ElementSummary;
import com.storyhelper.dto.EventRequest;
import com.storyhelper.dto.LocationDetailResponse;
import com.storyhelper.dto.LocationRequest;
import com.storyhelper.dto.ElementLinkDtos.NewLinkRequest;
import com.storyhelper.dto.ObjectDtos.ObjectRequest;
import com.storyhelper.dto.PaginatedResponse;
import com.storyhelper.model.Character;
import com.storyhelper.model.ElementKind;
import com.storyhelper.model.EventRelationKind;
import com.storyhelper.model.Series;
import com.storyhelper.repository.CharacterRepository;
import com.storyhelper.repository.SeriesRepository;
import com.storyhelper.service.BookPageService;
import com.storyhelper.service.BookService;
import com.storyhelper.service.ChapterPageService;
import com.storyhelper.service.ChapterService;
import com.storyhelper.service.CharacterBookService;
import com.storyhelper.service.CharacterChapterService;
import com.storyhelper.service.CharacterService;
import com.storyhelper.service.ElementPlacementService;
import com.storyhelper.service.ElementLinkService;
import com.storyhelper.service.ElementService;
import com.storyhelper.service.ElementPlacementService.Placement;
import com.storyhelper.service.EventRelationshipService;
import com.storyhelper.service.EventService;
import com.storyhelper.service.LocationService;
import com.storyhelper.service.ObjectService;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/**
 * Characters, locations, events and objects as story elements: the schema Flyway builds, the
 * database refusing mixed-up kinds, the placement rules for every kind, and deletes cleaning up.
 */
@SpringBootTest
class StoryElementsTests {

    @Autowired private DatabaseClient db;
    @Autowired private Flyway flyway;
    @Autowired private SeriesRepository seriesRepository;
    @Autowired private CharacterRepository characterRepository;
    @Autowired private BookService bookService;
    @Autowired private ChapterService chapterService;
    @Autowired private CharacterService characterService;
    @Autowired private CharacterBookService characterBookService;
    @Autowired private CharacterChapterService characterChapterService;
    @Autowired private LocationService locationService;
    @Autowired private EventService eventService;
    @Autowired private EventRelationshipService relationshipService;
    @Autowired private ObjectService objectService;
    @Autowired private ChapterPageService chapterPageService;
    @Autowired private BookPageService bookPageService;
    @Autowired private ElementPlacementService placementService;
    @Autowired private ElementService elementService;
    @Autowired private ElementLinkService linkService;

    // --- Setup ---

    @Test
    void flywayBuiltTheSchemaAndLoadedTheSampleData() {
        MigrationInfo[] applied = flyway.info().applied();
        assertThat(applied).extracting(MigrationInfo::getDescription).containsExactly("story elements", "link roles", "relationship periods", "relationship and containment periods", "organizations", "series setting", "mention ids", "sample data");
        assertThat(applied).allMatch(info -> info.getState().isApplied() && !info.getState().isFailed());
    }

    // --- Kind integrity ---

    @Test
    void theDatabaseRefusesDetailsOfAnotherKind() {
        Long frodo = character(series(), "Frodo");
        expectViolation(sql("INSERT INTO locations (element_id) VALUES (:a)", frodo), "fk_locations_element");
        expectViolation(sql("INSERT INTO locations (element_id, kind) VALUES (:a, 'CHARACTER')", frodo), "ck_locations_kind");
        expectViolation(sql("INSERT INTO story_objects (element_id) VALUES (:a)", frodo), "fk_story_objects_element");
    }

    @Test
    void relationshipsWithinAKindRefuseOtherKinds() {
        Long seriesId = series();
        Long frodo = character(seriesId, "Frodo");
        Long shire = location("Shire " + UUID.randomUUID(), List.of());
        Long party = event("Party " + UUID.randomUUID());
        Long ring = object(seriesId, "Ring " + UUID.randomUUID());

        expectViolation(sql("INSERT INTO character_relationships (source_character_id, target_character_id, relationship_type)"
                + " VALUES (:a, :b, 'ally')", frodo, shire), "fk_character_relationships_target");
        expectViolation(sql("INSERT INTO location_containment (parent_location_id, child_location_id, created_at, updated_at)"
                + " VALUES (:a, :b, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)", shire, frodo), "fk_location_containment_child");
        expectViolation(sql("INSERT INTO event_relationships (source_event_id, target_event_id, relationship_type, created_at)"
                + " VALUES (:a, :b, 'BEFORE', CURRENT_TIMESTAMP)", party, ring), "fk_event_relationships_target");

        // The services answer as if there were no such element.
        expectStatus(locationService.addContainedLocation(shire, frodo, null), HttpStatus.NOT_FOUND, "Location not found with id: " + frodo);
        expectStatus(relationshipService.addRelationship(party, EventRelationshipRequest.builder()
                .kind(EventRelationKind.BEFORE).targetEventId(ring).build()), HttpStatus.NOT_FOUND, "Event not found with id: " + ring);
    }

    @Test
    void pagesTakeAnElementOfAnyKindByItsId() {
        Story s = story();
        Long frodo = character(s.seriesId, "Frodo");
        Long inn = location("Inn " + UUID.randomUUID(), List.of());
        Long party = event("Party " + UUID.randomUUID());
        Long sting = object(s.seriesId, "Sting " + UUID.randomUUID());

        // The same call for every kind: each gets its kind's default role and is listed with its kind.
        for (Long id : List.of(frodo, inn, party, sting)) {
            chapterPageService.saveElement(s.chapterId, id, plain()).block();
        }
        assertThat(chapterPageService.getPage(s.chapterId).block().elements())
                .extracting(e -> e.id(), e -> e.kind(), e -> e.role())
                .containsExactly(tuple(frodo, ElementKind.CHARACTER, "MINOR"), tuple(inn, ElementKind.LOCATION, "SETTING"),
                        tuple(party, ElementKind.EVENT, "OCCURS"), tuple(sting, ElementKind.OBJECT, "APPEARS"));
        assertThat(placement(inn)).isEqualTo(placed(s.seriesId, Set.of(s.bookId), Set.of(s.chapterId)));

        // The role must be one of the element's kind, and the id must be an element's.
        expectStatus(chapterPageService.saveElement(s.chapterId, inn, new ChapterLinkRequest("POV", null, null)),
                HttpStatus.BAD_REQUEST, "Location role must be one of: MAIN_SETTING, SETTING, MENTIONED");
        expectStatus(bookPageService.saveElement(s.bookId, Long.MAX_VALUE, plain()), HttpStatus.NOT_FOUND,
                "Element not found with id: " + Long.MAX_VALUE);

        // A character can't leave its last book; the other kinds can, once their chapters let them go.
        expectStatus(bookPageService.removeElement(s.bookId, frodo), HttpStatus.CONFLICT,
                "Frodo must stay linked to at least one book");
        chapterPageService.removeElement(s.chapterId, sting).block();
        expectStatus(chapterPageService.removeElement(s.chapterId, sting), HttpStatus.NOT_FOUND, "isn't linked to this chapter");
        bookPageService.removeElement(s.bookId, sting).block();
        expectStatus(bookPageService.removeElement(s.bookId, sting), HttpStatus.NOT_FOUND, "isn't linked to this book");
        assertThat(placement(sting)).isEqualTo(placed(s.seriesId, Set.of(), Set.of()));
    }

    @Test
    void elementsOfEveryKindAreListedByNameWithTheirSeries() {
        Story s = story();
        String tag = "List" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        Long sam = character(s.seriesId, tag);
        Long inn = location(tag + " Inn", List.of(s.seriesId));
        Long road = location(tag + " Road", List.of());
        Long party = event(tag + " Party");
        Long sting = object(s.seriesId, tag + " Sting");
        chapterPageService.saveElement(s.chapterId, party, plain()).block();

        assertThat(list(null, null, null, null, tag, 0, 20).getContent())
                .extracting(e -> e.id(), e -> e.kind(), e -> e.type(), e -> e.seriesIds())
                .containsExactly(tuple(sam, ElementKind.CHARACTER, null, List.of(s.seriesId)),
                        tuple(inn, ElementKind.LOCATION, "Inn", List.of(s.seriesId)),
                        tuple(party, ElementKind.EVENT, "Misc", List.of(s.seriesId)),
                        tuple(road, ElementKind.LOCATION, "Inn", List.of()),
                        tuple(sting, ElementKind.OBJECT, "WEAPON", List.of(s.seriesId)));

        // Filters combine; kinds are read in any case.
        assertThat(ids(list(List.of("location"), null, null, null, tag, 0, 20))).containsExactly(inn, road);
        assertThat(ids(list(List.of("EVENT", "object"), s.seriesId, null, null, tag, 0, 20))).containsExactly(party, sting);
        assertThat(ids(list(null, null, s.bookId, null, tag, 0, 20))).containsExactly(party);
        assertThat(ids(list(null, null, null, s.chapterId, tag + " p", 0, 20))).containsExactly(party);
        assertThat(ids(list(null, null, null, null, tag + " nothing", 0, 20))).isEmpty();

        PaginatedResponse<ElementSummary> last = list(null, null, null, null, tag, 2, 2);
        assertThat(ids(last)).containsExactly(sting);
        assertThat(last.getTotalElements()).isEqualTo(5);
        assertThat(last.getTotalPages()).isEqualTo(3);
        assertThat(last.getHasNext()).isFalse();
        assertThat(last.getHasPrevious()).isTrue();

        expectStatus(elementService.list(List.of("dragon"), null, null, null, null, null, null), HttpStatus.BAD_REQUEST,
                "Kind must be one of: CHARACTER, LOCATION, EVENT, OBJECT");
    }

    // --- Characters ---

    @Test
    void aCharactersNameAndBiographyAreInTheCoreRow() {
        Long seriesId = series();
        Long sam = characterService.createCharacter(CharacterRequest.builder().seriesId(seriesId)
                .title("Master").firstName("Samwise").lastName("Gamgee").biography("A gardener").build()).block().getId();
        assertThat(core(sam)).containsExactly("CHARACTER", "Master Samwise Gamgee", "A gardener");

        characterService.updateCharacter(sam, CharacterRequest.builder().seriesId(seriesId)
                .firstName("Sam").lastName("Gamgee").biography("Mayor of the Shire").build()).block();
        assertThat(core(sam)).containsExactly("CHARACTER", "Sam Gamgee", "Mayor of the Shire");

        StepVerifier.create(characterService.createCharacter(CharacterRequest.builder().seriesId(seriesId).title(" ").build()))
                .expectError(IllegalArgumentException.class)
                .verify();
    }

    @Test
    void aCharacterAddedToAChapterJoinsItsBook() {
        Story s = story();
        Long second = bookService.createBook(s.seriesId, "Book two", null, 2).block().getId();
        Long frodo = character(s.seriesId, "Frodo");
        characterBookService.associateCharacterToBook(frodo, second).block();

        characterChapterService.associateCharacterToChapter(frodo, s.chapterId).block();
        assertThat(placement(frodo)).isEqualTo(placed(s.seriesId, Set.of(s.bookId, second), Set.of(s.chapterId)));

        // The book can't go while its chapter has him, from either screen.
        expectStatus(bookPageService.removeElement(s.bookId, frodo), HttpStatus.CONFLICT,
                "This character is still in chapter \"Chapter one\". Remove it from that chapter first.");
        expectStatus(characterBookService.disassociateCharacterFromBook(frodo, s.bookId), HttpStatus.CONFLICT, "still in chapter");

        characterChapterService.disassociateCharacterFromChapter(frodo, s.chapterId).block();
        characterBookService.disassociateCharacterFromBook(frodo, s.bookId).block();
        assertThat(placement(frodo)).isEqualTo(placed(s.seriesId, Set.of(second), Set.of()));
    }

    @Test
    void addingTwoChaptersOfABookAtOnceAddsTheBookOnce() {
        Story s = story();
        Long second = chapterService.createChapter(s.bookId, "Chapter two", null, 2).block().getId();
        Long sam = character(s.seriesId, "Sam");

        // The frontend adds a book's chapters in parallel; each adds the missing book.
        Mono.zip(characterChapterService.associateCharacterToChapter(sam, s.chapterId).subscribeOn(Schedulers.parallel()),
                        characterChapterService.associateCharacterToChapter(sam, second).subscribeOn(Schedulers.parallel()))
                .block(Duration.ofSeconds(30));

        assertThat(placement(sam)).isEqualTo(placed(s.seriesId, Set.of(s.bookId), Set.of(s.chapterId, second)));
    }

    // --- Locations ---

    @Test
    void aLocationAddedToAChapterJoinsItsBookAndSeries() {
        Story s = story();
        String name = "Prancing Pony " + UUID.randomUUID();
        Long inn = location(name, List.of());

        chapterPageService.saveElement(s.chapterId, inn, new ChapterLinkRequest("MAIN_SETTING", true, null)).block();
        assertThat(placement(inn)).isEqualTo(placed(s.seriesId, Set.of(s.bookId), Set.of(s.chapterId)));

        // The form doesn't list chapters, so it can't take the location out of its chapter's book...
        expectStatus(locationService.updateLocation(inn, LocationRequest.builder().name(name).type("Inn")
                .seriesIds(List.of(s.seriesId)).build()), HttpStatus.CONFLICT, "This location is still in chapter \"Chapter one\"");
        // ...nor can the series go while one of its books has it.
        expectStatus(locationService.removeSeriesAssociation(inn, s.seriesId), HttpStatus.CONFLICT,
                "This location is still in book \"Book one\". Remove it from that book first.");

        // Listing only the book keeps its series, and the chapter stays as it was.
        LocationDetailResponse kept = locationService.updateLocation(inn, LocationRequest.builder().name(name).type("Inn")
                .bookIds(List.of(s.bookId)).build()).block();
        assertThat(kept.getAssociatedSeries()).extracting(a -> a.getId()).containsExactly(s.seriesId);
        assertThat(chapterPageService.getPage(s.chapterId).block().elements(ElementKind.LOCATION))
                .extracting(l -> l.role(), l -> l.important()).containsExactly(org.assertj.core.groups.Tuple.tuple("MAIN_SETTING", true));
    }

    @Test
    void addingALocationToABookChecksItsNameInTheBooksSeries() {
        Story s = story();
        String name = "Weathertop " + UUID.randomUUID();
        location(name, List.of(s.seriesId));
        Long twin = location(name, List.of());

        expectStatus(locationService.addBookAssociation(twin, s.bookId), HttpStatus.BAD_REQUEST,
                "Another location in this series is already called");
        expectStatus(locationService.addSeriesAssociation(twin, s.seriesId), HttpStatus.BAD_REQUEST,
                "Another location in this series is already called");
        assertThat(placement(twin)).isEqualTo(new Placement(Set.of(), Set.of(), Set.of()));
    }

    @Test
    void locationAndObjectFormsKeepTheDetailsOfBookLinksThatStay() {
        Story s = story();
        Long second = bookService.createBook(s.seriesId, "Book two", null, 2).block().getId();
        String town = "Bree " + UUID.randomUUID();
        Long bree = location(town, List.of(s.seriesId));
        String sword = "Anduril " + UUID.randomUUID();
        Long anduril = object(s.seriesId, sword);
        bookPageService.saveElement(s.bookId, bree, new ChapterLinkRequest("MAIN_SETTING", true, "Where it starts")).block();
        bookPageService.saveElement(s.bookId, anduril, new ChapterLinkRequest("USED", true, "Reforged")).block();

        // Each form lists both books: the first link stays as it was, the second is new and gets the default role.
        locationService.updateLocation(bree, LocationRequest.builder().name(town).type("Town")
                .seriesIds(List.of(s.seriesId)).bookIds(List.of(s.bookId, second)).build()).block();
        objectService.updateObject(anduril, new ObjectRequest(s.seriesId, sword, "WEAPON", null,
                List.of(s.bookId, second), List.of())).block();

        BookPageResponse first = bookPageService.getPage(s.bookId).block();
        assertThat(first.elements(ElementKind.LOCATION)).extracting(l -> l.role(), l -> l.important(), l -> l.notes())
                .containsExactly(org.assertj.core.groups.Tuple.tuple("MAIN_SETTING", true, "Where it starts"));
        assertThat(first.elements(ElementKind.OBJECT)).extracting(o -> o.role(), o -> o.important(), o -> o.notes())
                .containsExactly(org.assertj.core.groups.Tuple.tuple("USED", true, "Reforged"));
        BookPageResponse other = bookPageService.getPage(second).block();
        assertThat(other.elements(ElementKind.LOCATION)).extracting(l -> l.role()).containsExactly("SETTING");
        assertThat(other.elements(ElementKind.OBJECT)).extracting(o -> o.role()).containsExactly("APPEARS");
    }

    // --- Events ---

    @Test
    void anEventCantLeaveABookWhileItsChaptersHaveIt() {
        Story s = story();
        Long second = chapterService.createChapter(s.bookId, "Chapter two", null, 2).block().getId();
        Long feast = event("Feast " + UUID.randomUUID());
        chapterPageService.saveElement(s.chapterId, feast, plain()).block();
        chapterPageService.saveElement(second, feast, plain()).block();
        assertThat(placement(feast)).isEqualTo(placed(s.seriesId, Set.of(s.bookId), Set.of(s.chapterId, second)));

        expectStatus(bookPageService.removeElement(s.bookId, feast), HttpStatus.CONFLICT,
                "This event is still in chapters \"Chapter one\", \"Chapter two\". Remove it from those chapters first.");

        // Once its chapters let it go, the book can too; the series stays.
        chapterPageService.removeElement(s.chapterId, feast).block();
        chapterPageService.removeElement(second, feast).block();
        bookPageService.removeElement(s.bookId, feast).block();
        assertThat(placement(feast)).isEqualTo(placed(s.seriesId, Set.of(), Set.of()));
    }

    @Test
    void anEventFormKeepsTheDetailsOfLinksThatStay() {
        Story s = story();
        Long second = chapterService.createChapter(s.bookId, "Chapter two", null, 2).block().getId();
        Long party = event("Party " + UUID.randomUUID());
        chapterPageService.saveElement(s.chapterId, party, new ChapterLinkRequest("FLASHBACK", true, "Remembered")).block();

        // The form lists chapters: the first stays as it was, the second is new and gets the default role.
        eventService.updateEvent(party, EventRequest.builder().name("Party").type("Misc")
                .chapterIds(List.of(s.chapterId, second)).build()).block();
        assertThat(placement(party)).isEqualTo(placed(s.seriesId, Set.of(s.bookId), Set.of(s.chapterId, second)));
        assertThat(chapterPageService.getPage(s.chapterId).block().elements(ElementKind.EVENT))
                .extracting(e -> e.role(), e -> e.important(), e -> e.notes())
                .containsExactly(org.assertj.core.groups.Tuple.tuple("FLASHBACK", true, "Remembered"));
        assertThat(chapterPageService.getPage(second).block().elements(ElementKind.EVENT)).extracting(e -> e.role()).containsExactly("OCCURS");

        // Leaving a chapter out takes the event out of it; its book and series stay while listed.
        eventService.updateEvent(party, EventRequest.builder().name("Party").type("Misc")
                .bookIds(List.of(s.bookId)).build()).block();
        assertThat(placement(party)).isEqualTo(placed(s.seriesId, Set.of(s.bookId), Set.of()));
    }

    // --- Objects ---

    @Test
    void anObjectStaysInOneSeries() {
        Story s = story();
        Story elsewhere = story();
        String name = "Sting " + UUID.randomUUID();
        Long sting = object(s.seriesId, name);

        chapterPageService.saveElement(s.chapterId, sting, plain()).block();
        assertThat(placement(sting)).isEqualTo(placed(s.seriesId, Set.of(s.bookId), Set.of(s.chapterId)));
        expectStatus(chapterPageService.saveElement(elsewhere.chapterId, sting, plain()), HttpStatus.BAD_REQUEST,
                "\"" + name + "\" belongs to a different series");
        expectStatus(objectService.updateObject(sting, new ObjectRequest(s.seriesId, name, "WEAPON", null,
                List.of(elsewhere.bookId), List.of())), HttpStatus.BAD_REQUEST, "\"Book one\" belongs to a different series");

        // Moving it to another series takes it out of the old series' books and chapters.
        objectService.updateObject(sting, new ObjectRequest(elsewhere.seriesId, name, "WEAPON", null,
                List.of(), List.of(elsewhere.chapterId))).block();
        assertThat(placement(sting)).isEqualTo(placed(elsewhere.seriesId, Set.of(elsewhere.bookId), Set.of(elsewhere.chapterId)));
        assertThat(objectService.getObject(sting).block().seriesId()).isEqualTo(elsewhere.seriesId);
    }

    // --- Deleting ---

    @Test
    void deletingACharacterRemovesEverythingThatRefersToItAndClearsItsMentions() {
        Story s = story();
        Long frodo = character(s.seriesId, "Frodo");
        characterChapterService.associateCharacterToChapter(frodo, s.chapterId).block();
        Long ring = objectService.createObject(new ObjectRequest(s.seriesId, "Ring " + UUID.randomUUID(), "JEWELRY", null,
                List.of(), List.of())).block().id();
        linkService.create(ring, new NewLinkRequest(frodo, "CARRIER", null, null)).block();
        Long party = eventService.createEvent(EventRequest.builder().name("Party").type("Misc").build()).block().getId();
        linkService.create(party, new NewLinkRequest(frodo, null, null, null)).block();
        String mention = "Frodo " + UUID.randomUUID();
        sql("INSERT INTO element_mentions (source_type, source_id, target_element_id, mention_text) VALUES ('CHAPTER', :a, :b, '"
                + mention + "')", s.chapterId, frodo).block();

        characterService.deleteCharacter(frodo).block();

        assertThat(references(frodo)).isZero();
        assertThat(count("SELECT COUNT(*) AS n FROM element_mentions WHERE mention_text = '" + mention
                + "' AND target_element_id IS NULL")).isEqualTo(1);
        assertThat(linkService.linksOf(ring).block()).isEmpty();
        assertThat(linkService.linksOf(party).block()).isEmpty();
    }

    @Test
    void deletingALocationRemovesEverythingThatRefersToIt() {
        Story s = story();
        Long region = location("Eriador " + UUID.randomUUID(), List.of(s.seriesId));
        Long town = location("Bree " + UUID.randomUUID(), List.of());
        Long inn = location("Inn " + UUID.randomUUID(), List.of());
        locationService.addContainedLocation(region, town, null).block();
        locationService.addContainedLocation(town, inn, null).block();
        chapterPageService.saveElement(s.chapterId, town, plain()).block();
        Long party = eventService.createEvent(EventRequest.builder().name("Party").type("Misc").build()).block().getId();
        linkService.create(party, new NewLinkRequest(town, null, null, null)).block();

        locationService.deleteLocation(town).block();

        assertThat(references(town)).isZero();
        assertThat(locationService.getLocationDetail(region).block().getContainedLocations()).isEmpty();
        assertThat(locationService.getLocationDetail(inn).block().getParentLocations()).isEmpty();
        assertThat(linkService.linksOf(party).block()).isEmpty();
    }

    @Test
    void deletingAnEventRemovesEverythingThatRefersToIt() {
        Story s = story();
        Long frodo = character(s.seriesId, "Frodo");
        Long party = eventService.createEvent(EventRequest.builder().name("Party").type("Misc")
                .chapterIds(List.of(s.chapterId)).build()).block().getId();
        linkService.create(party, new NewLinkRequest(frodo, null, null, null)).block();
        Long journey = event("Journey " + UUID.randomUUID());
        relationshipService.addRelationship(party, EventRelationshipRequest.builder()
                .kind(EventRelationKind.BEFORE).targetEventId(journey).build()).block();

        eventService.deleteEvent(party).block();

        assertThat(references(party)).isZero();
        assertThat(eventService.getEventDetail(journey).block().getRelationships()).isEmpty();
        assertThat(characterRepository.findById(frodo).block()).isNotNull();
    }

    @Test
    void deletingAnObjectRemovesEverythingThatRefersToIt() {
        Story s = story();
        Long frodo = character(s.seriesId, "Frodo");
        Long ring = objectService.createObject(new ObjectRequest(s.seriesId, "Ring " + UUID.randomUUID(), "JEWELRY", null,
                List.of(), List.of(s.chapterId))).block().id();
        linkService.create(ring, new NewLinkRequest(frodo, null, null, null)).block();

        objectService.deleteObject(ring).block();

        assertThat(references(ring)).isZero();
        assertThat(characterRepository.findById(frodo).block()).isNotNull();
    }

    // --- Fixtures ---

    private record Story(Long seriesId, Long bookId, Long chapterId) {
    }

    /** A series with "Book one", which has "Chapter one". */
    private Story story() {
        Long seriesId = series();
        Long bookId = bookService.createBook(seriesId, "Book one", null, 1).block().getId();
        Long chapterId = chapterService.createChapter(bookId, "Chapter one", null, 1).block().getId();
        return new Story(seriesId, bookId, chapterId);
    }

    private Long series() {
        LocalDateTime now = LocalDateTime.now();
        Series series = new Series();
        series.setTitle("Story elements " + UUID.randomUUID());
        series.setIsDeleted(false);
        series.setCreatedAt(now);
        series.setUpdatedAt(now);
        return seriesRepository.save(series).block().getId();
    }

    private Long character(Long seriesId, String firstName) {
        return characterRepository.save(Character.builder().seriesId(seriesId).firstName(firstName).build()).block().getId();
    }

    private Long location(String name, List<Long> seriesIds) {
        return locationService.createLocation(LocationRequest.builder().name(name).type("Inn").seriesIds(seriesIds).build())
                .block().getId();
    }

    private Long event(String name) {
        return eventService.createEvent(EventRequest.builder().name(name).type("Misc").build()).block().getId();
    }

    private Long object(Long seriesId, String name) {
        return objectService.createObject(new ObjectRequest(seriesId, name, "WEAPON", null, List.of(), List.of()))
                .block().id();
    }

    private static ChapterLinkRequest plain() {
        return new ChapterLinkRequest(null, null, null);
    }

    private PaginatedResponse<ElementSummary> list(List<String> kinds, Long seriesId, Long bookId, Long chapterId,
                                                   String search, Integer page, Integer size) {
        return elementService.list(kinds, seriesId, bookId, chapterId, search, page, size).block();
    }

    private static List<Long> ids(PaginatedResponse<ElementSummary> page) {
        return page.getContent().stream().map(ElementSummary::id).toList();
    }

    private Placement placement(Long elementId) {
        return placementService.placementOf(elementId).block();
    }

    private static Placement placed(Long seriesId, Set<Long> bookIds, Set<Long> chapterIds) {
        return new Placement(Set.of(seriesId), bookIds, chapterIds);
    }

    /** The element's kind, name and description, from the core row. */
    private List<String> core(Long id) {
        return db.sql("SELECT kind, name, description FROM story_elements WHERE id = :id").bind("id", id)
                .map(row -> Arrays.asList(row.get("kind", String.class), row.get("name", String.class), row.get("description", String.class)))
                .one().block();
    }

    /** Rows anywhere that still refer to the element, mentions included. */
    private long references(Long id) {
        List<String> wheres = new ArrayList<>(List.of(
                "story_elements WHERE id", "characters WHERE element_id", "locations WHERE element_id",
                "events WHERE element_id", "story_objects WHERE element_id", "element_series WHERE element_id",
                "element_books WHERE element_id", "element_chapters WHERE element_id", "element_links WHERE source_id",
                "element_links WHERE target_id", "element_mentions WHERE target_element_id",
                "character_relationships WHERE source_character_id", "character_relationships WHERE target_character_id",
                "location_containment WHERE parent_location_id", "location_containment WHERE child_location_id",
                "event_relationships WHERE source_event_id", "event_relationships WHERE target_event_id"));
        return Flux.fromIterable(wheres)
                .concatMap(where -> db.sql("SELECT COUNT(*) AS n FROM " + where + " = :id").bind("id", id)
                        .map(row -> row.get("n", Long.class)).one())
                .reduce(0L, Long::sum)
                .block();
    }

    private long count(String query) {
        return db.sql(query).map(row -> row.get("n", Long.class)).one().block();
    }

    /** Runs a statement with :a (and :b) bound. */
    private Mono<Void> sql(String statement, Long a, Long b) {
        return db.sql(statement).bind("a", a).bind("b", b).then();
    }

    private Mono<Void> sql(String statement, Long a) {
        return db.sql(statement).bind("a", a).then();
    }

    private static void expectViolation(Mono<?> call, String constraint) {
        StepVerifier.create(call)
                .expectErrorSatisfies(error -> {
                    assertThat(error).isInstanceOf(DataIntegrityViolationException.class);
                    assertThat(error.getMessage()).containsIgnoringCase(constraint);
                })
                .verify();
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
