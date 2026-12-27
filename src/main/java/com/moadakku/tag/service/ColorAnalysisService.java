package com.moadakku.tag.service;

import nu.pattern.OpenCV;
import org.opencv.core.Mat;
import org.opencv.core.MatOfByte;
import org.opencv.core.Size;
import org.opencv.imgcodecs.Imgcodecs;
import org.opencv.imgproc.Imgproc;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

// 사진의 대표 색상과 비율을 구한다(OpenCV)
// 초기 상품 데이터를 만든 crawlingData/scripts/features_1_extract_item_colors.py의 opencv 방식과 기준이 같다
@Service
public class ColorAnalysisService {

    private static final int MAX_SIDE = 200;
    private static final int BORDER = 4;
    private static final double BACKGROUND_DISTANCE = 18.0;
    private static final double MIN_RATIO = 0.05;
    private static final double MIN_CHROMATIC_RATIO = 0.15;
    private static final int MAX_COLOR_COUNT = 5;
    private static final Set<String> NEUTRAL_COLORS = Set.of("화이트", "그레이", "블랙");

    static {
        OpenCV.loadLocally();
    }

    // 색상 이름과 비율(0~1). 첫 번째가 대표 색상이고 나머지는 비율이 큰 순서다
    public Map<String, BigDecimal> analyze(byte[] image) {
        Mat bgr = read(image);
        int width = bgr.cols();
        int height = bgr.rows();
        byte[] lab = convert(bgr, Imgproc.COLOR_BGR2Lab);
        byte[] hsv = convert(bgr, Imgproc.COLOR_BGR2HSV);
        boolean[] mask = findSubject(lab, width, height);

        Map<String, Integer> counts = new HashMap<>();
        int total = 0;
        for (int i = 0; i < mask.length; i++) {
            if (mask[i]) {
                counts.merge(toColorName(hsv[i * 3] & 0xFF, hsv[i * 3 + 1] & 0xFF, hsv[i * 3 + 2] & 0xFF),
                    1, Integer::sum);
                total++;
            }
        }
        return toRatios(counts, total);
    }

