package com.moadakku.tag.service;

import com.moadakku.color.repository.ColorRepository;
import com.moadakku.product.enums.ProductCategory;
import com.moadakku.tag.dto.TagResponseDto;
import com.moadakku.tag.enums.TagType;
import com.moadakku.theme.repository.ThemeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.HashMap;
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

    // 고른 색상·테마가 모두 목록에 있는지 확인한다
    public boolean existsAll(List<Integer> colorIds, List<Integer> themeIds) {
        return colorRepository.findAllById(colorIds).size() == colorIds.size()
            && themeRepository.findAllById(themeIds).size() == themeIds.size();
    }

    // AI가 추천한 태그인지 확인한다
    public boolean isAnalyzed(List<TagResponseDto> analyzedTags, TagType type, Integer id) {
        return analyzedTags.stream().anyMatch(tag -> tag.type() == type && tag.id().equals(id));
    }

    // 색상별 비율. AI가 추천한 색상은 사진에서 계산한 비율을 그대로 쓴다
    // 직접 고른 색상은 남은 비율을 똑같이 나누고, 나누어떨어지지 않은 나머지는 그중 첫 번째 색상에 더한다
    public Map<Integer, BigDecimal> getColorRatios(List<Integer> colorIds, List<TagResponseDto> analyzedTags) {
        Map<Integer, BigDecimal> ratios = new HashMap<>();
        analyzedTags.stream()
            .filter(tag -> tag.type() == TagType.COLOR && colorIds.contains((Integer) tag.id()))
            .forEach(tag -> ratios.put((Integer) tag.id(), tag.colorRatio()));

        List<Integer> directColorIds = colorIds.stream().filter(colorId -> !ratios.containsKey(colorId)).toList();
        if (!directColorIds.isEmpty()) {
            BigDecimal rest = BigDecimal.ONE
                .subtract(ratios.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add)).max(BigDecimal.ZERO);
            BigDecimal count = BigDecimal.valueOf(directColorIds.size());
            BigDecimal ratio = rest.divide(count, 3, RoundingMode.DOWN);
            directColorIds.forEach(colorId -> ratios.put(colorId, ratio));
            ratios.merge(directColorIds.getFirst(), rest.subtract(ratio.multiply(count)), BigDecimal::add);
        }
        return ratios;
    }

    private Stream<TagResponseDto> findTags(TagType type) {
        return switch (type) {
            case CATEGORY -> Arrays.stream(ProductCategory.values()).map(TagResponseDto::from);
            case COLOR -> colorRepository.findAllByOrderByIdAsc().stream().map(TagResponseDto::from);
            case THEME -> themeRepository.findAllByOrderByIdAsc().stream().map(TagResponseDto::from);
        };
    }
}
