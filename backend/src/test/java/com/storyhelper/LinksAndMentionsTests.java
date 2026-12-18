package com.storyhelper;

import com.storyhelper.dto.CharacterRequest;
import com.storyhelper.dto.ElementLinkDtos.LinkRequest;
import com.storyhelper.dto.ElementLinkDtos.NewLinkRequest;
import com.storyhelper.dto.ElementLinkDtos.LinkedElement;
import com.storyhelper.dto.EventRequest;
import com.storyhelper.dto.LocationRequest;
import com.storyhelper.dto.MentionReference;
import com.storyhelper.dto.MentionSourceType;
import com.storyhelper.dto.MentionSuggestionResponse;
import com.storyhelper.dto.ObjectDtos.ObjectRequest;
import com.storyhelper.dto.RenderedMentionSegmentResponse;
import com.storyhelper.exception.MentionAmbiguityException;
import com.storyhelper.model.Character;
import com.storyhelper.model.ElementKind;
import com.storyhelper.model.Series;
import com.storyhelper.repository.CharacterRepository;
import com.storyhelper.repository.SeriesRepository;
import com.storyhelper.service.CharacterService;
import com.storyhelper.service.ElementLinkService;
import com.storyhelper.service.EventService;
import com.storyhelper.service.LocationService;
import com.storyhelper.service.MentionRenderService;
import com.storyhelper.service.MentionService;
import com.storyhelper.service.ObjectService;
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

/** Phase 3 of story elements: links between every pair of kinds, and mentions of every kind. */
@SpringBootTest
class LinksAndMentionsTests {

    @Autowired private DatabaseClient db;
    @Autowired private SeriesRepository seriesRepository;
    @Autowired private CharacterRepository characterRepository;
    @Autowired private CharacterService characterService;
    @Autowired private LocationService locationService;
    @Autowired private EventService eventService;
    @Autowired private ObjectService objectService;
    @Autowired private ElementLinkService linkService;
    @Autowired private MentionService mentionService;
    @Autowired private MentionRenderService renderService;

    // --- Links ---

    @Test
    void everyPairOfKindsLinksFromEitherEnd() {
        Long seriesId = series();
        Long frodo = character(seriesId, "Frodo");
        Long sam = character(seriesId, "Sam");
        Long bree = location("Bree " + UUID.randomUUID(), seriesId);
        Long party = event("Party " + UUID.randomUUID(), seriesId);
        Long ring = object(seriesId, "Ring " + UUID.randomUUID());

        linkService.create(bree, new NewLinkRequest(frodo, "BIRTHPLACE", "Born at the inn", null)).block();
        linkService.create(frodo, new NewLinkRequest(party, "WITNESS", null, null)).block();
        linkService.create(party, new NewLinkRequest(bree, null, null, null)).block();
        linkService.create(frodo, new NewLinkRequest(ring, "CARRIER", null, null)).block();
        linkService.create(ring, new NewLinkRequest(sam, "OWNER", null, null)).block();
        linkService.create(ring, new NewLinkRequest(bree, "FOUND_AT", null, null)).block();
        List<LinkedElement> fromParty = linkService.create(party, new NewLinkRequest(ring, "LOST_IN", null, null)).block();

        // Each element sees its links by the other end's kind, then role order, then name.
        assertThat(fromParty).extracting(LinkedElement::id, LinkedElement::kind, LinkedElement::role).containsExactly(
                tuple(frodo, ElementKind.CHARACTER, "WITNESS"), tuple(bree, ElementKind.LOCATION, "HAPPENS_AT"),
                tuple(ring, ElementKind.OBJECT, "LOST_IN"));
        assertThat(linkService.linksOf(frodo).block()).extracting(LinkedElement::id, LinkedElement::role, LinkedElement::notes)
                .containsExactly(tuple(bree, "BIRTHPLACE", "Born at the inn"), tuple(party, "WITNESS", null), tuple(ring, "CARRIER", null));
        assertThat(linkService.linksOf(ring).block()).extracting(LinkedElement::id, LinkedElement::role).containsExactly(
                tuple(sam, "OWNER"), tuple(frodo, "CARRIER"), tuple(bree, "FOUND_AT"), tuple(party, "LOST_IN"));

        // A link is stored once, in its pair's direction, and changing it from the other end changes that row.
        assertThat(count("SELECT COUNT(*) AS n FROM element_links WHERE source_id = :a AND target_id = :b", frodo, bree)).isEqualTo(1);
        assertThat(count("SELECT COUNT(*) AS n FROM element_links WHERE source_id = :a AND target_id = :b", ring, party)).isEqualTo(1);
        Long birthplace = linkId(linkService.linksOf(frodo).block(), bree);
        linkService.update(frodo, birthplace, new LinkRequest("HOME", null, null)).block();
        assertThat(linkService.linksOf(bree).block()).extracting(LinkedElement::id, LinkedElement::role, LinkedElement::notes)
                .containsExactly(tuple(frodo, "HOME", null), tuple(party, "HAPPENS_AT", null), tuple(ring, "FOUND_AT", null));
        assertThat(count("SELECT COUNT(*) AS n FROM element_links WHERE (source_id = :a AND target_id = :b)"
                + " OR (source_id = :b AND target_id = :a)", frodo, bree)).isEqualTo(1);

        assertThat(linkService.remove(bree, birthplace).block()).extracting(LinkedElement::id).containsExactly(party, ring);
        assertThat(linkService.linksOf(frodo).block()).extracting(LinkedElement::id).containsExactly(party, ring);
    }

