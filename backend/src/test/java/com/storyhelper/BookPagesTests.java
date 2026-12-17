package com.storyhelper;

import com.storyhelper.dto.BookPageResponse;
import com.storyhelper.dto.ChapterLinkRequest;
import com.storyhelper.dto.DocumentDtos.VersionSummary;
import com.storyhelper.dto.EventRequest;
import com.storyhelper.dto.LocationRequest;
import com.storyhelper.model.Character;
import com.storyhelper.model.CharacterBook;
import com.storyhelper.model.DocumentKind;
import com.storyhelper.model.DocumentOwner;
import com.storyhelper.model.Series;
import com.storyhelper.repository.CharacterBookRepository;
import com.storyhelper.repository.CharacterRepository;
import com.storyhelper.repository.EventLink;
import com.storyhelper.repository.EventLinkRepository;
import com.storyhelper.repository.SeriesRepository;
import com.storyhelper.service.BookPageService;
import com.storyhelper.service.BookService;
import com.storyhelper.service.ChapterPageService;
import com.storyhelper.service.ChapterService;
import com.storyhelper.service.EventService;
import com.storyhelper.service.LocationService;
import com.storyhelper.service.StoryDocumentService;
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
class BookPagesTests {

    @Autowired private BookPageService pageService;
    @Autowired private ChapterPageService chapterPageService;
    @Autowired private StoryDocumentService documentService;
    @Autowired private BookService bookService;
    @Autowired private ChapterService chapterService;
    @Autowired private EventService eventService;
    @Autowired private LocationService locationService;
    @Autowired private SeriesRepository seriesRepository;
    @Autowired private CharacterRepository characterRepository;
    @Autowired private CharacterBookRepository characterBookRepository;
    @Autowired private EventLinkRepository eventLinkRepository;

    @Test
    void thePageShowsTheBookInItsSeriesWithItsChapters() {
        Fixture f = fixture();
        Long second = bookService.createBook(f.seriesId, "The Two Towers", null, 2).block().getId();
        bookService.updateBook(f.bookId, "The Fellowship of the Ring", "Part one", "Form the Fellowship", 1).block();

        Long council = chapterService.createChapter(f.bookId, "The Council", "Everyone argues", 2).block().getId();
        documentService.saveDraft(DocumentOwner.CHAPTER, f.chapterId, DocumentKind.TEXT, "<p>Three words here.</p>").block();
        documentService.saveDraft(DocumentOwner.CHAPTER, council, DocumentKind.TEXT, "<p>Two words.</p>").block();
        documentService.saveDraft(DocumentOwner.CHAPTER, council, DocumentKind.OUTLINE, "[{\"id\":\"a\",\"text\":\"Argue loudly\",\"depth\":0}]").block();
        Long sam = character(f.seriesId, null, "Sam");
        chapterPageService.saveCharacter(council, sam, new ChapterLinkRequest("POV", null, null)).block();
        chapterPageService.saveCharacter(council, f.characterId, new ChapterLinkRequest("POV", null, null)).block();

        BookPageResponse page = pageService.getPage(f.bookId).block();
        assertThat(page.book().purpose()).isEqualTo("Form the Fellowship");
        assertThat(page.series().id()).isEqualTo(f.seriesId);
        assertThat(page.bookCount()).isEqualTo(2);
        assertThat(page.previousBook()).isNull();
        assertThat(page.nextBook().id()).isEqualTo(second);
        assertThat(page.chapters()).extracting(c -> c.id(), c -> c.description(), c -> c.textWords(), c -> c.outlineWords())
                .containsExactly(tuple(f.chapterId, null, 3, 0), tuple(council, "Everyone argues", 2, 2));
        assertThat(page.chapters().get(1).povCharacters()).containsExactly("Mr. Frodo", "Sam");
        assertThat(page.chapters().get(0).povCharacters()).isEmpty();
        assertThat(page.totalWords()).isEqualTo(5);

        // The old update keeps the purpose.
        bookService.updateBook(f.bookId, "The Fellowship of the Ring", "Part one", 1).block();
        assertThat(pageService.getPage(f.bookId).block().book().purpose()).isEqualTo("Form the Fellowship");
    }

    @Test
    void charactersCarryARoleAndMustStayInABook() {
        Fixture f = fixture();
        Long stranger = character(fixture().seriesId, null, "Stranger");

        BookPageResponse page = pageService.saveCharacter(f.bookId, f.characterId,
                new ChapterLinkRequest("POV", null, " Carries the Ring ")).block();
        assertThat(page.characters()).extracting(c -> c.id(), c -> c.role(), c -> c.notes())
                .containsExactly(tuple(f.characterId, "POV", "Carries the Ring"));
        expectStatus(pageService.saveCharacter(f.bookId, stranger, new ChapterLinkRequest(null, null, null)),
                HttpStatus.BAD_REQUEST, "different series");

        // Frodo is only in this book, so he can't leave it.
        expectStatus(pageService.removeCharacter(f.bookId, f.characterId), HttpStatus.CONFLICT, "at least one book");

        Long second = bookService.createBook(f.seriesId, "The Two Towers", null, 2).block().getId();
        pageService.saveCharacter(second, f.characterId, new ChapterLinkRequest(null, null, null)).block();
        assertThat(pageService.removeCharacter(f.bookId, f.characterId).block().characters()).isEmpty();
    }

