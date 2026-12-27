package com.moadakku.tag.controller;

import com.moadakku.tag.dto.TagAnalysisResponseDto;
import com.moadakku.tag.dto.TagResponseDto;
import com.moadakku.tag.enums.TagTargetType;
import com.moadakku.tag.enums.TagType;
import com.moadakku.tag.service.TagAnalysisService;
import com.moadakku.tag.service.TagService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

// 태그 API
@RestController
@RequiredArgsConstructor
public class TagController {

    private final TagService tagService;
    private final TagAnalysisService tagAnalysisService;

    // 공통 태그·문구 코드 목록 조회
    @GetMapping("/api/codes/product-tags")
    public List<TagResponseDto> getTags(@RequestParam(required = false) TagType type) {
        return tagService.getTags(type);
    }

    // 작품·문구 AI 자동 태깅 실행·재시도. 태그를 저장하지는 않는다
    @PostMapping("/api/ai/tag-analyses")
    public ResponseEntity<TagAnalysisResponseDto> analyzeTags(@RequestParam MultipartFile image,
                                                              @RequestParam TagTargetType targetType,
                                                              @RequestParam(required = false) String analysisId,
                                                              HttpSession session) throws IOException {
        return tagAnalysisService.analyze(image.getBytes(), targetType, analysisId, session);
    }
}
