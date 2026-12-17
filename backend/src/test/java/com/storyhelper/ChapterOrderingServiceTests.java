package com.storyhelper;

import com.storyhelper.exception.ContiguousOrderingException;
import com.storyhelper.model.Book;
import com.storyhelper.model.Chapter;
import com.storyhelper.model.Series;
import com.storyhelper.repository.BookRepository;
import com.storyhelper.repository.ChapterRepository;
import com.storyhelper.repository.SeriesRepository;
import com.storyhelper.service.ChapterService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class ChapterOrderingServiceTests {

    @Autowired
    private ChapterService chapterService;

    @Autowired
    private ChapterRepository chapterRepository;

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private SeriesRepository seriesRepository;

    @Test
    void deletingAChapterClosesTheGapSoNewChaptersCanBeAppended() {
        Long bookId = bookWithChapters("A", "B", "C");

        chapterService.deleteChapter(chapterAt(bookId, 2).getId()).block();
        assertOrder(bookId, "A", "C");

        chapterService.createChapter(bookId, "D", null, 3).block();
        assertOrder(bookId, "A", "C", "D");
    }

    @Test
    void creatingAChapterInTheMiddleShiftsLaterChaptersDown() {
        Long bookId = bookWithChapters("A", "B", "C");

        chapterService.createChapter(bookId, "New", null, 2).block();
        assertOrder(bookId, "A", "New", "B", "C");
    }

    @Test
    void movingAChapterLaterShiftsTheChaptersInBetweenUp() {
        Long bookId = bookWithChapters("A", "B", "C", "D");

        chapterService.updateChapter(chapterAt(bookId, 1).getId(), "A", null, 3).block();
        assertOrder(bookId, "B", "C", "A", "D");
    }

    @Test
    void movingAChapterEarlierShiftsTheChaptersInBetweenDown() {
        Long bookId = bookWithChapters("A", "B", "C", "D");

        chapterService.updateChapter(chapterAt(bookId, 4).getId(), "D", null, 2).block();
        assertOrder(bookId, "A", "D", "B", "C");
    }

    @Test
    void orderNumbersOutsideTheBookAreRejected() {
        Long bookId = bookWithChapters("A", "B");

        StepVerifier.create(chapterService.updateChapter(chapterAt(bookId, 1).getId(), "A", null, 3))
                .expectError(ContiguousOrderingException.class)
                .verify();
        StepVerifier.create(chapterService.createChapter(bookId, "Far", null, 4))
                .expectError(ContiguousOrderingException.class)
                .verify();
        assertOrder(bookId, "A", "B");
    }

    @Test
    void creatingAChapterInAMissingBookIsRejected() {
        StepVerifier.create(chapterService.createChapter(Long.MAX_VALUE, "Lost", null, 1))
                .expectError(IllegalArgumentException.class)
                .verify();
    }

    @Test
    void failedMoveRollsBackTheSiblingShift() {
        Long bookId = bookWithChapters("A", "B", "C");

        // The shift runs before mention resolution fails on the unknown name,
        // so without a transaction B and C would be left renumbered.
        StepVerifier.create(chapterService.updateChapter(chapterAt(bookId, 1).getId(), "A",
                        "Meets {{Nobody " + UUID.randomUUID() + "}}", 3))
                .expectError(IllegalArgumentException.class)
                .verify();
        assertOrder(bookId, "A", "B", "C");
    }

    private Long bookWithChapters(String... titles) {
        Series series = new Series();
        series.setTitle("Chapter ordering " + UUID.randomUUID());
        series.setIsDeleted(false);
        series.setCreatedAt(LocalDateTime.now());
        series.setUpdatedAt(LocalDateTime.now());
        Long seriesId = seriesRepository.save(series).map(Series::getId).block();

        Book book = new Book();
        book.setSeriesId(seriesId);
        book.setTitle("Book");
        book.setOrderNumber(1);
        book.setCreatedAt(LocalDateTime.now());
        book.setUpdatedAt(LocalDateTime.now());
        Long bookId = bookRepository.save(book).map(Book::getId).block();

        Flux.range(0, titles.length)
                .concatMap(i -> {
                    Chapter chapter = new Chapter();
                    chapter.setBookId(bookId);
                    chapter.setTitle(titles[i]);
                    chapter.setOrderNumber(i + 1);
                    chapter.setCreatedAt(LocalDateTime.now());
                    chapter.setUpdatedAt(LocalDateTime.now());
                    return chapterRepository.save(chapter);
                })
                .blockLast();
        return bookId;
    }

    private Chapter chapterAt(Long bookId, int order) {
        return chapterRepository.findByBookIdAndOrderNumber(bookId, order).block();
    }

    private void assertOrder(Long bookId, String... expectedTitles) {
        List<Chapter> chapters = chapterService.getChaptersByBookId(bookId).collectList().block();
        assertThat(chapters).extracting(Chapter::getTitle).containsExactly(expectedTitles);
        assertThat(chapters).extracting(Chapter::getOrderNumber)
                .containsExactlyElementsOf(IntStream.rangeClosed(1, expectedTitles.length).boxed().toList());
    }
}
