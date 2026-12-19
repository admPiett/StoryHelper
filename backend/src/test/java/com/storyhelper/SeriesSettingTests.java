package com.storyhelper;

import com.storyhelper.dto.MentionSourceType;
import com.storyhelper.dto.OrganizationDtos.OrganizationRequest;
import com.storyhelper.dto.SeriesDetailResponse;
import com.storyhelper.model.Series;
import com.storyhelper.service.MentionService;
import com.storyhelper.service.OrganizationService;
import com.storyhelper.service.SeriesService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@AutoConfigureWebTestClient
class SeriesSettingTests {

    @Autowired private SeriesService seriesService;
    @Autowired private OrganizationService organizationService;
    @Autowired private MentionService mentionService;
    @Autowired private WebTestClient webTestClient;

    @Test
    void aSeriesHasADescriptionAndASettingThatCanBeChanged() {
        String title = "Earthsea " + UUID.randomUUID();
        Series created = seriesService.createSeries(title, " Wizards and islands ", "  An archipelago of a thousand islands. ").block();

        SeriesDetailResponse detail = seriesService.getSeriesDetail(created.getId()).block();
        assertThat(detail.title()).isEqualTo(title);
        assertThat(detail.description()).isEqualTo("Wizards and islands");
        assertThat(detail.setting()).isEqualTo("An archipelago of a thousand islands.");
        assertThat(seriesService.getSeriesNavigationInfo(created.getId()).block().getDescription()).isEqualTo("Wizards and islands");

        SeriesDetailResponse updated = seriesService.updateSeries(created.getId(), title + " Cycle", null,
                "The Kargad Lands lie to the east.").block();
        assertThat(updated.title()).isEqualTo(title + " Cycle");
        assertThat(updated.description()).isNull();
        assertThat(updated.setting()).isEqualTo("The Kargad Lands lie to the east.");

        // A blank setting clears it.
        assertThat(seriesService.updateSeries(created.getId(), title, "Back", " ").block().setting()).isNull();
    }

    @Test
    void theSettingAndDescriptionMentionElementsSeparately() {
        Series series = seriesService.createSeries("Mentions " + UUID.randomUUID(), null, null).block();
        Long council = organizationService.createOrganization(new OrganizationRequest("Council of the Wise", "COUNCIL", null,
                List.of(series.getId()), List.of(), List.of())).block().id();

        seriesService.updateSeries(series.getId(), series.getTitle(), "The {{Council of the Wise}} meets",
                "Long ago the {{Council of the Wise}} was founded").block();

        assertThat(mentionService.references(council).block())
                .extracting(ref -> ref.sourceType() + ":" + ref.sourceTitle() + ":" + ref.excerpt())
                .containsExactly(
                        MentionSourceType.SERIES + ":" + series.getTitle() + ":Council of the Wise",
                        MentionSourceType.SERIES_SETTING + ":" + series.getTitle() + ":Council of the Wise");

        // Clearing the setting drops its mentions only.
        seriesService.updateSeries(series.getId(), series.getTitle(), "The {{Council of the Wise}} meets", null).block();
        assertThat(mentionService.references(council).block()).extracting(ref -> ref.sourceType())
                .containsExactly(MentionSourceType.SERIES);

        StepVerifier.create(seriesService.updateSeries(series.getId(), series.getTitle(), null, "{{Nobody here}}"))
                .expectErrorSatisfies(error -> assertThat(error.getMessage()).contains("Nothing is called \"Nobody here\""))
                .verify();
    }

    @Test
    void titlesAreCheckedWhenChanged() {
        String title = "Titles " + UUID.randomUUID();
        Series first = seriesService.createSeries(title, null, null).block();
        Series second = seriesService.createSeries(title + " II", null, null).block();

        expectStatus(seriesService.updateSeries(second.getId(), title.toUpperCase(), null, null), HttpStatus.CONFLICT,
                "Series title already exists");
        expectStatus(seriesService.updateSeries(second.getId(), "  ", null, null), HttpStatus.BAD_REQUEST,
                "Series title is required");
        // Its own title, in another case, is fine.
        assertThat(seriesService.updateSeries(first.getId(), title.toLowerCase(), null, null).block().title())
                .isEqualTo(title.toLowerCase());

        seriesService.deleteSeries(second.getId()).block();
        expectStatus(seriesService.updateSeries(second.getId(), "Anything", null, null), HttpStatus.NOT_FOUND, "Series not found");
        expectStatus(seriesService.getSeriesDetail(second.getId()), HttpStatus.NOT_FOUND, "Series not found");
        expectStatus(seriesService.getSeriesDetail(-1L), HttpStatus.NOT_FOUND, "Series not found with id: -1");
    }

    @Test
    void theEndpointsWorkOverHttp() {
        String title = "Http " + UUID.randomUUID();
        Long id = webTestClient.post().uri("/api/series")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("title", title, "setting", "A drowned world"))
                .exchange()
                .expectStatus().isCreated()
                .expectBody(Series.class)
                .returnResult().getResponseBody().getId();

        webTestClient.get().uri("/api/series/{id}/details", id)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.setting").isEqualTo("A drowned world");

        webTestClient.put().uri("/api/series/{id}", id)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("title", title, "description", "Short", "setting", "A drowned world, long after the flood"))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.description").isEqualTo("Short")
                .jsonPath("$.setting").isEqualTo("A drowned world, long after the flood");

        webTestClient.get().uri("/api/series/{id}", id)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.description").isEqualTo("Short");

        webTestClient.put().uri("/api/series/{id}", id)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("title", ""))
                .exchange()
                .expectStatus().isBadRequest();
        webTestClient.get().uri("/api/series/{id}/details", -5).exchange().expectStatus().isNotFound();
    }

    private static void expectStatus(Mono<?> call, HttpStatus status, String messagePart) {
        StepVerifier.create(call)
                .expectErrorSatisfies(error -> {
                    assertThat(error).isInstanceOf(ResponseStatusException.class);
                    ResponseStatusException rse = (ResponseStatusException) error;
                    assertThat(rse.getStatusCode()).isEqualTo(status);
                    assertThat(rse.getReason()).contains(messagePart);
                })
                .verify();
    }
}
