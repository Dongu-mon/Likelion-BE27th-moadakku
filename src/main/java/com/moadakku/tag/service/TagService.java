package com.moadakku.tag.service;

import com.moadakku.color.repository.ColorRepository;
import com.moadakku.product.enums.ProductCategory;
import com.moadakku.tag.dto.TagResponseDto;
import com.moadakku.tag.enums.TagType;
import com.moadakku.theme.repository.ThemeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// 정해진 태그 목록. 화면 선택지와 AI 태깅이 같은 목록을 쓴다
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TagService {

    private final ColorRepository colorRepository;
    private final ThemeRepository themeRepository;

    // type이 없으면 문구 종류·색상·테마를 모두 돌려준다
    public List<TagResponseDto> getTags(TagType type) {
        if (type == null) {
            return Arrays.stream(TagType.values()).flatMap(this::findTags).toList();
        }
        return findTags(type).toList();
    }

    // 이름으로 태그를 찾을 때 쓴다. 목록 순서를 그대로 지킨다
    public Map<String, TagResponseDto> getTagsByLabel(TagType type) {
        return findTags(type).collect(Collectors.toMap(
            TagResponseDto::label, Function.identity(), (first, second) -> first, LinkedHashMap::new));
    }

    private Stream<TagResponseDto> findTags(TagType type) {
        return switch (type) {
            case CATEGORY -> Arrays.stream(ProductCategory.values()).map(TagResponseDto::from);
            case COLOR -> colorRepository.findAllByOrderByIdAsc().stream().map(TagResponseDto::from);
            case THEME -> themeRepository.findAllByOrderByIdAsc().stream().map(TagResponseDto::from);
        };
    }
}
