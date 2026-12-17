package com.storyhelper;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.util.Map;

@SpringBootTest
@AutoConfigureWebTestClient
class EventApiTests {

    @Autowired
    private WebTestClient webTestClient;

    @Test
    void createReadRelateAndDeleteOverHttp() {
        Long first = createEvent("Sauron returns", "Beginning", "3000-01-01");
        Long second = createEvent("War of the Ring", "War", "3018-01-01");

        webTestClient.post().uri("/api/events/{id}/relationships", second)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("kind", "CAUSED_BY", "targetEventId", first))
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.relationships[0].label").isEqualTo("Caused by")
                .jsonPath("$.relationships[0].relatedEvent.name").isEqualTo("Sauron returns");

        webTestClient.get().uri("/api/events/{id}", first)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.startDate").isEqualTo("3000-01-01")
                .jsonPath("$.relationships[0].kind").isEqualTo("CAUSES");

        webTestClient.delete().uri("/api/events/{id}", first).exchange().expectStatus().isNoContent();
        webTestClient.get().uri("/api/events/{id}", first).exchange().expectStatus().isNotFound()
                .expectBody().jsonPath("$.message").isEqualTo("Event not found with id: " + first);
    }

    @Test
    void validationErrorsComeBackWithAReadableMessage() {
        webTestClient.post().uri("/api/events")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("name", " ", "type", "War"))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.message").value(message -> org.assertj.core.api.Assertions.assertThat((String) message)
                        .contains("Name is required").doesNotContain("date"));
    }

    @Test
    void serviceErrorsComeBackWithTheirReason() {
        webTestClient.post().uri("/api/events")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("name", "Backwards", "type", "War", "startDate", "2000-05-01", "endDate", "2000-04-01"))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.message").isEqualTo("End date can't be before the start date");
    }

    @Test
    void anUndatedEventCanBePlacedWithBeforeAndAfter() {
        Long dated = createEvent("Coronation", "Beginning", "3019-05-01");
        Long undated = createEvent("Secret council", "Misc", null);

        webTestClient.get().uri("/api/events/{id}", undated)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.startDate").doesNotExist();

        webTestClient.post().uri("/api/events/{id}/relationships", undated)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("kind", "BEFORE", "targetEventId", dated))
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.relationships[0].label").isEqualTo("Before");

        webTestClient.get().uri("/api/events/{id}", dated)
                .exchange()
                .expectBody()
                .jsonPath("$.relationships[0].kind").isEqualTo("AFTER");

        // The reverse would contradict it.
        webTestClient.post().uri("/api/events/{id}/relationships", dated)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("kind", "BEFORE", "targetEventId", undated))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.message").isEqualTo("That would create a loop of Before/After relationships");
    }

    private Long createEvent(String name, String type, String startDate) {
        Map<String, Object> body = new java.util.HashMap<>(Map.of("name", name, "type", type));
        if (startDate != null) {
            body.put("startDate", startDate);
        }
        return ((Number) webTestClient.post().uri("/api/events")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body)
                .exchange()
                .expectStatus().isCreated()
                .expectBody(Map.class)
                .returnResult()
                .getResponseBody()
                .get("id")).longValue();
    }
}
