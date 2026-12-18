package com.storyhelper.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.storyhelper.dto.PeriodDtos.Period;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CharacterResponse {

    private Long id;
    private Long seriesId;
    private String firstName;
    private String middleName;
    private String lastName;
    private String title;
    private Integer age;
    private String biography;
    private String height;
    private String weight;
    private String gender;
    private String eyeColor;
    private String hairColor;
    private List<RelationshipDetail> relationships;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RelationshipDetail {
        private Long relationshipId;
        private Long relatedCharacterId;
        private String relatedCharacterName;
        private String relationshipType;

        /** When the relationship is true; none means always. */
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private Period period;

        /** The series both characters are in: the timelines the period can be on. */
        private List<Long> sharedSeriesIds;
    }
}
