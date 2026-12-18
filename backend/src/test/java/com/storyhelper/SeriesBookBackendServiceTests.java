package com.storyhelper;

import com.storyhelper.dto.CharacterRequest;
import com.storyhelper.dto.CharacterResponse;
import com.storyhelper.dto.RelationshipRequest;
import com.storyhelper.exception.ContiguousOrderingException;
import com.storyhelper.exception.CrossSeriesAssociationException;
import com.storyhelper.model.Book;
import com.storyhelper.model.Character;
import com.storyhelper.model.Chapter;
import com.storyhelper.model.Series;
import com.storyhelper.repository.BookRepository;
import com.storyhelper.repository.StoryLink;
import com.storyhelper.repository.StoryLinkRepository;
import com.storyhelper.repository.CharacterRepository;
import com.storyhelper.repository.SeriesRepository;
import com.storyhelper.service.BookService;
import com.storyhelper.service.CharacterBookService;
import com.storyhelper.service.CharacterChapterService;
import com.storyhelper.service.CharacterService;
import com.storyhelper.service.ChapterService;
import com.storyhelper.service.SeriesService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.LocalDateTime;

@SpringBootTest
class SeriesBookBackendServiceTests {

    @Autowired
    private BookService bookService;

    @Autowired
    private ChapterService chapterService;

    @Autowired
    private CharacterService characterService;

        @Autowired
        private SeriesService seriesService;

    @Autowired
    private CharacterBookService characterBookService;

        @Autowired
        private CharacterChapterService characterChapterService;

    @Autowired
    private SeriesRepository seriesRepository;

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private CharacterRepository characterRepository;

        @Autowired
        private StoryLinkRepository storyLinkRepository;

    @Test
    void createBookRejectsNonContiguousOrder() {
        StepVerifier.create(bookService.createBook(1L, "Invalid Order Book", "Should fail", 5))
                .expectError(ContiguousOrderingException.class)
                .verify();
    }

    @Test
    void createChapterRejectsNonContiguousOrder() {
        StepVerifier.create(chapterService.createChapter(1L, "Invalid Chapter", "Should fail", 5))
                .expectError(ContiguousOrderingException.class)
                .verify();
    }

    @Test
    void crossSeriesBookAssociationIsBlocked() {
        Mono<Void> scenario = createSeries("Second Series")
                .flatMap(series -> createBook(series.getId(), "Book In Second Series", 1)
                        .flatMap(book -> createCharacter(series.getId(), "Boromir")
                                .flatMap(otherSeriesCharacter ->
                                        characterBookService.associateCharacterToBook(otherSeriesCharacter.getId(), 1L)
                                                .then())))
                .then();

        StepVerifier.create(scenario)
                .expectError(CrossSeriesAssociationException.class)
                .verify();
    }

    @Test
    void crossSeriesRelationshipIsBlocked() {
        Mono<Void> scenario = createSeries("Third Series")
                .flatMap(series -> createCharacter(series.getId(), "Faramir")
                        .flatMap(otherSeriesCharacter -> {
                            RelationshipRequest relationshipRequest = RelationshipRequest.builder()
                                    .targetCharacterId(otherSeriesCharacter.getId())
                                    .relationshipType("ally")
                                    .build();
                            return characterService.addRelationship(1L, relationshipRequest).then();
                        }))
                .then();

        StepVerifier.create(scenario)
                .expectError(CrossSeriesAssociationException.class)
                .verify();
    }

    @Test
    void seriesReassignmentBlockedWhenAssociationsExist() {
        Mono<Void> scenario = createCharacter(1L, "Eomer")
                .flatMap(character -> characterBookService.associateCharacterToBook(character.getId(), 1L)
                        .then(createSeries("Fourth Series"))
                        .flatMap(newSeries -> {
                            CharacterRequest update = CharacterRequest.builder()
                                    .seriesId(newSeries.getId())
                                    .firstName("Eomer")
                                    .lastName("Rohan")
                                    .build();
                            return characterService.updateCharacter(character.getId(), update).then();
                        }))
                .then();

        StepVerifier.create(scenario)
                .expectError()
                .verify();
    }

    @Test
    void duplicateSeriesTitleIsBlockedCaseInsensitively() {
        Mono<Void> scenario = seriesService.createSeries("Title Conflict Series", "first")
                .then(seriesService.createSeries("title conflict series", "second"))
                .then();

        StepVerifier.create(scenario)
                .expectError(ResponseStatusException.class)
                .verify();
    }

    @Test
    void seriesAssignmentCannotBeChangedDuringEdit() {
        Mono<Void> scenario = createSeries("Locked Source Series")
                .flatMap(source -> createCharacter(source.getId(), "LockedChar")
                        .flatMap(character -> createSeries("Locked Target Series")
                                .flatMap(target -> {
                                    CharacterRequest update = CharacterRequest.builder()
                                            .seriesId(target.getId())
                                            .firstName("LockedChar")
                                            .lastName("Edited")
                                            .build();
                                    return characterService.updateCharacter(character.getId(), update);
                                })))
                .then();

        StepVerifier.create(scenario)
                .expectError(ResponseStatusException.class)
                .verify();
    }

    @Test
    void deletingBookCascadesItsChapters() {
        Mono<Void> scenario = createSeries("Cascade Series")
                .flatMap(series -> createBook(series.getId(), "Cascade Book", 1)
                        .flatMap(book -> chapterService.createChapter(book.getId(), "Temp Chapter", "To be deleted", 1)
                                .flatMap(chapter -> bookService.deleteBook(book.getId())
                                        .then(chapterService.getChapter(chapter.getId()).hasElement())
                                        .flatMap(stillExists -> {
                                            if (stillExists) {
                                                return Mono.error(new AssertionError("Chapter still exists after deleting parent book"));
                                            }
                                            return Mono.empty();
                                        }))));

        StepVerifier.create(scenario).verifyComplete();
    }

