package com.storyhelper;

import com.storyhelper.exception.ContiguousOrderingException;
import com.storyhelper.model.Book;
import com.storyhelper.model.Series;
import com.storyhelper.repository.BookRepository;
import com.storyhelper.repository.SeriesRepository;
import com.storyhelper.service.BookService;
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
class BookOrderingServiceTests {

    @Autowired
    private BookService bookService;

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private SeriesRepository seriesRepository;

    @Test
    void deletingABookClosesTheGapSoNewBooksCanBeAppended() {
        Long seriesId = seriesWithBooks("A", "B", "C");

        Book b = bookAt(seriesId, 2);
        bookService.deleteBook(b.getId()).block();
        assertOrder(seriesId, "A", "C");

        bookService.createBook(seriesId, "D", null, 3).block();
        assertOrder(seriesId, "A", "C", "D");
    }

    @Test
    void creatingABookInTheMiddleShiftsLaterBooksDown() {
        Long seriesId = seriesWithBooks("A", "B", "C");

        bookService.createBook(seriesId, "New", null, 1).block();
        assertOrder(seriesId, "New", "A", "B", "C");
    }

    @Test
    void movingABookLaterShiftsTheBooksInBetweenUp() {
        Long seriesId = seriesWithBooks("A", "B", "C", "D");

        Book a = bookAt(seriesId, 1);
        bookService.updateBook(a.getId(), "A", null, 3).block();
        assertOrder(seriesId, "B", "C", "A", "D");
    }

    @Test
    void movingABookEarlierShiftsTheBooksInBetweenDown() {
        Long seriesId = seriesWithBooks("A", "B", "C", "D");

        Book d = bookAt(seriesId, 4);
        bookService.updateBook(d.getId(), "D", null, 2).block();
        assertOrder(seriesId, "A", "D", "B", "C");
    }

    @Test
    void orderNumbersOutsideTheSeriesAreRejected() {
        Long seriesId = seriesWithBooks("A", "B");
        Book a = bookAt(seriesId, 1);

        StepVerifier.create(bookService.updateBook(a.getId(), "A", null, 3))
                .expectError(ContiguousOrderingException.class)
                .verify();
        StepVerifier.create(bookService.createBook(seriesId, "Far", null, 4))
                .expectError(ContiguousOrderingException.class)
                .verify();
        assertOrder(seriesId, "A", "B");
    }

    @Test
    void failedMoveRollsBackTheSiblingShift() {
        Long seriesId = seriesWithBooks("A", "B", "C");
        Book a = bookAt(seriesId, 1);

        // The shift runs before mention resolution fails on the unknown name,
        // so without a transaction B and C would be left renumbered.
        StepVerifier.create(bookService.updateBook(a.getId(), "A", "Meets {{Nobody " + UUID.randomUUID() + "}}", 3))
                .expectError(IllegalArgumentException.class)
                .verify();
        assertOrder(seriesId, "A", "B", "C");
    }

    @Test
    void failedStandAloneCreateDoesNotLeaveAnOrphanSeries() {
        String title = "Orphan " + UUID.randomUUID();

        // Stand-alone series start empty, so order 2 is invalid after the series is created.
        StepVerifier.create(bookService.createBook(null, title, null, 2))
                .expectError(ContiguousOrderingException.class)
                .verify();

        Long matching = seriesRepository.countByNormalizedTitle(title).block();
        assertThat(matching).isZero();
    }

    private Long seriesWithBooks(String... titles) {
        Series series = new Series();
        series.setTitle("Ordering " + UUID.randomUUID());
        series.setIsDeleted(false);
        series.setCreatedAt(LocalDateTime.now());
        series.setUpdatedAt(LocalDateTime.now());
        Long seriesId = seriesRepository.save(series).map(Series::getId).block();

        Flux.range(0, titles.length)
                .concatMap(i -> {
                    Book book = new Book();
                    book.setSeriesId(seriesId);
                    book.setTitle(titles[i]);
                    book.setOrderNumber(i + 1);
                    book.setCreatedAt(LocalDateTime.now());
                    book.setUpdatedAt(LocalDateTime.now());
                    return bookRepository.save(book);
                })
                .blockLast();
        return seriesId;
    }

    private Book bookAt(Long seriesId, int order) {
        return bookRepository.findBySeriesIdAndOrderNumber(seriesId, order).block();
    }

    private void assertOrder(Long seriesId, String... expectedTitles) {
        List<Book> books = bookService.getBooksBySeriesId(seriesId).collectList().block();
        assertThat(books).extracting(Book::getTitle).containsExactly(expectedTitles);
        assertThat(books).extracting(Book::getOrderNumber)
                .containsExactlyElementsOf(IntStream.rangeClosed(1, expectedTitles.length).boxed().toList());
    }
}
