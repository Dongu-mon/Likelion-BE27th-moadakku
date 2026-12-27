package com.moadakku.tag.controller;

import com.moadakku.tag.dto.TagResponseDto;
import com.moadakku.tag.enums.TagType;
import com.moadakku.tag.service.TagService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// 태그 API
@RestController
@RequiredArgsConstructor
public class TagController {

    private final TagService tagService;

    // 공통 태그·문구 코드 목록 조회
    @GetMapping("/api/codes/product-tags")
    public List<TagResponseDto> getTags(@RequestParam(required = false) TagType type) {
        return tagService.getTags(type);
    }
}
