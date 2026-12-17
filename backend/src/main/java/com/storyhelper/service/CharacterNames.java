package com.storyhelper.service;

import com.storyhelper.model.Character;

import java.util.stream.Collectors;
import java.util.stream.Stream;

/** How a character's name is shown in lists: title first, e.g. "King Théoden". */
public final class CharacterNames {

    private CharacterNames() {
    }

    public static String displayName(Character character) {
        return Stream.of(character.getTitle(), character.getFirstName(), character.getMiddleName(), character.getLastName())
                .filter(part -> part != null && !part.isBlank())
                .map(String::trim)
                .collect(Collectors.joining(" "));
    }
}
