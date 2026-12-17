package com.storyhelper.repository;

import com.storyhelper.dto.CalendarDtos.CalendarResponse;
import com.storyhelper.dto.CalendarDtos.DateParts;
import com.storyhelper.dto.CalendarDtos.Month;
import io.r2dbc.spi.Readable;
import lombok.RequiredArgsConstructor;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.List;

/** Calendars with their months and weekdays, which are always written together. */
@Repository
@RequiredArgsConstructor
public class CalendarStore {

    private final DatabaseClient db;

    /** The calendar row without its months and weekdays. */
    public record Header(Long id, Long seriesId, String name, String yearSuffix, DateParts dayZero, int dayZeroWeekday,
                         LocalDateTime createdAt, LocalDateTime updatedAt) {
    }

    public Flux<CalendarResponse> findBySeries(Long seriesId) {
        return db.sql("SELECT * FROM calendars WHERE series_id = :series ORDER BY id")
                .bind("series", seriesId)
                .map(CalendarStore::header)
                .all()
                .concatMap(this::complete);
    }

    public Mono<CalendarResponse> findById(Long id) {
        return db.sql("SELECT * FROM calendars WHERE id = :id")
                .bind("id", id)
                .map(CalendarStore::header)
                .one()
                .flatMap(this::complete);
    }

    public Mono<Long> countBySeries(Long seriesId) {
        return db.sql("SELECT COUNT(*) AS n FROM calendars WHERE series_id = :series")
                .bind("series", seriesId)
                .map(row -> ((Number) row.get("n")).longValue())
                .one();
    }

    public Mono<Long> insert(Long seriesId, String name, String yearSuffix, DateParts dayZero, int dayZeroWeekday,
                             List<Month> months, List<String> weekdays) {
        LocalDateTime now = LocalDateTime.now();
        return bindNullable(db.sql("INSERT INTO calendars (series_id, name, year_suffix, day_zero_year, day_zero_month,"
                        + " day_zero_day, day_zero_weekday, created_at, updated_at)"
                        + " VALUES (:series, :name, :suffix, :year, :month, :day, :weekday, :now, :now)")
                .bind("series", seriesId)
                .bind("name", name), "suffix", yearSuffix)
                .bind("year", dayZero.year())
                .bind("month", dayZero.month())
                .bind("day", dayZero.day())
                .bind("weekday", dayZeroWeekday)
                .bind("now", now)
                .filter(statement -> statement.returnGeneratedValues("id"))
                .map(row -> ((Number) row.get("id")).longValue())
                .one()
                .flatMap(id -> replaceParts(id, months, weekdays).thenReturn(id));
    }

    public Mono<Void> update(Long id, String name, String yearSuffix, DateParts dayZero, int dayZeroWeekday,
                             List<Month> months, List<String> weekdays) {
        return updateHeader(id, name, yearSuffix, dayZero, dayZeroWeekday)
                .then(replaceParts(id, months, weekdays));
    }

    /** Moves day 0 to another date and weekday, keeping everything else. */
    public Mono<Void> updateDayZero(Long id, DateParts dayZero, int dayZeroWeekday) {
        return db.sql("UPDATE calendars SET day_zero_year = :year, day_zero_month = :month, day_zero_day = :day,"
                        + " day_zero_weekday = :weekday WHERE id = :id")
                .bind("year", dayZero.year())
                .bind("month", dayZero.month())
                .bind("day", dayZero.day())
                .bind("weekday", dayZeroWeekday)
                .bind("id", id)
                .then();
    }

    public Mono<Long> delete(Long id) {
        return db.sql("DELETE FROM calendars WHERE id = :id").bind("id", id).fetch().rowsUpdated();
    }

    private Mono<Void> updateHeader(Long id, String name, String yearSuffix, DateParts dayZero, int dayZeroWeekday) {
        return bindNullable(db.sql("UPDATE calendars SET name = :name, year_suffix = :suffix, day_zero_year = :year,"
                        + " day_zero_month = :month, day_zero_day = :day, day_zero_weekday = :weekday, updated_at = :now"
                        + " WHERE id = :id")
                .bind("name", name), "suffix", yearSuffix)
                .bind("year", dayZero.year())
                .bind("month", dayZero.month())
                .bind("day", dayZero.day())
                .bind("weekday", dayZeroWeekday)
                .bind("now", LocalDateTime.now())
                .bind("id", id)
                .then();
    }

    private Mono<Void> replaceParts(Long id, List<Month> months, List<String> weekdays) {
        Mono<Void> clear = db.sql("DELETE FROM calendar_months WHERE calendar_id = :id").bind("id", id).then()
                .then(db.sql("DELETE FROM calendar_weekdays WHERE calendar_id = :id").bind("id", id).then());
        Flux<Void> monthRows = Flux.range(0, months.size()).concatMap(i -> db.sql(
                        "INSERT INTO calendar_months (calendar_id, position, name, days) VALUES (:id, :position, :name, :days)")
                .bind("id", id)
                .bind("position", i)
                .bind("name", months.get(i).name())
                .bind("days", months.get(i).days())
                .then());
        Flux<Void> weekdayRows = Flux.range(0, weekdays.size()).concatMap(i -> db.sql(
                        "INSERT INTO calendar_weekdays (calendar_id, position, name) VALUES (:id, :position, :name)")
                .bind("id", id)
                .bind("position", i)
                .bind("name", weekdays.get(i))
                .then());
        return clear.thenMany(monthRows).thenMany(weekdayRows).then();
    }

    private Mono<CalendarResponse> complete(Header header) {
        Mono<List<Month>> months = db.sql("SELECT name, days FROM calendar_months WHERE calendar_id = :id ORDER BY position")
                .bind("id", header.id())
                .map(row -> new Month(row.get("name", String.class), ((Number) row.get("days")).intValue()))
                .all()
                .collectList();
        Mono<List<String>> weekdays = db.sql("SELECT name FROM calendar_weekdays WHERE calendar_id = :id ORDER BY position")
                .bind("id", header.id())
                .map(row -> row.get("name", String.class))
                .all()
                .collectList();
        return Mono.zip(months, weekdays).map(t -> new CalendarResponse(header.id(), header.seriesId(), header.name(),
                header.yearSuffix(), t.getT1(), t.getT2(), header.dayZero(), header.dayZeroWeekday(),
                t.getT1().stream().mapToInt(Month::days).sum(), header.createdAt(), header.updatedAt()));
    }

    private static Header header(Readable row) {
        return new Header(
                ((Number) row.get("id")).longValue(),
                ((Number) row.get("series_id")).longValue(),
                row.get("name", String.class),
                row.get("year_suffix", String.class),
                new DateParts(intOf(row, "day_zero_year"), intOf(row, "day_zero_month"), intOf(row, "day_zero_day")),
                intOf(row, "day_zero_weekday"),
                row.get("created_at", LocalDateTime.class),
                row.get("updated_at", LocalDateTime.class));
    }

    private static int intOf(Readable row, String column) {
        return ((Number) row.get(column)).intValue();
    }

    private static DatabaseClient.GenericExecuteSpec bindNullable(DatabaseClient.GenericExecuteSpec spec, String name, String value) {
        return value == null ? spec.bindNull(name, String.class) : spec.bind(name, value);
    }
}
