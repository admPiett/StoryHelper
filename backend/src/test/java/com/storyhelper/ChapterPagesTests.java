package com.storyhelper;

import com.storyhelper.dto.DocumentDtos.VersionSummary;
import com.storyhelper.dto.ChapterLinkRequest;
import com.storyhelper.dto.ChapterPageResponse;
import com.storyhelper.dto.EventRequest;
import com.storyhelper.model.Book;
import com.storyhelper.model.DocumentKind;
import com.storyhelper.model.DocumentOwner;
import com.storyhelper.model.ElementKind;
import com.storyhelper.model.Character;
import com.storyhelper.model.Location;
import com.storyhelper.model.Series;
import com.storyhelper.repository.BookRepository;
import com.storyhelper.repository.DocumentStore;
import com.storyhelper.repository.CharacterRepository;
import com.storyhelper.repository.LocationRepository;
import com.storyhelper.repository.SeriesRepository;
import com.storyhelper.service.StoryDocumentService;
import com.storyhelper.service.ChapterPageService;
import com.storyhelper.service.ChapterService;
import com.storyhelper.service.EventService;
import com.storyhelper.service.LocationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@SpringBootTest
class ChapterPagesTests {

    @Autowired private ChapterPageService pageService;
    @Autowired private StoryDocumentService documentService;
    @Autowired private ChapterService chapterService;
    @Autowired private EventService eventService;
    @Autowired private SeriesRepository seriesRepository;
    @Autowired private BookRepository bookRepository;
    @Autowired private CharacterRepository characterRepository;
    @Autowired private LocationRepository locationRepository;
    @Autowired private LocationService locationService;
    @Autowired private DocumentStore documentStore;

    // --- Overview ---

    @Test
    void thePageShowsTheChapterInItsBook() {
        Fixture f = fixture();
        Long second = chapterService.createChapter(f.bookId, "The Council", null, 2).block().getId();
        Long third = chapterService.createChapter(f.bookId, "The Ring Goes South", null, 3).block().getId();

        chapterService.updateChapter(second, "The Council of Elrond", "Everyone argues", "Decide the Ring's fate", 2).block();

        ChapterPageResponse page = pageService.getPage(second).block();
        assertThat(page.chapter().title()).isEqualTo("The Council of Elrond");
        assertThat(page.chapter().purpose()).isEqualTo("Decide the Ring's fate");
        assertThat(page.book().id()).isEqualTo(f.bookId);
        assertThat(page.series().id()).isEqualTo(f.seriesId);
        assertThat(page.chapterCount()).isEqualTo(3);
        assertThat(page.previousChapter().id()).isEqualTo(f.chapterId);
        assertThat(page.nextChapter().id()).isEqualTo(third);
        assertThat(page.outline().updatedAt()).isNull();

        // The old four-argument update keeps the purpose.
        chapterService.updateChapter(second, "The Council of Elrond", "Everyone argues", 2).block();
        assertThat(pageService.getPage(second).block().chapter().purpose()).isEqualTo("Decide the Ring's fate");
        // A blank purpose clears it.
        chapterService.updateChapter(second, "The Council of Elrond", null, " ", 2).block();
        assertThat(pageService.getPage(second).block().chapter().purpose()).isNull();
    }

    // --- Details: characters, events, locations ---

    @Test
    void charactersCarryARoleAndNotesWithPovFirst() {
        Fixture f = fixture();
        Long sam = character(f.seriesId, null, "Sam");

        pageService.saveElement(f.chapterId, sam, new ChapterLinkRequest(null, null, null)).block();
        ChapterPageResponse page = pageService.saveElement(f.chapterId, f.characterId,
                new ChapterLinkRequest("POV", null, "  Sees the Ring for the first time  ")).block();

        assertThat(page.elements(ElementKind.CHARACTER)).extracting(c -> c.id(), c -> c.role(), c -> c.notes())
                .containsExactly(tuple(f.characterId, "POV", "Sees the Ring for the first time"), tuple(sam, "MINOR", null));

        // Saving again updates rather than duplicating.
        page = pageService.saveElement(f.chapterId, sam, new ChapterLinkRequest("MENTIONED", null, "Asleep")).block();
        assertThat(page.elements(ElementKind.CHARACTER)).hasSize(2);
        assertThat(page.elements(ElementKind.CHARACTER).get(1).role()).isEqualTo("MENTIONED");

        page = pageService.removeElement(f.chapterId, sam).block();
        assertThat(page.elements(ElementKind.CHARACTER)).extracting(c -> c.id()).containsExactly(f.characterId);
    }

