package com.storyhelper.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("character_mentions")
public class CharacterMention {

    @Id
    private Long id;

    @Column("source_type")
    private String sourceType;

    @Column("source_id")
    private Long sourceId;

    @Column("target_character_id")
    private Long targetCharacterId;

    @Column("mention_text")
    private String mentionText;

    @Column("start_offset")
    private Integer startOffset;

    @Column("end_offset")
    private Integer endOffset;

    @Column("created_at")
    private LocalDateTime createdAt;

    @Column("updated_at")
    private LocalDateTime updatedAt;
}
