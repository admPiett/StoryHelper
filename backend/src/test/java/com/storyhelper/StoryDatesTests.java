package com.storyhelper;

import com.storyhelper.dto.CalendarDtos.CalendarRequest;
import com.storyhelper.dto.CalendarDtos.CalendarResponse;
import com.storyhelper.dto.CalendarDtos.DateParts;
import com.storyhelper.dto.CalendarDtos.Month;
import com.storyhelper.dto.EventRequest;
import com.storyhelper.model.Series;
import com.storyhelper.repository.ChapterRepository;
import com.storyhelper.repository.SeriesRepository;
import com.storyhelper.service.BookService;
import com.storyhelper.service.CalendarMath;
import com.storyhelper.service.CalendarService;
import com.storyhelper.service.ChapterPageService;
import com.storyhelper.service.ChapterService;
import com.storyhelper.service.EventService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class StoryDatesTests {

    @Autowired private ChapterPageService chapterPageService;
    @Autowired private ChapterService chapterService;
    @Autowired private BookService bookService;
    @Autowired private CalendarService calendarService;
    @Autowired private EventService eventService;
    @Autowired private SeriesRepository seriesRepository;
    @Autowired private ChapterRepository chapterRepository;

    private static final List<Month> MONTHS = List.of(new Month("Frost", 30), new Month("Thaw", 31), new Month("Sun", 30));
    private static final List<String> WEEK = List.of("Moonday", "Treeday", "Fireday", "Starday", "Restday");

    // --- Day 0 ---

    @Test
    void theFirstChapterIsDayZero() {
        Long seriesId = series();
        Long bookId = bookService.createBook(seriesId, "Book one", null, 1).block().getId();
        Long first = chapterService.createChapter(bookId, "Arrival", null, 1).block().getId();
        Long second = chapterService.createChapter(bookId, "Next morning", null, 2).block().getId();

        assertThat(day(first)).isEqualTo(0);
        assertThat(day(second)).isNull();
        var page = chapterPageService.getPage(first).block();
        assertThat(page.chapter().dayZero()).isTrue();
        assertThat(chapterPageService.getPage(second).block().chapter().dayZero()).isFalse();
    }

    @Test
    void preludesComeBeforeDayZeroAndEverythingMovesWithIt() {
        Long seriesId = series();
        Long bookId = bookService.createBook(seriesId, "Book one", null, 1).block().getId();
        Long prologue = chapterService.createChapter(bookId, "Long ago", null, 1).block().getId();
        Long arrival = chapterService.createChapter(bookId, "Arrival", null, 2).block().getId();
        Long later = chapterService.createChapter(bookId, "A week later", null, 3).block().getId();
        chapterPageService.saveTiming(later, false, 7, 8).block();
        Long event = eventService.createEvent(EventRequest.builder().name("Storm").type("Misc")
                .seriesIds(List.of(seriesId)).startDay(3).build()).block().getId();
        CalendarResponse calendar = calendarService.create(seriesId, calendar(new DateParts(100, 2, 10), 1)).block();

        // The prologue becomes a prelude ten years earlier: Arrival, not the prologue, is now day 0.
        // Arrival was undated until now, sharing day 0 with the prologue; it takes day 0 and nothing moves.
        chapterPageService.saveTiming(prologue, true, -910, null).block();
        assertThat(day(prologue)).isEqualTo(-910);
        assertThat(day(arrival)).isEqualTo(0);
        assertThat(day(later)).isEqualTo(7);

        // Arrival moves after "A week later", which becomes the first chapter: day 7 becomes day 0.
        chapterService.updateChapter(arrival, "Arrival", null, 3).block();
        assertThat(day(later)).isEqualTo(0);
        assertThat(endDay(later)).isEqualTo(1);
        assertThat(day(arrival)).isEqualTo(-7);
        assertThat(day(prologue)).isEqualTo(-917);
        assertThat(eventService.getEventDetail(event).block().getStartDay()).isEqualTo(-4);

        // The calendar's day 0 moved seven days on, so every date reads the same as before.
        CalendarResponse moved = calendarService.get(calendar.id()).block();
        assertThat(moved.dayZero()).isEqualTo(new DateParts(100, 2, 17));
        assertThat(moved.dayZeroWeekday()).isEqualTo((1 + 7) % WEEK.size());
    }

    @Test
    void deletingTheDayZeroChapterMakesTheNextOneDayZero() {
        Long seriesId = series();
        Long bookId = bookService.createBook(seriesId, "Book one", null, 1).block().getId();
        Long first = chapterService.createChapter(bookId, "One", null, 1).block().getId();
        Long second = chapterService.createChapter(bookId, "Two", null, 2).block().getId();
        chapterPageService.saveTiming(second, false, 5, null).block();

        chapterService.deleteChapter(first).block();
        assertThat(day(second)).isEqualTo(0);
    }

    @Test
    void chapterDaysAreChecked() {
        Long seriesId = series();
        Long bookId = bookService.createBook(seriesId, "Book one", null, 1).block().getId();
        Long chapter = chapterService.createChapter(bookId, "One", null, 1).block().getId();
        expectStatus(chapterPageService.saveTiming(chapter, false, 5, 2), HttpStatus.BAD_REQUEST, "end day can't be before");
        expectStatus(chapterPageService.saveTiming(chapter, false, null, 2), HttpStatus.BAD_REQUEST, "start day before an end day");
        expectStatus(chapterPageService.saveTiming(chapter, false, 20_000_000, null), HttpStatus.BAD_REQUEST, "Days must be between");
    }

    // --- Events ---

    @Test
    void eventDaysAreOnTheTimelineOfALinkedSeries() {
        Long one = series();
        Long two = series();
        expectStatus(eventService.createEvent(EventRequest.builder().name("Lost").type("Misc").startDay(1).build()),
                HttpStatus.BAD_REQUEST, "Link the event to a series");
        expectStatus(eventService.createEvent(EventRequest.builder().name("Both").type("Misc").startDay(1)
                .seriesIds(List.of(one, two)).build()), HttpStatus.BAD_REQUEST, "Choose which series' timeline");
        expectStatus(eventService.createEvent(EventRequest.builder().name("Elsewhere").type("Misc").startDay(1)
                .seriesIds(List.of(one)).timelineSeriesId(two).build()), HttpStatus.BAD_REQUEST, "a series the event is linked to");

        var event = eventService.createEvent(EventRequest.builder().name("Both").type("Misc").startDay(1)
                .seriesIds(List.of(one, two)).timelineSeriesId(two).build()).block();
        assertThat(event.getTimelineSeriesId()).isEqualTo(two);
    }

    // --- Calendars ---

    @Test
    void aSeriesHasOneCalendarForNow() {
        Long seriesId = series();
        CalendarResponse created = calendarService.create(seriesId, calendar(new DateParts(-3, 3, 30), 4)).block();
        assertThat(created.daysPerYear()).isEqualTo(91);
        assertThat(created.weekdays()).containsExactlyElementsOf(WEEK);
        assertThat(created.months()).extracting(Month::name).containsExactly("Frost", "Thaw", "Sun");
        assertThat(calendarService.list(seriesId).collectList().block()).hasSize(1);

        expectStatus(calendarService.create(seriesId, calendar(new DateParts(1, 1, 1), 0)), HttpStatus.CONFLICT, "already has a calendar");

        CalendarResponse updated = calendarService.update(created.id(), new CalendarRequest("Shire Reckoning", "SR",
                List.of(new Month("Afteryule", 30)), List.of("Sterday", "Sunday"), new DateParts(1400, 1, 2), 1)).block();
        assertThat(updated.name()).isEqualTo("Shire Reckoning");
        assertThat(updated.yearSuffix()).isEqualTo("SR");
        assertThat(updated.months()).hasSize(1);

        calendarService.delete(created.id()).block();
        assertThat(calendarService.list(seriesId).collectList().block()).isEmpty();
    }

    @Test
    void calendarsAreChecked() {
        Long seriesId = series();
        expectStatus(calendarService.create(seriesId, new CalendarRequest(" ", null, MONTHS, WEEK, new DateParts(1, 1, 1), 0)),
                HttpStatus.BAD_REQUEST, "Name is required");
        expectStatus(calendarService.create(seriesId, new CalendarRequest("C", null, List.of(), WEEK, new DateParts(1, 1, 1), 0)),
                HttpStatus.BAD_REQUEST, "months");
        expectStatus(calendarService.create(seriesId, new CalendarRequest("C", null, List.of(new Month("M", 0)), WEEK,
                new DateParts(1, 1, 1), 0)), HttpStatus.BAD_REQUEST, "between 1 and");
        expectStatus(calendarService.create(seriesId, new CalendarRequest("C", null, MONTHS, List.of(), new DateParts(1, 1, 1), 0)),
                HttpStatus.BAD_REQUEST, "A week needs");
        expectStatus(calendarService.create(seriesId, calendar(new DateParts(1, 2, 32), 0)),
                HttpStatus.BAD_REQUEST, "Day 0 must be a date in the calendar");
        expectStatus(calendarService.create(seriesId, calendar(new DateParts(1, 1, 1), 5)),
                HttpStatus.BAD_REQUEST, "day of the week");
        expectStatus(calendarService.create(Long.MAX_VALUE, calendar(new DateParts(1, 1, 1), 0)),
                HttpStatus.NOT_FOUND, "Series not found");
    }

    @Test
    void calendarArithmeticCrossesMonthsAndYearsBothWays() {
        DateParts start = new DateParts(100, 1, 1);
        assertThat(CalendarMath.plusDays(MONTHS, start, 30)).isEqualTo(new DateParts(100, 2, 1));
        assertThat(CalendarMath.plusDays(MONTHS, start, 91)).isEqualTo(new DateParts(101, 1, 1));
        assertThat(CalendarMath.plusDays(MONTHS, start, -1)).isEqualTo(new DateParts(99, 3, 30));
        assertThat(CalendarMath.plusDays(MONTHS, new DateParts(0, 1, 1), -91)).isEqualTo(new DateParts(-1, 1, 1));
    }

    // --- Helpers ---

    private static CalendarRequest calendar(DateParts dayZero, int weekday) {
        return new CalendarRequest("Elven Reckoning", null, MONTHS, WEEK, dayZero, weekday);
    }

    private Integer day(Long chapterId) {
        return chapterRepository.findById(chapterId).block().getStartDay();
    }

    private Integer endDay(Long chapterId) {
        return chapterRepository.findById(chapterId).block().getEndDay();
    }

    private Long series() {
        LocalDateTime now = LocalDateTime.now();
        Series series = new Series();
        series.setTitle("Dates " + UUID.randomUUID());
        series.setIsDeleted(false);
        series.setCreatedAt(now);
        series.setUpdatedAt(now);
        return seriesRepository.save(series).block().getId();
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