    @Test
    void anEventCantLeaveABookWhileItsChaptersHaveIt() {
        Fixture f = fixture();
        Long eventId = eventService.createEvent(EventRequest.builder().name("Weathertop").type("Battle").build())
                .block().getId();

        BookPageResponse page = pageService.saveEvent(f.bookId, eventId, new ChapterLinkRequest("OCCURS", true, null)).block();
        assertThat(page.events()).extracting(e -> e.id(), e -> e.important()).containsExactly(tuple(eventId, true));
        assertThat(eventLinkRepository.findTargetIds(EventLink.SERIES, eventId).collectList().block()).containsExactly(f.seriesId);

        chapterPageService.saveEvent(f.chapterId, eventId, new ChapterLinkRequest(null, null, null)).block();
        expectStatus(pageService.removeEvent(f.bookId, eventId), HttpStatus.CONFLICT, "Many Meetings");

        chapterPageService.removeLink(f.chapterId, com.storyhelper.repository.StoryLink.CHAPTER_EVENT, eventId).block();
        assertThat(pageService.removeEvent(f.bookId, eventId).block().events()).isEmpty();
    }

    @Test
    void locationLinksCheckNamesAndSurviveEditingTheLocation() {
        Fixture f = fixture();
        String name = "Bree " + UUID.randomUUID();
        Long bree = locationService.createLocation(LocationRequest.builder().name(name).type("Town")
                .seriesIds(List.of(f.seriesId)).build()).block().getId();
        // The same name in another series is fine until it joins this book.
        Long otherSeries = fixture().seriesId;
        Long twin = locationService.createLocation(LocationRequest.builder().name(name).type("Town")
                .seriesIds(List.of(otherSeries)).build()).block().getId();

        BookPageResponse page = pageService.saveLocation(f.bookId, bree, new ChapterLinkRequest("MAIN_SETTING", true, "The Prancing Pony")).block();
        assertThat(page.locations()).extracting(l -> l.id(), l -> l.role(), l -> l.notes())
                .containsExactly(tuple(bree, "MAIN_SETTING", "The Prancing Pony"));
        expectStatus(pageService.saveLocation(f.bookId, twin, new ChapterLinkRequest(null, null, null)),
                HttpStatus.BAD_REQUEST, "already called");

        // Editing the location elsewhere keeps the book link's details.
        locationService.updateLocation(bree, LocationRequest.builder().name(name).type("Town")
                .seriesIds(List.of(f.seriesId)).bookIds(List.of(f.bookId)).build()).block();
        assertThat(pageService.getPage(f.bookId).block().locations())
                .extracting(l -> l.role(), l -> l.notes()).containsExactly(tuple("MAIN_SETTING", "The Prancing Pony"));

        assertThat(pageService.removeLocation(f.bookId, bree).block().locations()).isEmpty();
        expectStatus(pageService.removeLocation(f.bookId, bree), HttpStatus.NOT_FOUND, "isn't linked to this book");
    }

    @Test
    void booksHaveAVersionedOutlineButNoText() {
        Fixture f = fixture();
        String outline = "[{\"id\":\"a\",\"text\":\"Leave the Shire\",\"depth\":0}]";
        VersionSummary first = documentService.saveVersion(DocumentOwner.BOOK, f.bookId, DocumentKind.OUTLINE, outline, "Plan").block();
        assertThat(first.versionNumber()).isEqualTo(1);
        documentService.saveDraft(DocumentOwner.BOOK, f.bookId, DocumentKind.OUTLINE, "[]").block();

        assertThat(pageService.getPage(f.bookId).block().outline().versionCount()).isEqualTo(1);
        assertThat(documentService.restoreVersion(DocumentOwner.BOOK, f.bookId, DocumentKind.OUTLINE, first.id()).block().content())
                .contains("Leave the Shire");
        // A chapter's versions aren't the book's, even with the same id.
        expectStatus(documentService.getVersion(DocumentOwner.CHAPTER, f.chapterId, DocumentKind.OUTLINE, first.id()),
                HttpStatus.NOT_FOUND, "Version not found");
        expectStatus(documentService.getDraft(DocumentOwner.BOOK, f.bookId, DocumentKind.TEXT),
                HttpStatus.NOT_FOUND, "Books don't have a text document");

        bookService.deleteBook(f.bookId).block();
        expectStatus(documentService.listVersions(DocumentOwner.BOOK, f.bookId, DocumentKind.OUTLINE),
                HttpStatus.NOT_FOUND, "Book not found");
    }

    // --- Fixtures ---

    private record Fixture(Long seriesId, Long bookId, Long chapterId, Long characterId) {
    }

    private Fixture fixture() {
        LocalDateTime now = LocalDateTime.now();
        Series series = new Series();
        series.setTitle("Book pages " + UUID.randomUUID());
        series.setIsDeleted(false);
        series.setCreatedAt(now);
        series.setUpdatedAt(now);
        Long seriesId = seriesRepository.save(series).block().getId();
        Long bookId = bookService.createBook(seriesId, "The Fellowship of the Ring", null, 1).block().getId();
        Long chapterId = chapterService.createChapter(bookId, "Many Meetings", null, 1).block().getId();
        Long characterId = character(seriesId, "Mr.", "Frodo");
        characterBookRepository.save(new CharacterBook(null, characterId, bookId, now)).block();
        return new Fixture(seriesId, bookId, chapterId, characterId);
    }

    private Long character(Long seriesId, String title, String firstName) {
        return characterRepository.save(Character.builder().seriesId(seriesId).title(title).firstName(firstName).build())
                .block().getId();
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
