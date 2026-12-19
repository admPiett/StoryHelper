package com.storyhelper;

import com.storyhelper.dto.EventRequest;
import com.storyhelper.dto.LocationRequest;
import com.storyhelper.model.Series;
import com.storyhelper.repository.SeriesRepository;
import com.storyhelper.service.BookService;
import com.storyhelper.service.ChapterService;
import com.storyhelper.service.ElementLinkService;
import com.storyhelper.service.EventService;
import com.storyhelper.service.LocationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The element endpoints over HTTP: the shared list, chapter and book links, links between elements, and mentions. */
@SpringBootTest
@AutoConfigureWebTestClient
class ElementApiTests {

    @Autowired private WebTestClient webTestClient;
    @Autowired private SeriesRepository seriesRepository;
    @Autowired private BookService bookService;
    @Autowired private ChapterService chapterService;
    @Autowired private EventService eventService;
    @Autowired private LocationService locationService;
    @Autowired private ElementLinkService linkService;

    @Test
    void chaptersAndBooksTakeElementsOfAnyKind() {
        Long seriesId = series();
        Long bookId = bookService.createBook(seriesId, "Book one", null, 1).block().getId();
        Long chapterId = chapterService.createChapter(bookId, "Chapter one", null, 1).block().getId();
        Long battle = eventService.createEvent(EventRequest.builder().name("Battle " + UUID.randomUUID()).type("Battle")
                .startDay(3).endDay(4).chapterIds(List.of(chapterId)).build()).block().getId();
        Long inn = locationService.createLocation(LocationRequest.builder().name("Inn " + UUID.randomUUID()).type("Inn").build())
                .block().getId();

        // One list for every kind; only events have days.
        webTestClient.put().uri("/api/chapters/{id}/elements/{elementId}", chapterId, inn)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("role", "MAIN_SETTING", "important", true, "notes", "Where they meet"))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.characters").doesNotExist()
                .jsonPath("$.elements.length()").isEqualTo(2)
                .jsonPath("$.elements[0].id").isEqualTo(inn.intValue())
                .jsonPath("$.elements[0].kind").isEqualTo("LOCATION")
                .jsonPath("$.elements[0].type").isEqualTo("Inn")
                .jsonPath("$.elements[0].role").isEqualTo("MAIN_SETTING")
                .jsonPath("$.elements[0].important").isEqualTo(true)
                .jsonPath("$.elements[0].notes").isEqualTo("Where they meet")
                .jsonPath("$.elements[0].startDay").doesNotExist()
                .jsonPath("$.elements[1].id").isEqualTo(battle.intValue())
                .jsonPath("$.elements[1].kind").isEqualTo("EVENT")
                .jsonPath("$.elements[1].role").isEqualTo("OCCURS")
                .jsonPath("$.elements[1].startDay").isEqualTo(3)
                .jsonPath("$.elements[1].endDay").isEqualTo(4)
                .jsonPath("$.elements[1].timelineSeriesId").isEqualTo(seriesId.intValue());

        // The chapter brought the location into its book and series.
        webTestClient.get().uri(uri -> uri.path("/api/elements").queryParam("bookId", bookId).queryParam("kind", "location").build())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.totalElements").isEqualTo(1)
                .jsonPath("$.content[0].id").isEqualTo(inn.intValue())
                .jsonPath("$.content[0].kind").isEqualTo("LOCATION")
                .jsonPath("$.content[0].seriesIds[0]").isEqualTo(seriesId.intValue());

