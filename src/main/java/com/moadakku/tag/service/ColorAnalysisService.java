package com.moadakku.tag.service;

import nu.pattern.OpenCV;
import org.opencv.core.Core;
import org.opencv.core.CvType;
import org.opencv.core.Mat;
import org.opencv.core.MatOfByte;
import org.opencv.core.Point;
import org.opencv.core.Scalar;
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
import java.util.stream.IntStream;

// 사진의 대표 색상과 비율을 구한다(OpenCV)
// 초기 상품 데이터를 만든 crawlingData/scripts/features_1_extract_item_colors.py의 opencv 방식에
// 밝기 맞추기와 연한 색(파스텔) 기준을 더하고, 그늘진 종이도 화이트로 보게 했다
@Service
public class ColorAnalysisService {

    private static final int MAX_SIDE = 200;
    private static final int BORDER = 4;
    private static final double BACKGROUND_DISTANCE = 18.0;
    private static final double MIN_RATIO = 0.05;
    private static final double MIN_CHROMATIC_RATIO = 0.15;
    private static final int MAX_COLOR_COUNT = 5;
    private static final double WHITE_BRIGHTNESS = 245;
    private static final double MAX_SCALE = 2;
    private static final double MAX_SHADOW_SCALE = 1.5;
    private static final int PASTEL_CHROMA = 12;
    private static final int PASTEL_BLUE_CHROMA = 22;
    private static final List<Point> CENTER_AREA = List.of(
        new Point(0.1, 0.1), new Point(0.9, 0.1), new Point(0.9, 0.9), new Point(0.1, 0.9));
    private static final Set<String> NEUTRAL_COLORS = Set.of("화이트", "그레이", "블랙");

    static {
        OpenCV.loadLocally();
    }

    // 색상 이름과 비율(0~1). 첫 번째가 대표 색상이고 나머지는 비율이 큰 순서다
    // 어둡게 찍은 사진은 밝기를 맞추고, 연한 색(파스텔)도 같은 계열의 색으로 센다
    // area는 다이어리나 문구의 꼭짓점이다. null이면 배경색을 빼고 세거나 가운데 80%를 센다
    public Map<String, BigDecimal> analyze(byte[] image, List<Point> area) {
        Mat bgr = read(image);
        int width = bgr.cols();
        int height = bgr.rows();
        byte[] lab = convert(bgr, Imgproc.COLOR_BGR2Lab);
        boolean[] mask = area == null ? removeBackground(lab, width, height) : null;
        if (mask == null) {
            mask = toMask(area == null ? CENTER_AREA : area, width, height);
        }
        brighten(bgr);
        byte[] hsv = convert(bgr, Imgproc.COLOR_BGR2HSV);

        Map<String, Integer> counts = new HashMap<>();
        int total = 0;
        for (int i = 0; i < mask.length; i++) {
            if (mask[i]) {
                int h = hsv[i * 3] & 0xFF;
                int s = hsv[i * 3 + 1] & 0xFF;
                int v = hsv[i * 3 + 2] & 0xFF;
                String pastel = toPastelName(h, s, v);
                counts.merge(pastel != null ? pastel : toColorName(h, s, v), 1, Integer::sum);
                total++;
            }
        }
        return toRatios(counts, total);
    }

    // 배경이 한 가지 색이라 배경색만 빼면 되는 사진인지 확인한다. 읽을 수 없는 사진이면 400이다
    public boolean hasPlainBackground(byte[] image) {
        Mat bgr = read(image);
        return removeBackground(convert(bgr, Imgproc.COLOR_BGR2Lab), bgr.cols(), bgr.rows()) != null;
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
        return toBytes(converted);
    }

    private byte[] toBytes(Mat mat) {
        byte[] pixels = new byte[mat.cols() * mat.rows() * mat.channels()];
        mat.get(0, 0, pixels);
        return pixels;
    }

    // 테두리가 한 가지 색이면 그 색을 배경으로 보고, 배경을 뺀 부분만 true로 한다. 아니면 null
    private boolean[] removeBackground(byte[] lab, int width, int height) {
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

        if (sameColorCount <= border.size() * 0.7) {
            return null;
        }
        boolean[] mask = new boolean[width * height];
        int subjectCount = 0;
        for (int i = 0; i < mask.length; i++) {
            mask[i] = distance(lab, i, background) >= BACKGROUND_DISTANCE;
            if (mask[i]) subjectCount++;
        }
        // 남은 부분이 10%도 안 되면 배경을 잘못 고른 것으로 본다
        return subjectCount >= mask.length * 0.1 ? mask : null;
    }

