package com.storyhelper;

import com.storyhelper.dto.LocationRequest;
import com.storyhelper.dto.MentionReference;
import com.storyhelper.dto.MentionSourceType;
import com.storyhelper.model.ElementMention;
import com.storyhelper.model.Series;
import com.storyhelper.repository.SeriesRepository;
import com.storyhelper.service.LocationService;
import com.storyhelper.service.MentionService;
import com.storyhelper.service.SeriesService;
import db.migration.V7__mention_ids;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.test.StepVerifier;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/** Mentions written {{text|id}}: saving, renaming, deleting, looking elements up, and moving old text over. */
@SpringBootTest
@AutoConfigureWebTestClient
class MentionIdTests {

    @Autowired private SeriesService seriesService;
    @Autowired private SeriesRepository seriesRepository;
    @Autowired private LocationService locationService;
    @Autowired private MentionService mentionService;
    @Autowired private WebTestClient webTestClient;
    @Autowired private Flyway flyway;

    @Test
    void savingGivesEveryMentionItsElementsId() {
        String tag = tag();
        Series series = series();
        Long bree = location("Bree " + tag, series.getId());

        String stored = seriesService.updateSeries(series.getId(), series.getTitle(),
                "At {{bree  " + tag + "}}, {{The Pony|" + bree + "}} and {{ |" + bree + "}}", null).block().description();

        // By name gets the id, keeping the text as typed; own text is kept; no text gets the name.
        assertThat(stored).isEqualTo("At {{bree  " + tag + "|" + bree + "}}, {{The Pony|" + bree + "}} and {{Bree " + tag + "|" + bree + "}}");
        assertThat(seriesRepository.findById(series.getId()).block().getDescription()).isEqualTo(stored);
        List<ElementMention> mentions = mentionService.resolveMentions(MentionSourceType.SERIES, series.getId(), stored).block().mentions();
        assertThat(mentions).extracting(ElementMention::getTargetElementId, ElementMention::getMentionText).containsExactly(
                tuple(bree, "bree  " + tag), tuple(bree, "The Pony"), tuple(bree, "Bree " + tag));
        assertThat(stored.substring(mentions.get(1).getStartOffset(), mentions.get(1).getEndOffset()))
                .isEqualTo("{{The Pony|" + bree + "}}");
    }

    @Test
    void aMentionWithAnIdNeedsNoUniqueName() {
        String tag = tag();
        Long here = location("Inn " + tag, series().getId());
        Long there = location("Inn " + tag, series().getId());
        Long elsewhere = series().getId();

        // By name, the two inns can't be told apart from a third series.
        StepVerifier.create(seriesService.updateSeries(elsewhere, seriesRepository.findById(elsewhere).block().getTitle(),
                        "{{Inn " + tag + "}}", null))
                .expectErrorSatisfies(error -> assertThat(error).hasMessageContaining("More than one element"))
                .verify();
        // Picked from the suggestions, each has its id.
        String stored = seriesService.updateSeries(elsewhere, seriesRepository.findById(elsewhere).block().getTitle(),
                "{{Inn " + tag + "|" + there + "}}", null).block().description();
        assertThat(stored).isEqualTo("{{Inn " + tag + "|" + there + "}}");
        assertThat(references(there)).extracting(MentionReference::sourceId).containsExactly(elsewhere);
        assertThat(references(here)).isEmpty();
    }

