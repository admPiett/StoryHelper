package com.storyhelper;

import com.storyhelper.dto.ChapterLinkRequest;
import com.storyhelper.dto.MentionSourceType;
import com.storyhelper.dto.OrganizationDtos.OrganizationDetailResponse;
import com.storyhelper.dto.OrganizationDtos.OrganizationRequest;
import com.storyhelper.dto.OrganizationDtos.OrganizationResponse;
import com.storyhelper.model.Character;
import com.storyhelper.model.ElementKind;
import com.storyhelper.model.Series;
import com.storyhelper.repository.CharacterRepository;
import com.storyhelper.repository.OrganizationRepository.Filter;
import com.storyhelper.repository.SeriesRepository;
import com.storyhelper.service.BookPageService;
import com.storyhelper.service.BookService;
import com.storyhelper.service.ChapterPageService;
import com.storyhelper.service.ChapterService;
import com.storyhelper.service.MentionService;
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
class OrganizationTests {

    @Autowired private OrganizationService organizationService;
    @Autowired private MentionService mentionService;
    @Autowired private ChapterPageService chapterPageService;
    @Autowired private BookPageService bookPageService;
    @Autowired private ChapterService chapterService;
    @Autowired private BookService bookService;
    @Autowired private SeriesRepository seriesRepository;
    @Autowired private CharacterRepository characterRepository;
    @Autowired private WebTestClient webTestClient;

    @Test
    void anOrganizationCanBeInSeveralSeriesOrNone() {
        Long first = series("Middle-earth");
        Long second = series("Beleriand");

        OrganizationDetailResponse council = organizationService.createOrganization(new OrganizationRequest(
                "  The White Council ", "council", "Wise of the West", List.of(first, second), List.of(), List.of())).block();
        assertThat(council.name()).isEqualTo("The White Council");
        assertThat(council.type()).isEqualTo("COUNCIL");
        assertThat(council.series()).extracting(s -> s.id()).containsExactlyInAnyOrder(first, second);

        OrganizationDetailResponse loose = organizationService.createOrganization(request("Wandering Guild", "GUILD")).block();
        assertThat(loose.series()).isEmpty();
        assertThat(organizationService.getOrganization(loose.id()).block().name()).isEqualTo("Wandering Guild");

        // Dropping a series moves it out of that series only.
        OrganizationDetailResponse moved = organizationService.updateOrganization(council.id(), new OrganizationRequest(
                "The White Council", "COUNCIL", null, List.of(second), List.of(), List.of())).block();
        assertThat(moved.series()).extracting(s -> s.id()).containsExactly(second);
        assertThat(moved.description()).isNull();
    }

    @Test
    void aChapterBringsItsBookAndSeriesAndDetailsAreKept() {
        Long seriesId = series("Gondor");
        Long bookId = bookService.createBook(seriesId, "The Return of the King", null, 1).block().getId();
        Long chapterId = chapterService.createChapter(bookId, "Minas Tirith", null, 1).block().getId();

        OrganizationDetailResponse army = organizationService.createOrganization(new OrganizationRequest(
                "Army of Gondor", "ARMY", null, List.of(), List.of(), List.of(chapterId))).block();
        assertThat(army.series()).extracting(s -> s.id()).containsExactly(seriesId);
        assertThat(army.books()).extracting(b -> b.id()).containsExactly(bookId);
        assertThat(army.chapters()).extracting(c -> c.title() + " / " + c.bookTitle()).containsExactly("Minas Tirith / The Return of the King");
        assertThat(army.chapters().get(0).role()).isEqualTo("APPEARS");

        chapterPageService.saveElement(chapterId, army.id(), new ChapterLinkRequest("MAJOR", true, "Holds the walls")).block();
        OrganizationDetailResponse updated = organizationService.updateOrganization(army.id(), new OrganizationRequest(
                "Army of Gondor", "ARMY", "Defenders of the city", List.of(seriesId), List.of(bookId), List.of(chapterId))).block();
        assertThat(updated.chapters().get(0).role()).isEqualTo("MAJOR");
        assertThat(updated.chapters().get(0).important()).isTrue();
        assertThat(updated.chapters().get(0).notes()).isEqualTo("Holds the walls");

        // The chapter and book pages list it with the other kinds.
        assertThat(chapterPageService.getPage(chapterId).block().elements(ElementKind.ORGANIZATION))
                .extracting(e -> e.name()).containsExactly("Army of Gondor");
        assertThat(bookPageService.getPage(bookId).block().elements(ElementKind.ORGANIZATION))
                .extracting(e -> e.name()).containsExactly("Army of Gondor");
        expectStatus(bookPageService.removeElement(bookId, army.id()), HttpStatus.CONFLICT, "still in chapter \"Minas Tirith\"");

        // Dropping the chapter unlinks it; the book stays because it's still listed.
        updated = organizationService.updateOrganization(army.id(), new OrganizationRequest(
                "Army of Gondor", "ARMY", null, List.of(seriesId), List.of(bookId), List.of())).block();
        assertThat(updated.chapters()).isEmpty();
        assertThat(updated.books()).hasSize(1);
    }

