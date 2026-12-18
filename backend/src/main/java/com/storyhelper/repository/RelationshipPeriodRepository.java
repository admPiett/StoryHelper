package com.storyhelper.repository;

import com.storyhelper.dto.PeriodDtos.BoundType;
import com.storyhelper.dto.PeriodDtos.Edge;
import io.r2dbc.spi.Readable;
import lombok.RequiredArgsConstructor;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;

/**
 * Periods of relationships ({@code relationship_periods}). Reads join each bound's event or chapter,
 * so a period can be resolved without further queries. {@code PeriodService} checks and resolves them.
 */
@Repository
@RequiredArgsConstructor
public class RelationshipPeriodRepository {

    /** A bound to write. A null bound is open. */
    public record BoundValues(BoundType type, Integer day, Long eventId, Long chapterId, Edge edge, int offset) {
    }

    /** A period to write. */
    public record PeriodValues(Long timelineSeriesId, BoundValues start, BoundValues end) {
    }

    /**
     * A bound as stored, with what's needed to resolve it: its event's or chapter's name, days and the
     * series whose timeline those days are on (an event's timeline series, a chapter's book's series).
     */
    public record StoredBound(BoundType type, Integer day, Long eventId, Long chapterId, Edge edge, int offset,
                              String name, Integer chapterNumber, String bookTitle,
                              Integer anchorStart, Integer anchorEnd, Long anchorSeriesId) {
    }

    /** What a period belongs to: a link between elements, a character relationship or a containment. */
    public enum Owner {
        ELEMENT_LINK("element_link_id"),
        CHARACTER_RELATIONSHIP("character_relationship_id"),
        LOCATION_CONTAINMENT("location_containment_id");

        private final String column;

        Owner(String column) {
            this.column = column;
        }
    }

    /** A period as stored. owner and ownerId say which relationship it belongs to. */
    public record Stored(Long id, Owner owner, Long ownerId, Long timelineSeriesId, StoredBound start, StoredBound end) {
    }

    /** An event a bound can follow. */
    public record EventAnchor(Long id, String name, Integer startDay, Integer endDay, Long timelineSeriesId) {
    }

    /** A chapter a bound can follow. */
    public record ChapterAnchor(Long id, String title, Integer number, String bookTitle, Integer startDay, Integer endDay,
                                Long seriesId) {
    }

    private static final String SELECT = "SELECT p.id, p.element_link_id, p.character_relationship_id, p.location_containment_id, p.timeline_series_id, "
            + boundColumns("start") + ", " + boundColumns("end")
            + " FROM relationship_periods p " + boundJoins("start") + " " + boundJoins("end");

    private final DatabaseClient db;

    /** The periods of many relationships of one sort, keyed by their ids. Those without one are left out. */
    public Mono<Map<Long, Stored>> findByOwners(Owner owner, Collection<Long> ownerIds) {
        if (ownerIds.isEmpty()) {
            return Mono.just(Map.of());
        }
        return db.sql(SELECT + " WHERE p." + owner.column + " IN (:ids)")
                .bind("ids", ownerIds)
                .map(RelationshipPeriodRepository::read)
                .all()
                .collectMap(Stored::ownerId);
    }

    /** The periods with a bound that follows the event. */
    public Flux<Stored> findFollowingEvent(Long eventId) {
        return db.sql(SELECT + " WHERE p.start_event_id = :id OR p.end_event_id = :id")
                .bind("id", eventId)
                .map(RelationshipPeriodRepository::read)
                .all();
    }

    /** The periods with a bound that follows a chapter of the book, or the one chapter when chapterId is given. */
    public Flux<Stored> findFollowingChapters(Long bookId, Long chapterId) {
        String chapters = chapterId != null ? "(:chapterId)" : "(SELECT id FROM chapters WHERE book_id = :bookId)";
        DatabaseClient.GenericExecuteSpec spec = db.sql(SELECT
                + " WHERE p.start_chapter_id IN " + chapters + " OR p.end_chapter_id IN " + chapters);
        spec = chapterId != null ? spec.bind("chapterId", chapterId) : spec.bind("bookId", bookId);
        return spec.map(RelationshipPeriodRepository::read).all();
    }

