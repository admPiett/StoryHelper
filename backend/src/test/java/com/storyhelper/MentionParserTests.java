package com.storyhelper;

import com.storyhelper.service.MentionParser;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MentionParserTests {

    private final MentionParser mentionParser = new MentionParser();

    @Test
    void normalizesWhitespaceInsideMentionToken() {
        List<MentionParser.MentionToken> tokens = mentionParser.parseTokens("A {{  John   Snow  }} mention");

        assertEquals(1, tokens.size());
        assertEquals("John   Snow", tokens.get(0).value());
    }

    @Test
    void ignoresPartialMentionTokens() {
        List<MentionParser.MentionToken> tokens = mentionParser.parseTokens("Starts {{incomplete token");

        assertEquals(0, tokens.size());
    }
}
