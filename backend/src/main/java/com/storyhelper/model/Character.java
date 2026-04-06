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
@Table("characters")
public class Character {

    @Id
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
}