    @Test
    void linksThatCantBeMadeAreRefused() {
        Long seriesId = series();
        Long other = series();
        Long frodo = character(seriesId, "Frodo");
        Long sam = character(seriesId, "Sam");
        Long stranger = character(other, "Stranger");
        Long bree = location("Bree " + UUID.randomUUID(), seriesId);
        Long ring = object(seriesId, "Ring " + UUID.randomUUID());

        expectStatus(linkService.create(frodo, new NewLinkRequest(sam, null, null, null)), HttpStatus.BAD_REQUEST, "Characters can't be linked to characters");
        expectStatus(linkService.create(bree, new NewLinkRequest(bree, null, null, null)), HttpStatus.BAD_REQUEST, "An element can't be linked to itself");
        expectStatus(linkService.create(bree, new NewLinkRequest(Long.MAX_VALUE, null, null, null)), HttpStatus.NOT_FOUND, "Element not found with id: " + Long.MAX_VALUE);
        expectStatus(linkService.create(bree, new NewLinkRequest(frodo, "OWNER", null, null)), HttpStatus.BAD_REQUEST,
                "Character–location link role must be one of: HOME, BIRTHPLACE, RULES, OTHER");
        // Two elements that are each in exactly one series must share it; other kinds can be linked across series.
        expectStatus(linkService.create(ring, new NewLinkRequest(stranger, null, null, null)), HttpStatus.BAD_REQUEST, "\"Stranger\" belongs to a different series");
        List<LinkedElement> strangers = linkService.create(stranger, new NewLinkRequest(bree, null, null, null)).block();
        assertThat(strangers).extracting(LinkedElement::id).containsExactly(bree);

        // A link can only be changed or removed through one of its own ends.
        Long strangerAtBree = strangers.get(0).linkId();
        expectStatus(linkService.remove(frodo, strangerAtBree), HttpStatus.NOT_FOUND, "Link not found with id: " + strangerAtBree);
        expectStatus(linkService.update(frodo, strangerAtBree, null), HttpStatus.NOT_FOUND, "Link not found");
        expectStatus(linkService.remove(frodo, Long.MAX_VALUE), HttpStatus.NOT_FOUND, "Link not found");
        expectStatus(linkService.create(frodo, null), HttpStatus.BAD_REQUEST, "Choose what to link to");
        expectStatus(linkService.linksOf(Long.MAX_VALUE), HttpStatus.NOT_FOUND, "Element not found");
    }

