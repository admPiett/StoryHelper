package com.storyhelper;

import com.storyhelper.dto.ChapterLinkRequest;
import com.storyhelper.dto.ElementLinkDtos.NewLinkRequest;
import com.storyhelper.dto.ObjectDtos.ObjectDetailResponse;
import com.storyhelper.dto.ObjectDtos.ObjectRequest;
import com.storyhelper.dto.ObjectDtos.ObjectResponse;
import com.storyhelper.model.Character;
import com.storyhelper.model.ElementKind;
import com.storyhelper.model.Series;
import com.storyhelper.repository.CharacterRepository;
import com.storyhelper.repository.SeriesRepository;
import com.storyhelper.repository.StoryObjectQueryRepository.Filter;
import com.storyhelper.service.BookPageService;
import com.storyhelper.service.BookService;
import com.storyhelper.service.ChapterPageService;
import com.storyhelper.service.ChapterService;
import com.storyhelper.service.ElementLinkService;
import com.storyhelper.service.ObjectService;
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

@SpringBootTest
class ObjectTests {

    @Autowired private ObjectService objectService;
    @Autowired private ElementLinkService linkService;
    @Autowired private ChapterPageService chapterPageService;
    @Autowired private BookPageService bookPageService;
    @Autowired private ChapterService chapterService;
    @Autowired private BookService bookService;
    @Autowired private SeriesRepository seriesRepository;
    @Autowired private CharacterRepository characterRepository;

    @Test
    void anObjectHasCharactersBooksAndChapters() {
        Long seriesId = series();
        Long bookId = bookService.createBook(seriesId, "The Hobbit", null, 1).block().getId();
        Long chapterId = chapterService.createChapter(bookId, "Riddles in the Dark", null, 1).block().getId();
        Long bilbo = character(seriesId, "Bilbo");
        Long gollum = character(seriesId, "Gollum");

        ObjectDetailResponse ring = objectService.createObject(new ObjectRequest(seriesId, "  The One Ring ", "jewelry",
                "A plain gold ring", List.of(), List.of(chapterId))).block();
        // Links can be made from either end.
        linkService.create(ring.id(), new NewLinkRequest(gollum, "OWNER", "Lost it", null)).block();
        linkService.create(bilbo, new NewLinkRequest(ring.id(), "CARRIER", null, null)).block();

        assertThat(ring.name()).isEqualTo("The One Ring");
        assertThat(ring.category()).isEqualTo("JEWELRY");
        assertThat(linkService.linksOf(ring.id()).block()).extracting(c -> c.name() + ":" + c.role() + ":" + c.notes())
                .containsExactly("Gollum:OWNER:Lost it", "Bilbo:CARRIER:null");
        assertThat(linkService.linksOf(bilbo).block()).extracting(c -> c.name() + ":" + c.role())
                .containsExactly("The One Ring:CARRIER");
        // The chapter brought its book.
        assertThat(ring.books()).extracting(b -> b.id()).containsExactly(bookId);
        assertThat(ring.chapters()).extracting(c -> c.title()).containsExactly("Riddles in the Dark");
        assertThat(ring.chapters().get(0).bookTitle()).isEqualTo("The Hobbit");

        List<ObjectResponse> listed = objectService.getObjects(0, 20, new Filter(null, null, null, bilbo, null, null)).block().getContent();
        assertThat(listed).hasSize(1);
        assertThat(listed.get(0).owners()).containsExactly("Gollum");
        assertThat(listed.get(0).characterCount()).isEqualTo(2);
        assertThat(listed.get(0).bookCount()).isEqualTo(1);
        assertThat(listed.get(0).chapterCount()).isEqualTo(1);

        var page = chapterPageService.getPage(chapterId).block();
        assertThat(page.elements(ElementKind.OBJECT)).extracting(o -> o.name()).containsExactly("The One Ring");
    }

    @Test
    void animalsAndFiltersByCategoryAndSearch() {
        Long seriesId = series();
        objectService.createObject(request(seriesId, "Sting", "WEAPON")).block();
        objectService.createObject(request(seriesId, "Shadowfax", "ANIMAL")).block();

        assertThat(names(new Filter(seriesId, null, null, null, "ANIMAL", null))).containsExactly("Shadowfax");
        assertThat(names(new Filter(seriesId, null, null, null, null, "STI"))).containsExactly("Sting");
        assertThat(names(new Filter(seriesId, null, null, null, null, null))).containsExactly("Shadowfax", "Sting");
    }

    @Test
    void namesAreUniqueWithinASeriesAndEverythingMustBeInIt() {
        Long seriesId = series();
        Long other = series();
        objectService.createObject(request(seriesId, "Sting", "WEAPON")).block();
        // The same name in another series is fine.
        objectService.createObject(request(other, "Sting", "WEAPON")).block();

        expectStatus(objectService.createObject(request(seriesId, "sting", "WEAPON")), HttpStatus.BAD_REQUEST, "already called");
        expectStatus(objectService.createObject(request(seriesId, "Glamdring", "SPOON")), HttpStatus.BAD_REQUEST, "Category must be one of");
        expectStatus(objectService.createObject(request(seriesId, " ", "WEAPON")), HttpStatus.BAD_REQUEST, "Name is required");

        Long orcrist = objectService.createObject(request(seriesId, "Orcrist", "WEAPON")).block().id();
        Long stranger = character(other, "Stranger");
        expectStatus(linkService.create(orcrist, new NewLinkRequest(stranger, null, null, null)), HttpStatus.BAD_REQUEST, "\"Stranger\" belongs to a different series");
        Long otherBook = bookService.createBook(other, "Elsewhere", null, 1).block().getId();
        expectStatus(objectService.createObject(new ObjectRequest(seriesId, "Glamdring", "WEAPON", null,
                List.of(otherBook), List.of())), HttpStatus.BAD_REQUEST, "different series");
        Long me = character(seriesId, "Thorin");
        expectStatus(linkService.create(orcrist, new NewLinkRequest(me, "KING", null, null)), HttpStatus.BAD_REQUEST,
                "Object–character link role must be one of: OWNER, CARRIER, CREATOR, HANDLER, OTHER");

        // Its characters are in its series, so it can't move to another while it has any.
        linkService.create(me, new NewLinkRequest(orcrist, null, null, null)).block();
        expectStatus(objectService.updateObject(orcrist, request(other, "Orcrist", "WEAPON")), HttpStatus.CONFLICT,
                "\"Orcrist\" is linked to characters in its series. Remove those links before moving it to another series.");
        linkService.remove(orcrist, linkService.linksOf(orcrist).block().get(0).linkId()).block();
        assertThat(objectService.updateObject(orcrist, request(other, "Orcrist", "WEAPON")).block().seriesId()).isEqualTo(other);
    }

