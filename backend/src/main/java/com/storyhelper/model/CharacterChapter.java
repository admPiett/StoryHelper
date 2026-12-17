package com.storyhelper.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Table("character_chapters")
public class CharacterChapter {

    @Id
    private Long id;

    @Column("character_id")
    private Long characterId;

    @Column("chapter_id")
    private Long chapterId;

    /** POV, MAJOR, MINOR or MENTIONED (see ChapterLinkRoles). */
    @Column("role")
    private String role;

    @Column("notes")
    private String notes;

    @Column("created_at")
    private LocalDateTime createdAt;
}
