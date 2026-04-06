package com.storyhelper.dto;

import jakarta.validation.constraints.AssertTrue;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CharacterRequest {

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

    @AssertTrue(message = "At least a first name or last name is required")
    public boolean isNameValid() {
        boolean hasFirst = firstName != null && !firstName.isBlank();
        boolean hasLast = lastName != null && !lastName.isBlank();
        return hasFirst || hasLast;
    }
}
