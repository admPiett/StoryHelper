package com.storyhelper;

import com.storyhelper.dto.ElementLinkDtos.LinkRequest;
import com.storyhelper.dto.ElementLinkDtos.LinkedElement;
import com.storyhelper.dto.ElementLinkDtos.NewLinkRequest;
import com.storyhelper.dto.EventRequest;
import com.storyhelper.dto.LocationRequest;
import com.storyhelper.dto.ObjectDtos.ObjectRequest;
import com.storyhelper.dto.OrganizationDtos.OrganizationRequest;
import com.storyhelper.dto.PeriodDtos.BoundRequest;
import com.storyhelper.dto.PeriodDtos.BoundType;
import com.storyhelper.dto.PeriodDtos.PeriodRequest;
import com.storyhelper.model.Character;
import com.storyhelper.model.Series;
import com.storyhelper.repository.CharacterRepository;
import com.storyhelper.repository.SeriesRepository;
import com.storyhelper.service.ElementLinkService;
import com.storyhelper.service.EventService;
import com.storyhelper.service.LocationService;
import com.storyhelper.service.ObjectService;
import com.storyhelper.service.OrganizationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@AutoConfigureWebTestClient
class OrganizationLinkTests {

    @Autowired private OrganizationService organizationService;
    @Autowired private ElementLinkService linkService;
    @Autowired private LocationService locationService;
    @Autowired private EventService eventService;
    @Autowired private ObjectService objectService;
    @Autowired private SeriesRepository seriesRepository;
    @Autowired private CharacterRepository characterRepository;
    @Autowired private WebTestClient webTestClient;

    @Test
    void organizationsLinkToEveryOtherKindFromEitherEnd() {
        Long seriesId = series();
        Long rangers = organization("Rangers", seriesId);
        Long aragorn = character(seriesId, "Aragorn");
        Long bree = locationService.createLocation(LocationRequest.builder().name("Bree " + UUID.randomUUID()).type("Town")
                .seriesIds(List.of(seriesId)).build()).block().getId();
        Long battle = eventService.createEvent(EventRequest.builder().name("Battle " + UUID.randomUUID()).type("Battle")
                .seriesIds(List.of(seriesId)).build()).block().getId();
        Long star = objectService.createObject(new ObjectRequest(seriesId, "Star of the Dúnedain", "JEWELRY", null,
                List.of(), List.of())).block().id();

        linkService.create(aragorn, new NewLinkRequest(rangers, "LEADER", "Chieftain", null)).block();
        linkService.create(rangers, new NewLinkRequest(bree, "BASED_AT", null, null)).block();
        linkService.create(battle, new NewLinkRequest(rangers, "MAJOR_PARTICIPANT", null, null)).block();
        linkService.create(rangers, new NewLinkRequest(star, "SYMBOL", null, null)).block();
        // Without a role, each pair's default.
        linkService.create(rangers, new NewLinkRequest(aragorn, null, null, null)).block();

        assertThat(linkService.linksOf(rangers).block()).extracting(link -> link.kind() + ":" + link.role())
                .containsExactly("CHARACTER:MEMBER", "CHARACTER:LEADER", "LOCATION:BASED_AT",
                        "EVENT:MAJOR_PARTICIPANT", "OBJECT:SYMBOL");
        assertThat(linkService.linksOf(aragorn).block()).extracting(link -> link.name() + ":" + link.role() + ":" + link.notes())
                .containsExactly("Rangers:MEMBER:null", "Rangers:LEADER:Chieftain");
        assertThat(linkService.linksOf(star).block()).extracting(LinkedElement::role).containsExactly("SYMBOL");

        expectStatus(linkService.create(aragorn, new NewLinkRequest(rangers, "KING", null, null)), HttpStatus.BAD_REQUEST,
                "Character–organization link role must be one of: MEMBER, LEADER, FOUNDER, AGENT, ENEMY, OTHER");
        expectStatus(linkService.create(rangers, new NewLinkRequest(bree, "PARENT_OF", null, null)), HttpStatus.BAD_REQUEST,
                "Organization–location link role must be one of: LOCATED_AT, LOCATED_WITHIN, BASED_AT, CONTROLS, OTHER");
    }

    @Test
    void organizationLinksReadAsSeenFromEachEnd() {
        Long seriesId = series();
        Long rangers = organization("Rangers", seriesId);
        Long dunedain = organization("Dúnedain", seriesId);
        Long arnor = organization("Arnor", seriesId);
        Long gondor = organization("Gondor", seriesId);

        // Given from the part's end, and from the parent's: both are stored as PART_OF.
        linkService.create(rangers, new NewLinkRequest(dunedain, "PART_OF", null, null)).block();
        linkService.create(dunedain, new NewLinkRequest(arnor, "PREDECESSOR_OF", null, null)).block();
        linkService.create(arnor, new NewLinkRequest(gondor, "ALLY", null, null)).block();

        assertThat(roles(rangers)).containsExactly("Dúnedain:PART_OF");
        assertThat(roles(dunedain)).containsExactly("Rangers:PARENT_OF", "Arnor:PREDECESSOR_OF");
        assertThat(roles(arnor)).containsExactly("Gondor:ALLY", "Dúnedain:SUCCESSOR_OF");
        assertThat(roles(gondor)).containsExactly("Arnor:ALLY");

        expectStatus(linkService.create(rangers, new NewLinkRequest(gondor, "MEMBER", null, null)), HttpStatus.BAD_REQUEST,
                "Organization–organization link role must be one of: PART_OF, PARENT_OF, ALLY, ENEMY, RIVAL, SUCCESSOR_OF, PREDECESSOR_OF, OTHER");
    }