    @Test
    void characterLinksAreChecked() {
        Fixture f = fixture();
        Long otherSeries = fixture().seriesId;
        Long stranger = character(otherSeries, null, "Stranger");

        expectStatus(pageService.saveElement(f.chapterId, f.characterId, new ChapterLinkRequest("HERO", null, null)),
                HttpStatus.BAD_REQUEST, "role must be one of");
        expectStatus(pageService.saveElement(f.chapterId, stranger, new ChapterLinkRequest(null, null, null)),
                HttpStatus.BAD_REQUEST, "different series");
        expectStatus(pageService.saveElement(f.chapterId, Long.MAX_VALUE, new ChapterLinkRequest(null, null, null)),
                HttpStatus.NOT_FOUND, "Element not found with id: " + Long.MAX_VALUE);
        expectStatus(pageService.removeElement(f.chapterId, f.characterId),
                HttpStatus.NOT_FOUND, "isn't linked");
    }

    @Test
    void linkingAnEventAlsoLinksItsBookAndSeriesAndSurvivesEditingTheEvent() {
        Fixture f = fixture();
        Long eventId = eventService.createEvent(EventRequest.builder().name("Breaking of the Fellowship").type("Ending").build())
                .block().getId();

        ChapterPageResponse page = pageService.saveElement(f.chapterId, eventId,
                new ChapterLinkRequest("FLASHBACK", true, "Remembered by Frodo")).block();
        assertThat(page.elements(ElementKind.EVENT)).extracting(e -> e.id(), e -> e.role(), e -> e.important(), e -> e.notes())
                .containsExactly(tuple(eventId, "FLASHBACK", true, "Remembered by Frodo"));
        assertThat(eventService.getEventDetail(eventId).block().getAssociatedSeries()).extracting(s -> s.getId()).containsExactly(f.seriesId);
        assertThat(eventService.getEventDetail(eventId).block().getAssociatedBooks()).extracting(b -> b.getId()).containsExactly(f.bookId);

        // Editing the event elsewhere keeps the chapter link's details.
        eventService.updateEvent(eventId, EventRequest.builder().name("Breaking of the Fellowship").type("Ending")
                .seriesIds(List.of(f.seriesId)).bookIds(List.of(f.bookId)).chapterIds(List.of(f.chapterId)).build()).block();
        assertThat(pageService.getPage(f.chapterId).block().elements(ElementKind.EVENT))
                .extracting(e -> e.role(), e -> e.notes()).containsExactly(tuple("FLASHBACK", "Remembered by Frodo"));

        // A deleted event drops off the page.
        eventService.deleteEvent(eventId).block();
        assertThat(pageService.getPage(f.chapterId).block().elements(ElementKind.EVENT)).isEmpty();
    }

    @Test
    void locationsCarryARoleAndImportance() {
        Fixture f = fixture();
        ChapterPageResponse page = pageService.saveElement(f.chapterId, f.locationId,
                new ChapterLinkRequest("MAIN_SETTING", true, null)).block();
        assertThat(page.elements(ElementKind.LOCATION)).extracting(l -> l.id(), l -> l.role(), l -> l.important())
                .containsExactly(tuple(f.locationId, "MAIN_SETTING", true));

        locationService.deleteLocation(f.locationId).block();
        assertThat(pageService.getPage(f.chapterId).block().elements(ElementKind.LOCATION)).isEmpty();
        expectStatus(pageService.saveElement(f.chapterId, f.locationId, new ChapterLinkRequest(null, null, null)),
                HttpStatus.NOT_FOUND, "Element not found with id: " + f.locationId);
    }

    // --- Outline and text ---

    @Test
    void draftsSaveWithoutMakingVersions() {
        Fixture f = fixture();
        assertThat(documentService.getDraft(DocumentOwner.CHAPTER, f.chapterId, DocumentKind.TEXT).block().content()).isEmpty();
        assertThat(documentService.getDraft(DocumentOwner.CHAPTER, f.chapterId, DocumentKind.OUTLINE).block().content()).isEqualTo("[]");

        var draft = documentService.saveDraft(DocumentOwner.CHAPTER, f.chapterId, DocumentKind.TEXT,
                "<p>It was a <strong>dark</strong>&nbsp;night.</p><hr><p>— Then dawn.</p>").block();
        assertThat(draft.wordCount()).isEqualTo(7);
        documentService.saveDraft(DocumentOwner.CHAPTER, f.chapterId, DocumentKind.TEXT, "<p>Rewritten.</p>").block();

        assertThat(documentService.listVersions(DocumentOwner.CHAPTER, f.chapterId, DocumentKind.TEXT).block()).isEmpty();
        assertThat(documentService.getDraft(DocumentOwner.CHAPTER, f.chapterId, DocumentKind.TEXT).block().content()).isEqualTo("<p>Rewritten.</p>");
        assertThat(pageService.getPage(f.chapterId).block().text().wordCount()).isEqualTo(1);
    }

