package com.moadakku.notification.support;

import com.jayway.jsonpath.JsonPath;
import com.moadakku.post.entity.Post;
import com.moadakku.post.enums.PostStatus;
import com.moadakku.post.service.PostService;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.SignupType;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 진짜 서버를 띄우고 HTTP로 연결해서, 새 알림이 브라우저까지 바로 오는지 확인한다.
 * 커밋이 필요하므로 롤백하지 않고, 만든 데이터는 끝나면 지운다.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SseStreamIntegrationTest {

    @Value("${local.server.port}") private int port;
    @Autowired private PostService postService;
    @Autowired private EntityManager entityManager;
    @Autowired private TransactionTemplate transaction;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JdbcTemplate jdbc;

    private final String password = UUID.randomUUID().toString();
    private final List<InputStream> streams = new ArrayList<>();
    private User receiver;
    private User other;
    private Post post;
    private boolean typeInserted;

    @BeforeEach
    void setUp() {
        typeInserted = jdbc.update("INSERT IGNORE INTO notification_type (code, display_name, source_type) "
            + "VALUES ('LIKE', '좋아요', 'POST')") == 1;
        transaction.executeWithoutResult(status -> {
            receiver = createUser();
            other = createUser();
            post = new Post(receiver, "SSE 테스트", PostStatus.ACTIVE);
            entityManager.persist(post);
        });
    }

    @AfterEach
    void cleanUp() throws Exception {
        for (InputStream stream : streams) {
            stream.close();
        }
        if (post != null && post.getId() != null) {
            jdbc.update("DELETE FROM notification WHERE receiver_id IN (?, ?)", receiver.getId(), other.getId());
            jdbc.update("DELETE FROM post_like WHERE post_id = ?", post.getId());
            jdbc.update("DELETE FROM post WHERE id = ?", post.getId());
            jdbc.update("DELETE FROM user WHERE id IN (?, ?)", receiver.getId(), other.getId());
        }
        if (typeInserted) {
            jdbc.update("DELETE FROM notification_type WHERE code = 'LIKE'");
        }
    }

    @Test
    void 좋아요를_누르면_작성자가_열어_둔_모든_탭에_1초_안에_알림이_온다() throws Exception {
        BlockingQueue<String> firstTab = connect(receiver);
        BlockingQueue<String> secondTab = connect(receiver);
        BlockingQueue<String> othersTab = connect(other);

        postService.like(post.getId(), other.getId());

        assertLikeEvent(firstTab);
        assertLikeEvent(secondTab);
        // 다른 회원에게는 가지 않는다
        assertThat(othersTab.poll(500, TimeUnit.MILLISECONDS)).isNull();
    }

    private void assertLikeEvent(BlockingQueue<String> events) throws Exception {
        String event = events.poll(1, TimeUnit.SECONDS);
        assertThat(event).isNotNull().contains("id:").contains("event:LIKE");
        String json = event.lines().filter(line -> line.startsWith("data:")).findFirst().orElseThrow().substring(5);
        assertThat(JsonPath.<String>read(json, "$.type")).isEqualTo("LIKE");
        assertThat(JsonPath.<String>read(json, "$.sourceType")).isEqualTo("POST");
        assertThat(JsonPath.<Integer>read(json, "$.sourceId")).isEqualTo(post.getId());
        assertThat(JsonPath.<String>read(json, "$.content")).isEqualTo(other.getNickname() + "님이 회원님의 작품을 좋아해요.");
        assertThat(JsonPath.<String>read(json, "$.createdAt")).endsWith("+09:00");
    }

    // 로그인하고 SSE에 연결한다. 받은 이벤트는 빈 줄 단위로 잘라 큐에 넣는다
    private BlockingQueue<String> connect(User user) throws Exception {
        HttpClient client = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
        String loginPage = client.send(HttpRequest.newBuilder(uri("/auth/login")).build(),
            HttpResponse.BodyHandlers.ofString()).body();
        Matcher csrf = Pattern.compile("name=\"_csrf\"[^>]*value=\"([^\"]+)\"").matcher(loginPage);
        assertThat(csrf.find()).isTrue();
        String form = "loginId=" + user.getLoginId() + "&password=" + password + "&_csrf=" + csrf.group(1);
        client.send(HttpRequest.newBuilder(uri("/auth/login"))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(form)).build(), HttpResponse.BodyHandlers.discarding());

        HttpResponse<InputStream> response = client.send(HttpRequest.newBuilder(uri("/api/me/notifications/stream"))
            .header("Accept", "text/event-stream").build(), HttpResponse.BodyHandlers.ofInputStream());
        streams.add(response.body());
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Content-Type").orElse("")).startsWith("text/event-stream");

        BlockingQueue<String> events = new LinkedBlockingQueue<>();
        Thread.ofVirtual().start(() -> {
            StringBuilder event = new StringBuilder();
            new BufferedReader(new InputStreamReader(response.body(), StandardCharsets.UTF_8))
                .lines().forEach(line -> {
                    if (line.isEmpty()) {
                        events.add(event.toString());
                        event.setLength(0);
                    } else {
                        event.append(line).append('\n');
                    }
                });
        });
        assertThat(events.poll(5, TimeUnit.SECONDS)).contains("event:connect");
        return events;
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private User createUser() {
        String loginId = "ss" + UUID.randomUUID().toString().substring(0, 8);
        User user = new User(loginId, passwordEncoder.encode(password),
            loginId + "@example.com", loginId, SignupType.NORMAL);
        entityManager.persist(user);
        return user;
    }
}
