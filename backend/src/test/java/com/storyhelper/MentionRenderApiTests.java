package com.storyhelper;

import com.storyhelper.dto.CharacterRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class MentionRenderApiTests {

    @Autowired
    private WebTestClient webTestClient;

    @Test
    void previewRenderIncludesLinkAndMissingSegments() {
        CharacterRequest existing = CharacterRequest.builder()
                .seriesId(1L)
                .firstName("Navi")
                .lastName("Link")
                .build();

        webTestClient.post()
                .uri("/api/characters")
                .bodyValue(existing)
                .exchange()
                .expectStatus().isCreated();

        webTestClient.post()
                .uri("/api/descriptions/preview-render")
                .bodyValue(new PreviewRequest("SERIES", 1L, "See {{Navi Link}} and {{Missing Person}}"))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$[1].type").isEqualTo("MENTION_LINK")
                .jsonPath("$[1].href").value(value -> org.assertj.core.api.Assertions
                        .assertThat((String) value)
                        .matches("/characters/\\d+"))
                .jsonPath("$[3].type").isEqualTo("MENTION_MISSING");
    }

    private record PreviewRequest(String sourceType, Long sourceId, String description) {
    }
}