    // --- Mentions ---

    @Test
    void aMentionLooksInItsOwnSeriesFirstThenEverywhere() {
        String tag = UUID.randomUUID().toString().substring(0, 8);
        Long first = series();
        Long second = series();
        Long third = series();
        Long breeHere = location("Bree " + tag, first);
        Long breeThere = location("Bree " + tag, second);
        Long rivendell = location("Rivendell " + tag, null);

        assertThat(targets(MentionSourceType.SERIES, first, "At {{Bree " + tag + "}}")).containsExactly(breeHere);
        assertThat(targets(MentionSourceType.SERIES, second, "At {{bree  " + tag.toUpperCase() + " }}")).containsExactly(breeThere);
        // In neither series, both match at the same step.
        StepVerifier.create(mentionService.resolveMentions(MentionSourceType.SERIES, third, "At {{Bree " + tag + "}}"))
                .expectError(MentionAmbiguityException.class).verify();
        // Only one element anywhere has the name.
        assertThat(targets(MentionSourceType.SERIES, third, "Off to {{Rivendell " + tag + "}}")).containsExactly(rivendell);
        StepVerifier.create(mentionService.resolveMentions(MentionSourceType.SERIES, first, "{{Nobody " + tag + "}}"))
                .expectErrorSatisfies(error -> assertThat(error).isInstanceOf(IllegalArgumentException.class)
                        .hasMessageContaining("Nothing is called \"Nobody " + tag + "\""))
                .verify();

        // An element's own series count as its description's: an event in the second series means its Bree.
        Long fair = eventService.createEvent(EventRequest.builder().name("Fair " + tag).type("Misc")
                .seriesIds(List.of(second)).description("Held in {{Bree " + tag + "}}").build()).block().getId();
        assertThat(references(breeThere)).extracting(MentionReference::sourceType, MentionReference::sourceId, MentionReference::sourceTitle)
                .containsExactly(tuple(MentionSourceType.EVENT, fair, "Fair " + tag));
        assertThat(references(breeHere)).isEmpty();

        // Showing a description links each mention to its element, with the element's kind.
        List<RenderedMentionSegmentResponse> segments = renderService
                .previewSegments(MentionSourceType.EVENT, fair, "Held in {{Bree " + tag + "}} and {{Bree x}}").block();
        assertThat(segments).extracting(RenderedMentionSegmentResponse::type, RenderedMentionSegmentResponse::elementId,
                RenderedMentionSegmentResponse::kind).containsExactly(
                tuple("TEXT", null, null), tuple("MENTION_LINK", breeThere, ElementKind.LOCATION),
                tuple("TEXT", null, null), tuple("MENTION_MISSING", null, null));
        assertThat(renderService.previewSegments(MentionSourceType.SERIES, third, "{{Bree " + tag + "}}").block())
                .extracting(RenderedMentionSegmentResponse::type).containsExactly("MENTION_MISSING");

        // Suggestions name each element's kind and type, with the source's own series first.
        List<MentionSuggestionResponse> suggestions = mentionService.getSuggestions("bree " + tag, MentionSourceType.SERIES, second)
                .collectList().block();
        assertThat(suggestions).extracting(MentionSuggestionResponse::elementId, MentionSuggestionResponse::kind,
                MentionSuggestionResponse::type).containsExactly(
                tuple(breeThere, ElementKind.LOCATION, "Inn"), tuple(breeHere, ElementKind.LOCATION, "Inn"));
        assertThat(mentionService.getSuggestions("bree " + tag, MentionSourceType.SERIES, first).collectList().block())
                .extracting(MentionSuggestionResponse::elementId).containsExactly(breeHere, breeThere);
    }

