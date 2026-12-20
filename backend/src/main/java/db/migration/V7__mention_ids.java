package db.migration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Mentions get the id of the element they point at: every {{Name}} becomes {{text|id}}.
 *
 * <ol>
 *   <li>A mention with a stored row, at the same place and with the same text, whose element still
 *   exists, gets that element. If the element's name has changed since, the text becomes the name:
 *   until now a mention had to be a name.</li>
 *   <li>Otherwise the element is found by name as before: in the description's own series first,
 *   then among every element.</li>
 *   <li>Otherwise it becomes {{text|0}}: no element has id 0, so it's shown as gone.</li>
 * </ol>
 *
 * Then every row of {@code element_mentions} is rebuilt from the new text, and its text column is
 * widened to hold any name. This keeps its own copy of the mention rules, so later changes to the app
 * don't change what it does.
 */
public class V7__mention_ids extends BaseJavaMigration {

    private static final Pattern MENTION = Pattern.compile("\\{\\{(.*?)\\}\\}");
    private static final Pattern WITH_ID = Pattern.compile("^(.*)\\|\\s*(\\d{1,18})\\s*$");

    @Override
    public void migrate(Context context) throws Exception {
        Connection connection = context.getConnection();
        try (Statement statement = connection.createStatement()) {
            statement.execute("ALTER TABLE element_mentions ALTER COLUMN mention_text SET DATA TYPE VARCHAR(400)");
        }
        rewrite(connection);
    }

    private record Text(String sourceType, long id, String table, String column, String value) {
    }

    private record StoredRow(Long target, String text) {
    }

    private record NewRow(String sourceType, long sourceId, long target, String text, int start, int end) {
    }

