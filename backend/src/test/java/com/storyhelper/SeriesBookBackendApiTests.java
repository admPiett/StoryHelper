package com.storyhelper;

import com.storyhelper.dto.BookRequest;
import com.storyhelper.dto.CharacterRequest;
import com.storyhelper.dto.SeriesRequest;
import com.storyhelper.model.Book;
import com.storyhelper.model.Character;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class SeriesBookBackendApiTests {

    @Autowired
    private WebTestClient webTestClient;

    @Test
    void booksAreReturnedInOrderForSeries() {
        webTestClient.get()
                .uri(uriBuilder -> uriBuilder.path("/api/books").queryParam("seriesId", 1).build())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$[0].orderNumber").isEqualTo(1)
                .jsonPath("$[1].orderNumber").isEqualTo(2)
                .jsonPath("$[2].orderNumber").isEqualTo(3);
    }

    @Test
    void chaptersAreReturnedInOrderForBook() {
        webTestClient.get()
                .uri(uriBuilder -> uriBuilder.path("/api/chapters").queryParam("bookId", 1).build())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$[0].orderNumber").isEqualTo(1)
                .jsonPath("$[1].orderNumber").isEqualTo(2);
    }

    @Test
    void characterListCanBeFilteredBySeriesId() {
        webTestClient.get()
                .uri(uriBuilder -> uriBuilder.path("/api/characters").queryParam("seriesId", 1).build())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$[0].seriesId").isEqualTo(1);
    }

    @Test
    void seriesNavigationIsBookSelectWhenMultipleBooksExist() {
        webTestClient.get()
                .uri("/api/series/1")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.bookCount").isEqualTo(3)
                .jsonPath("$.nextStep").isEqualTo("BOOK_SELECT");
    }

    @Test
    void seriesNavigationIsBookDirectWhenSingleBookExists() {
        BookRequest request = BookRequest.builder()
                .title("Standalone Test Book")
                .description("single book standalone")
                .orderNumber(1)
                .build();

        Book created = webTestClient.post()
                .uri("/api/books")
                .bodyValue(request)
                .exchange()
                .expectStatus().isCreated()
                .expectBody(Book.class)
                .returnResult()
                .getResponseBody();

        assertNotNull(created);
        assertNotNull(created.getSeriesId());
        assertNotNull(created.getId());

        webTestClient.get()
                .uri("/api/series/{id}", created.getSeriesId())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.bookCount").isEqualTo(1)
                .jsonPath("$.nextStep").isEqualTo("BOOK_DIRECT")
                .jsonPath("$.defaultBookId").isEqualTo(created.getId().intValue());
    }

    @Test
    void createSeriesFromMainScreenWorks() {
        SeriesRequest request = SeriesRequest.builder()
                .title("Main Screen Created Series")
                .description("Created through API test")
                .build();

        webTestClient.post()
                .uri("/api/series")
                .bodyValue(request)
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.id").exists()
                .jsonPath("$.title").isEqualTo("Main Screen Created Series")
                .jsonPath("$.description").isEqualTo("Created through API test");
    }

    @Test
    void createSeriesRejectsCaseInsensitiveDuplicateTitle() {
        SeriesRequest first = SeriesRequest.builder()
                .title("Duplicate Name Series")
                .description("first")
                .build();

        SeriesRequest duplicate = SeriesRequest.builder()
                .title("duplicate name series")
                .description("second")
                .build();

        webTestClient.post()
                .uri("/api/series")
                .bodyValue(first)
                .exchange()
                .expectStatus().isCreated();

        webTestClient.post()
                .uri("/api/series")
                .bodyValue(duplicate)
                .exchange()
                .expectStatus().isEqualTo(409);
    }

    @Test
    void characterUpdatePersistsAllEditableFields() {
        CharacterRequest createRequest = CharacterRequest.builder()
                .seriesId(1L)
                .firstName("Full")
                .lastName("Fields")
                .build();

        Character created = webTestClient.post()
                .uri("/api/characters")
                .bodyValue(createRequest)
                .exchange()
                .expectStatus().isCreated()
                .expectBody(Character.class)
                .returnResult()
                .getResponseBody();

        assertNotNull(created);

        CharacterRequest updateRequest = CharacterRequest.builder()
                .seriesId(created.getSeriesId())
                .firstName("Updated")
                .middleName("Middle")
                .lastName("Character")
                .title("Captain")
                .age(34)
                .biography("Detailed biography")
                .height("6ft")
                .weight("180")
                .gender("Non-binary")
                .eyeColor("Green")
                .hairColor("Black")
                .build();

        webTestClient.put()
                .uri("/api/characters/{id}", created.getId())
                .bodyValue(updateRequest)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.firstName").isEqualTo("Updated")
                .jsonPath("$.middleName").isEqualTo("Middle")
                .jsonPath("$.lastName").isEqualTo("Character")
                .jsonPath("$.title").isEqualTo("Captain")
                .jsonPath("$.age").isEqualTo(34)
                .jsonPath("$.biography").isEqualTo("Detailed biography")
                .jsonPath("$.height").isEqualTo("6ft")
                .jsonPath("$.weight").isEqualTo("180")
                .jsonPath("$.gender").isEqualTo("Non-binary")
                .jsonPath("$.eyeColor").isEqualTo("Green")
                .jsonPath("$.hairColor").isEqualTo("Black");
    }

    @Test
    void characterSeriesAssignmentCannotChangeDuringEdit() {
        SeriesRequest targetSeriesRequest = SeriesRequest.builder()
                .title("Character Edit Target Series")
                .description("target")
                .build();

        Map<String, Object> createdSeries = webTestClient.post()
                .uri("/api/series")
                .bodyValue(targetSeriesRequest)
                .exchange()
                .expectStatus().isCreated()
                .expectBody(Map.class)
                .returnResult()
                .getResponseBody();

        CharacterRequest createRequest = CharacterRequest.builder()
                .seriesId(1L)
                .firstName("Series")
                .lastName("Locked")
                .build();

        Character created = webTestClient.post()
                .uri("/api/characters")
                .bodyValue(createRequest)
                .exchange()
                .expectStatus().isCreated()
                .expectBody(Character.class)
                .returnResult()
                .getResponseBody();

        assertNotNull(created);
        assertNotNull(createdSeries);
        Number targetSeriesId = (Number) createdSeries.get("id");
        assertNotNull(targetSeriesId);

        CharacterRequest illegalUpdate = CharacterRequest.builder()
                .seriesId(targetSeriesId.longValue())
                .firstName("Series")
                .lastName("Changed")
                .build();

        webTestClient.put()
                .uri("/api/characters/{id}", created.getId())
                .bodyValue(illegalUpdate)
                .exchange()
                .expectStatus().isEqualTo(409);
    }
}