    public Flux<Long> findChapterIds(Long bookId) {
        return db.sql("SELECT id FROM chapters WHERE book_id = :bookId").bind("bookId", bookId)
                .map(row -> row.get("id", Long.class)).all();
    }

    public Mono<Void> insert(Owner owner, Long ownerId, PeriodValues period) {
        DatabaseClient.GenericExecuteSpec spec = db.sql("INSERT INTO relationship_periods (" + owner.column + ", timeline_series_id, "
                        + "start_type, start_day, start_event_id, start_chapter_id, start_edge, start_offset, "
                        + "end_type, end_day, end_event_id, end_chapter_id, end_edge, end_offset) VALUES (:owner, :timeline, "
                        + ":start_type, :start_day, :start_event_id, :start_chapter_id, :start_edge, :start_offset, "
                        + ":end_type, :end_day, :end_event_id, :end_chapter_id, :end_edge, :end_offset)")
                .bind("owner", ownerId);
        spec = Bind.nullable(spec, "timeline", period.timelineSeriesId(), Long.class);
        spec = bindBound(spec, "start", period.start());
        spec = bindBound(spec, "end", period.end());
        return spec.then();
    }

    public Mono<Void> delete(Owner owner, Long ownerId) {
        return db.sql("DELETE FROM relationship_periods WHERE " + owner.column + " = :id").bind("id", ownerId).then();
    }

    /** Replaces the relationship's period with the one given, or with none. */
    public Mono<Void> replace(Owner owner, Long ownerId, Optional<PeriodValues> period) {
        return delete(owner, ownerId).then(period.map(values -> insert(owner, ownerId, values)).orElse(Mono.empty()));
    }

    /** Replaces one bound of a period ("start" or "end"); null makes it open. */
    public Mono<Void> replaceBound(Long periodId, String side, BoundValues bound) {
        String prefix = side.equals("start") ? "start" : "end";
        DatabaseClient.GenericExecuteSpec spec = db.sql("UPDATE relationship_periods SET "
                        + prefix + "_type = :" + prefix + "_type, " + prefix + "_day = :" + prefix + "_day, "
                        + prefix + "_event_id = :" + prefix + "_event_id, " + prefix + "_chapter_id = :" + prefix + "_chapter_id, "
                        + prefix + "_edge = :" + prefix + "_edge, " + prefix + "_offset = :" + prefix + "_offset WHERE id = :id")
                .bind("id", periodId);
        return bindBound(spec, prefix, bound).then();
    }

    /** Moves every day bound on the series' timeline by -d, as the series is renumbered. */
    public Mono<Void> shiftDays(Long seriesId, int d) {
        return db.sql("UPDATE relationship_periods SET start_day = start_day - :d"
                        + " WHERE timeline_series_id = :series AND start_type = 'DAY'")
                .bind("d", d).bind("series", seriesId).then()
                .then(db.sql("UPDATE relationship_periods SET end_day = end_day - :d"
                                + " WHERE timeline_series_id = :series AND end_type = 'DAY'")
                        .bind("d", d).bind("series", seriesId).then());
    }

    public Mono<EventAnchor> findEvent(Long eventId) {
        return db.sql("SELECT e.element_id, s.name, e.start_day, e.end_day, e.timeline_series_id FROM events e"
                        + " JOIN story_elements s ON s.id = e.element_id WHERE e.element_id = :id")
                .bind("id", eventId)
                .map(row -> new EventAnchor(row.get("element_id", Long.class), row.get("name", String.class),
                        row.get("start_day", Integer.class), row.get("end_day", Integer.class),
                        row.get("timeline_series_id", Long.class)))
                .one();
    }

    public Mono<ChapterAnchor> findChapter(Long chapterId) {
        return db.sql("SELECT c.id, c.title, c.order_number, b.title AS book_title, c.start_day, c.end_day, b.series_id"
                        + " FROM chapters c JOIN books b ON b.id = c.book_id WHERE c.id = :id")
                .bind("id", chapterId)
                .map(row -> new ChapterAnchor(row.get("id", Long.class), row.get("title", String.class),
                        row.get("order_number", Integer.class), row.get("book_title", String.class),
                        row.get("start_day", Integer.class), row.get("end_day", Integer.class),
                        row.get("series_id", Long.class)))
                .one();
    }

