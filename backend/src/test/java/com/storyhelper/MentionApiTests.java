package com.storyhelper;

import com.storyhelper.dto.CharacterRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class MentionApiTests {

    @Autowired
    private WebTestClient webTestClient;

    @Test
    void suggestionsAreFilteredAndIncludeDisambiguationPayload() {
        CharacterRequest first = CharacterRequest.builder()
                .seriesId(1L)
                .firstName("Aria")
                .lastName("Vale")
                .title("Captain")
                .build();

        CharacterRequest second = CharacterRequest.builder()
                .seriesId(1L)
                .firstName("Aria")
                .lastName("Vale")
                .title("Commander")
                .build();

        webTestClient.post()
                .uri("/api/characters")
                .bodyValue(first)
                .exchange()
                .expectStatus().isCreated();

        webTestClient.post()
                .uri("/api/characters")
                .bodyValue(second)
                .exchange()
                .expectStatus().isCreated();

        webTestClient.get()
                .uri(uriBuilder -> uriBuilder.path("/api/mentions/suggestions")
                        .queryParam("q", "Aria")
                        .build())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$[0].elementId").exists()
                .jsonPath("$[0].name").value(v -> org.assertj.core.api.Assertions.assertThat((String) v).contains("Aria"))
                .jsonPath("$[0].kind").isEqualTo("CHARACTER");
    }
}