    @Test
    void deletingChapterCascadesCharacterChapterAssociation() {
        Mono<Void> scenario = createCharacter(1L, "CascadeCharacter")
                .flatMap(character -> characterBookService.associateCharacterToBook(character.getId(), 1L)
                        .then(chapterService.createChapter(1L, "Association Chapter", "Temp", 3)
                                .flatMap(chapter -> characterChapterService.associateCharacterToChapter(character.getId(), chapter.getId())
                                        .then(chapterService.deleteChapter(chapter.getId()))
                                        .then(storyLinkRepository.exists(StoryLink.CHAPTER, chapter.getId(), character.getId()))
                                        .flatMap(linked -> {
                                            if (linked) {
                                                return Mono.error(new AssertionError("Character-chapter association still exists after deleting chapter"));
                                            }
                                            return Mono.empty();
                                        }))));

        StepVerifier.create(scenario).verifyComplete();
    }

    @Test
    void characterMustKeepAtLeastOneBookAssociation() {
        Mono<Void> scenario = createCharacter(1L, "MinAssoc")
                .flatMap(character -> characterBookService.associateCharacterToBook(character.getId(), 1L)
                        .then(characterBookService.disassociateCharacterFromBook(character.getId(), 1L)))
                .then();

        StepVerifier.create(scenario).expectError().verify();
    }

    @Test
    void endToEndSeriesBookChapterCharacterFlowWorks() {
        Mono<Void> scenario = seriesService.createSeries("E2E Series", "Integration flow")
                .flatMap(series -> bookService.createBook(series.getId(), "E2E Book", "Book desc", 1)
                        .flatMap(book -> chapterService.createChapter(book.getId(), "E2E Chapter", "Chapter desc", 1)
                                .flatMap(chapter -> createCharacterRequest(series.getId(), "E2EOne")
                                        .flatMap(characterOne -> createCharacterRequest(series.getId(), "E2ETwo")
                                                .flatMap(characterTwo -> characterBookService.associateCharacterToBook(characterOne.getId(), book.getId())
                                                        .then(characterBookService.associateCharacterToBook(characterTwo.getId(), book.getId()))
                                                        .then(characterChapterService.associateCharacterToChapter(characterOne.getId(), chapter.getId()))
                                                        .then(characterService.addRelationship(characterOne.getId(), RelationshipRequest.builder()
                                                                .targetCharacterId(characterTwo.getId())
                                                                .relationshipType("ally")
                                                                .build()))
                                                        .then())))))
                .then();

        StepVerifier.create(scenario).verifyComplete();
    }

    @Test
    void softDeleteSeriesHidesItButKeepsChildData() {
        Mono<Void> scenario = seriesService.createSeries("SoftDelete Series", "to be hidden")
                .flatMap(series -> bookService.createBook(series.getId(), "SoftDelete Book", "Book", 1)
                        .flatMap(book -> chapterService.createChapter(book.getId(), "SoftDelete Chapter", "Chapter", 1)
                                .flatMap(chapter -> seriesService.deleteSeries(series.getId())
                                        .then(seriesService.getActiveSeriesForNavigation()
                                                .filter(info -> info.getSeriesId().equals(series.getId()))
                                                .hasElements())
                                        .flatMap(found -> {
                                            if (found) {
                                                return Mono.error(new AssertionError("Soft-deleted series should not be listed"));
                                            }
                                            return Mono.empty();
                                        })
                                        .then(bookService.getBook(book.getId()).hasElement())
                                        .flatMap(bookStillExists -> {
                                            if (!bookStillExists) {
                                                return Mono.error(new AssertionError("Book should remain after series soft delete"));
                                            }
                                            return Mono.empty();
                                        })
                                        .then(chapterService.getChapter(chapter.getId()).hasElement())
                                        .flatMap(chapterStillExists -> {
                                            if (!chapterStillExists) {
                                                return Mono.error(new AssertionError("Chapter should remain after series soft delete"));
                                            }
                                            return Mono.empty();
                                        }))));

        StepVerifier.create(scenario).verifyComplete();
    }

    private Mono<Series> createSeries(String title) {
        Series series = new Series();
        series.setTitle(title);
        series.setDescription("Test series");
        series.setIsDeleted(false);
        series.setCreatedAt(LocalDateTime.now());
        series.setUpdatedAt(LocalDateTime.now());
        return seriesRepository.save(series);
    }

    private Mono<Book> createBook(Long seriesId, String title, Integer order) {
        Book book = new Book();
        book.setSeriesId(seriesId);
        book.setTitle(title);
        book.setDescription("Test book");
        book.setOrderNumber(order);
        book.setCreatedAt(LocalDateTime.now());
        book.setUpdatedAt(LocalDateTime.now());
        return bookRepository.save(book);
    }

    private Mono<Character> createCharacter(Long seriesId, String firstName) {
        Character character = Character.builder()
                .seriesId(seriesId)
                .firstName(firstName)
                .lastName("Test")
                .build();
        return characterRepository.save(character);
    }

        private Mono<CharacterResponse> createCharacterRequest(Long seriesId, String firstName) {
                CharacterRequest request = CharacterRequest.builder()
                                .seriesId(seriesId)
                                .firstName(firstName)
                                .lastName("Flow")
                                .build();
                return characterService.createCharacter(request);
        }
}
