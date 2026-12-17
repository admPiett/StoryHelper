package com.storyhelper;

import com.storyhelper.service.ChapterService;
import com.storyhelper.model.Book;
import com.storyhelper.model.Series;
import com.storyhelper.repository.BookRepository;
import com.storyhelper.repository.SeriesRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@SpringBootTest
@AutoConfigureWebTestClient
class ChapterPagesApiTests {

    @Autowired private WebTestClient webTestClient;
    @Autowired private ChapterService chapterService;
    @Autowired private SeriesRepository seriesRepository;
    @Autowired private BookRepository bookRepository;

    @Test
    void aLongChapterCanBeSavedAndVersionedOverHttp() {
        Long chapterId = chapter();
        // Well over WebFlux's default 256 KB request limit.
        String longText = "<p>" + "word ".repeat(120_000) + "</p>";

        webTestClient.post().uri("/api/chapters/{id}/documents/text/versions", chapterId)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("content", longText, "label", "Full draft"))
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.versionNumber").isEqualTo(1)
                .jsonPath("$.wordCount").isEqualTo(120_000);

        webTestClient.get().uri("/api/chapters/{id}/page", chapterId)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.text.versionCount").isEqualTo(1)
                .jsonPath("$.text.wordCount").isEqualTo(120_000)
                .jsonPath("$.book.title").isEqualTo("The Hobbit");
    }

    @Test
    void unknownChaptersAndDocumentsAre404WithAMessage() {
        webTestClient.get().uri("/api/chapters/{id}/page", Long.MAX_VALUE)
                .exchange()
                .expectStatus().isNotFound()
                .expectBody().jsonPath("$.message").isEqualTo("Chapter not found with id: " + Long.MAX_VALUE);

        webTestClient.get().uri("/api/chapters/{id}/documents/notes", chapter())
                .exchange()
                .expectStatus().isNotFound()
                .expectBody().jsonPath("$.message").isEqualTo("No such document: notes");
    }

    private Long chapter() {
        LocalDateTime now = LocalDateTime.now();
        Series series = new Series();
        series.setTitle("API chapter pages " + UUID.randomUUID());
        series.setIsDeleted(false);
        series.setCreatedAt(now);
        series.setUpdatedAt(now);
        Long seriesId = seriesRepository.save(series).block().getId();
        Book book = new Book();
        book.setSeriesId(seriesId);
        book.setTitle("The Hobbit");
        book.setOrderNumber(1);
        book.setCreatedAt(now);
        book.setUpdatedAt(now);
        Long bookId = bookRepository.save(book).block().getId();
        return chapterService.createChapter(bookId, "An Unexpected Party", null, 1).block().getId();
    }
}
