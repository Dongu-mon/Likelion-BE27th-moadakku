package com.moadakku.tag.service;

import com.moadakku.tag.enums.TagTargetType;
import lombok.extern.slf4j.Slf4j;
import org.opencv.core.CvType;
import org.opencv.core.Mat;
import org.opencv.core.MatOfByte;
import org.opencv.core.MatOfPoint;
import org.opencv.core.Point;
import org.opencv.core.Rect;
import org.opencv.core.Scalar;
import org.opencv.core.Size;
import org.opencv.imgcodecs.Imgcodecs;
import org.opencv.imgproc.Imgproc;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Service;
import org.springframework.util.MimeTypeUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// 사진에서 다이어리나 문구의 범위를 찾는다. 책상이나 이불을 빼고 색상과 테마를 분석하는 데 쓴다
// Ollama가 대략적인 네모를 알려 주면, 그 근처에서 테두리에 가장 잘 맞는 기울어진 사각형을 찾는다(OpenCV)
@Slf4j
@Service
public class AreaAnalysisService {

    private static final int MAX_SIDE = 1024;
    private static final double MIN_RATIO = 0.1;
    private static final double MAX_RATIO = 0.95;

    private static final int EDGE_SIDE = 300;           // 테두리를 찾을 때 줄인 사진의 긴 변
    private static final int CANDIDATE_COUNT = 60_000;
    private static final int BEST_COUNT = 20;
    private static final int MOVE_COUNT = 150;
    private static final double[] MOVE_SIZES = {6, 4, 2.5, 1.5, 1};
    private static final double MAX_TILT = 0.75;        // 꼭짓점이 네모의 변을 따라 움직일 수 있는 비율
    private static final int POINT_COUNT = 40;
    private static final int EDGE_GAP = 4;              // 선에서 안팎으로 떨어져 색을 비교하는 거리
    private static final double MIN_SCORE = 40;

    // Gemma가 위치를 답하는 형식. 순서는 위, 왼쪽, 아래, 오른쪽이고 값은 0~1000이다
    private static final Pattern BOX = Pattern.compile(
        "\"box_2d\"\\s*:\\s*\\[\\s*(\\d{1,4})\\s*,\\s*(\\d{1,4})\\s*,\\s*(\\d{1,4})\\s*,\\s*(\\d{1,4})\\s*]");

    private final ChatClient chatClient;

    public AreaAnalysisService(ChatClient.Builder chatClientBuilder) {
        this.chatClient = chatClientBuilder.build();
    }

    // 시계 방향으로 놓인 꼭짓점 4개(가로·세로 0~1). 찾지 못했거나 작품이 사진을 거의 다 채우면 null이다
    public List<Point> analyze(byte[] image, TagTargetType targetType) {
        try {
            long startedAt = System.currentTimeMillis();
            String answer = chatClient.prompt()
                .options(OllamaChatOptions.builder().temperature(0.0).numCtx(4096).numPredict(300).disableThinking())
                .user(user -> user
                    .text(toPrompt(targetType))
                    .media(MimeTypeUtils.IMAGE_JPEG, new ByteArrayResource(ThemeAnalysisService.toJpeg(image, MAX_SIDE))))
                .call()
                .content();
            long answeredAt = System.currentTimeMillis();
            List<Integer> box = toBox(answer);
            List<Point> area = box == null ? null : findCorners(image, box);
            log.info("범위 분석 AI {}ms, 테두리 {}ms [답] {} [꼭짓점] {}",
                answeredAt - startedAt, System.currentTimeMillis() - answeredAt, answer, area);
            return area;
        } catch (RuntimeException exception) {
            log.warn("범위 분석에 실패해 사진의 가운데 부분을 씁니다.", exception);
            return null;
        }
    }

    // 범위 밖을 흰색으로 지우고, 범위를 감싸는 크기로 자른다
    public byte[] crop(byte[] image, List<Point> area) {
        Mat bgr = Imgcodecs.imdecode(new MatOfByte(image), Imgcodecs.IMREAD_COLOR);
        MatOfPoint corners = toCorners(area, bgr.cols(), bgr.rows());
        Mat outside = new Mat(bgr.size(), CvType.CV_8U, new Scalar(255));
        Imgproc.fillPoly(outside, List.of(corners), new Scalar(0));
        bgr.setTo(new Scalar(255, 255, 255), outside);

        Rect box = Imgproc.boundingRect(corners);
        int left = Math.max(0, box.x);
        int top = Math.max(0, box.y);
        int right = Math.min(bgr.cols(), box.x + box.width);
        int bottom = Math.min(bgr.rows(), box.y + box.height);
        MatOfByte cropped = new MatOfByte();
        Imgcodecs.imencode(".png", bgr.submat(top, bottom, left, right), cropped);
        return cropped.toArray();
    }