    // 분석 속도를 위해 긴 변을 200px로 줄인다
    private Mat read(byte[] image) {
        Mat bgr = image.length == 0 ? new Mat() : Imgcodecs.imdecode(new MatOfByte(image), Imgcodecs.IMREAD_COLOR);
        if (bgr.empty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "읽을 수 없는 사진입니다.");
        }
        double scale = (double) MAX_SIDE / Math.max(bgr.cols(), bgr.rows());
        if (scale < 1) {
            Size size = new Size(Math.max(1, (int) (bgr.cols() * scale)), Math.max(1, (int) (bgr.rows() * scale)));
            Imgproc.resize(bgr, bgr, size, 0, 0, Imgproc.INTER_AREA);
        }
        return bgr;
    }

    private byte[] convert(Mat bgr, int code) {
        Mat converted = new Mat();
        Imgproc.cvtColor(bgr, converted, code);
        byte[] pixels = new byte[converted.cols() * converted.rows() * 3];
        converted.get(0, 0, pixels);
        return pixels;
    }

    // 배경을 뺀 부분만 true. 테두리가 한 가지 색이면 그 색을 배경으로 보고, 아니면 가운데 70%만 쓴다
    private boolean[] findSubject(byte[] lab, int width, int height) {
        List<Integer> border = new ArrayList<>();
        for (int i = 0; i < width * height; i++) {
            int x = i % width;
            int y = i / width;
            // 모서리는 가로줄과 세로줄에 모두 들어가므로 두 번 센다
            if (y < BORDER) border.add(i);
            if (y >= height - BORDER) border.add(i);
            if (x < BORDER) border.add(i);
            if (x >= width - BORDER) border.add(i);
        }
        double[] background = {median(lab, border, 0), median(lab, border, 1), median(lab, border, 2)};
        long sameColorCount = border.stream()
            .filter(i -> distance(lab, i, background) < BACKGROUND_DISTANCE).count();

        boolean[] mask = new boolean[width * height];
        if (sameColorCount > border.size() * 0.7) {
            int subjectCount = 0;
            for (int i = 0; i < mask.length; i++) {
                mask[i] = distance(lab, i, background) >= BACKGROUND_DISTANCE;
                if (mask[i]) subjectCount++;
            }
            // 남은 부분이 10%도 안 되면 배경을 잘못 고른 것으로 본다
            if (subjectCount >= mask.length * 0.1) {
                return mask;
            }
        }

        int marginX = (int) (width * 0.15);
        int marginY = (int) (height * 0.15);
        for (int i = 0; i < mask.length; i++) {
            int x = i % width;
            int y = i / width;
            mask[i] = x >= marginX && x < width - marginX && y >= marginY && y < height - marginY;
        }
        return mask;
    }

    private double median(byte[] lab, List<Integer> pixels, int channel) {
        int[] values = pixels.stream().mapToInt(i -> lab[i * 3 + channel] & 0xFF).sorted().toArray();
        int middle = values.length / 2;
        return values.length % 2 == 1 ? values[middle] : (values[middle - 1] + values[middle]) / 2.0;
    }

    private double distance(byte[] lab, int pixel, double[] color) {
        double sum = 0;
        for (int channel = 0; channel < 3; channel++) {
            double difference = (lab[pixel * 3 + channel] & 0xFF) - color[channel];
            sum += difference * difference;
        }
        return Math.sqrt(sum);
    }

    // OpenCV의 HSV 값(H 0~179, S·V 0~255)을 color 테이블의 색상 이름 12개로 바꾼다
    private String toColorName(int h, int s, int v) {
        // 상품 데이터를 만들 때처럼 비슷한 색을 한 칸으로 묶어서 판단한다
        h = h / 3 * 3 + 1;
        s = s / 8 * 8 + 4;
        v = v / 8 * 8 + 4;

        if (v < 50) return "블랙";
        if (s < 30) return v > 215 ? "화이트" : "그레이";
        if (s < 70 && v > 190) {
            if (h < 8 || h >= 160) return "핑크";
            if (h < 25) return "베이지";
            if (h < 35) return "옐로우";
            if (h < 85) return "그린";
            if (h < 130) return "블루";
            return "퍼플";
        }
        if (h < 8 || h >= 170) return s > 150 ? "레드" : "핑크";
        if (h < 20) return v < 160 ? "브라운" : "오렌지";
        if (h < 35) return "옐로우";
        if (h < 95) return "그린";
        if (h < 130) return "블루";
        if (h < 150) return "퍼플";
        return "핑크";
    }

    private Map<String, BigDecimal> toRatios(Map<String, Integer> counts, int total) {
        List<String> names = counts.keySet().stream()
            .sorted(Comparator.comparing((String name) -> counts.get(name)).reversed()
                .thenComparing(Comparator.naturalOrder()))
            .toList();

        // 흰색·회색·검정은 종이나 배경인 경우가 많아, 다른 색이 15% 이상이면 그중 가장 많은 색을 대표로 한다
        int chromaticCount = names.stream().filter(name -> !NEUTRAL_COLORS.contains(name)).mapToInt(counts::get).sum();
        boolean chromatic = chromaticCount >= total * MIN_CHROMATIC_RATIO;
        String mainColor = names.stream()
            .filter(name -> NEUTRAL_COLORS.contains(name) != chromatic).findFirst().orElseThrow();

        Map<String, BigDecimal> ratios = new LinkedHashMap<>();
        ratios.put(mainColor, toRatio(counts.get(mainColor), total));
        names.stream()
            .filter(name -> !name.equals(mainColor) && counts.get(name) >= total * MIN_RATIO)
            .limit(MAX_COLOR_COUNT - 1)
            .forEach(name -> ratios.put(name, toRatio(counts.get(name), total)));
        return ratios;
    }

    private BigDecimal toRatio(int count, int total) {
        return BigDecimal.valueOf(count).divide(BigDecimal.valueOf(total), 3, RoundingMode.HALF_UP);
    }
}
