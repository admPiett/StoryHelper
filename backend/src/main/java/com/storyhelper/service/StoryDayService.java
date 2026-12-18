package com.storyhelper.service;

import com.storyhelper.model.Chapter;
import com.storyhelper.repository.BookRepository;
import com.storyhelper.repository.ChapterRepository;
import com.storyhelper.repository.RelationshipPeriodRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

/**
 * Story time as day numbers. Each series has one timeline, and day 0 is the start of its first chapter
 * that isn't a prelude (books in order, then chapters in order). Preludes and anything else earlier
 * have negative days.
 *
 * <p>Day numbers are stored as shown, so whenever a change could alter which chapter is first
 * (adding, moving or deleting chapters or books, or marking a prelude), {@link #rebase} renumbers the
 * series: if the new first chapter starts on day d, every chapter, event and period day on the timeline moves
 * by -d and each calendar moves its day 0 to the date day d had. Dates read in a calendar don't change.
 * A first chapter with no day yet is given day 0.
 */
@Service
@RequiredArgsConstructor
public class StoryDayService {

    /** Days are limited to about 27,000 years either side of day 0. */
    public static final int DAY_LIMIT = 10_000_000;

    private final DatabaseClient db;
    private final ChapterRepository chapterRepository;
    private final BookRepository bookRepository;
    private final CalendarService calendarService;
    private final RelationshipPeriodRepository periods;

    /** Checks a start and end day; throws 400. Chapters need a start day if they have an end day. */
    public static void requireDays(Integer startDay, Integer endDay, boolean endNeedsStart) {
        for (Integer day : new Integer[] {startDay, endDay}) {
            if (day != null && Math.abs(day) > DAY_LIMIT) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Days must be between -" + DAY_LIMIT + " and " + DAY_LIMIT);
            }
        }
        if (endNeedsStart && endDay != null && startDay == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Give a start day before an end day");
        }
        if (startDay != null && endDay != null && endDay < startDay) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The end day can't be before the start day");
        }
    }

    /** Marks a chapter as a prelude or not and sets its days, then renumbers the series if day 0 moved. */
    @Transactional
    public Mono<Chapter> setChapterTiming(Long chapterId, boolean prelude, Integer startDay, Integer endDay) {
        return Mono.defer(() -> {
            requireDays(startDay, endDay, true);
            return chapterRepository.findById(chapterId)
                    .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND,
                            "Chapter not found with id: " + chapterId)))
                    .flatMap(chapter -> {
                        chapter.setIsPrelude(prelude);
                        chapter.setStartDay(startDay);
                        chapter.setEndDay(endDay);
                        chapter.setUpdatedAt(LocalDateTime.now());
                        return chapterRepository.save(chapter);
                    })
                    .flatMap(saved -> rebaseForBook(saved.getBookId()).then(chapterRepository.findById(chapterId)));
        });
    }

    /** The chapter that is day 0 in a series: its first chapter that isn't a prelude. */
    public Mono<Long> dayZeroChapterId(Long seriesId) {
        return firstChapter(seriesId).map(FirstChapter::id);
    }

    public Mono<Void> rebaseForBook(Long bookId) {
        return bookRepository.findById(bookId).flatMap(book -> rebase(book.getSeriesId()));
    }

    /** Makes the series' first non-prelude chapter day 0 again, moving everything else with it. */
    public Mono<Void> rebase(Long seriesId) {
        return firstChapter(seriesId).flatMap(first -> {
            if (first.startDay() == null) {
                return db.sql("UPDATE chapters SET start_day = 0 WHERE id = :id").bind("id", first.id()).then();
            }
            int d = first.startDay();
            if (d == 0) {
                return Mono.empty();
            }
            return db.sql("UPDATE chapters SET start_day = start_day - :d, end_day = end_day - :d"
                            + " WHERE book_id IN (SELECT id FROM books WHERE series_id = :series)")
                    .bind("d", d).bind("series", seriesId).then()
                    .then(db.sql("UPDATE events SET start_day = start_day - :d, end_day = end_day - :d"
                                    + " WHERE timeline_series_id = :series")
                            .bind("d", d).bind("series", seriesId).then())
                    .then(periods.shiftDays(seriesId, d))
                    .then(calendarService.moveDayZero(seriesId, d));
        });
    }

    private record FirstChapter(Long id, Integer startDay) {
    }

    private Mono<FirstChapter> firstChapter(Long seriesId) {
        return db.sql("SELECT c.id, c.start_day FROM chapters c JOIN books b ON b.id = c.book_id"
                        + " WHERE b.series_id = :series AND c.is_prelude = FALSE"
                        + " ORDER BY b.order_number, c.order_number LIMIT 1")
                .bind("series", seriesId)
                .map(row -> {
                    Object start = row.get("start_day");
                    return new FirstChapter(((Number) row.get("id")).longValue(),
                            start == null ? null : ((Number) start).intValue());
                })
                .one();
    }
}