    // 0~1로 나타낸 꼭짓점을 사진 크기에 맞춘다
    static MatOfPoint toCorners(List<Point> area, int width, int height) {
        return new MatOfPoint(area.stream()
            .map(point -> new Point(Math.round(point.x * width), Math.round(point.y * height)))
            .toArray(Point[]::new));
    }

    // 한국어보다 영어로 물었을 때 위치가 더 정확했다
    private String toPrompt(TagTargetType targetType) {
        String target = targetType == TagTargetType.POST
            ? "diary or notebook (all of its visible pages)" : "stationery product";
        return "Detect the " + target + ". Output only JSON: "
            + "[{\"box_2d\": [y1, x1, y2, x2], \"label\": \"" + (targetType == TagTargetType.POST ? "diary" : "product") + "\"}]";
    }

    // 위아래 페이지를 따로 답하기도 하므로 모든 네모를 감싸는 네모 하나로 합친다
    private List<Integer> toBox(String answer) {
        int top = 1000;
        int left = 1000;
        int bottom = 0;
        int right = 0;
        Matcher matcher = BOX.matcher(answer);
        while (matcher.find()) {
            top = Math.min(top, Integer.parseInt(matcher.group(1)));
            left = Math.min(left, Integer.parseInt(matcher.group(2)));
            bottom = Math.max(bottom, Math.min(1000, Integer.parseInt(matcher.group(3))));
            right = Math.max(right, Math.min(1000, Integer.parseInt(matcher.group(4))));
        }
        if (bottom <= top || right <= left) {
            return null;
        }
        double ratio = (bottom - top) * (right - left) / 1_000_000.0;
        return ratio >= MIN_RATIO && ratio <= MAX_RATIO ? List.of(top, left, bottom, right) : null;
    }

    // 네모에 꼭 맞게 들어가는 사각형을 여러 기울기로 만들어 보고, 테두리에 가장 잘 맞는 것을 고른다
    private List<Point> findCorners(byte[] image, List<Integer> box) {
        Mat photo = Imgcodecs.imdecode(new MatOfByte(image), Imgcodecs.IMREAD_COLOR);
        double scale = (double) EDGE_SIDE / Math.max(photo.cols(), photo.rows());
        int width = Math.max(1, (int) Math.round(photo.cols() * scale));
        int height = Math.max(1, (int) Math.round(photo.rows() * scale));
        Imgproc.resize(photo, photo, new Size(width, height), 0, 0, Imgproc.INTER_AREA);
        Imgproc.GaussianBlur(photo, photo, new Size(0, 0), 1.5);    // 글씨나 작은 무늬를 흐리게 한다
        Imgproc.cvtColor(photo, photo, Imgproc.COLOR_BGR2Lab);
        byte[] lab = new byte[width * height * 3];
        photo.get(0, 0, lab);

        // 같은 사진이면 항상 같은 결과가 나오게 한다
        Random random = new Random(0);
        List<Candidate> candidates = new ArrayList<>();
        for (int i = 0; i < CANDIDATE_COUNT; i++) {
            candidates.add(toCandidate(createCorners(box, width, height, random), lab, width, height));
        }
        List<Candidate> best = selectBest(candidates);

        // 잘 맞는 것들의 꼭짓점을 조금씩 움직이며 다듬는다
        for (double size : MOVE_SIZES) {
            candidates = new ArrayList<>(best);
            for (Candidate candidate : best) {
                for (int i = 0; i < MOVE_COUNT; i++) {
                    double[] corners = candidate.corners().clone();
                    for (int j = 0; j < corners.length; j++) {
                        corners[j] += random.nextGaussian() * size;
                    }
                    candidates.add(toCandidate(corners, lab, width, height));
                }
            }
            best = selectBest(candidates);
        }

        Candidate first = best.getFirst();
        if (first.score() < MIN_SCORE) {
            return null;
        }
        List<Point> area = new ArrayList<>();
        for (int i = 0; i < 8; i += 2) {
            area.add(new Point(first.corners()[i] / width, first.corners()[i + 1] / height));
        }
        return area;
    }

    private List<Candidate> selectBest(List<Candidate> candidates) {
        return candidates.stream()
            .sorted(Comparator.comparingDouble(Candidate::score).reversed()).limit(BEST_COUNT).toList();
    }

    private Candidate toCandidate(double[] corners, byte[] lab, int width, int height) {
        return new Candidate(corners, getScore(corners, lab, width, height));
    }

