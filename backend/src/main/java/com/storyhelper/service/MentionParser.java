package com.storyhelper.service;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class MentionParser {

    private static final Pattern MENTION_PATTERN = Pattern.compile("\\{\\{(.*?)\\}\\}");

    public List<MentionToken> parseTokens(String text) {
        List<MentionToken> tokens = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return tokens;
        }

        Matcher matcher = MENTION_PATTERN.matcher(text);
        while (matcher.find()) {
            String rawValue = matcher.group(1);
            String normalizedValue = rawValue == null ? "" : rawValue.trim();
            if (!normalizedValue.isEmpty()) {
                tokens.add(new MentionToken(normalizedValue, matcher.start(), matcher.end()));
            }
        }

        return tokens;
    }

    public record MentionToken(String value, int startOffset, int endOffset) {
    }
}
