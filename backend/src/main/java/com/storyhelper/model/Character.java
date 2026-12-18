package com.storyhelper.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A character: a story element whose details are in the {@code characters} table. Its element's
 * name is its full name, built from the name parts on every save, and its biography is the
 * element's description. Read and written by {@code CharacterRepository}.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Character {

    private Long id;

    /** The one series the character is in; set when it's made and never changed. */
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
}
