package com.moadakku.tag.controller;

import com.moadakku.post.entity.ImageColor;
import com.moadakku.post.entity.ImageTheme;
import com.moadakku.product.entity.ProductColor;
import com.moadakku.product.entity.ProductTheme;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.SignupType;
import com.sun.net.httpserver.HttpServer;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.closeTo;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 사진 분석 API를 호출해 본다. Ollama 대신 정해진 답을 돌려주는 가짜 서버를 쓴다.
 */
@SpringBootTest(properties = {"spring.http.clients.read-timeout=1s", "app.upload.dir=target/test-uploads"})
@Transactional
class TagAnalysisControllerTest {

    private static final JsonMapper JSON = new JsonMapper();
    private static final HttpServer OLLAMA = startOllama();
    private static final AtomicInteger requestCount = new AtomicInteger();
    private static volatile String answer;
    private static volatile String areaAnswer;
    private static volatile long delayMillis;
    private static volatile int failCount;
    private static volatile JsonNode lastRequest;

    @Autowired private WebApplicationContext context;
    @Autowired private EntityManager entityManager;
    @Autowired private PasswordEncoder passwordEncoder;

    private MockMvc mvc;
    private MockHttpSession session;

    @DynamicPropertySource
    static void useFakeOllama(DynamicPropertyRegistry registry) {
        registry.add("spring.ai.ollama.base-url", () -> "http://localhost:" + OLLAMA.getAddress().getPort());
    }

    @AfterAll
    static void stopOllama() {
        OLLAMA.stop(0);
    }

    @BeforeEach
    void setUp() throws Exception {
        answer = "{\"motifs\": [\"고양이\"], \"themes\": [\"귀여운\"]}";
        areaAnswer = "";
        delayMillis = 0;
        failCount = 0;
        requestCount.set(0);
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();

        String loginId = "ta" + UUID.randomUUID().toString().substring(0, 8);
        String password = UUID.randomUUID().toString();
        entityManager.persist(new User(loginId, passwordEncoder.encode(password),
            loginId + "@example.com", loginId, SignupType.NORMAL));

        session = (MockHttpSession) mvc.perform(post("/auth/login").with(csrf())
                .param("loginId", loginId).param("password", password))
            .andReturn().getRequest().getSession(false);
    }

    @Test
    @DisplayName("사진을 보내면 색상(대표·비율)과 테마 태그를 돌려준다")
    void analyze() throws Exception {
        request(png(Color.RED), "PRODUCT", null)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.attemptCount").value(1))
            .andExpect(jsonPath("$.retryAllowed").value(true))
            .andExpect(jsonPath("$.tags.length()").value(2))
            .andExpect(jsonPath("$.tags[0].label").value("레드"))
            .andExpect(jsonPath("$.tags[0].type").value("COLOR"))
            .andExpect(jsonPath("$.tags[0].colorType").value("MAIN"))
            .andExpect(jsonPath("$.tags[0].colorRatio").value(1.0))
            .andExpect(jsonPath("$.tags[1].label").value("귀여운"))
            .andExpect(jsonPath("$.tags[1].type").value("THEME"))
            .andExpect(jsonPath("$.tags[1].colorType").doesNotExist());

        assertThat(lastRequest.path("messages").path(0).path("images").size()).isEqualTo(1);
        assertThat(lastRequest.path("think").asBoolean(true)).isFalse();
        assertThat(lastRequest.path("format").path("properties").path("themes").path("maxItems").asInt()).isEqualTo(3);
        assertThat(lastRequest.path("options").path("num_ctx").asInt()).isEqualTo(4096);
    }

