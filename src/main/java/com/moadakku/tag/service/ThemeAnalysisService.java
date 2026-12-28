package com.moadakku.tag.service;

import org.opencv.core.Mat;
import org.opencv.core.MatOfByte;
import org.opencv.core.MatOfInt;
import org.opencv.core.Size;
import org.opencv.imgcodecs.Imgcodecs;
import org.opencv.imgproc.Imgproc;
import com.moadakku.tag.enums.TagTargetType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Service;
import org.springframework.util.MimeTypeUtils;
import tools.jackson.databind.json.JsonMapper;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// 사진의 분위기에 맞는 테마를 Ollama에 물어본다
// 옵션과 출력 형식은 초기 상품 데이터를 만든 crawlingData/scripts/features_2_theme_sample_ollama.py를 바탕으로 한다
@Slf4j
@Service
public class ThemeAnalysisService {

    private static final int MAX_SIDE = 768;

    // 테마를 고르는 기준. 테마 이름은 theme 테이블과 같다
    private static final Map<String, String> THEME_CRITERIA = Map.ofEntries(
        Map.entry("귀여운", "동글동글한 캐릭터나 동물이 중심인 아기자기한 느낌"),
        Map.entry("러블리", "리본, 하트, 레이스, 꽃 등 분홍빛의 사랑스러운 느낌"),
        Map.entry("키치", "쨍한 원색과 과장된 그림이 섞인 톡톡 튀는 느낌"),
        Map.entry("유머·위트", "웃긴 표정, 말장난, 밈처럼 웃음을 주는 그림이나 글"),
        Map.entry("빈티지", "바랜 종이, 갈색 톤, 옛 우표·영수증·식물 도감처럼 오래된 느낌"),
        Map.entry("레트로", "1970~90년대 복고풍 글씨, 픽셀, 카세트테이프, 옛날 간판 느낌"),
        Map.entry("감성", "풍경, 하늘, 짧은 글귀, 필름 사진처럼 잔잔한 느낌"),
        Map.entry("심플·미니멀", "그림이나 무늬가 거의 없는 단색, 선, 여백 위주"),
        Map.entry("포근·코지", "뜨개질, 이불, 따뜻한 음료, 벽난로처럼 따뜻하고 아늑한 느낌"),
        Map.entry("몽환·판타지", "별, 달, 우주, 요정, 마법, 오로라처럼 신비로운 느낌"),
        Map.entry("내추럴", "나뭇잎, 꽃, 숲, 과일 등 자연을 그대로 담은 느낌"),
        Map.entry("시크·다크", "검정 위주의 어둡고 세련되거나 고딕한 느낌"),
        Map.entry("동양·전통", "한복, 기와, 민화, 전통 문양처럼 동양적인 느낌"));

    private final ChatClient chatClient;
    private final JsonMapper jsonMapper;

    public ThemeAnalysisService(ChatClient.Builder chatClientBuilder, JsonMapper jsonMapper) {
        this.chatClient = chatClientBuilder.build();
        this.jsonMapper = jsonMapper;
    }

    // themes 안에서 어울리는 테마를 고른다. 문구는 1개, 작품은 3개까지다. 쓸 수 있는 답이 없으면 예외를 던진다
    public List<String> analyze(byte[] image, List<String> themes, TagTargetType targetType) {
        int maxCount = targetType.getMaxThemeCount();
        String prompt = toPrompt(themes, targetType);
        long startedAt = System.currentTimeMillis();
        String answer = chatClient.prompt()
            .options(OllamaChatOptions.builder()
                .temperature(0.0)
                .numCtx(4096)
                .disableThinking()
                .format(toFormat(themes, maxCount)))
            .user(user -> user
                .text(prompt)
                .media(MimeTypeUtils.IMAGE_JPEG, new ByteArrayResource(toJpeg(image, MAX_SIDE))))
            .call()
            .content();
        log.info("AI 테마 분석 {}ms\n[질문]\n{}[답] {}", System.currentTimeMillis() - startedAt, prompt, answer);

        // 목록에 없는 테마는 버린다
        List<String> found = jsonMapper.readValue(answer, ThemeAnswer.class).themes().stream()
            .filter(themes::contains).distinct().limit(maxCount).toList();
        if (found.isEmpty()) {
            throw new IllegalStateException("목록에 있는 테마가 없습니다: " + answer);
        }
        return found;
    }

    private String toPrompt(List<String> themes, TagTargetType targetType) {
        int maxCount = targetType.getMaxThemeCount();
        String count = maxCount == 1 ? "가장 잘 맞는 것 1개" : "잘 맞는 순서로 1~" + maxCount + "개";
        String criteria = themes.stream()
            .map(theme -> "  - " + theme + ": " + THEME_CRITERIA.getOrDefault(theme, "이름 그대로의 분위기"))
            .collect(Collectors.joining("\n"));
        return """
            너는 다이어리 꾸미기(다꾸) 사진의 분위기를 분류하는 전문가다. 이 사진은 %s이다.
            아래 순서대로 판단하고 JSON만 출력한다.

            1. motifs: 사진에 실제로 보이는 그림·무늬·물건을 한국어 명사로 최대 5개 적는다. \
            색 이름은 쓰지 않는다. 그림이나 무늬가 없으면 빈 배열이다.
            2. themes: motifs와 색감, 그림체, 전체 분위기를 함께 보고 아래 목록에서 %s 고른다.
            %s

            주의할 점
            - 책상, 손, 포장지 같은 배경은 빼고 판단한다.
            - '귀여운'은 캐릭터나 동물이 중심일 때만 고른다. 다른 테마의 특징이 더 뚜렷하면 그 테마를 고른다.
            - '심플·미니멀'은 그림이나 무늬가 거의 없을 때만 고른다.
            - 확실히 어울리는 것만 고른다. 애매하면 1개만 고른다.
            """.formatted(targetType.getDescription(), count, criteria);
    }

    // 답을 정해진 모양의 JSON으로 받기 위한 JSON 스키마. 사진에 보이는 것(motifs)을 먼저 적고 테마를 고르게 한다
    private Map<String, Object> toFormat(List<String> themes, int maxCount) {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("motifs", Map.of("type", "array", "items", Map.of("type", "string"), "maxItems", 5));
        properties.put("themes", Map.of(
            "type", "array",
            "items", Map.of("type", "string", "enum", themes),
            "minItems", 1,
            "maxItems", maxCount));
        return Map.of("type", "object", "properties", properties, "required", List.of("motifs", "themes"));
    }

    // 큰 사진은 분석이 오래 걸리므로 긴 변을 줄여 JPEG로 보낸다
    static byte[] toJpeg(byte[] image, int maxSide) {
        Mat bgr = Imgcodecs.imdecode(new MatOfByte(image), Imgcodecs.IMREAD_COLOR);
        double scale = (double) maxSide / Math.max(bgr.cols(), bgr.rows());
        if (scale < 1) {
            Size size = new Size(Math.max(1, Math.round(bgr.cols() * scale)), Math.max(1, Math.round(bgr.rows() * scale)));
            Imgproc.resize(bgr, bgr, size, 0, 0, Imgproc.INTER_AREA);
        }
        MatOfByte jpeg = new MatOfByte();
        Imgcodecs.imencode(".jpg", bgr, jpeg, new MatOfInt(Imgcodecs.IMWRITE_JPEG_QUALITY, 90));
        return jpeg.toArray();
    }

    private record ThemeAnswer(List<String> themes) {
    }
}