    @Test
    void namesAreFreeInEachSeriesBookAndAmongUnplaced() {
        Long seriesId = series("Names");
        Long other = series("Elsewhere");
        Long bookId = bookService.createBook(seriesId, "Book", null, 1).block().getId();
        organizationService.createOrganization(new OrganizationRequest("Rangers", "ARMY", null,
                List.of(seriesId), List.of(), List.of())).block();
        // The same name in another series is fine.
        organizationService.createOrganization(new OrganizationRequest("Rangers", "ARMY", null,
                List.of(other), List.of(), List.of())).block();

        expectStatus(organizationService.createOrganization(new OrganizationRequest("rangers ", "CLUB", null,
                List.of(other, seriesId), List.of(), List.of())), HttpStatus.BAD_REQUEST,
                "Another organization in this series is already called \"rangers\"");
        expectStatus(organizationService.createOrganization(new OrganizationRequest("Rangers", "ARMY", null,
                List.of(), List.of(bookId), List.of())), HttpStatus.BAD_REQUEST, "already called");

        String unplaced = "Lonely Club " + UUID.randomUUID();
        Long lonely = organizationService.createOrganization(request(unplaced, "CLUB")).block().id();
        expectStatus(organizationService.createOrganization(request(unplaced.toUpperCase(), "CLUB")), HttpStatus.BAD_REQUEST,
                "Another organization in no series is already called");
        // Renaming it to its own name is fine.
        assertThat(organizationService.updateOrganization(lonely, request(unplaced, "SCHOOL")).block().type()).isEqualTo("SCHOOL");

        expectStatus(organizationService.createOrganization(request(" ", "CLUB")), HttpStatus.BAD_REQUEST, "Name is required");
        expectStatus(organizationService.createOrganization(request("x".repeat(256), "CLUB")), HttpStatus.BAD_REQUEST,
                "Name must be at most 255 characters");
        expectStatus(organizationService.createOrganization(request("Spoons", "SPOON")), HttpStatus.BAD_REQUEST,
                "Type must be one of: ARMY, GOVERNMENT, RELIGIOUS_ORDER, SCHOOL, CLUB, GUILD, COMPANY, NOBLE_HOUSE, "
                        + "SECRET_SOCIETY, COUNCIL, TRIBE, OTHER");
    }

    @Test
    void missingThingsAreNotFound() {
        Long seriesId = series("Missing");
        LocalDateTime now = LocalDateTime.now();
        Series gone = new Series();
        gone.setTitle("Gone " + UUID.randomUUID());
        gone.setIsDeleted(true);
        gone.setCreatedAt(now);
        gone.setUpdatedAt(now);
        Long goneId = seriesRepository.save(gone).block().getId();

        expectStatus(organizationService.createOrganization(new OrganizationRequest("A", "CLUB", null,
                List.of(goneId), List.of(), List.of())), HttpStatus.NOT_FOUND, "Series not found with id: " + goneId);
        expectStatus(organizationService.createOrganization(new OrganizationRequest("A", "CLUB", null,
                List.of(seriesId), List.of(-1L), List.of())), HttpStatus.NOT_FOUND, "Book not found with id: -1");
        expectStatus(organizationService.createOrganization(new OrganizationRequest("A", "CLUB", null,
                List.of(seriesId), List.of(), List.of(-2L))), HttpStatus.NOT_FOUND, "Chapter not found with id: -2");
        expectStatus(organizationService.getOrganization(-3L), HttpStatus.NOT_FOUND, "Organization not found with id: -3");
        expectStatus(organizationService.updateOrganization(-3L, request("A", "CLUB")), HttpStatus.NOT_FOUND, "Organization not found");
        expectStatus(organizationService.deleteOrganization(-3L), HttpStatus.NOT_FOUND, "Organization not found");
    }

    @Test
    void theListFiltersBySeriesBookChapterTypeAndSearch() {
        Long seriesId = series("Filters");
        Long bookId = bookService.createBook(seriesId, "Book", null, 1).block().getId();
        Long chapterId = chapterService.createChapter(bookId, "Chapter", null, 1).block().getId();
        organizationService.createOrganization(new OrganizationRequest("Rangers", "ARMY", "Guard the North",
                List.of(seriesId), List.of(), List.of())).block();
        organizationService.createOrganization(new OrganizationRequest("Entmoot", "COUNCIL", null,
                List.of(), List.of(bookId), List.of())).block();
        organizationService.createOrganization(new OrganizationRequest("Istari", "RELIGIOUS_ORDER", null,
                List.of(), List.of(), List.of(chapterId))).block();

        assertThat(names(new Filter(seriesId, null, null, null, null))).containsExactly("Entmoot", "Istari", "Rangers");
        assertThat(names(new Filter(null, bookId, null, null, null))).containsExactly("Entmoot", "Istari");
        assertThat(names(new Filter(null, null, chapterId, null, null))).containsExactly("Istari");
        assertThat(names(new Filter(seriesId, null, null, "army", null))).containsExactly("Rangers");
        assertThat(names(new Filter(seriesId, null, null, null, "NORTH"))).containsExactly("Rangers");

        OrganizationResponse listed = organizationService.getOrganizations(0, 20, new Filter(null, null, chapterId, null, null))
                .block().getContent().get(0);
        assertThat(listed.seriesIds()).containsExactly(seriesId);
        assertThat(listed.bookCount()).isEqualTo(1);
        assertThat(listed.chapterCount()).isEqualTo(1);

        // Paging.
        var page = organizationService.getOrganizations(1, 2, new Filter(seriesId, null, null, null, null)).block();
        assertThat(page.getContent()).extracting(OrganizationResponse::name).containsExactly("Rangers");
        assertThat(page.getTotalElements()).isEqualTo(3L);
        assertThat(page.getHasPrevious()).isTrue();
        assertThat(page.getHasNext()).isFalse();
    }

