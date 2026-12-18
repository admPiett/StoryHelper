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
/**
 * A {{Name}} mention in a description, stored in {@code element_mentions}. The target can be an
 * element of any kind; see {@code MentionResolver} for how a name is matched.
 */
@Table("element_mentions")
public class ElementMention {

    @Id
    private Long id;

    @Column("source_type")
    private String sourceType;

    @Column("source_id")
    private Long sourceId;

    /** The mentioned element; null once it has been deleted. */
    @Column("target_element_id")
    private Long targetElementId;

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
