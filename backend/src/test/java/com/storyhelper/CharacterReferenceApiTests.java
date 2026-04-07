package com.storyhelper;

import com.storyhelper.dto.CharacterRequest;
import com.storyhelper.dto.CharacterResponse;
import com.storyhelper.dto.MentionSourceType;
import com.storyhelper.model.CharacterMention;
import com.storyhelper.repository.CharacterMentionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.time.LocalDateTime;
import java.util.List;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class CharacterReferenceApiTests {

    @Autowired
    private WebTestClient webTestClient;

    @Autowired
    private CharacterMentionRepository characterMentionRepository;

    @BeforeEach
    void cleanMentions() {
        characterMentionRepository.deleteAll().block();
    }

    @Test
    void referencesEndpointReturnsSourcesAcrossAllSupportedTypes() {
        CharacterResponse target = createCharacter("Ref", "Target");
        CharacterResponse sourceCharacter = createCharacter("Source", "Character");

        LocalDateTime now = LocalDateTime.now();
        List<CharacterMention> mentions = List.of(
                mention(MentionSourceType.SERIES, 1L, target.getId(), "Ref Target", now),
                mention(MentionSourceType.BOOK, 1L, target.getId(), "Ref Target", now),
                mention(MentionSourceType.CHAPTER, 1L, target.getId(), "Ref Target", now),
                mention(MentionSourceType.CHARACTER, sourceCharacter.getId(), target.getId(), "Ref Target", now)
        );

        characterMentionRepository.saveAll(mentions).collectList().block();

        webTestClient.get()
                .uri("/api/characters/{id}/references", target.getId())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$[?(@.sourceType == 'SERIES')]").isNotEmpty()
                .jsonPath("$[?(@.sourceType == 'BOOK')]").isNotEmpty()
                .jsonPath("$[?(@.sourceType == 'CHAPTER')]").isNotEmpty()
                .jsonPath("$[?(@.sourceType == 'CHARACTER')]").isNotEmpty();
    }

    private CharacterResponse createCharacter(String firstName, String lastName) {
        CharacterRequest request = CharacterRequest.builder()
                .seriesId(1L)
                .firstName(firstName)
                .lastName(lastName)
                .build();

        return webTestClient.post()
                .uri("/api/characters")
                .bodyValue(request)
                .exchange()
                .expectStatus().isCreated()
                .expectBody(CharacterResponse.class)
                .returnResult()
                .getResponseBody();
    }

    private CharacterMention mention(MentionSourceType type, Long sourceId, Long targetId, String text, LocalDateTime now) {
        return CharacterMention.builder()
                .sourceType(type.name())
                .sourceId(sourceId)
                .targetCharacterId(targetId)
                .mentionText(text)
                .startOffset(0)
                .endOffset(text.length())
                .createdAt(now)
                .updatedAt(now)
                .build();
    }
}