    @Test
    @DisplayName("목록에 없는 테마는 버리고, 문구와 작품 모두 테마를 3개까지 돌려준다")
    void dropUnknownTheme() throws Exception {
        answer = "{\"themes\": [\"빈티지풍\", \"빈티지\", \"레트로\", \"감성\", \"키치\"]}";

        for (String targetType : List.of("PRODUCT", "POST")) {
            request(png(Color.RED), targetType, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tags.length()").value(4))
                .andExpect(jsonPath("$.tags[1].label").value("빈티지"))
                .andExpect(jsonPath("$.tags[3].label").value("감성"));
        }
    }

    @Test
    @DisplayName("기울어진 다이어리의 범위를 찾아 그 안의 색상만 세고, 테마도 그 범위만 보고 고른다")
    void analyzeDiaryArea() throws Exception {
        // 초록·노랑 배경 위에 20도 기울어진 파란 다이어리
        areaAnswer = "```json [{\"box_2d\": [220, 180, 500, 820], \"label\": \"diary\"}, {\"box_2d\": [500, 180, 780, 820]}] ```";
        String body = request(tiltedDiary(), "POST", null)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.tags.length()").value(2))
            .andExpect(jsonPath("$.tags[0].label").value("블루"))
            .andReturn().getResponse().getContentAsString();
        assertThat(JSON.readTree(body).path("tags").path(0).path("colorRatio").asDouble()).isGreaterThan(0.9);     // 테두리 1~2칸은 섞일 수 있다

        String sent = lastRequest.path("messages").path(0).path("images").path(0).asString();
        BufferedImage themeImage = ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(sent)));
        assertThat(themeImage.getWidth()).isBetween(180, 205);
        assertThat(themeImage.getHeight()).isBetween(155, 180);
        assertThat(new Color(themeImage.getRGB(2, 2)).getRed()).isGreaterThan(240);     // 범위 밖은 흰색
    }

    @Test
    @DisplayName("범위를 찾지 못하면 사진 전체로 테마를 고르고, 색상은 가운데 80%를 센다")
    void analyzeWithoutArea() throws Exception {
        for (String area : List.of("[]", "[0, 1000, 1000, 500]", "[0, 0, 100, 100]", "[0, 0, 1000, 1000]",
            "[300, 50, 700, 450]")) {
            areaAnswer = "[{\"box_2d\": " + area + "}]";
            request(png(Color.RED, Color.BLUE), "POST", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tags[0].colorRatio").value(closeTo(0.5, 0.01)))
                .andExpect(jsonPath("$.tags[1].colorRatio").value(closeTo(0.5, 0.01)));
        }
    }

    @Test
    @DisplayName("실패하면 자동으로 다시 시도하고, 성공하면 태그를 돌려준다")
    void retryAutomatically() throws Exception {
        failCount = 2;

        request(png(Color.RED), "PRODUCT", null)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.attemptCount").value(3))
            .andExpect(jsonPath("$.retryAllowed").value(false))
            .andExpect(jsonPath("$.tags.length()").value(2));

        assertThat(requestCount.get()).isEqualTo(3);
    }

    @Test
    @DisplayName("3번 모두 실패하면 503이고, 그 뒤 요청은 AI를 부르지 않고 429로 거부한다")
    void limitAttempts() throws Exception {
        failCount = 10;

        String body = request(png(Color.RED), "PRODUCT", null)
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.attemptCount").value(3))
            .andExpect(jsonPath("$.retryAllowed").value(false))
            .andReturn().getResponse().getContentAsString();
        String analysisId = JSON.readTree(body).path("analysisId").asString();

        request(png(Color.RED), "PRODUCT", analysisId)
            .andExpect(status().isTooManyRequests())
            .andExpect(jsonPath("$.retryAllowed").value(false));

        assertThat(requestCount.get()).isEqualTo(3);
    }

    @Test
    @DisplayName("성공한 뒤 다시 분석해도 합쳐서 3번까지만 할 수 있다")
    void countSuccess() throws Exception {
        String body = request(png(Color.RED), "PRODUCT", null)
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String analysisId = JSON.readTree(body).path("analysisId").asString();

        request(png(Color.RED), "PRODUCT", analysisId).andExpect(jsonPath("$.attemptCount").value(2));
        request(png(Color.RED), "PRODUCT", analysisId).andExpect(jsonPath("$.attemptCount").value(3));
        request(png(Color.RED), "PRODUCT", analysisId).andExpect(status().isTooManyRequests());
    }

    @Test
    @DisplayName("제한 시간 안에 답이 없을 때도 총 3번만 요청한다")
    void timeout() throws Exception {
        delayMillis = 1500;

        request(png(Color.RED), "PRODUCT", null)
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.attemptCount").value(3));

        assertThat(requestCount.get()).isEqualTo(3);
    }

    @Test
    @DisplayName("사진이 아닌 파일, 없는 대상, 모르는 analysisId는 400이다")
    void rejectInvalidRequest() throws Exception {
        request(new byte[]{1, 2, 3}, "PRODUCT", null).andExpect(status().isBadRequest());
        request(new byte[0], "PRODUCT", null).andExpect(status().isBadRequest());
        request(png(Color.RED), "COMMENT", null).andExpect(status().isBadRequest());
        request(png(Color.RED), "PRODUCT", "unknown").andExpect(status().isBadRequest());

        assertThat(requestCount.get()).isZero();
    }

    @Test
    @DisplayName("문구를 등록하면 AI가 추천한 태그는 실제 비율과 is_ai=1로, 직접 고른 태그는 남은 비율과 is_ai=0으로 저장한다")
    void saveProduct() throws Exception {
        String body = request(png(Color.RED), "PRODUCT", null).andReturn().getResponse().getContentAsString();
        JsonNode result = JSON.readTree(body);
        int red = result.path("tags").path(0).path("id").asInt();
        int theme = result.path("tags").path(1).path("id").asInt();
        int other = red == 1 ? 2 : 1;

        int otherTheme = theme == 1 ? 2 : 1;
        createProduct(result.path("analysisId").asString(), List.of(theme, otherTheme), red, other)
            .andExpect(status().isSeeOther());
        assertThat(savedColors()).containsExactly(red + " MAIN 1.000 true", other + " SUB 0.000 false");
        assertThat(savedThemes()).containsExactly(theme + " true", otherTheme + " false");

        // 분석 결과가 없으면 전처럼 비율을 똑같이 나눈다
        createProduct("", List.of(theme), 1, 2, 3).andExpect(status().isSeeOther());
        assertThat(savedColors()).containsExactly("1 MAIN 0.334 false", "2 SUB 0.333 false", "3 SUB 0.333 false");
        assertThat(savedThemes()).containsExactly(theme + " false");
    }

    @Test
    @DisplayName("문구 상세에 테마를 고른 순서대로 모두 보여주고, 상세 API는 처음 고른 테마를 돌려준다")
    void showProductThemes() throws Exception {
        createProduct("", List.of(3, 1, 2), 1).andExpect(status().isSeeOther());
        List<String> names = entityManager.createQuery("""
            select t.name from ProductTheme pt join Theme t on t.id = pt.themeId
            where pt.productId = (select max(p.id) from Product p) order by pt.id
            """, String.class).getResultList();
        Integer productId = entityManager.createQuery("select max(p.id) from Product p", Integer.class).getSingleResult();

        mvc.perform(get("/products/" + productId).session(session))
            .andExpect(content().string(containsString(String.join(", ", names))));

        // 회원이 직접 등록한 문구는 상세 API로 볼 수 없어서 관리자가 등록한 문구로 바꾼다
        entityManager.createNativeQuery("update product set source = 'ADMIN' where id = " + productId).executeUpdate();
        entityManager.clear();
        mvc.perform(get("/api/products/" + productId).session(session))
            .andExpect(jsonPath("$.theme").value(names.getFirst()));
    }

    @Test
    @DisplayName("문구 등록에서 테마가 없거나 색상 5개·테마 3개를 넘으면 400으로 등록 화면을 다시 보여준다")
    void rejectInvalidProductTags() throws Exception {
        createProduct("", List.of(), 1).andExpect(status().isBadRequest())
            .andExpect(content().string(containsString("테마를 1개 이상 골라 주세요.</p>")));
        createProduct("", List.of(1, 2, 3, 4), 1).andExpect(status().isBadRequest())
            .andExpect(content().string(containsString("테마는 3개까지 고를 수 있어요.")));
        createProduct("", List.of(1), 1, 2, 3, 4, 5, 6).andExpect(status().isBadRequest())
            .andExpect(content().string(containsString("색상은 5개까지 고를 수 있어요.")));
    }

    @Test
    @DisplayName("작품을 등록하면 태그를 첫 번째 사진에만 저장하고, AI가 추천한 태그는 실제 비율과 is_ai=1로 저장한다")
    void savePost() throws Exception {
        answer = "{\"themes\": [\"빈티지\", \"감성\"]}";
        JsonNode result = JSON.readTree(
            request(png(Color.RED), "POST", null).andReturn().getResponse().getContentAsString());
        int red = result.path("tags").path(0).path("id").asInt();
        int vintage = result.path("tags").path(1).path("id").asInt();
        int other = red == 1 ? 2 : 1;
        int otherTheme = vintage == 1 ? 2 : 1;

        createPost(result.path("analysisId").asString(), List.of(red, other), List.of(vintage, otherTheme))
            .andExpect(status().is3xxRedirection());
        assertThat(savedPostTags()).containsExactly(
            "0 " + red + " MAIN 1.000 true", "0 " + other + " SUB 0.000 false",
            "0 " + vintage + " true", "0 " + otherTheme + " false");

        // AI 자동 태깅을 하지 않으면 비율을 똑같이 나눈다
        createPost("", List.of(3, 1, 2), List.of(2)).andExpect(status().is3xxRedirection());
        assertThat(savedPostTags()).containsExactly(
            "0 3 MAIN 0.334 false", "0 1 SUB 0.333 false", "0 2 SUB 0.333 false", "0 2 false");
    }

    @Test
    @DisplayName("작품 태그가 목록에 없거나 색상 5개, 테마 3개를 넘으면 400이다")
    void rejectInvalidPostTags() throws Exception {
        createPost("", List.of(999999), List.of(1)).andExpect(status().isBadRequest());
        createPost("", List.of(1), List.of(999999)).andExpect(status().isBadRequest());
        createPost("", List.of(1, 2, 3, 4, 5, 6), List.of(1)).andExpect(status().isBadRequest());
        createPost("", List.of(1), List.of(1, 2, 3, 4)).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("색상이나 테마를 고르지 않으면 등록 화면에서 이유와 쓰던 내용을 보여준다")
    void requirePostTag() throws Exception {
        createPost("", List.of(1), List.of()).andExpect(status().isBadRequest());
        createPost("", List.of(), List.of(1))
            .andExpect(status().isBadRequest())
            .andExpect(content().string(containsString("색상과 테마를 각각 1개 이상 골라 주세요.")))
            .andExpect(content().string(containsString("봄 다이어리")));
    }

    @Test
    @DisplayName("작품을 수정하면 그대로 둔 AI 태그는 비율을 지키고, 새로 고른 태그는 is_ai=0으로 저장한다")
    void updatePostTags() throws Exception {
        answer = "{\"themes\": [\"빈티지\", \"감성\"]}";
        JsonNode result = JSON.readTree(
            request(png(Color.RED), "POST", null).andReturn().getResponse().getContentAsString());
        int red = result.path("tags").path(0).path("id").asInt();
        int vintage = result.path("tags").path(1).path("id").asInt();
        int other = red == 1 ? 2 : 1;
        int otherTheme = vintage == 1 ? 2 : 1;
        String url = createPost(result.path("analysisId").asString(), List.of(red), List.of(vintage))
            .andReturn().getResponse().getRedirectedUrl();

        mvc.perform(get(url).session(session)).andExpect(status().isOk())
            .andExpect(content().string(containsString("레드 100%")))
            .andExpect(content().string(containsString("빈티지")));
        mvc.perform(get(url + "/edit").session(session)).andExpect(status().isOk())
            .andExpect(content().string(containsString("data-selected=\"" + red + "\"")))
            .andExpect(content().string(containsString("data-selected=\"" + vintage + "\"")));

        // 테마를 바꾸고 색상을 하나 더 고른다
        updatePost(url, List.of(red, other), List.of(otherTheme)).andExpect(redirectedUrl(url));
        assertThat(savedPostTags()).containsExactly(
            "0 " + red + " MAIN 1.000 true", "0 " + other + " SUB 0.000 false",
            "0 " + otherTheme + " false");

        // 테마를 고르지 않으면 저장하지 않고 수정 화면으로 돌아간다
        updatePost(url, List.of(red), List.of()).andExpect(redirectedUrl(url + "/edit"))
            .andExpect(flash().attribute("error", "색상과 테마를 각각 1개 이상 골라 주세요."));
        assertThat(savedPostTags()).hasSize(3);
    }

    @Test
    @DisplayName("태그를 바꾸지 않고 작품 설명만 고치면 태그는 그대로다")
    void keepPostTags() throws Exception {
        String url = createPost("", List.of(3, 1), List.of(2)).andReturn().getResponse().getRedirectedUrl();
        entityManager.createQuery("update ImageColor c set c.colorRatio = case when c.colorId = 3 then 0.700 else 0.200 end"
            + " where c.postImageId = (select max(i.id) - 1 from post_image i)").executeUpdate();
        entityManager.clear();

        updatePost(url, List.of(3, 1), List.of(2)).andExpect(redirectedUrl(url));
        assertThat(savedPostTags()).containsExactly("0 3 MAIN 0.700 false", "0 1 SUB 0.200 false", "0 2 false");
    }

    private ResultActions updatePost(String url, List<Integer> colorIds, List<Integer> themeIds) throws Exception {
        ResultActions result = mvc.perform(post(url + "/edit").param("content", "여름 다이어리")
            .param("colorIds", colorIds.stream().map(String::valueOf).toArray(String[]::new))
            .param("themeIds", themeIds.stream().map(String::valueOf).toArray(String[]::new))
            .session(session).with(csrf()));
        entityManager.flush();
        entityManager.clear();
        return result;
    }

    @Test
    @DisplayName("문구와 작품 모두 어두운 사진의 연한 색을 같은 계열로 센다")
    void countPastelColor() throws Exception {
        byte[] palePink = png(new Color(150, 140, 143));

        request(palePink, "POST", null).andExpect(jsonPath("$.tags[0].label").value("핑크"));
        request(palePink, "PRODUCT", null).andExpect(jsonPath("$.tags[0].label").value("핑크"));
        request(png(new Color(150, 150, 150)), "POST", null)
            .andExpect(jsonPath("$.tags[0].label").value("화이트"));
        // 오른쪽 절반만 그늘진 사진
        request(png(Color.WHITE, new Color(150, 140, 143)), "POST", null)
            .andExpect(jsonPath("$.tags[0].label").value("핑크"));
    }

    // 사진 2장을 올린다
    private ResultActions createPost(String analysisId, List<Integer> colorIds, List<Integer> themeIds)
            throws Exception {
        ResultActions result = mvc.perform(multipart("/posts")
            .file(new MockMultipartFile("items[0].file", "a.png", "image/png", png(Color.RED)))
            .file(new MockMultipartFile("items[1].file", "b.png", "image/png", png(Color.BLUE)))
            .param("content", "봄 다이어리").param("analysisId", analysisId)
            .param("colorIds", colorIds.stream().map(String::valueOf).toArray(String[]::new))
            .param("themeIds", themeIds.stream().map(String::valueOf).toArray(String[]::new))
            .session(session).with(csrf()));
        entityManager.flush();
        return result;
    }

    // 방금 등록한 작품의 색상, 테마 순서. 맨 앞은 태그가 붙은 사진의 순서(sort_order)
    private List<String> savedPostTags() {
        List<String> tags = new ArrayList<>();
        entityManager.createQuery("""
                select i.sortOrder, c from ImageColor c join post_image i on i.id = c.postImageId
                where i.post.id = (select max(p.id) from Post p) order by c.id
                """, Object[].class).getResultList().forEach(row -> {
            ImageColor color = (ImageColor) row[1];
            tags.add(row[0] + " " + color.getColorId() + " " + color.getColorType() + " "
                + color.getColorRatio() + " " + color.isAi());
        });
        entityManager.createQuery("""
                select i.sortOrder, t from ImageTheme t join post_image i on i.id = t.postImageId
                where i.post.id = (select max(p.id) from Post p) order by t.id
                """, Object[].class).getResultList().forEach(row -> {
            ImageTheme theme = (ImageTheme) row[1];
            tags.add(row[0] + " " + theme.getThemeId() + " " + theme.isAi());
        });
        return tags;
    }

    private ResultActions createProduct(String analysisId, List<Integer> themeIds, int... colorIds) throws Exception {
        ResultActions result = mvc.perform(multipart("/me/product/custom")
                .file(new MockMultipartFile("image", "a.png", "image/png", png(Color.RED)))
                .param("name", "스티커").param("category", "STICKER").param("status", "ACTIVE")
                .param("themeIds", themeIds.stream().map(String::valueOf).toArray(String[]::new))
                .param("analysisId", analysisId)
                .param("colorIds", Arrays.stream(colorIds).mapToObj(String::valueOf).toArray(String[]::new))
                .session(session).with(csrf()));
        entityManager.flush();
        return result;
    }

    private List<String> savedColors() {
        return entityManager.createQuery("""
                select c from ProductColor c where c.productId = (select max(p.id) from Product p) order by c.id
                """, ProductColor.class).getResultList().stream()
            .map(color -> color.getColorId() + " " + color.getProductColorType() + " "
                + color.getColorRatio() + " " + color.isAi()).toList();
    }

    private List<String> savedThemes() {
        return entityManager.createQuery("""
                select t from ProductTheme t where t.productId = (select max(p.id) from Product p) order by t.id
                """, ProductTheme.class).getResultList().stream()
            .map(theme -> theme.getThemeId() + " " + theme.isAi()).toList();
    }

    private ResultActions request(byte[] image, String targetType, String analysisId) throws Exception {
        var request = multipart("/api/ai/tag-analyses")
            .file(new MockMultipartFile("image", "a.png", "image/png", image))
            .param("targetType", targetType);
        if (analysisId != null) {
            request.param("analysisId", analysisId);
        }
        return mvc.perform(request.session(session).with(csrf()));
    }

    private static byte[] png(Color color) throws IOException {
        return png(color, color);
    }

    private static byte[] png(Color left, Color right) throws IOException {
        BufferedImage image = new BufferedImage(300, 200, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(left);
        graphics.fillRect(0, 0, 150, 200);
        graphics.setColor(right);
        graphics.fillRect(150, 0, 150, 200);
        graphics.dispose();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }

    private static byte[] tiltedDiary() throws IOException {
        BufferedImage image = new BufferedImage(300, 300, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(Color.GREEN);
        graphics.fillRect(0, 0, 150, 300);
        graphics.setColor(Color.YELLOW);
        graphics.fillRect(150, 0, 150, 300);
        graphics.rotate(Math.toRadians(20), 150, 150);
        graphics.setColor(Color.BLUE);
        graphics.fillRect(70, 90, 160, 120);
        graphics.dispose();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }

    private static HttpServer startOllama() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.setExecutor(Executors.newCachedThreadPool());
            server.createContext("/api/chat", exchange -> {
                JsonNode request = JSON.readTree(exchange.getRequestBody().readAllBytes());
                String content = areaAnswer;
                // 답의 형식(format)을 정해서 보내면 테마, 아니면 영역을 묻는 요청이다
                if (request.has("format")) {
                    content = requestCount.incrementAndGet() <= failCount ? "JSON이 아닌 답" : answer;
                    lastRequest = request;
                    try {
                        Thread.sleep(delayMillis);
                    } catch (InterruptedException exception) {
                        Thread.currentThread().interrupt();
                    }
                }
                byte[] body = JSON.writeValueAsBytes(Map.of(
                    "model", "gemma4:e4b", "created_at", "2026-12-27T00:00:00Z", "done", true,
                    "message", Map.of("role", "assistant", "content", content)));
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