    @Test
    void renamingAnElementRenamesTheMentionsShowingItsName() {
        String tag = tag();
        Series series = series();
        Long inn = location("Old Inn " + tag, series.getId());
        seriesService.updateSeries(series.getId(), series.getTitle(),
                "Meet at {{old  inn " + tag + "|" + inn + "}}, also called {{The Pony|" + inn + "}}.", null).block();
        LocalDateTime updatedAt = seriesRepository.findById(series.getId()).block().getUpdatedAt();

        locationService.updateLocation(inn, LocationRequest.builder().name("New Inn " + tag).type("Inn")
                .seriesIds(List.of(series.getId())).build()).block();

        Series after = seriesRepository.findById(series.getId()).block();
        assertThat(after.getDescription()).isEqualTo("Meet at {{New Inn " + tag + "|" + inn + "}}, also called {{The Pony|" + inn + "}}.");
        assertThat(after.getUpdatedAt()).isEqualTo(updatedAt);
        assertThat(references(inn)).extracting(MentionReference::sourceType, MentionReference::excerpt)
                .containsExactly(tuple(MentionSourceType.SERIES, "New Inn " + tag));
        // The rows moved with the text.
        String description = after.getDescription();
        assertThat(mentionService.resolveMentions(MentionSourceType.SERIES, series.getId(), description).block().mentions())
                .extracting(mention -> description.substring(mention.getStartOffset(), mention.getEndOffset()))
                .containsExactly("{{New Inn " + tag + "|" + inn + "}}", "{{The Pony|" + inn + "}}");
    }

    @Test
    void aMentionOfADeletedElementStillSaves() {
        String tag = tag();
        Series series = series();
        Long inn = location("Gone Inn " + tag, series.getId());
        String text = "Once at {{Gone Inn " + tag + "|" + inn + "}}, and {{Lost|0}}.";
        seriesService.updateSeries(series.getId(), series.getTitle(), text, null).block();

        locationService.deleteLocation(inn).block();

        String stored = seriesService.updateSeries(series.getId(), series.getTitle() + " again", text, null).block().description();
        assertThat(stored).isEqualTo(text);
        assertThat(mentionService.resolveMentions(MentionSourceType.SERIES, series.getId(), text).block().mentions()).isEmpty();
    }

    @Test
    void elementsCanBeLookedUpById() {
        String tag = tag();
        Long series = series().getId();
        Long first = location("Look " + tag, series);
        Long second = location("Up " + tag, series);

        webTestClient.get().uri("/api/elements/lookup?ids={a},{b},999999999", first, second)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.length()").isEqualTo(2)
                .jsonPath("$[0].id").isEqualTo(first)
                .jsonPath("$[0].kind").isEqualTo("LOCATION")
                .jsonPath("$[0].name").isEqualTo("Look " + tag)
                .jsonPath("$[1].id").isEqualTo(second);

        String tooMany = LongStream.rangeClosed(1, 201).mapToObj(Long::toString).collect(Collectors.joining(","));
        webTestClient.get().uri("/api/elements/lookup?ids=" + tooMany).exchange().expectStatus().isBadRequest();
    }

    @Test
    void namesCantHoldWhatMentionsAreWrittenWith() {
        String tag = tag();
        Long series = series().getId();
        StepVerifier.create(locationService.createLocation(LocationRequest.builder().name("A|B " + tag).type("Inn")
                        .seriesIds(List.of(series)).build()))
                .expectErrorSatisfies(error -> assertThat(error).hasMessage("A name can't contain {{, }} or |"))
                .verify();
        Long inn = location("Plain " + tag, series);
        StepVerifier.create(locationService.updateLocation(inn, LocationRequest.builder().name("{{Plain}} " + tag).type("Inn")
                        .seriesIds(List.of(series)).build()))
                .expectErrorSatisfies(error -> assertThat(error).hasMessage("A name can't contain {{, }} or |"))
                .verify();
    }

