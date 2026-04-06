package com.storyhelper.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("character_relationships")
public class CharacterRelationship {

    @Id
    private Long id;

    private Long sourceCharacterId;
    private Long targetCharacterId;

    /**
     * The relationship type from the perspective of sourceCharacter toward targetCharacter.
     * e.g., "son of", "father of", "married to", "mother of", "sibling of"
     */
    private String relationshipType;
}
