package com.storyhelper;

import com.storyhelper.model.Book;
import com.storyhelper.model.Chapter;
import com.storyhelper.model.Character;
import com.storyhelper.model.Series;
import com.storyhelper.repository.BookRepository;
import com.storyhelper.repository.ChapterRepository;
import com.storyhelper.repository.CharacterRepository;
import com.storyhelper.repository.SeriesRepository;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SeriesNavigationPerformanceTests {

    @Autowired
    private WebTestClient webTestClient;

    @Autowired
    private DatabaseClient databaseClient;

    @Autowired
    private SeriesRepository seriesRepository;

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private ChapterRepository chapterRepository;

    @Autowired
    private CharacterRepository characterRepository;

    @BeforeAll
    void seedPerformanceDataset() {
        clearAllData();

        LocalDateTime now = LocalDateTime.now();
        List<Long> seriesIds = new ArrayList<>(100);
        List<Long> bookIds = new ArrayList<>(1000);

        for (int s = 1; s <= 100; s++) {
            Series series = new Series();
            series.setTitle("Perf Series " + s);
            series.setDescription("Performance dataset series " + s);
            series.setIsDeleted(false);
            series.setCreatedAt(now);
            series.setUpdatedAt(now);
            Long seriesId = seriesRepository.save(series).map(Series::getId).block();
            seriesIds.add(seriesId);
        }

        for (Long seriesId : seriesIds) {
            for (int b = 1; b <= 10; b++) {
                Book book = new Book();
                book.setSeriesId(seriesId);
                book.setTitle("Book " + b + " in series " + seriesId);
                book.setDescription("Performance dataset book");
                book.setOrderNumber(b);
                book.setCreatedAt(now);
                book.setUpdatedAt(now);
                Long bookId = bookRepository.save(book).map(Book::getId).block();
                bookIds.add(bookId);
            }
        }

        for (Long bookId : bookIds) {
            for (int c = 1; c <= 10; c++) {
                Chapter chapter = new Chapter();
                chapter.setBookId(bookId);
                chapter.setTitle("Chapter " + c + " in book " + bookId);
                chapter.setDescription("Performance dataset chapter");
                chapter.setOrderNumber(c);
                chapter.setCreatedAt(now);
                chapter.setUpdatedAt(now);
                chapterRepository.save(chapter).block();
            }
        }

        for (int i = 1; i <= 500; i++) {
            Character character = Character.builder()
                    .seriesId(seriesIds.get((i - 1) % seriesIds.size()))
                    .firstName("PerfChar" + i)
                    .lastName("Load")
                    .build();
            characterRepository.save(character).block();
        }
    }

    @Test
    void seriesNavigationMedianLatencyIsUnder500ms() {
        for (int i = 0; i < 5; i++) {
            webTestClient.get()
                    .uri("/api/series")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBodyList(Map.class)
                    .hasSize(100);
        }

        List<Long> durationsMs = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            long start = System.nanoTime();
            webTestClient.get()
                    .uri("/api/series")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBodyList(Map.class)
                    .hasSize(100);
            long elapsedMs = (System.nanoTime() - start) / 1_000_000;
            durationsMs.add(elapsedMs);
        }

        Collections.sort(durationsMs);
        long medianMs = durationsMs.get(durationsMs.size() / 2);
        System.out.println("/api/series median latency (ms): " + medianMs + " with dataset 100/1000/10000/500");

        assertTrue(medianMs < 500,
                "Expected /api/series median latency < 500ms, but was " + medianMs + "ms");
    }

    private void clearAllData() {
        databaseClient.sql("DELETE FROM character_relationships").fetch().rowsUpdated().block();
        databaseClient.sql("DELETE FROM character_chapters").fetch().rowsUpdated().block();
        databaseClient.sql("DELETE FROM character_books").fetch().rowsUpdated().block();
        databaseClient.sql("DELETE FROM chapters").fetch().rowsUpdated().block();
        databaseClient.sql("DELETE FROM books").fetch().rowsUpdated().block();
        databaseClient.sql("DELETE FROM characters").fetch().rowsUpdated().block();
        databaseClient.sql("DELETE FROM series").fetch().rowsUpdated().block();
    }
}
