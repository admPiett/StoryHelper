package com.storyhelper;

import com.storyhelper.service.MentionParser;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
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

    @Test
    void readsTheIdAfterTheLastBar() {
        List<MentionParser.MentionToken> tokens = mentionParser.parseTokens(
                "{{ Strider | 17 }} {{|42}} {{A|b|9}} {{Agent|x}} {{}} {{Frodo}}");

        assertEquals(List.of("Strider", "", "A|b", "Agent|x", "Frodo"),
                tokens.stream().map(MentionParser.MentionToken::value).toList());
        assertEquals(Arrays.asList(17L, 42L, 9L, null, null),
                tokens.stream().map(MentionParser.MentionToken::elementId).toList());
        assertEquals("{{Strider|17}}", MentionParser.format(" Strider ", 17L));
    }
}
