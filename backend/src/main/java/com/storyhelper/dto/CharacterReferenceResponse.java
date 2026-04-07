package com.storyhelper.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CharacterReferenceResponse {
    private MentionSourceType sourceType;
    private Long sourceId;
    private String sourceTitle;
    private String excerpt;
}
