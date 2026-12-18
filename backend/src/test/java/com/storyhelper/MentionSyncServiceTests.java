package com.storyhelper;

import com.storyhelper.dto.MentionSourceType;
import com.storyhelper.model.ElementMention;
import com.storyhelper.repository.ElementMentionRepository;
import com.storyhelper.service.MentionSyncService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import reactor.test.StepVerifier;

import java.time.LocalDateTime;
import java.util.List;

@SpringBootTest
class MentionSyncServiceTests {

    @Autowired
    private MentionSyncService mentionSyncService;

    @Autowired
    private ElementMentionRepository elementMentionRepository;

    @BeforeEach
    void cleanMentions() {
        elementMentionRepository.deleteAll().block();
    }

    @Test
    void replaceSourceMentionsReplacesPreviousSourceScopedRows() {
        Long sourceId = 9001L;

        ElementMention first = mention(MentionSourceType.BOOK, sourceId, "First", 0, 9);
        ElementMention second = mention(MentionSourceType.BOOK, sourceId, "Second", 10, 20);
        ElementMention replacement = mention(MentionSourceType.BOOK, sourceId, "Replacement", 0, 14);

        StepVerifier.create(
                mentionSyncService.replaceSourceMentions(MentionSourceType.BOOK, sourceId, List.of(first, second))
                        .thenMany(mentionSyncService.getSourceMentions(MentionSourceType.BOOK, sourceId))
                        .collectList()
                        .flatMapMany(initial -> {
                            if (initial.size() != 2) {
                                return reactor.core.publisher.Flux.error(new AssertionError("Expected 2 initial mentions"));
                            }
                            return mentionSyncService.replaceSourceMentions(MentionSourceType.BOOK, sourceId, List.of(replacement))
                                    .thenMany(mentionSyncService.getSourceMentions(MentionSourceType.BOOK, sourceId));
                        })
                        .collectList()
        )
                .assertNext(finalMentions -> {
                    if (finalMentions.size() != 1) {
                        throw new AssertionError("Expected only one mention after replacement");
                    }
                    if (!"Replacement".equals(finalMentions.get(0).getMentionText())) {
                        throw new AssertionError("Expected replacement mention text to be persisted");
                    }
                })
                .verifyComplete();
    }

    private ElementMention mention(MentionSourceType sourceType, Long sourceId, String text, int start, int end) {
        LocalDateTime now = LocalDateTime.now();
        return ElementMention.builder()
                .sourceType(sourceType.name())
                .sourceId(sourceId)
                .targetElementId(null)
                .mentionText(text)
                .startOffset(start)
                .endOffset(end)
                .createdAt(now)
                .updatedAt(now)
                .build();
    }
}