        webTestClient.delete().uri("/api/books/{id}/elements/{elementId}", bookId, inn)
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.CONFLICT)
                .expectBody().jsonPath("$.message")
                .isEqualTo("This location is still in chapter \"Chapter one\". Remove it from that chapter first.");

        webTestClient.delete().uri("/api/chapters/{id}/elements/{elementId}", chapterId, inn)
                .exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.elements.length()").isEqualTo(1).jsonPath("$.elements[0].kind").isEqualTo("EVENT");

        webTestClient.delete().uri("/api/books/{id}/elements/{elementId}", bookId, inn)
                .exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.elements.length()").isEqualTo(1).jsonPath("$.elements[0].kind").isEqualTo("EVENT");
    }

    @Test
    void unknownElementsAndKindsAreRefusedWithAMessage() {
        Long seriesId = series();
        Long bookId = bookService.createBook(seriesId, "Book one", null, 1).block().getId();

        webTestClient.put().uri("/api/books/{id}/elements/{elementId}", bookId, Long.MAX_VALUE)
                .exchange()
                .expectStatus().isNotFound()
                .expectBody().jsonPath("$.message").isEqualTo("Element not found with id: " + Long.MAX_VALUE);

        webTestClient.get().uri("/api/elements?kind=dragon")
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.message").isEqualTo("Kind must be one of: CHARACTER, LOCATION, EVENT, OBJECT, ORGANIZATION");
    }

    @Test
    void elementsLinkFromEitherEndAndShowWhereTheyreMentioned() {
        Long seriesId = series();
        String tag = UUID.randomUUID().toString().substring(0, 8);
        Long inn = locationService.createLocation(LocationRequest.builder().name("Inn " + tag).type("Inn")
                .seriesIds(List.of(seriesId)).build()).block().getId();
        Long battle = eventService.createEvent(EventRequest.builder().name("Battle " + tag).type("Battle")
                .seriesIds(List.of(seriesId)).description("Fought outside the {{Inn " + tag + "}}").build()).block().getId();

        webTestClient.post().uri("/api/elements/{id}/links", inn)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("otherId", battle, "period", Map.of(
                        "start", Map.of("type", "EVENT", "eventId", battle),
                        "end", Map.of("type", "DAY", "day", 12))))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.length()").isEqualTo(1)
                .jsonPath("$[0].linkId").exists()
                .jsonPath("$[0].id").isEqualTo(battle.intValue())
                .jsonPath("$[0].kind").isEqualTo("EVENT")
                .jsonPath("$[0].type").isEqualTo("Battle")
                .jsonPath("$[0].role").isEqualTo("HAPPENS_AT")
                .jsonPath("$[0].notes").doesNotExist()
                .jsonPath("$[0].sharedSeriesIds[0]").isEqualTo(seriesId.intValue())
                .jsonPath("$[0].period.timelineSeriesId").isEqualTo(seriesId.intValue())
                // The battle has no days yet, so its start resolves to nothing.
                .jsonPath("$[0].period.start.type").isEqualTo("EVENT")
                .jsonPath("$[0].period.start.name").isEqualTo("Battle " + tag)
                .jsonPath("$[0].period.start.edge").isEqualTo("START")
                .jsonPath("$[0].period.start.offset").isEqualTo(0)
                .jsonPath("$[0].period.start.resolvedDay").doesNotExist()
                .jsonPath("$[0].period.end.type").isEqualTo("DAY")
                .jsonPath("$[0].period.end.day").isEqualTo(12)
                .jsonPath("$[0].period.end.resolvedDay").isEqualTo(12)
                .jsonPath("$[0].period.endsBeforeStart").isEqualTo(false);
        Long linkId = linkService.linksOf(inn).block().get(0).linkId();

        webTestClient.put().uri("/api/elements/{id}/links/{linkId}", battle, linkId)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("notes", "Outside the walls"))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$[0].id").isEqualTo(inn.intValue())
                .jsonPath("$[0].kind").isEqualTo("LOCATION")
                .jsonPath("$[0].role").isEqualTo("HAPPENS_AT")
                .jsonPath("$[0].notes").isEqualTo("Outside the walls")
                .jsonPath("$[0].period").doesNotExist();

        webTestClient.post().uri("/api/elements/{id}/links", battle)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("otherId", battle))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.message").isEqualTo("An element can't be linked to itself");

        webTestClient.delete().uri("/api/elements/{id}/links/{linkId}", battle, linkId)
                .exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.length()").isEqualTo(0);
        webTestClient.delete().uri("/api/elements/{id}/links/{linkId}", battle, linkId)
                .exchange()
                .expectStatus().isNotFound()
                .expectBody().jsonPath("$.message").isEqualTo("Link not found with id: " + linkId);

        webTestClient.get().uri("/api/elements/{id}/references", inn)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.length()").isEqualTo(1)
                .jsonPath("$[0].sourceType").isEqualTo("EVENT")
                .jsonPath("$[0].sourceId").isEqualTo(battle.intValue())
                .jsonPath("$[0].sourceTitle").isEqualTo("Battle " + tag);
        webTestClient.get().uri("/api/elements/{id}/references", Long.MAX_VALUE)
                .exchange()
                .expectStatus().isNotFound();

        webTestClient.get().uri(uri -> uri.path("/api/mentions/suggestions").queryParam("q", "inn " + tag)
                        .queryParam("sourceType", "EVENT").queryParam("sourceId", battle).build())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.length()").isEqualTo(1)
                .jsonPath("$[0].elementId").isEqualTo(inn.intValue())
                .jsonPath("$[0].kind").isEqualTo("LOCATION")
                .jsonPath("$[0].name").isEqualTo("Inn " + tag)
                .jsonPath("$[0].type").isEqualTo("Inn");
    }

    private Long series() {
        LocalDateTime now = LocalDateTime.now();
        Series series = new Series();
        series.setTitle("Element API " + UUID.randomUUID());
        series.setIsDeleted(false);
        series.setCreatedAt(now);
        series.setUpdatedAt(now);
        return seriesRepository.save(series).block().getId();
    }
}
