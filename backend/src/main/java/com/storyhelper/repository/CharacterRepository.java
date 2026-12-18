package com.storyhelper.repository;

import com.storyhelper.model.Character;
import com.storyhelper.model.ElementKind;
import com.storyhelper.service.CharacterNames;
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
 * Characters: the element row and the {@code characters} row, read with one join and written
 * together in the caller's transaction. The element's name is the character's full name, rebuilt on
 * every save, and its description is the biography.
 */
@Repository
@RequiredArgsConstructor
public class CharacterRepository {

    private static final String SELECT = "SELECT e.id, e.description, c.title, c.first_name, c.middle_name, c.last_name,"
            + " c.age, c.height, c.weight, c.gender, c.eye_color, c.hair_color,"
            + " (SELECT MIN(s.series_id) FROM element_series s WHERE s.element_id = e.id) AS series_id"
            + " FROM story_elements e JOIN characters c ON c.element_id = e.id";

    private static final String NAME_PART_MATCHES = "LOWER(COALESCE(c.%s, '')) LIKE LOWER(CONCAT('%%', TRIM(:query), '%%'))";

    private final DatabaseClient db;
    private final StoryElementRepository elements;
    private final ElementSeriesRepository seriesLinks;

    public Mono<Character> findById(Long id) {
        return db.sql(SELECT + " WHERE e.id = :id").bind("id", id).map(CharacterRepository::read).one();
    }

    public Flux<Character> findAllById(Iterable<Long> ids) {
        List<Long> list = new ArrayList<>();
        ids.forEach(list::add);
        if (list.isEmpty()) {
            return Flux.empty();
        }
        return db.sql(SELECT + " WHERE e.id IN (:ids) ORDER BY e.id").bind("ids", list).map(CharacterRepository::read).all();
    }

    public Flux<Character> findAll() {
        return db.sql(SELECT + " ORDER BY e.id").map(CharacterRepository::read).all();
    }

    public Flux<Character> findBySeriesId(Long seriesId) {
        return db.sql(SELECT + " WHERE e.id IN (SELECT element_id FROM element_series WHERE series_id = :seriesId)"
                        + " ORDER BY c.first_name, e.id")
                .bind("seriesId", seriesId)
                .map(CharacterRepository::read)
                .all();
    }

    /** Characters whose first or last name contains the query, ignoring case. */
    public Flux<Character> search(String query) {
        return db.sql(SELECT + " WHERE " + String.format(NAME_PART_MATCHES, "first_name")
                        + " OR " + String.format(NAME_PART_MATCHES, "last_name") + " ORDER BY e.id")
                .bind("query", query == null ? "" : query)
                .map(CharacterRepository::read)
                .all();
    }

    /** Characters with any part of the name (title, first, middle or last) containing the query: mention suggestions. */
    public Flux<Character> findByDisplayNameLike(String query) {
        return db.sql(SELECT + " WHERE " + String.format(NAME_PART_MATCHES, "title")
                        + " OR " + String.format(NAME_PART_MATCHES, "first_name")
                        + " OR " + String.format(NAME_PART_MATCHES, "middle_name")
                        + " OR " + String.format(NAME_PART_MATCHES, "last_name")
                        + " ORDER BY c.first_name, c.last_name, e.id")
                .bind("query", query == null ? "" : query)
                .map(CharacterRepository::read)
                .all();
    }

    /**
     * Inserts a new character, in its series, or updates an existing one. The series isn't changed on
     * update: a character's series is fixed.
     */
    public Mono<Character> save(Character character) {
        return Mono.defer(() -> {
            String name = CharacterNames.displayName(character);
            if (name.isBlank()) {
                return Mono.error(new IllegalArgumentException("At least a first name or last name is required"));
            }
            LocalDateTime now = LocalDateTime.now();
            if (character.getId() == null) {
                return elements.insert(ElementKind.CHARACTER, name, null, character.getBiography(), now)
                        .flatMap(id -> details("INSERT INTO characters (element_id, title, first_name, middle_name, last_name,"
                                        + " age, height, weight, gender, eye_color, hair_color) VALUES (:id, :title, :firstName,"
                                        + " :middleName, :lastName, :age, :height, :weight, :gender, :eyeColor, :hairColor)", id, character)
                                .then(character.getSeriesId() == null ? Mono.empty() : seriesLinks.insert(id, character.getSeriesId()))
                                .then(Mono.fromSupplier(() -> {
                                    character.setId(id);
                                    return character;
                                })));
            }
            return elements.update(character.getId(), ElementKind.CHARACTER, name, null, character.getBiography(), now)
                    .then(details("UPDATE characters SET title = :title, first_name = :firstName, middle_name = :middleName,"
                            + " last_name = :lastName, age = :age, height = :height, weight = :weight, gender = :gender,"
                            + " eye_color = :eyeColor, hair_color = :hairColor WHERE element_id = :id", character.getId(), character))
                    .thenReturn(character);
        });
    }

    /** Deletes the character and, through the database, everything that refers to it. */
    public Mono<Void> deleteById(Long id) {
        return elements.delete(id, ElementKind.CHARACTER).then();
    }

    private Mono<Void> details(String sql, Long id, Character character) {
        DatabaseClient.GenericExecuteSpec spec = db.sql(sql).bind("id", id);
        spec = Bind.nullable(spec, "title", character.getTitle(), String.class);
        spec = Bind.nullable(spec, "firstName", character.getFirstName(), String.class);
        spec = Bind.nullable(spec, "middleName", character.getMiddleName(), String.class);
        spec = Bind.nullable(spec, "lastName", character.getLastName(), String.class);
        spec = Bind.nullable(spec, "age", character.getAge(), Integer.class);
        spec = Bind.nullable(spec, "height", character.getHeight(), String.class);
        spec = Bind.nullable(spec, "weight", character.getWeight(), String.class);
        spec = Bind.nullable(spec, "gender", character.getGender(), String.class);
        spec = Bind.nullable(spec, "eyeColor", character.getEyeColor(), String.class);
        spec = Bind.nullable(spec, "hairColor", character.getHairColor(), String.class);
        return spec.then();
    }

    private static Character read(Readable row) {
        return Character.builder()
                .id(row.get("id", Long.class))
                .seriesId(row.get("series_id", Long.class))
                .title(row.get("title", String.class))
                .firstName(row.get("first_name", String.class))
                .middleName(row.get("middle_name", String.class))
                .lastName(row.get("last_name", String.class))
                .age(row.get("age", Integer.class))
                .biography(row.get("description", String.class))
                .height(row.get("height", String.class))
                .weight(row.get("weight", String.class))
                .gender(row.get("gender", String.class))
                .eyeColor(row.get("eye_color", String.class))
                .hairColor(row.get("hair_color", String.class))
                .build();
    }
}
