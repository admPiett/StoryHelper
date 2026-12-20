package com.storyhelper.service;

import com.storyhelper.dto.CharacterRequest;
import com.storyhelper.dto.MentionSourceType;
import com.storyhelper.dto.CharacterResponse;
import com.storyhelper.dto.CharacterResponse.RelationshipDetail;
import com.storyhelper.dto.PeriodDtos.Period;
import com.storyhelper.dto.PeriodDtos.PeriodRequest;
import com.storyhelper.dto.RelationshipChangeRequest;
import com.storyhelper.dto.RelationshipRequest;
import com.storyhelper.exception.CrossSeriesAssociationException;
import com.storyhelper.model.Character;
import com.storyhelper.model.CharacterRelationship;
import com.storyhelper.model.ElementKind;
import com.storyhelper.repository.CharacterRelationshipRepository;
import com.storyhelper.repository.CharacterRepository;
import com.storyhelper.repository.ElementSeriesRepository;
import com.storyhelper.repository.RelationshipPeriodRepository;
import com.storyhelper.repository.RelationshipPeriodRepository.Owner;
import com.storyhelper.repository.RelationshipPeriodRepository.PeriodValues;
import com.storyhelper.repository.StoryElementRepository;
import com.storyhelper.repository.SeriesRepository;
import com.storyhelper.repository.StoryLink;
import com.storyhelper.repository.StoryLinkRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class CharacterService {

    private final CharacterRepository characterRepository;
    private final CharacterRelationshipRepository relationshipRepository;
        private final SeriesRepository seriesRepository;
        private final StoryLinkRepository storyLinkRepository;
                private final MentionService mentionService;
    private final StoryElementRepository elements;
    private final ElementSeriesRepository seriesLinks;
    private final RelationshipPeriodRepository periods;
    private final PeriodService periodService;

    public Flux<CharacterResponse> getAllCharacters() {
        return characterRepository.findAll()
                .flatMap(this::enrichWithRelationships);
    }

        public Flux<CharacterResponse> getCharactersBySeries(Long seriesId) {
                return characterRepository.findBySeriesId(seriesId)
                                .flatMap(this::enrichWithRelationships);
        }

        public Flux<CharacterResponse> getCharactersByBook(Long bookId) {
                return storyLinkRepository.findByParent(StoryLink.BOOK, bookId, ElementKind.CHARACTER)
                                .concatMap(link -> characterRepository.findById(link.id()))
                                .flatMap(this::enrichWithRelationships);
        }

    public Mono<CharacterResponse> getCharacterById(Long id) {
        return characterRepository.findById(id)
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Character not found with id: " + id)))
                .flatMap(this::enrichWithRelationships);
    }

    public Flux<CharacterResponse> searchCharacters(String query) {
        return characterRepository.search(query)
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
                            .flatMap(saved -> mentionService
                                    .replaceSourceMentions(MentionSourceType.CHARACTER, saved.getId(), saved.getBiography())
                                    .doOnNext(saved::setBiography)
                                    .thenReturn(saved))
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
                                                .doOnNext(saved::setBiography)
                                                .thenReturn(saved))
                .flatMap(this::enrichWithRelationships);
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
                            return checkPeriod(request.getPeriod(), sourceId, target.getId())
                                    .flatMap(period -> relationshipRepository.save(relationship)
                                            .flatMap(saved -> periods.replace(Owner.CHARACTER_RELATIONSHIP, saved.getId(), period)));
                        })
                )
                .then(Mono.defer(() -> getCharacterById(sourceId)));
    }

    /**
     * Changes a relationship's type and period; a missing period makes it always true. 404 if there's
     * no such relationship; 400 for a period that doesn't check out. Returns the source character.
     */
    @Transactional
    public Mono<CharacterResponse> updateRelationship(Long relationshipId, RelationshipChangeRequest request) {
        return relationshipRepository.findById(relationshipId)
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Relationship not found with id: " + relationshipId)))
                .flatMap(rel -> checkPeriod(request.getPeriod(), rel.getSourceCharacterId(), rel.getTargetCharacterId())
                        .flatMap(period -> {
                            rel.setRelationshipType(request.getRelationshipType().trim());
                            return relationshipRepository.save(rel)
                                    .then(periods.replace(Owner.CHARACTER_RELATIONSHIP, relationshipId, period));
                        })
                        .then(Mono.defer(() -> getCharacterById(rel.getSourceCharacterId()))));
    }

    private Mono<Optional<PeriodValues>> checkPeriod(PeriodRequest period, Long sourceId, Long targetId) {
        if (period == null || (period.start() == null && period.end() == null)) {
            return Mono.just(Optional.empty());
        }
        return elements.findById(sourceId)
                .zipWith(elements.findById(targetId))
                .flatMap(pair -> periodService.check(period, pair.getT1(), pair.getT2()));
    }

    @Transactional
    public Mono<Void> removeRelationship(Long relationshipId) {
        return relationshipRepository.findById(relationshipId)
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Relationship not found with id: " + relationshipId)))
                .flatMap(rel -> relationshipRepository.deleteById(relationshipId));
    }

    // --- Private helpers ---

    /**
     * The character with the relationships it's the source of, each with its period: by the other
     * character's name, then type, then when each starts.
     */
    private Mono<CharacterResponse> enrichWithRelationships(Character character) {
        return relationshipRepository.findBySourceCharacterId(character.getId())
                .concatMap(rel -> characterRepository.findById(rel.getTargetCharacterId())
                        .filter(target -> target.getSeriesId() != null
                                && target.getSeriesId().equals(character.getSeriesId()))
                        .map(target -> RelationshipDetail.builder()
                                .relationshipId(rel.getId())
                                .relatedCharacterId(target.getId())
                                .relatedCharacterName(buildDisplayName(target))
                                .relationshipType(rel.getRelationshipType())
                                .build()))
                .collectList()
                .flatMap(relationships -> {
                    if (relationships.isEmpty()) {
                        return Mono.just(relationships);
                    }
                    Set<Long> characterIds = new HashSet<>();
                    characterIds.add(character.getId());
                    relationships.forEach(rel -> characterIds.add(rel.getRelatedCharacterId()));
                    return periodService.periodsOf(Owner.CHARACTER_RELATIONSHIP,
                                    relationships.stream().map(RelationshipDetail::getRelationshipId).toList())
                            .zipWith(seriesLinks.findSeriesIds(characterIds))
                            .map(found -> {
                                for (RelationshipDetail rel : relationships) {
                                    rel.setPeriod(found.getT1().get(rel.getRelationshipId()));
                                    rel.setSharedSeriesIds(PeriodService.shared(found.getT2(), character.getId(), rel.getRelatedCharacterId()));
                                }
                                return relationships.stream()
                                        .sorted(Comparator.comparing(RelationshipDetail::getRelatedCharacterName, String.CASE_INSENSITIVE_ORDER)
                                                .thenComparing(RelationshipDetail::getRelationshipType, String.CASE_INSENSITIVE_ORDER)
                                                .thenComparing(CharacterService::startDay, Comparator.nullsFirst(Comparator.naturalOrder()))
                                                .thenComparing(RelationshipDetail::getRelationshipId))
                                        .toList();
                            });
                })
                .map(relationships -> toResponse(character, relationships));
    }

    private static Integer startDay(RelationshipDetail rel) {
        Period period = rel.getPeriod();
        return period == null || period.start() == null ? null : period.start().resolvedDay();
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
}