    @Test
    void everyKindsDescriptionCanMentionAndEveryElementShowsWhereItsMentioned() {
        String tag = UUID.randomUUID().toString().substring(0, 8);
        Long seriesId = series();
        Long butterbur = character(seriesId, "Barliman" + tag);
        Long pony = location("Prancing Pony " + tag, seriesId);
        Long ring = objectService.createObject(new ObjectRequest(seriesId, "Ring " + tag, "JEWELRY",
                "Last seen at {{Prancing Pony " + tag + "}}", List.of(), List.of())).block().id();

        locationService.updateLocation(pony, LocationRequest.builder().name("Prancing Pony " + tag).type("Inn")
                .seriesIds(List.of(seriesId)).description("Kept by {{Barliman" + tag + "}}").build()).block();
        Long frodo = characterService.createCharacter(CharacterRequest.builder().seriesId(seriesId).firstName("Frodo" + tag)
                .biography("Carries {{Ring " + tag + "}} and stays at {{Prancing Pony " + tag + "}}").build()).block().getId();
        Long party = eventService.createEvent(EventRequest.builder().name("Party " + tag).type("Misc").seriesIds(List.of(seriesId))
                .description("{{Frodo" + tag + "}} leaves").build()).block().getId();

        assertThat(references(butterbur)).extracting(MentionReference::sourceType, MentionReference::sourceTitle)
                .containsExactly(tuple(MentionSourceType.LOCATION, "Prancing Pony " + tag));
        // One entry per description, by kind of source.
        assertThat(references(pony)).extracting(MentionReference::sourceType, MentionReference::sourceId)
                .containsExactly(tuple(MentionSourceType.CHARACTER, frodo), tuple(MentionSourceType.OBJECT, ring));
        assertThat(references(ring)).extracting(MentionReference::sourceType).containsExactly(MentionSourceType.CHARACTER);
        assertThat(references(frodo)).extracting(MentionReference::sourceType, MentionReference::excerpt)
                .containsExactly(tuple(MentionSourceType.EVENT, "Frodo" + tag));

        // Deleting an element deletes the mentions in its description, so it no longer shows as a reference.
        eventService.deleteEvent(party).block();
        assertThat(count("SELECT COUNT(*) AS n FROM element_mentions WHERE source_type = 'EVENT' AND source_id = :a AND source_id = :b",
                party, party))
                .isZero();
        assertThat(references(frodo)).isEmpty();
    }

    // --- Fixtures ---

    private Long series() {
        LocalDateTime now = LocalDateTime.now();
        Series series = new Series();
        series.setTitle("Links " + UUID.randomUUID());
        series.setIsDeleted(false);
        series.setCreatedAt(now);
        series.setUpdatedAt(now);
        return seriesRepository.save(series).block().getId();
    }

    private Long character(Long seriesId, String firstName) {
        return characterRepository.save(Character.builder().seriesId(seriesId).firstName(firstName).build()).block().getId();
    }

    private Long location(String name, Long seriesId) {
        return locationService.createLocation(LocationRequest.builder().name(name).type("Inn")
                .seriesIds(seriesId == null ? List.of() : List.of(seriesId)).build()).block().getId();
    }

    private Long event(String name, Long seriesId) {
        return eventService.createEvent(EventRequest.builder().name(name).type("Misc").seriesIds(List.of(seriesId)).build())
                .block().getId();
    }

    private Long object(Long seriesId, String name) {
        return objectService.createObject(new ObjectRequest(seriesId, name, "JEWELRY", null, List.of(), List.of())).block().id();
    }

    private List<Long> targets(MentionSourceType sourceType, Long sourceId, String description) {
        return mentionService.resolveMentions(sourceType, sourceId, description).block().stream()
                .map(mention -> mention.getTargetElementId()).toList();
    }

    private List<MentionReference> references(Long elementId) {
        return mentionService.references(elementId).block();
    }

    private static Long linkId(List<LinkedElement> links, Long otherId) {
        return links.stream().filter(link -> link.id().equals(otherId)).findFirst().orElseThrow().linkId();
    }

    private long count(String query, Long a, Long b) {
        return db.sql(query).bind("a", a).bind("b", b).map(row -> row.get("n", Long.class)).one().block();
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
