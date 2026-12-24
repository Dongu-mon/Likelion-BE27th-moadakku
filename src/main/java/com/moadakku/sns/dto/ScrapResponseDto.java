package com.moadakku.sns.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@AllArgsConstructor
@Getter
@Setter
public class ScrapResponseDto {
    private Integer postId;
    private boolean scrapped;
}
