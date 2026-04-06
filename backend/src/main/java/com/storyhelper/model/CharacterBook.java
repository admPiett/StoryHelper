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
@Table("character_books")
public class CharacterBook {

    @Id
    private Long id;

    @Column("character_id")
    private Long characterId;

    @Column("book_id")
    private Long bookId;

    @Column("created_at")
    private LocalDateTime createdAt;
}
