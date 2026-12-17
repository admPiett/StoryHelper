package com.storyhelper.service;

import com.storyhelper.dto.CharacterRequest;
import com.storyhelper.dto.CharacterReferenceResponse;
import com.storyhelper.dto.MentionSourceType;
import com.storyhelper.dto.CharacterResponse;
import com.storyhelper.dto.CharacterResponse.RelationshipDetail;
import com.storyhelper.dto.RelationshipRequest;
import com.storyhelper.exception.CrossSeriesAssociationException;
import com.storyhelper.model.Character;
import com.storyhelper.model.CharacterMention;
import com.storyhelper.model.CharacterRelationship;
import com.storyhelper.repository.BookRepository;
import com.storyhelper.repository.ChapterRepository;
import com.storyhelper.repository.CharacterMentionRepository;
import com.storyhelper.repository.CharacterBookRepository;
import com.storyhelper.repository.CharacterChapterRepository;
import com.storyhelper.repository.CharacterRelationshipRepository;
import com.storyhelper.repository.CharacterRepository;
import com.storyhelper.repository.SeriesRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CharacterService {

    private final CharacterRepository characterRepository;
    private final CharacterRelationshipRepository relationshipRepository;
        private final SeriesRepository seriesRepository;
                private final BookRepository bookRepository;
                private final ChapterRepository chapterRepository;
                private final CharacterMentionRepository characterMentionRepository;
        private final CharacterBookRepository characterBookRepository;
        private final CharacterChapterRepository characterChapterRepository;
                private final MentionService mentionService;

    public Flux<CharacterResponse> getAllCharacters() {
        return characterRepository.findAll()
                .flatMap(this::enrichWithRelationships);
    }

        public Flux<CharacterResponse> getCharactersBySeries(Long seriesId) {
                return characterRepository.findBySeriesId(seriesId)
                                .flatMap(this::enrichWithRelationships);
        }

        public Flux<CharacterResponse> getCharactersByBook(Long bookId) {
                return characterBookRepository.findByBookId(bookId)
                                .flatMap(link -> characterRepository.findById(link.getCharacterId()))
                                .flatMap(this::enrichWithRelationships);
        }

    public Mono<CharacterResponse> getCharacterById(Long id) {
        return characterRepository.findById(id)
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Character not found with id: " + id)))
                .flatMap(this::enrichWithRelationships);
    }

    public Flux<CharacterResponse> searchCharacters(String query) {
        return characterRepository.findByFirstNameContainingIgnoreCaseOrLastNameContainingIgnoreCase(query, query)
                .flatMap(this::enrichWithRelationships);
    }

    @Transactional
    public Mono<CharacterResponse> createCharacter(CharacterRequest request) {
        if (request.getSeriesId() == null) {
            return Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "seriesId is required"));
        }
        return seriesRepository.findById(request.getSeriesId())
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Series not found with id: " + request.getSeriesId())))
                .flatMap(series -> {
                    if (Boolean.TRUE.equals(series.getIsDeleted())) {
                        return Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST,
                                "Cannot create character in a deleted series"));
                    }
                    Character character = mapToEntity(request);
                    return characterRepository.save(character)
                            .map(saved -> toResponse(saved, List.of()));
                });
    }

    @Transactional
    public Mono<CharacterResponse> updateCharacter(Long id, CharacterRequest request) {
        return characterRepository.findById(id)
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Character not found with id: " + id)))
                .flatMap(existing -> {
                    if (request.getSeriesId() != null
                            && !existing.getSeriesId().equals(request.getSeriesId())) {
                        return Mono.error(new ResponseStatusException(HttpStatus.CONFLICT,
                                "Character series assignment cannot be changed during edit"));
                    }

                    Character updated = mapToEntity(request);
                    updated.setId(existing.getId());
                    updated.setSeriesId(existing.getSeriesId());
                    return characterRepository.save(updated);
                })
                                .flatMap(saved -> mentionService
                                                .replaceSourceMentions(MentionSourceType.CHARACTER, saved.getId(), saved.getBiography())
                                                .thenReturn(saved))
                .flatMap(this::enrichWithRelationships);
    }

    public Flux<CharacterReferenceResponse> getCharacterReferences(Long characterId) {
                return characterMentionRepository.findByTargetCharacterId(characterId)
                                .flatMap(this::toCharacterReference)
                                .distinct(ref -> ref.getSourceType().name() + ":" + ref.getSourceId());
        }

    @Transactional
    public Mono<Void> deleteCharacter(Long id) {
        return characterRepository.findById(id)
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Character not found with id: " + id)))
                .flatMap(character -> relationshipRepository.findBySourceCharacterId(id)
                        .concatWith(relationshipRepository.findByTargetCharacterId(id))
                        .hasElements()
                        .flatMap(hasRelations -> {
                            if (hasRelations) {
                                return Mono.error(new ResponseStatusException(HttpStatus.CONFLICT,
                                        "Cannot delete character while relationships exist"));
                            }
                            return characterRepository.deleteById(id);
                        }));
    }

    @Transactional
    public Mono<CharacterResponse> addRelationship(Long sourceId, RelationshipRequest request) {
        return characterRepository.findById(sourceId)
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Source character not found with id: " + sourceId)))
                .flatMap(source -> characterRepository.findById(request.getTargetCharacterId())
                        .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND,
                                "Target character not found with id: " + request.getTargetCharacterId())))
                                                .flatMap(target -> {
                                                        if (!source.getSeriesId().equals(target.getSeriesId())) {
                                                                return Mono.error(new CrossSeriesAssociationException(
                                                                                "Characters can only have relationships within the same series"
                                                                ));
                                                        }
                            CharacterRelationship relationship = CharacterRelationship.builder()
                                    .sourceCharacterId(sourceId)
                                    .targetCharacterId(request.getTargetCharacterId())
                                    .relationshipType(request.getRelationshipType())
                                    .build();
                            return relationshipRepository.save(relationship);
                        })
                )
                .flatMap(saved -> getCharacterById(sourceId));
    }

    @Transactional
    public Mono<Void> removeRelationship(Long relationshipId) {
        return relationshipRepository.findById(relationshipId)
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Relationship not found with id: " + relationshipId)))
                .flatMap(rel -> relationshipRepository.deleteById(relationshipId));
    }

    // --- Private helpers ---

    private Mono<CharacterResponse> enrichWithRelationships(Character character) {
        return relationshipRepository.findBySourceCharacterId(character.getId())
                .flatMap(rel -> characterRepository.findById(rel.getTargetCharacterId())
                        .filter(target -> target.getSeriesId() != null
                                && target.getSeriesId().equals(character.getSeriesId()))
                        .map(target -> RelationshipDetail.builder()
                                .relationshipId(rel.getId())
                                .relatedCharacterId(target.getId())
                                .relatedCharacterName(buildDisplayName(target))
                                .relationshipType(rel.getRelationshipType())
                                .build()))
                .collectList()
                .map(relationships -> toResponse(character, relationships));
    }

    private CharacterResponse toResponse(Character character, List<RelationshipDetail> relationships) {
        return CharacterResponse.builder()
                .id(character.getId())
                                .seriesId(character.getSeriesId())
                .firstName(character.getFirstName())
                .middleName(character.getMiddleName())
                .lastName(character.getLastName())
                .title(character.getTitle())
                .age(character.getAge())
                .biography(character.getBiography())
                .height(character.getHeight())
                .weight(character.getWeight())
                .gender(character.getGender())
                .eyeColor(character.getEyeColor())
                .hairColor(character.getHairColor())
                .relationships(relationships)
                .build();
    }

    private Character mapToEntity(CharacterRequest request) {
        return Character.builder()
                                .seriesId(request.getSeriesId())
                .firstName(request.getFirstName())
                .middleName(request.getMiddleName())
                .lastName(request.getLastName())
                .title(request.getTitle())
                .age(request.getAge())
                .biography(request.getBiography())
                .height(request.getHeight())
                .weight(request.getWeight())
                .gender(request.getGender())
                .eyeColor(request.getEyeColor())
                .hairColor(request.getHairColor())
                .build();
    }

    private String buildDisplayName(Character character) {
        StringBuilder sb = new StringBuilder();
        if (character.getTitle() != null && !character.getTitle().isBlank()) {
            sb.append(character.getTitle()).append(" ");
        }
        if (character.getFirstName() != null && !character.getFirstName().isBlank()) {
            sb.append(character.getFirstName()).append(" ");
        }
        if (character.getMiddleName() != null && !character.getMiddleName().isBlank()) {
            sb.append(character.getMiddleName()).append(" ");
        }
        if (character.getLastName() != null && !character.getLastName().isBlank()) {
            sb.append(character.getLastName());
        }
        return sb.toString().trim();
    }

    private Mono<CharacterReferenceResponse> toCharacterReference(CharacterMention mention) {
        MentionSourceType sourceType = MentionSourceType.valueOf(mention.getSourceType());

        return switch (sourceType) {
            case SERIES -> seriesRepository.findById(mention.getSourceId())
                    .map(series -> CharacterReferenceResponse.builder()
                            .sourceType(sourceType)
                            .sourceId(series.getId())
                            .sourceTitle(series.getTitle())
                            .excerpt(mention.getMentionText())
                            .build());
            case BOOK -> bookRepository.findById(mention.getSourceId())
                    .map(book -> CharacterReferenceResponse.builder()
                            .sourceType(sourceType)
                            .sourceId(book.getId())
                            .sourceTitle(book.getTitle())
                            .excerpt(mention.getMentionText())
                            .build());
            case CHAPTER -> chapterRepository.findById(mention.getSourceId())
                    .map(chapter -> CharacterReferenceResponse.builder()
                            .sourceType(sourceType)
                            .sourceId(chapter.getId())
                            .sourceTitle(chapter.getTitle())
                            .excerpt(mention.getMentionText())
                            .build());
            case CHARACTER -> characterRepository.findById(mention.getSourceId())
                    .map(sourceCharacter -> CharacterReferenceResponse.builder()
                            .sourceType(sourceType)
                            .sourceId(sourceCharacter.getId())
                            .sourceTitle(buildDisplayName(sourceCharacter))
                            .excerpt(mention.getMentionText())
                            .build());
        };
    }
}
