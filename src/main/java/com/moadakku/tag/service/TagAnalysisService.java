package com.moadakku.tag.service;

import com.moadakku.product.enums.ProductColorType;
import com.moadakku.tag.dto.TagAnalysisResponseDto;
import com.moadakku.tag.dto.TagResponseDto;
import com.moadakku.tag.enums.TagTargetType;
import com.moadakku.tag.enums.TagType;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.opencv.core.Point;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.WebUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// 사진으로 색상·테마 태그를 추천한다. 문구와 작품이 함께 쓴다
@Slf4j
@Service
@RequiredArgsConstructor
public class TagAnalysisService {

    private static final int MAX_ATTEMPT_COUNT = 3;
    private static final String SESSION_KEY = "tagAnalysis:";
    private static final String TAGS_SESSION_KEY = "tagAnalysisTags:";

    private final TagService tagService;
    private final ColorAnalysisService colorAnalysisService;
    private final AreaAnalysisService areaAnalysisService;
    private final ThemeAnalysisService themeAnalysisService;

    // 처음 요청하면 analysisId 없이, 다시 분석할 때는 앞에서 받은 analysisId를 함께 보낸다
    public ResponseEntity<TagAnalysisResponseDto> analyze(byte[] image, TagTargetType targetType,
                                                          String analysisId, HttpSession session) {
        // 읽을 수 없는 사진은 시도 횟수를 쓰지 않고 400으로 끝낸다
        boolean plainBackground = colorAnalysisService.hasPlainBackground(image);

        String id = analysisId == null ? UUID.randomUUID().toString() : analysisId;
        int attemptCount = countAttempt(id, analysisId == null, session);
        if (attemptCount > MAX_ATTEMPT_COUNT) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(new TagAnalysisResponseDto(
                id, List.of(), MAX_ATTEMPT_COUNT, false, "AI 태깅은 3번까지 할 수 있어요. 태그를 직접 골라 주세요."));
        }

        // 책상이나 이불을 빼고 다이어리나 문구만 분석한다. 배경이 한 가지 색이면 범위를 찾지 않고 배경색만 뺀다
        List<Point> area = plainBackground ? null : areaAnalysisService.analyze(image, targetType);
        Map<String, BigDecimal> colors = colorAnalysisService.analyze(image, area);
        byte[] themeImage = area == null ? image : areaAnalysisService.crop(image, area);
        log.info("사진 색상 분석 {}", colors);

        // 실패하면 남은 횟수만큼 자동으로 다시 시도한다
        while (attemptCount <= MAX_ATTEMPT_COUNT) {
            try {
                List<TagResponseDto> tags = new ArrayList<>(toColorTags(colors));
                tags.addAll(findThemeTags(themeImage, targetType));
                session.setAttribute(TAGS_SESSION_KEY + id, tags);
                return ResponseEntity.ok(new TagAnalysisResponseDto(
                    id, tags, attemptCount, attemptCount < MAX_ATTEMPT_COUNT, null));
            } catch (RuntimeException exception) {
                log.warn("AI 태깅에 실패했습니다. 시도 {}회", attemptCount, exception);
                attemptCount = countAttempt(id, false, session);
            }
        }
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(new TagAnalysisResponseDto(
            id, List.of(), MAX_ATTEMPT_COUNT, false, "태그를 만들지 못했어요. 태그를 직접 골라 주세요."));
    }

    // 등록할 때 AI가 추천한 태그인지 확인하려고 마지막 분석 결과를 꺼낸다. 분석하지 않았으면 빈 목록이다
    @SuppressWarnings("unchecked")
    public List<TagResponseDto> getAnalyzedTags(String analysisId, HttpSession session) {
        Object tags = session.getAttribute(TAGS_SESSION_KEY + analysisId);
        return tags == null ? List.of() : (List<TagResponseDto>) tags;
    }

    // 등록 건(analysisId)마다 시도 횟수를 세션에 센다. 동시에 눌러도 정확히 세도록 세션을 잠근다
    private int countAttempt(String id, boolean first, HttpSession session) {
        synchronized (WebUtils.getSessionMutex(session)) {
            Integer previous = (Integer) session.getAttribute(SESSION_KEY + id);
            if (previous == null && !first) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "분석 정보를 찾을 수 없습니다.");
            }
            int attemptCount = previous == null ? 1 : previous + 1;
            session.setAttribute(SESSION_KEY + id, attemptCount);
            return attemptCount;
        }
    }

    // 첫 번째 색상이 대표(MAIN), 나머지는 보조(SUB)
    private List<TagResponseDto> toColorTags(Map<String, BigDecimal> colors) {
        Map<String, TagResponseDto> tags = tagService.getTagsByLabel(TagType.COLOR);
        List<TagResponseDto> colorTags = new ArrayList<>();
        colors.forEach((name, ratio) -> {
            if (tags.containsKey(name)) {
                colorTags.add(tags.get(name).withColor(
                    colorTags.isEmpty() ? ProductColorType.MAIN : ProductColorType.SUB, ratio));
            }
        });
        return colorTags;
    }

    private List<TagResponseDto> findThemeTags(byte[] image, TagTargetType targetType) {
        Map<String, TagResponseDto> tags = tagService.getTagsByLabel(TagType.THEME);
        return themeAnalysisService.analyze(image, List.copyOf(tags.keySet()), targetType)
            .stream().map(tags::get).toList();
    }
}