    @Test
    void versionsAreNumberedAndCanBeReadAndRestored() {
        Fixture f = fixture();
        VersionSummary first = documentService.saveVersion(DocumentOwner.CHAPTER, f.chapterId, DocumentKind.OUTLINE,
                outline("Arrive at Rivendell", "Council"), "  First pass ").block();
        VersionSummary second = documentService.saveVersion(DocumentOwner.CHAPTER, f.chapterId, DocumentKind.OUTLINE,
                outline("Arrive", "Council", "Departure"), null).block();
        documentService.saveDraft(DocumentOwner.CHAPTER, f.chapterId, DocumentKind.OUTLINE, outline("Work in progress")).block();

        assertThat(first.versionNumber()).isEqualTo(1);
        assertThat(first.label()).isEqualTo("First pass");
        assertThat(second.versionNumber()).isEqualTo(2);
        assertThat(second.wordCount()).isEqualTo(3);
        assertThat(documentService.listVersions(DocumentOwner.CHAPTER, f.chapterId, DocumentKind.OUTLINE).block())
                .extracting(VersionSummary::versionNumber).containsExactly(2, 1);
        // Versions of the outline and the text are counted separately.
        assertThat(documentService.listVersions(DocumentOwner.CHAPTER, f.chapterId, DocumentKind.TEXT).block()).isEmpty();

        assertThat(documentService.getVersion(DocumentOwner.CHAPTER, f.chapterId, DocumentKind.OUTLINE, first.id()).block().content())
                .contains("Arrive at Rivendell");
        expectStatus(documentService.getVersion(DocumentOwner.CHAPTER, f.chapterId, DocumentKind.TEXT, first.id()),
                HttpStatus.NOT_FOUND, "Version not found");

        var restored = documentService.restoreVersion(DocumentOwner.CHAPTER, f.chapterId, DocumentKind.OUTLINE, first.id()).block();
        assertThat(restored.content()).contains("Arrive at Rivendell");
        assertThat(documentService.listVersions(DocumentOwner.CHAPTER, f.chapterId, DocumentKind.OUTLINE).block()).hasSize(2);
        assertThat(pageService.getPage(f.chapterId).block().outline().versionCount()).isEqualTo(2);
    }

    @Test
    void outlinesMustHaveTheRightShape() {
        Fixture f = fixture();
        expectStatus(documentService.saveDraft(DocumentOwner.CHAPTER, f.chapterId, DocumentKind.OUTLINE, "not json"),
                HttpStatus.BAD_REQUEST, "isn't valid JSON");
        expectStatus(documentService.saveDraft(DocumentOwner.CHAPTER, f.chapterId, DocumentKind.OUTLINE, "{\"text\":\"x\"}"),
                HttpStatus.BAD_REQUEST, "list of items");
        expectStatus(documentService.saveDraft(DocumentOwner.CHAPTER, f.chapterId, DocumentKind.OUTLINE, "[{\"text\":\"x\",\"depth\":99}]"),
                HttpStatus.BAD_REQUEST, "depth from 0");
        expectStatus(documentService.saveDraft(DocumentOwner.CHAPTER, Long.MAX_VALUE, DocumentKind.TEXT, "<p>x</p>"),
                HttpStatus.NOT_FOUND, "Chapter not found");
    }

    @Test
    void deletingAChapterRemovesItsVersions() {
        Fixture f = fixture();
        documentService.saveVersion(DocumentOwner.CHAPTER, f.chapterId, DocumentKind.TEXT, "<p>Gone soon</p>", null).block();
        chapterService.deleteChapter(f.chapterId).block();
        assertThat(documentStore.listVersions(DocumentOwner.CHAPTER, f.chapterId, DocumentKind.TEXT).collectList().block()).isEmpty();
    }

    // --- Fixtures ---

    private record Fixture(Long seriesId, Long bookId, Long chapterId, Long characterId, Long locationId) {
    }

    private Fixture fixture() {
        LocalDateTime now = LocalDateTime.now();
        Series series = new Series();
        series.setTitle("Chapter pages " + UUID.randomUUID());
        series.setIsDeleted(false);
        series.setCreatedAt(now);
        series.setUpdatedAt(now);
        Long seriesId = seriesRepository.save(series).block().getId();

        Book book = new Book();
        book.setSeriesId(seriesId);
        book.setTitle("The Fellowship of the Ring");
        book.setOrderNumber(1);
        book.setCreatedAt(now);
        book.setUpdatedAt(now);
        Long bookId = bookRepository.save(book).block().getId();

        Long chapterId = chapterService.createChapter(bookId, "Many Meetings", null, 1).block().getId();
        Long characterId = character(seriesId, "Mr.", "Frodo");
        Long locationId = locationRepository.save(Location.builder()
                .name("Rivendell " + UUID.randomUUID()).type("Town")
                .createdAt(now).updatedAt(now).build()).block().getId();
        return new Fixture(seriesId, bookId, chapterId, characterId, locationId);
    }

    private Long character(Long seriesId, String title, String firstName) {
        return characterRepository.save(Character.builder().seriesId(seriesId).title(title).firstName(firstName).build())
                .block().getId();
    }

    private static String outline(String... items) {
        StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < items.length; i++) {
            if (i > 0) {
                json.append(',');
            }
            json.append("{\"id\":\"i").append(i).append("\",\"text\":\"").append(items[i]).append("\",\"depth\":").append(i % 2).append('}');
        }
        return json.append(']').toString();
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
