package com.storyhelper.repository;

import com.storyhelper.model.ElementKind;
import com.storyhelper.model.Event;
import io.r2dbc.spi.Readable;
import lombok.RequiredArgsConstructor;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Events: the element row and the {@code events} row with the event's days, read with one join and
 * written together in the caller's transaction.
 */
@Repository
@RequiredArgsConstructor
public class EventRepository {

    private static final String SELECT = "SELECT e.id, e.name, e.type, e.description, e.created_at, e.updated_at,"
            + " v.start_day, v.end_day, v.timeline_series_id"
            + " FROM story_elements e JOIN events v ON v.element_id = e.id";

    private final DatabaseClient db;
    private final StoryElementRepository elements;

    public Mono<Event> findById(Long id) {
        return db.sql(SELECT + " WHERE e.id = :id").bind("id", id).map(EventRepository::read).one();
    }

    public Flux<Event> findAllById(Iterable<Long> ids) {
        List<Long> list = new ArrayList<>();
        ids.forEach(list::add);
        if (list.isEmpty()) {
            return Flux.empty();
        }
        return db.sql(SELECT + " WHERE e.id IN (:ids) ORDER BY e.id").bind("ids", list).map(EventRepository::read).all();
    }

    public Flux<Event> findAll() {
        return db.sql(SELECT + " ORDER BY e.id").map(EventRepository::read).all();
    }

    /** Inserts a new event or updates an existing one. */
    public Mono<Event> save(Event event) {
        return Mono.defer(() -> {
            LocalDateTime now = LocalDateTime.now();
            event.setUpdatedAt(now);
            if (event.getId() == null) {
                event.setCreatedAt(now);
                return elements.insert(ElementKind.EVENT, event.getName(), event.getType(), event.getDescription(), now)
                        .flatMap(id -> days("INSERT INTO events (element_id, start_day, end_day, timeline_series_id)"
                                        + " VALUES (:id, :startDay, :endDay, :timelineSeriesId)", id, event)
                                .then(Mono.fromSupplier(() -> {
                                    event.setId(id);
                                    return event;
                                })));
            }
            return elements.update(event.getId(), ElementKind.EVENT, event.getName(), event.getType(), event.getDescription(), now)
                    .then(days("UPDATE events SET start_day = :startDay, end_day = :endDay, timeline_series_id = :timelineSeriesId"
                            + " WHERE element_id = :id", event.getId(), event))
                    .thenReturn(event);
        });
    }

    /** Deletes the event and, through the database, its relationships, links and places. */
    public Mono<Void> deleteById(Long id) {
        return elements.delete(id, ElementKind.EVENT).then();
    }

    private Mono<Void> days(String sql, Long id, Event event) {
        DatabaseClient.GenericExecuteSpec spec = db.sql(sql).bind("id", id);
        spec = Bind.nullable(spec, "startDay", event.getStartDay(), Integer.class);
        spec = Bind.nullable(spec, "endDay", event.getEndDay(), Integer.class);
        spec = Bind.nullable(spec, "timelineSeriesId", event.getTimelineSeriesId(), Long.class);
        return spec.then();
    }

    private static Event read(Readable row) {
        return Event.builder()
                .id(row.get("id", Long.class))
                .name(row.get("name", String.class))
                .type(row.get("type", String.class))
                .description(row.get("description", String.class))
                .startDay(row.get("start_day", Integer.class))
                .endDay(row.get("end_day", Integer.class))
                .timelineSeriesId(row.get("timeline_series_id", Long.class))
                .createdAt(row.get("created_at", LocalDateTime.class))
                .updatedAt(row.get("updated_at", LocalDateTime.class))
                .build();
    }
}
