package com.storyhelper;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The migration that gives links ids (V3) keeps the links a database already has. Runs on its own
 * in-memory H2 database, so it can stop at V2 and add links before V3 runs.
 */
class LinkMigrationTests {

    @Test
    void existingLinksKeepTheirRolesAndNotesAndGetIds() throws Exception {
        String url = "jdbc:h2:mem:links-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1";
        flyway(url, "2").migrate();

        try (Connection connection = DriverManager.getConnection(url, "sa", "");
             Statement statement = connection.createStatement()) {
            statement.execute("INSERT INTO story_elements (id, kind, name) VALUES (1, 'EVENT', 'Party'), (2, 'CHARACTER', 'Bilbo'),"
                    + " (3, 'LOCATION', 'Bag End')");
            statement.execute("INSERT INTO element_links (source_id, target_id, role, notes) VALUES"
                    + " (1, 2, 'PARTICIPANT', 'Gives a speech'), (1, 3, 'HAPPENS_AT', NULL)");
        }

        flyway(url, "3").migrate();

        try (Connection connection = DriverManager.getConnection(url, "sa", "");
             Statement statement = connection.createStatement()) {
            List<String> links = new ArrayList<>();
            try (ResultSet rows = statement.executeQuery("SELECT id, source_id, target_id, role, notes FROM element_links ORDER BY target_id")) {
                while (rows.next()) {
                    assertThat(rows.getLong("id")).isPositive();
                    links.add(rows.getLong("source_id") + "-" + rows.getLong("target_id") + " " + rows.getString("role")
                            + " " + rows.getString("notes"));
                }
            }
            assertThat(links).containsExactly("1-2 PARTICIPANT Gives a speech", "1-3 HAPPENS_AT null");

            // The pair is no longer unique, the keys still hold, and a link can have a period.
            statement.execute("INSERT INTO element_links (source_id, target_id, role) VALUES (1, 2, 'WITNESS')");
            statement.execute("INSERT INTO relationship_periods (element_link_id, start_type, start_day)"
                    + " SELECT id, 'DAY', 3 FROM element_links WHERE role = 'WITNESS'");
            statement.execute("DELETE FROM story_elements WHERE id = 2");
            try (ResultSet rows = statement.executeQuery("SELECT (SELECT COUNT(*) FROM element_links) AS links,"
                    + " (SELECT COUNT(*) FROM relationship_periods) AS periods")) {
                rows.next();
                assertThat(rows.getLong("links")).isEqualTo(1);
                assertThat(rows.getLong("periods")).isZero();
            }
        }
    }

    private static Flyway flyway(String url, String target) {
        return Flyway.configure()
                .dataSource(url, "sa", "")
                .locations("classpath:db/migration")
                .target(target)
                .load();
    }
}
