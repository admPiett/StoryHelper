package com.storyhelper;

import com.storyhelper.dto.CharacterRequest;
import com.storyhelper.dto.CharacterResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class MentionRenameStabilityTests {

    @Autowired
    private WebTestClient webTestClient;

    @Test
    void characterReferencesRemainStableAfterTargetRename() {
        CharacterResponse target = createCharacter("Old", "Name");
        CharacterResponse source = createCharacter("Source", "Holder");

        CharacterRequest sourceWithMention = CharacterRequest.builder()
                .seriesId(source.getSeriesId())
                .firstName(source.getFirstName())
                .lastName(source.getLastName())
                .biography("Mentions {{Old Name}} in biography")
                .build();

        webTestClient.put()
                .uri("/api/characters/{id}", source.getId())
                .bodyValue(sourceWithMention)
                .exchange()
                .expectStatus().isOk();

        webTestClient.get()
                .uri("/api/characters/{id}/references", target.getId())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$[?(@.sourceType == 'CHARACTER' && @.sourceId == %s)]".formatted(source.getId())).isNotEmpty();

        CharacterRequest renamedTarget = CharacterRequest.builder()
                .seriesId(target.getSeriesId())
                .firstName("New")
                .lastName("Identity")
                .build();

        webTestClient.put()
                .uri("/api/characters/{id}", target.getId())
                .bodyValue(renamedTarget)
                .exchange()
                .expectStatus().isOk();

        webTestClient.get()
                .uri("/api/characters/{id}/references", target.getId())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$[?(@.sourceType == 'CHARACTER' && @.sourceId == %s)]".formatted(source.getId())).isNotEmpty();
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
}