    @Test
    void changingPartOfToParentOfSwapsTheEndsAndKeepsThePeriod() {
        Long seriesId = series();
        Long guild = organization("Guild", seriesId);
        Long city = organization("City", seriesId);
        Long linkId = linkService.create(guild, new NewLinkRequest(city, "PART_OF", "Chartered",
                new PeriodRequest(seriesId, day(10), day(40)))).block().get(0).linkId();

        // From the guild's page, the city becomes part of the guild.
        List<LinkedElement> fromGuild = linkService.update(guild, linkId, new LinkRequest("PARENT_OF", "Chartered",
                new PeriodRequest(seriesId, day(10), day(40)))).block();
        assertThat(fromGuild).extracting(link -> link.linkId() + ":" + link.role()).containsExactly(linkId + ":PARENT_OF");
        assertThat(fromGuild.get(0).period().start().resolvedDay()).isEqualTo(10);
        assertThat(roles(city)).containsExactly("Guild:PART_OF");

        // Changed from the other end, to a role that reads the same both ways.
        linkService.update(city, linkId, new LinkRequest("RIVAL", null, null)).block();
        assertThat(roles(guild)).containsExactly("City:RIVAL");
        assertThat(roles(city)).containsExactly("Guild:RIVAL");
        assertThat(linkService.linksOf(city).block().get(0).period()).isNull();
    }

    @Test
    void partOfLinksCantLoop() {
        Long seriesId = series();
        Long company = organization("Company", seriesId);
        Long regiment = organization("Regiment", seriesId);
        Long army = organization("Army", seriesId);
        linkService.create(company, new NewLinkRequest(regiment, "PART_OF", null, null)).block();
        linkService.create(army, new NewLinkRequest(regiment, "PARENT_OF", null, null)).block();

        expectStatus(linkService.create(army, new NewLinkRequest(company, "PART_OF", null, null)), HttpStatus.BAD_REQUEST,
                "\"Army\" can't be part of \"Company\": \"Company\" is already part of \"Army\"");
        expectStatus(linkService.create(company, new NewLinkRequest(regiment, "PARENT_OF", null, null)), HttpStatus.BAD_REQUEST,
                "already part of");
        // Other roles may go either way.
        Long rivalry = linkService.create(army, new NewLinkRequest(company, "RIVAL", null, null)).block().stream()
                .filter(link -> link.id().equals(company)).findFirst().orElseThrow().linkId();
        expectStatus(linkService.update(army, rivalry, new LinkRequest("PART_OF", null, null)), HttpStatus.BAD_REQUEST,
                "already part of");

        // Turning a link round is checked without the link itself: the regiment can contain the company...
        Long companyInRegiment = linkService.linksOf(company).block().get(0).linkId();
        linkService.update(company, companyInRegiment, new LinkRequest("PARENT_OF", null, null)).block();
        assertThat(roles(regiment)).contains("Company:PART_OF", "Army:PART_OF");
        // ...and then the army, which no longer contains the company, can be part of it.
        linkService.update(army, rivalry, new LinkRequest("PART_OF", null, null)).block();
        assertThat(roles(company)).contains("Army:PARENT_OF");
    }

    @Test
    void linksAreMadeOverHttpWithTheRoleSeenFromThePath() {
        Long seriesId = series();
        Long rangers = organization("Rangers", seriesId);
        Long dunedain = organization("Dúnedain", seriesId);

        webTestClient.post().uri("/api/elements/{id}/links", dunedain)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("otherId", rangers, "role", "PARENT_OF"))
                .exchange()
                .expectStatus().is2xxSuccessful()
                .expectBody()
                .jsonPath("$[0].role").isEqualTo("PARENT_OF")
                .jsonPath("$[0].kind").isEqualTo("ORGANIZATION");

        webTestClient.get().uri("/api/elements/{id}/links", rangers)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$[0].role").isEqualTo("PART_OF")
                .jsonPath("$[0].name").isEqualTo("Dúnedain");
    }

    // --- Helpers ---

    private List<String> roles(Long elementId) {
        return linkService.linksOf(elementId).block().stream().map(link -> link.name() + ":" + link.role()).toList();
    }

    private Long organization(String name, Long seriesId) {
        return organizationService.createOrganization(new OrganizationRequest(name, "OTHER", null,
                List.of(seriesId), List.of(), List.of())).block().id();
    }

    private static BoundRequest day(int day) {
        return new BoundRequest(BoundType.DAY, day, null, null, null, null);
    }

    private Long series() {
        LocalDateTime now = LocalDateTime.now();
        Series series = new Series();
        series.setTitle("Organization links " + UUID.randomUUID());
        series.setIsDeleted(false);
        series.setCreatedAt(now);
        series.setUpdatedAt(now);
        return seriesRepository.save(series).block().getId();
    }

    private Long character(Long seriesId, String firstName) {
        Character character = new Character();
        character.setSeriesId(seriesId);
        character.setFirstName(firstName);
        return characterRepository.save(character).block().getId();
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
