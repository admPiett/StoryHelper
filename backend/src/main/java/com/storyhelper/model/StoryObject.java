package com.storyhelper.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.LocalDateTime;
import java.util.List;

/** A thing in the story, such as a ring, a sword or a horse. It belongs to one series. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("story_objects")
public class StoryObject {

    /** Every object has exactly one category; animals are objects in their own category. */
    public static final List<String> CATEGORIES = List.of(
            "WEAPON", "ARMOR", "JEWELRY", "ARTIFACT", "TOOL", "DOCUMENT", "CLOTHING", "VEHICLE", "ANIMAL", "OTHER");

    /** How a character is tied to an object. An object can have many owners over time. */
    public static final List<String> CHARACTER_ROLES = List.of("OWNER", "CARRIER", "CREATOR", "HANDLER", "OTHER");

    public static final String DEFAULT_CHARACTER_ROLE = "OWNER";

    @Id
    private Long id;

    @Column("series_id")
    private Long seriesId;

    @Column("name")
    private String name;

    @Column("category")
    private String category;

    @Column("description")
    private String description;

    @Column("created_at")
    private LocalDateTime createdAt;

    @Column("updated_at")
    private LocalDateTime updatedAt;
}