    @Test
    void updatingKeepsBookAndChapterDetails() {
        Long seriesId = series();
        Long bookId = bookService.createBook(seriesId, "Book", null, 1).block().getId();
        Long chapterId = chapterService.createChapter(bookId, "Chapter", null, 1).block().getId();
        Long id = objectService.createObject(new ObjectRequest(seriesId, "Sting", "WEAPON", null,
                List.of(), List.of(chapterId))).block().id();
        chapterPageService.saveElement(chapterId, id, new ChapterLinkRequest("USED", true, "Kills spiders")).block();

        ObjectDetailResponse updated = objectService.updateObject(id, new ObjectRequest(seriesId, "Sting", "WEAPON",
                "Glows blue", List.of(bookId), List.of(chapterId))).block();
        assertThat(updated.description()).isEqualTo("Glows blue");
        assertThat(updated.chapters().get(0).role()).isEqualTo("USED");
        assertThat(updated.chapters().get(0).important()).isTrue();
        assertThat(updated.chapters().get(0).notes()).isEqualTo("Kills spiders");

        // Dropping the chapter unlinks it; the book stays because it's still listed.
        updated = objectService.updateObject(id, new ObjectRequest(seriesId, "Sting", "WEAPON", null,
                List.of(bookId), List.of())).block();
        assertThat(updated.chapters()).isEmpty();
        assertThat(updated.books()).hasSize(1);
    }

    @Test
    void chapterAndBookPagesLinkObjects() {
        Long seriesId = series();
        Long bookId = bookService.createBook(seriesId, "Book", null, 1).block().getId();
        Long chapterId = chapterService.createChapter(bookId, "Chapter", null, 1).block().getId();
        Long id = objectService.createObject(request(seriesId, "Shadowfax", "ANIMAL")).block().id();

        // Adding to a chapter adds to its book too, and the book can't drop it while the chapter has it.
        var chapterPage = chapterPageService.saveElement(chapterId, id, new ChapterLinkRequest(null, true, null)).block();
        assertThat(chapterPage.elements(ElementKind.OBJECT).get(0).role()).isEqualTo("APPEARS");
        assertThat(chapterPage.elements(ElementKind.OBJECT).get(0).important()).isTrue();
        assertThat(bookPageService.getPage(bookId).block().elements(ElementKind.OBJECT)).extracting(o -> o.name()).containsExactly("Shadowfax");
        expectStatus(bookPageService.removeElement(bookId, id), HttpStatus.CONFLICT, "still in chapter \"Chapter\"");

        chapterPageService.removeElement(chapterId, id).block();
        assertThat(bookPageService.removeElement(bookId, id).block().elements(ElementKind.OBJECT)).isEmpty();

        Long elsewhere = objectService.createObject(request(series(), "Bill the Pony", "ANIMAL")).block().id();
        expectStatus(bookPageService.saveElement(bookId, elsewhere, new ChapterLinkRequest(null, null, null)),
                HttpStatus.BAD_REQUEST, "different series");
    }

    @Test
    void deletingRemovesTheObjectAndItsLinks() {
        Long seriesId = series();
        Long bookId = bookService.createBook(seriesId, "Book", null, 1).block().getId();
        Long thorin = character(seriesId, "Thorin");
        Long id = objectService.createObject(new ObjectRequest(seriesId, "Arkenstone", "ARTIFACT", null,
                List.of(bookId), List.of())).block().id();
        linkService.create(id, new NewLinkRequest(thorin, null, null, null)).block();

        objectService.deleteObject(id).block();
        assertThat(linkService.linksOf(thorin).block()).isEmpty();
        assertThat(bookPageService.getPage(bookId).block().elements(ElementKind.OBJECT)).isEmpty();
        expectStatus(objectService.getObject(id), HttpStatus.NOT_FOUND, "Object not found");
    }

    // --- Helpers ---

    private List<String> names(Filter filter) {
        return objectService.getObjects(0, 20, filter).block().getContent().stream().map(ObjectResponse::name).toList();
    }

    private static ObjectRequest request(Long seriesId, String name, String category) {
        return new ObjectRequest(seriesId, name, category, null, List.of(), List.of());
    }

    private Long series() {
        LocalDateTime now = LocalDateTime.now();
        Series series = new Series();
        series.setTitle("Objects " + UUID.randomUUID());
        series.setIsDeleted(false);
        series.setCreatedAt(now);
        series.setUpdatedAt(now);
        return seriesRepository.save(series).block().getId();
    }

    private Long character(Long seriesId, String firstName) {
        Character character = new Character();
        character.setSeriesId(seriesId);
        character.setFirstName(firstName);
        return characterRepository.save(character).block().getId();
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