    /** Rewrites every text with mentions and rebuilds element_mentions from them. */
    public static void rewrite(Connection connection) throws SQLException {
        Map<Long, String> names = new HashMap<>();
        Map<String, List<Long>> idsByName = new HashMap<>();
        try (ResultSet rows = query(connection, "SELECT id, name FROM story_elements")) {
            while (rows.next()) {
                long id = rows.getLong(1);
                names.put(id, rows.getString(2));
                idsByName.computeIfAbsent(normalize(rows.getString(2)), name -> new ArrayList<>()).add(id);
            }
        }
        Map<Long, Set<Long>> seriesOfElement = new HashMap<>();
        try (ResultSet rows = query(connection, "SELECT element_id, series_id FROM element_series")) {
            while (rows.next()) {
                seriesOfElement.computeIfAbsent(rows.getLong(1), id -> new HashSet<>()).add(rows.getLong(2));
            }
        }
        Map<Long, Long> seriesOfBook = pairs(connection, "SELECT id, series_id FROM books");
        Map<Long, Long> bookOfChapter = pairs(connection, "SELECT id, book_id FROM chapters");
        Map<String, StoredRow> stored = new HashMap<>();
        try (ResultSet rows = query(connection, "SELECT source_type, source_id, start_offset, end_offset, mention_text,"
                + " target_element_id FROM element_mentions")) {
            while (rows.next()) {
                stored.put(key(rows.getString(1), rows.getLong(2), (Integer) rows.getObject(3), (Integer) rows.getObject(4)),
                        new StoredRow(toLong(rows.getObject(6)), rows.getString(5)));
            }
        }

        List<Text> texts = new ArrayList<>();
        texts.addAll(texts(connection, "SERIES", "series", "description", null));
        texts.addAll(texts(connection, "SERIES_SETTING", "series", "setting", null));
        texts.addAll(texts(connection, "BOOK", "books", "description", null));
        texts.addAll(texts(connection, "CHAPTER", "chapters", "description", null));
        texts.addAll(texts(connection, null, "story_elements", "description", "kind"));

        List<NewRow> newRows = new ArrayList<>();
        for (Text text : texts) {
            Set<Long> ownSeries = switch (text.sourceType()) {
                case "SERIES", "SERIES_SETTING" -> Set.of(text.id());
                case "BOOK" -> setOf(seriesOfBook.get(text.id()));
                case "CHAPTER" -> setOf(seriesOfBook.get(bookOfChapter.get(text.id())));
                default -> seriesOfElement.getOrDefault(text.id(), Set.of());
            };
            StringBuilder result = new StringBuilder();
            int cursor = 0;
            Matcher matcher = MENTION.matcher(text.value());
            while (matcher.find()) {
                result.append(text.value(), cursor, matcher.start());
                cursor = matcher.end();
                String inner = matcher.group(1) == null ? "" : matcher.group(1);
                Matcher withId = WITH_ID.matcher(inner);
                String shown;
                long id;
                if (withId.matches()) {
                    shown = withId.group(1).trim();
                    id = Long.parseLong(withId.group(2));
                    if (shown.isEmpty() && names.containsKey(id)) {
                        shown = names.get(id);
                    }
                } else if (inner.trim().isEmpty()) {
                    result.append(matcher.group());
                    continue;
                } else {
                    shown = inner.trim();
                    StoredRow row = stored.get(key(text.sourceType(), text.id(), matcher.start(), matcher.end()));
                    if (row != null && row.target() != null && names.containsKey(row.target())
                            && normalize(row.text()).equals(normalize(shown))) {
                        id = row.target();
                        if (!normalize(names.get(id)).equals(normalize(shown))) {
                            shown = names.get(id);
                        }
                    } else {
                        id = byName(shown, idsByName, seriesOfElement, ownSeries);
                    }
                }
                int start = result.length();
                result.append("{{").append(shown).append('|').append(id).append("}}");
                if (names.containsKey(id)) {
                    newRows.add(new NewRow(text.sourceType(), text.id(), id, shown, start, result.length()));
                }
            }
            result.append(text.value().substring(cursor));
            String value = result.toString();
            if (!value.equals(text.value())) {
                try (PreparedStatement update = connection.prepareStatement(
                        "UPDATE " + text.table() + " SET " + text.column() + " = ? WHERE id = ?")) {
                    update.setString(1, value);
                    update.setLong(2, text.id());
                    update.executeUpdate();
                }
            }
        }

        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("DELETE FROM element_mentions");
        }
        Timestamp now = Timestamp.valueOf(LocalDateTime.now());
        try (PreparedStatement insert = connection.prepareStatement("INSERT INTO element_mentions (source_type, source_id,"
                + " target_element_id, mention_text, start_offset, end_offset, created_at, updated_at)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?, ?)")) {
            for (NewRow row : newRows) {
                insert.setString(1, row.sourceType());
                insert.setLong(2, row.sourceId());
                insert.setLong(3, row.target());
                insert.setString(4, row.text());
                insert.setInt(5, row.start());
                insert.setInt(6, row.end());
                insert.setTimestamp(7, now);
                insert.setTimestamp(8, now);
                insert.executeUpdate();
            }
        }
    }

    /** The one element with the name, in the description's own series first, then anywhere; else 0. */
    private static long byName(String name, Map<String, List<Long>> idsByName, Map<Long, Set<Long>> seriesOfElement,
                               Set<Long> ownSeries) {
        List<Long> named = idsByName.getOrDefault(normalize(name), List.of());
        List<Long> own = named.stream()
                .filter(id -> !Collections.disjoint(seriesOfElement.getOrDefault(id, Set.of()), ownSeries))
                .toList();
        List<Long> step = own.isEmpty() ? named : own;
        return step.size() == 1 ? step.get(0) : 0L;
    }

    private static List<Text> texts(Connection connection, String sourceType, String table, String column,
                                    String typeColumn) throws SQLException {
        List<Text> texts = new ArrayList<>();
        String select = "SELECT id, " + column + (typeColumn == null ? "" : ", " + typeColumn)
                + " FROM " + table + " WHERE " + column + " LIKE '%{{%'";
        try (ResultSet rows = query(connection, select)) {
            while (rows.next()) {
                texts.add(new Text(typeColumn == null ? sourceType : rows.getString(3), rows.getLong(1), table, column,
                        rows.getString(2)));
            }
        }
        return texts;
    }

    private static Map<Long, Long> pairs(Connection connection, String select) throws SQLException {
        Map<Long, Long> pairs = new HashMap<>();
        try (ResultSet rows = query(connection, select)) {
            while (rows.next()) {
                pairs.put(rows.getLong(1), rows.getLong(2));
            }
        }
        return pairs;
    }

    private static ResultSet query(Connection connection, String select) throws SQLException {
        // Closing the result set closes the statement too.
        Statement statement = connection.createStatement();
        statement.closeOnCompletion();
        return statement.executeQuery(select);
    }

    private static Long toLong(Object value) {
        return value == null ? null : ((Number) value).longValue();
    }

    private static Set<Long> setOf(Long id) {
        return id == null ? Set.of() : Set.of(id);
    }

    private static String key(String sourceType, long sourceId, Integer start, Integer end) {
        return sourceType + ":" + sourceId + ":" + start + ":" + end;
    }

    private static String normalize(String name) {
        return name == null ? "" : name.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
