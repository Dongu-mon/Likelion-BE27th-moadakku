package com.moadakku.comment.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class ReplyCountDto {
    private final Integer parentId;
    private final long replyCount;


}