    // 꼭짓점을 이은 범위 안만 true
    private boolean[] toMask(List<Point> area, int width, int height) {
        Mat inside = Mat.zeros(height, width, CvType.CV_8U);
        Imgproc.fillPoly(inside, List.of(AreaAnalysisService.toCorners(area, width, height)), new Scalar(1));
        byte[] pixels = toBytes(inside);
        boolean[] mask = new boolean[pixels.length];
        for (int i = 0; i < mask.length; i++) {
            mask[i] = pixels[i] == 1;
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

    // 밝은 쪽 5% 지점(보통 흰 종이나 배경)이 흰색 밝기가 되게 사진 전체를 밝히고, 그늘진 곳은 1.5배까지 더 밝힌다
    // 회색·검정 문구를 화이트로 바꾸지 않도록 배경까지 포함해서 재고, 모두 합쳐 2배까지만 밝힌다
    private void brighten(Mat bgr) {
        Mat brightness = new Mat();
        Imgproc.cvtColor(bgr, brightness, Imgproc.COLOR_BGR2HSV);
        Core.extractChannel(brightness, brightness, 2);
        byte[] values = toBytes(brightness);
        int[] sorted = IntStream.range(0, values.length).map(i -> values[i] & 0xFF).sorted().toArray();
        double scale = getScale(sorted[(int) ((sorted.length - 1) * 0.95)], 1, MAX_SCALE);

        // 글씨와 그림 선을 지우고 흐리게 해서 자리마다 종이가 얼마나 밝은지 구한다
        Mat paper = new Mat();
        Imgproc.morphologyEx(brightness, paper, Imgproc.MORPH_CLOSE, Mat.ones(25, 25, CvType.CV_8U));
        Imgproc.GaussianBlur(paper, paper, new Size(0, 0), 20);
        byte[] paperValues = toBytes(paper);

        byte[] pixels = toBytes(bgr);
        for (int i = 0; i < pixels.length; i++) {
            double pixelScale = getScale(paperValues[i / 3] & 0xFF, scale, Math.min(MAX_SCALE, scale * MAX_SHADOW_SCALE));
            pixels[i] = (byte) Math.min(255, (int) ((pixels[i] & 0xFF) * pixelScale));
        }
        bgr.put(0, 0, pixels);
    }

    private double getScale(int brightness, double min, double max) {
        return Math.clamp(WHITE_BRIGHTNESS / Math.max(1, brightness), min, max);
    }

    // toColorName()이 화이트·그레이로 볼 연한 색 중 핑크·퍼플·그린·블루 계열을 찾는다. 아니면 null
    // 흰 종이도 노란빛이나 푸른빛이 돌기 때문에 노란 계열은 찾지 않고, 블루는 더 진해야 인정한다
    private String toPastelName(int h, int s, int v) {
        if (s >= 32 || v < 48) return null;
        double chroma = s * v / 255.0;      // 가장 큰 RGB 값과 가장 작은 값의 차이
        if (h >= 9 && h < 36) return null;
        if (h >= 84 && h < 129) return chroma >= PASTEL_BLUE_CHROMA ? "블루" : null;
        if (chroma < PASTEL_CHROMA) return null;
        if (h < 9 || h >= 150) return "핑크";
        return h < 84 ? "그린" : "퍼플";
    }

    // OpenCV의 HSV 값(H 0~179, S·V 0~255)을 color 테이블의 색상 이름 12개로 바꾼다
    private String toColorName(int h, int s, int v) {
        // 상품 데이터를 만들 때처럼 비슷한 색을 한 칸으로 묶어서 판단한다
        h = h / 3 * 3 + 1;
        s = s / 8 * 8 + 4;
        v = v / 8 * 8 + 4;

        if (v < 50) return "블랙";
        if (s < 30) return v > 175 ? "화이트" : "그레이";
        if (s < 70 && v > 190) {
            if (h < 8 || h >= 150) return "핑크";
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