    @Test
    void descriptionsMentionAndAreMentioned() {
        Long seriesId = series("Mentions");
        Long aragorn = character(seriesId, "Strider");
        OrganizationDetailResponse rangers = organizationService.createOrganization(new OrganizationRequest(
                "Rangers of the North", "ARMY", "Led by {{Strider}}", List.of(seriesId), List.of(), List.of())).block();

        assertThat(mentionService.references(aragorn).block())
                .extracting(ref -> ref.sourceType() + ":" + ref.sourceTitle())
                .containsExactly(MentionSourceType.ORGANIZATION + ":Rangers of the North");

        // An organization can be mentioned by name too.
        OrganizationDetailResponse dunedain = organizationService.createOrganization(new OrganizationRequest(
                "Dúnedain", "TRIBE", "Their warriors ride as the {{Rangers of the North}}", List.of(seriesId), List.of(), List.of())).block();
        assertThat(mentionService.references(rangers.id()).block())
                .extracting(ref -> ref.sourceTitle()).containsExactly("Dúnedain");

        StepVerifier.create(organizationService.updateOrganization(dunedain.id(), new OrganizationRequest(
                        "Dúnedain", "TRIBE", "{{Nobody at all}}", List.of(seriesId), List.of(), List.of())))
                .expectErrorSatisfies(error -> assertThat(error.getMessage())
                        .contains("must name a character, location, event, object or organization"))
                .verify();
    }

    @Test
    void deletingRemovesItFromBooksAndChapters() {
        Long seriesId = series("Delete");
        Long bookId = bookService.createBook(seriesId, "Book", null, 1).block().getId();
        Long chapterId = chapterService.createChapter(bookId, "Chapter", null, 1).block().getId();
        Long id = organizationService.createOrganization(new OrganizationRequest("Fellowship", "OTHER", null,
                List.of(), List.of(), List.of(chapterId))).block().id();

        organizationService.deleteOrganization(id).block();
        assertThat(chapterPageService.getPage(chapterId).block().elements(ElementKind.ORGANIZATION)).isEmpty();
        assertThat(bookPageService.getPage(bookId).block().elements(ElementKind.ORGANIZATION)).isEmpty();
        expectStatus(organizationService.getOrganization(id), HttpStatus.NOT_FOUND, "Organization not found");
    }

    @Test
    void theEndpointsWorkOverHttp() {
        Long seriesId = series("Http");
        Long id = webTestClient.post().uri("/api/organizations")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("name", "Guild of Weavers", "type", "GUILD", "seriesIds", List.of(seriesId)))
                .exchange()
                .expectStatus().isCreated()
                .expectBody(OrganizationDetailResponse.class)
                .returnResult().getResponseBody().id();

        webTestClient.get().uri(uri -> uri.path("/api/organizations").queryParam("seriesId", seriesId).queryParam("type", "GUILD").build())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.content[0].name").isEqualTo("Guild of Weavers")
                .jsonPath("$.totalElements").isEqualTo(1);

        webTestClient.put().uri("/api/organizations/{id}", id)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("name", "Guild of Dyers", "type", "COMPANY", "seriesIds", List.of(seriesId)))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.name").isEqualTo("Guild of Dyers")
                .jsonPath("$.series[0].id").isEqualTo(seriesId.intValue());

        webTestClient.post().uri("/api/organizations")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("name", "Bad", "type", "NOPE"))
                .exchange()
                .expectStatus().isBadRequest();

        webTestClient.delete().uri("/api/organizations/{id}", id).exchange().expectStatus().isNoContent();
        webTestClient.get().uri("/api/organizations/{id}", id).exchange().expectStatus().isNotFound();
    }

    // --- Helpers ---

    private List<String> names(Filter filter) {
        return organizationService.getOrganizations(0, 20, filter).block().getContent().stream()
                .map(OrganizationResponse::name).toList();
    }

    private static OrganizationRequest request(String name, String type) {
        return new OrganizationRequest(name, type, null, List.of(), List.of(), List.of());
    }

    private Long series(String title) {
        LocalDateTime now = LocalDateTime.now();
        Series series = new Series();
        series.setTitle(title + " " + UUID.randomUUID());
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