    // 꼭짓점 4개를 x, y 순서로 시계 방향으로 적는다
    private double[] createCorners(List<Integer> box, int width, int height, Random random) {
        double boxHeight = (box.get(2) - box.get(0)) * height / 1000.0;
        double boxWidth = (box.get(3) - box.get(1)) * width / 1000.0;
        double top = box.get(0) * height / 1000.0 - createMargin(box.get(0), random) * boxHeight;
        double left = box.get(1) * width / 1000.0 - createMargin(box.get(1), random) * boxWidth;
        double bottom = box.get(2) * height / 1000.0 + createMargin(1000 - box.get(2), random) * boxHeight;
        double right = box.get(3) * width / 1000.0 + createMargin(1000 - box.get(3), random) * boxWidth;
        double x = random.nextDouble() * MAX_TILT * (right - left);
        double y = random.nextDouble() * MAX_TILT * (bottom - top);
        return random.nextBoolean()
            ? new double[]{left + x, top, right, top + y, right - x, bottom, left, bottom - y}
            : new double[]{left, top + y, right - x, top, right, bottom - y, left + x, bottom};
    }

    // AI가 답한 네모는 조금 어긋나므로 변을 안팎으로 움직인다. 사진 끝에 붙은 변은 밖으로 잘렸을 수 있어 더 넓힌다
    private double createMargin(int distanceToEdge, Random random) {
        return distanceToEdge < 20 ? random.nextDouble(-0.02, 0.12) : random.nextDouble(-0.05, 0.05);
    }

    // 네 변의 바로 안쪽과 바깥쪽 색이 많이 다를수록 높다. 한 변이라도 안 맞거나 모서리가 직각에서 멀면 낮아진다
    private double getScore(double[] corners, byte[] lab, int width, int height) {
        double sum = 0;
        double min = Double.MAX_VALUE;
        double maxCosine = 0;
        for (int side = 0; side < 4; side++) {
            double x = corners[side * 2];
            double y = corners[side * 2 + 1];
            double dx = corners[(side * 2 + 2) % 8] - x;
            double dy = corners[(side * 2 + 3) % 8] - y;
            double nextDx = corners[(side * 2 + 4) % 8] - corners[(side * 2 + 2) % 8];
            double nextDy = corners[(side * 2 + 5) % 8] - corners[(side * 2 + 3) % 8];
            double length = Math.max(1e-6, Math.hypot(dx, dy));
            double nextLength = Math.max(1e-6, Math.hypot(nextDx, nextDy));
            maxCosine = Math.max(maxCosine, Math.abs(dx * nextDx + dy * nextDy) / (length * nextLength));

            double score = getSideScore(x, y, dx, dy, length, lab, width, height);
            sum += score;
            min = Math.min(min, score);
        }
        return sum / 4 + min / 2 - 40 * Math.max(0, maxCosine - 0.08);
    }

    // 변 위의 점마다 안팎의 색을 비교한다(0~40). 변이 사진 밖에 있으면 비교할 수 없어 낮은 점수를 준다
    private double getSideScore(double x, double y, double dx, double dy, double length,
                                byte[] lab, int width, int height) {
        double gapX = dy / length * EDGE_GAP;
        double gapY = -dx / length * EDGE_GAP;
        double difference = 0;
        int differentCount = 0;
        int count = 0;
        for (int i = 0; i < POINT_COUNT; i++) {
            double position = 0.06 + 0.88 * i / (POINT_COUNT - 1);
            double pointX = x + dx * position;
            double pointY = y + dy * position;
            int outer = toPixel(pointX + gapX, pointY + gapY, width, height);
            int inner = toPixel(pointX - gapX, pointY - gapY, width, height);
            if (outer < 0 || inner < 0) {
                continue;
            }
            double distance = 0;
            for (int channel = 0; channel < 3; channel++) {
                double gap = (lab[outer * 3 + channel] & 0xFF) - (lab[inner * 3 + channel] & 0xFF);
                distance += gap * gap;
            }
            distance = Math.sqrt(distance);
            difference += Math.min(distance, 40);
            if (distance > 8) differentCount++;
            count++;
        }
        return count < 8 ? 9 : (difference / 2 + differentCount * 20.0) / count;
    }

    // 사진 밖이면 -1
    private int toPixel(double x, double y, int width, int height) {
        int column = (int) Math.round(x);
        int row = (int) Math.round(y);
        return column < 0 || column >= width || row < 0 || row >= height ? -1 : row * width + column;
    }

    private record Candidate(double[] corners, double score) {
    }
}
