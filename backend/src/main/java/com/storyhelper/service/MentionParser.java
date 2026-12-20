package com.storyhelper.service;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds the mentions in a description. A mention is {@code {{text|id}}}: the id of the element it
 * points at, after the last {@code |}, and the text shown for it. {@code {{Name}}}, with no id, is a
 * mention by name, which saving turns into one with an id.
 */
@Component
public class MentionParser {

    private static final Pattern MENTION_PATTERN = Pattern.compile("\\{\\{(.*?)\\}\\}");
    private static final Pattern WITH_ID = Pattern.compile("^(.*)\\|\\s*(\\d{1,18})\\s*$");

    public List<MentionToken> parseTokens(String text) {
        List<MentionToken> tokens = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return tokens;
        }

        Matcher matcher = MENTION_PATTERN.matcher(text);
        while (matcher.find()) {
            String inner = matcher.group(1) == null ? "" : matcher.group(1);
            Matcher withId = WITH_ID.matcher(inner);
            if (withId.matches()) {
                tokens.add(new MentionToken(withId.group(1).trim(), Long.parseLong(withId.group(2)),
                        matcher.start(), matcher.end()));
            } else if (!inner.trim().isEmpty()) {
                tokens.add(new MentionToken(inner.trim(), null, matcher.start(), matcher.end()));
            }
        }

        return tokens;
    }

    /** A mention as it's stored: {@code {{text|id}}}. */
    public static String format(String text, Long elementId) {
        return "{{" + (text == null ? "" : text.trim()) + "|" + elementId + "}}";
    }

    /**
     * One mention: its text, the id of the element it points at (null for a mention by name), and
     * where it is in the description.
     */
    public record MentionToken(String value, Long elementId, int startOffset, int endOffset) {
        public boolean hasId() {
            return elementId != null;
        }
    }
}
