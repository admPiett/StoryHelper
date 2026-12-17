package com.storyhelper.service;

import com.storyhelper.dto.CalendarDtos.CalendarRequest;
import com.storyhelper.dto.CalendarDtos.CalendarResponse;
import com.storyhelper.dto.CalendarDtos.DateParts;
import com.storyhelper.dto.CalendarDtos.Month;
import com.storyhelper.repository.CalendarStore;
import com.storyhelper.repository.SeriesRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * Custom calendars, which read a series' day numbers as dates with its own weeks, months and years.
 * A series has at most one for now. Dates are stored as day numbers, not in a calendar, so a series
 * could have several later without changing any stored date.
 */
@Service
@RequiredArgsConstructor
public class CalendarService {

    static final int MAX_CALENDARS_PER_SERIES = 1;
    static final int MAX_MONTHS = 100;
    static final int MAX_MONTH_DAYS = 1000;
    static final int MAX_WEEKDAYS = 50;
    static final int MAX_YEAR = 1_000_000;

    private final CalendarStore store;
    private final SeriesRepository seriesRepository;

    public Flux<CalendarResponse> list(Long seriesId) {
        return requireSeries(seriesId).thenMany(store.findBySeries(seriesId));
    }

    public Mono<CalendarResponse> get(Long id) {
        return store.findById(id).switchIfEmpty(notFound(id));
    }

    @Transactional
    public Mono<CalendarResponse> create(Long seriesId, CalendarRequest request) {
        return Mono.defer(() -> {
            Valid valid = validate(request);
            return requireSeries(seriesId)
                    .then(store.countBySeries(seriesId))
                    .flatMap(count -> count >= MAX_CALENDARS_PER_SERIES
                            ? Mono.<Long>error(new ResponseStatusException(HttpStatus.CONFLICT, "This series already has a calendar"))
                            : store.insert(seriesId, valid.name, valid.yearSuffix, valid.dayZero, valid.dayZeroWeekday,
                                    valid.months, valid.weekdays))
                    .flatMap(store::findById);
        });
    }

    @Transactional
    public Mono<CalendarResponse> update(Long id, CalendarRequest request) {
        return Mono.defer(() -> {
            Valid valid = validate(request);
            return get(id)
                    .flatMap(existing -> store.update(id, valid.name, valid.yearSuffix, valid.dayZero, valid.dayZeroWeekday,
                            valid.months, valid.weekdays))
                    .then(Mono.defer(() -> store.findById(id)));
        });
    }

    @Transactional
    public Mono<Void> delete(Long id) {
        return store.delete(id).flatMap(deleted -> deleted == 0 ? notFound(id) : Mono.<Void>empty());
    }

    /**
     * Day d becomes day 0: each of the series' calendars moves day 0 to the date and weekday that day d
     * had, so dates stay where they were.
     */
    public Mono<Void> moveDayZero(Long seriesId, int d) {
        if (d == 0) {
            return Mono.empty();
        }
        return store.findBySeries(seriesId)
                .concatMap(calendar -> store.updateDayZero(calendar.id(),
                        CalendarMath.plusDays(calendar.months(), calendar.dayZero(), d),
                        Math.floorMod(calendar.dayZeroWeekday() + d, calendar.weekdays().size())))
                .then();
    }

    // --- Validation ---

    private record Valid(String name, String yearSuffix, List<Month> months, List<String> weekdays,
                         DateParts dayZero, int dayZeroWeekday) {
    }

    private static Valid validate(CalendarRequest request) {
        if (request == null) {
            throw badRequest("Calendar details are required");
        }
        String name = trimmed(request.name());
        if (name == null) {
            throw badRequest("Name is required");
        }
        if (name.length() > 100) {
            throw badRequest("Name must be at most 100 characters");
        }
        String yearSuffix = trimmed(request.yearSuffix());
        if (yearSuffix != null && yearSuffix.length() > 20) {
            throw badRequest("Year label must be at most 20 characters");
        }

        List<Month> monthsIn = request.months() == null ? List.of() : request.months();
        if (monthsIn.isEmpty() || monthsIn.size() > MAX_MONTHS) {
            throw badRequest("A year needs between 1 and " + MAX_MONTHS + " months");
        }
        List<Month> months = monthsIn.stream().map(month -> {
            String monthName = month == null ? null : trimmed(month.name());
            if (monthName == null) {
                throw badRequest("Every month needs a name");
            }
            if (monthName.length() > 50) {
                throw badRequest("Month names must be at most 50 characters");
            }
            if (month.days() == null || month.days() < 1 || month.days() > MAX_MONTH_DAYS) {
                throw badRequest("\"" + monthName + "\" must have between 1 and " + MAX_MONTH_DAYS + " days");
            }
            return new Month(monthName, month.days());
        }).toList();

        List<String> weekdaysIn = request.weekdays() == null ? List.of() : request.weekdays();
        if (weekdaysIn.isEmpty() || weekdaysIn.size() > MAX_WEEKDAYS) {
            throw badRequest("A week needs between 1 and " + MAX_WEEKDAYS + " days");
        }
        List<String> weekdays = weekdaysIn.stream().map(day -> {
            String dayName = trimmed(day);
            if (dayName == null) {
                throw badRequest("Every day of the week needs a name");
            }
            if (dayName.length() > 50) {
                throw badRequest("Day names must be at most 50 characters");
            }
            return dayName;
        }).toList();

        DateParts dayZero = request.dayZero();
        if (dayZero == null || dayZero.year() == null || dayZero.month() == null || dayZero.day() == null) {
            throw badRequest("Choose the date of day 0");
        }
        if (Math.abs(dayZero.year()) > MAX_YEAR) {
            throw badRequest("Year must be between -" + MAX_YEAR + " and " + MAX_YEAR);
        }
        if (dayZero.month() < 1 || dayZero.month() > months.size()
                || dayZero.day() < 1 || dayZero.day() > months.get(dayZero.month() - 1).days()) {
            throw badRequest("Day 0 must be a date in the calendar");
        }
        int weekday = request.dayZeroWeekday() == null ? 0 : request.dayZeroWeekday();
        if (weekday < 0 || weekday >= weekdays.size()) {
            throw badRequest("Choose which day of the week day 0 falls on");
        }
        return new Valid(name, yearSuffix, months, weekdays, dayZero, weekday);
    }

    private static String trimmed(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private Mono<Void> requireSeries(Long seriesId) {
        return seriesRepository.findById(seriesId)
                .filter(series -> !Boolean.TRUE.equals(series.getIsDeleted()))
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "Series not found with id: " + seriesId)))
                .then();
    }

    private static <T> Mono<T> notFound(Long id) {
        return Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "Calendar not found with id: " + id));
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