    // --- SQL pieces ---

    private static String boundColumns(String p) {
        return String.join(", ",
                "p." + p + "_type", "p." + p + "_day", "p." + p + "_event_id", "p." + p + "_chapter_id",
                "p." + p + "_edge", "p." + p + "_offset",
                p + "_en.name AS " + p + "_event_name", p + "_ev.start_day AS " + p + "_event_start",
                p + "_ev.end_day AS " + p + "_event_end", p + "_ev.timeline_series_id AS " + p + "_event_series",
                p + "_ch.title AS " + p + "_chapter_title", p + "_ch.order_number AS " + p + "_chapter_number",
                p + "_ch.start_day AS " + p + "_chapter_start", p + "_ch.end_day AS " + p + "_chapter_end",
                p + "_bk.title AS " + p + "_book_title", p + "_bk.series_id AS " + p + "_chapter_series");
    }

    private static String boundJoins(String p) {
        return "LEFT JOIN events " + p + "_ev ON " + p + "_ev.element_id = p." + p + "_event_id"
                + " LEFT JOIN story_elements " + p + "_en ON " + p + "_en.id = p." + p + "_event_id"
                + " LEFT JOIN chapters " + p + "_ch ON " + p + "_ch.id = p." + p + "_chapter_id"
                + " LEFT JOIN books " + p + "_bk ON " + p + "_bk.id = " + p + "_ch.book_id";
    }

    private static DatabaseClient.GenericExecuteSpec bindBound(DatabaseClient.GenericExecuteSpec spec, String p, BoundValues bound) {
        spec = Bind.nullable(spec, p + "_type", bound == null ? null : bound.type().name(), String.class);
        spec = Bind.nullable(spec, p + "_day", bound == null ? null : bound.day(), Integer.class);
        spec = Bind.nullable(spec, p + "_event_id", bound == null ? null : bound.eventId(), Long.class);
        spec = Bind.nullable(spec, p + "_chapter_id", bound == null ? null : bound.chapterId(), Long.class);
        spec = Bind.nullable(spec, p + "_edge", bound == null || bound.edge() == null ? null : bound.edge().name(), String.class);
        return spec.bind(p + "_offset", bound == null ? 0 : bound.offset());
    }

    private static Stored read(Readable row) {
        Owner owner = null;
        Long ownerId = null;
        for (Owner candidate : Owner.values()) {
            Long id = row.get(candidate.column, Long.class);
            if (id != null) {
                owner = candidate;
                ownerId = id;
            }
        }
        return new Stored(row.get("id", Long.class), owner, ownerId,
                row.get("timeline_series_id", Long.class), readBound(row, "start"), readBound(row, "end"));
    }

    private static StoredBound readBound(Readable row, String p) {
        String type = row.get(p + "_type", String.class);
        if (type == null) {
            return null;
        }
        BoundType boundType = BoundType.valueOf(type);
        String edge = row.get(p + "_edge", String.class);
        Integer offset = row.get(p + "_offset", Integer.class);
        boolean event = boundType == BoundType.EVENT;
        return new StoredBound(boundType, row.get(p + "_day", Integer.class),
                row.get(p + "_event_id", Long.class), row.get(p + "_chapter_id", Long.class),
                edge == null ? null : Edge.valueOf(edge), offset == null ? 0 : offset,
                event ? row.get(p + "_event_name", String.class) : row.get(p + "_chapter_title", String.class),
                event ? null : row.get(p + "_chapter_number", Integer.class),
                event ? null : row.get(p + "_book_title", String.class),
                row.get(p + (event ? "_event_start" : "_chapter_start"), Integer.class),
                row.get(p + (event ? "_event_end" : "_chapter_end"), Integer.class),
                row.get(p + (event ? "_event_series" : "_chapter_series"), Long.class));
    }
}