    @Test
    void theMigrationGivesOldMentionsTheirIds() throws Exception {
        String tag = tag();
        try (Connection connection = flyway.getConfiguration().getDataSource().getConnection()) {
            connection.setAutoCommit(false);
            try {
                long own = insert(connection, "INSERT INTO series (title, description) VALUES (?, ?)", "Old text " + tag, null);
                long other = insert(connection, "INSERT INTO series (title, description) VALUES (?, ?)", "Other " + tag, null);
                long renamed = element(connection, "Renamed " + tag, own);
                long hereInn = element(connection, "Inn " + tag, own);
                element(connection, "Inn " + tag, other);
                long anywhere = element(connection, "Anywhere " + tag, other);
                element(connection, "Twin " + tag, other);
                element(connection, "Twin " + tag, other);

                String text = "{{Before " + tag + "}} {{Inn " + tag + "}} {{Anywhere " + tag + "}} {{Twin " + tag + "}} {{Nobody " + tag + "}}";
                try (PreparedStatement update = connection.prepareStatement("UPDATE series SET description = ? WHERE id = ?")) {
                    update.setString(1, text);
                    update.setLong(2, own);
                    update.executeUpdate();
                }
                // Saved when the element was still called "Before".
                try (PreparedStatement row = connection.prepareStatement("INSERT INTO element_mentions (source_type, source_id,"
                        + " target_element_id, mention_text, start_offset, end_offset) VALUES ('SERIES', ?, ?, ?, 0, ?)")) {
                    row.setLong(1, own);
                    row.setLong(2, renamed);
                    row.setString(3, "Before " + tag);
                    row.setInt(4, ("{{Before " + tag + "}}").length());
                    row.executeUpdate();
                }

                V7__mention_ids.rewrite(connection);

                // 1. the stored row, with the new name; 2. by name, own series first, then anywhere; 3. gone.
                assertThat(description(connection, own)).isEqualTo("{{Renamed " + tag + "|" + renamed + "}} {{Inn " + tag + "|" + hereInn
                        + "}} {{Anywhere " + tag + "|" + anywhere + "}} {{Twin " + tag + "|0}} {{Nobody " + tag + "|0}}");
                assertThat(rows(connection, own)).containsExactly(renamed, hereInn, anywhere);
            } finally {
                connection.rollback();
            }
        }
    }

    // --- Helpers ---

    private static String tag() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private Series series() {
        return seriesService.createSeries("Mention ids " + UUID.randomUUID(), null, null).block();
    }

    private Long location(String name, Long seriesId) {
        return locationService.createLocation(LocationRequest.builder().name(name).type("Inn")
                .seriesIds(List.of(seriesId)).build()).block().getId();
    }

    private List<MentionReference> references(Long elementId) {
        return mentionService.references(elementId).block();
    }

    private static long element(Connection connection, String name, long seriesId) throws Exception {
        long id = insert(connection, "INSERT INTO story_elements (kind, name) VALUES ('LOCATION', ?)", name);
        try (PreparedStatement link = connection.prepareStatement("INSERT INTO element_series (element_id, series_id) VALUES (?, ?)")) {
            link.setLong(1, id);
            link.setLong(2, seriesId);
            link.executeUpdate();
        }
        return id;
    }

    private static long insert(Connection connection, String sql, String... values) throws Exception {
        try (PreparedStatement insert = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 0; i < values.length; i++) {
                insert.setString(i + 1, values[i]);
            }
            insert.executeUpdate();
            try (ResultSet keys = insert.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    private static String description(Connection connection, long seriesId) throws Exception {
        try (PreparedStatement select = connection.prepareStatement("SELECT description FROM series WHERE id = ?")) {
            select.setLong(1, seriesId);
            try (ResultSet rows = select.executeQuery()) {
                rows.next();
                return rows.getString(1);
            }
        }
    }

    private static List<Long> rows(Connection connection, long seriesId) throws Exception {
        List<Long> targets = new ArrayList<>();
        try (PreparedStatement select = connection.prepareStatement("SELECT target_element_id FROM element_mentions"
                + " WHERE source_type = 'SERIES' AND source_id = ? ORDER BY start_offset")) {
            select.setLong(1, seriesId);
            try (ResultSet rows = select.executeQuery()) {
                while (rows.next()) {
                    targets.add(rows.getLong(1));
                }
            }
        }
        return targets;
    }
}
