package com.moadakku.notification.controller;

import com.moadakku.comment.entity.Comment;
import com.moadakku.notification.entity.Notification;
import com.moadakku.notification.enums.NotificationTypeCode;
import com.moadakku.notification.repository.NotificationRepository;
import com.moadakku.notification.repository.NotificationTypeRepository;
import com.moadakku.post.entity.Post;
import com.moadakku.post.enums.PostStatus;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.SignupType;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * 알림함 화면과 알림을 눌렀을 때 이동할 곳을 확인한다. 로컬 MySQL을 쓰고 데이터는 롤백된다.
 */
@SpringBootTest
@Transactional
class NotificationViewControllerTest {

    @Autowired private WebApplicationContext context;
    @Autowired private EntityManager entityManager;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private NotificationTypeRepository notificationTypeRepository;

    private MockMvc mvc;
    private User me;
    private User other;
    private Post post;
    private MockHttpSession session;
    private final String password = UUID.randomUUID().toString();

    @BeforeEach
    void setUp() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        // 로컬 DB에 알림 유형이 아직 없으면 테스트 안에서만 넣는다
        jdbc.update("INSERT IGNORE INTO notification_type (code, display_name, source_type) VALUES "
            + "('LIKE', '좋아요', 'POST'), ('COMMENT', '댓글', 'COMMENT'), ('FOLLOW', '팔로우', 'USER'), "
            + "('SUBSCRIBE', '구독 시작', NULL)");
        me = createUser();
        other = createUser();
        post = new Post(me, "알림 화면 테스트", PostStatus.ACTIVE);
        entityManager.persist(post);
        entityManager.flush();
        session = login();
    }

    @Test
    void 알림함_화면과_헤더_종_아이콘이_보인다() throws Exception {
        mvc.perform(get("/me/notifications").session(session))
            .andExpect(status().isOk())
            .andExpect(view().name("notification/list"))
            .andExpect(content().string(containsString("id=\"notificationBell\"")))
            .andExpect(content().string(containsString("data-api-url=\"/api/me/notifications\"")));
    }

    @Test
    void 좋아요_알림은_작품으로_이동한다() throws Exception {
        expectTarget(save(me, NotificationTypeCode.LIKE, post.getId()), "/posts/" + post.getId());
    }

    @Test
    void 댓글_알림은_그_작품의_댓글로_이동한다() throws Exception {
        Comment comment = new Comment(post, "댓글", other);
        entityManager.persist(comment);

        expectTarget(save(me, NotificationTypeCode.COMMENT, comment.getId()), "/posts/" + post.getId() + "#comments");
    }

    @Test
    void 팔로우는_프로필로_구독은_모꾸_플러스로_이동한다() throws Exception {
        expectTarget(save(me, NotificationTypeCode.FOLLOW, other.getId()), "/profile/" + other.getId());
        expectTarget(save(me, NotificationTypeCode.SUBSCRIBE, null), "/plus/manage");
    }

    @Test
    void 지워진_작품이면_알림함에서_안내한다() throws Exception {
        Notification notification = save(me, NotificationTypeCode.LIKE, post.getId());
        post.delete();
        entityManager.flush();

        mvc.perform(get("/me/notifications/{id}/target", notification.getId()).session(session))
            .andExpect(redirectedUrl("/me/notifications"))
            .andExpect(flash().attribute("targetMissing", true));
        mvc.perform(get("/me/notifications").session(session).flashAttr("targetMissing", true))
            .andExpect(content().string(containsString("삭제되었거나 볼 수 없는 내용이에요.")));
    }

    @Test
    void 다른_회원의_알림은_404() throws Exception {
        Notification others = save(other, NotificationTypeCode.LIKE, post.getId());

        mvc.perform(get("/me/notifications/{id}/target", others.getId()).session(session))
            .andExpect(status().isNotFound());
    }

    @Test
    void 탭을_고르면_그_종류의_알림만_보인다() throws Exception {
        Notification read = save(me, NotificationTypeCode.LIKE, post.getId());
        read.markAsRead();
        save(me, NotificationTypeCode.FOLLOW, other.getId());
        save(me, NotificationTypeCode.SUBSCRIBE, null);
        save(other, NotificationTypeCode.SUBSCRIBE, null);
        entityManager.flush();

        mvc.perform(get("/api/me/notifications").param("category", "ACTIVITY").session(session))
            .andExpect(jsonPath("$.totalElements").value(2))
            // 헤더 숫자에 쓰는 값이라 탭과 상관없이 전체를 센다
            .andExpect(jsonPath("$.unreadCount").value(2));
        mvc.perform(get("/api/me/notifications").param("category", "ACTIVITY").param("unreadOnly", "true").session(session))
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.items[0].type").value("FOLLOW"));
        mvc.perform(get("/api/me/notifications").param("category", "SUBSCRIPTION").session(session))
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.items[0].type").value("SUBSCRIBE"));
        mvc.perform(get("/api/me/notifications").param("category", "WEEKLY").session(session))
            .andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/me/notifications").param("category", "WRONG").session(session))
            .andExpect(status().isBadRequest());
    }

    private void expectTarget(Notification notification, String url) throws Exception {
        mvc.perform(get("/me/notifications/{id}/target", notification.getId()).session(session))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl(url));
    }

    private Notification save(User receiver, NotificationTypeCode code, Integer sourceId) {
        return notificationRepository.saveAndFlush(new Notification(receiver, null,
            notificationTypeRepository.findByCode(code).orElseThrow(), sourceId, code + " 알림"));
    }

    // 실제 로그인 폼으로 로그인해서 세션을 받아 온다
    private MockHttpSession login() throws Exception {
        var result = mvc.perform(post("/auth/login").with(csrf())
                .param("loginId", me.getLoginId()).param("password", password))
            .andReturn();
        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        assertThat(session).isNotNull();
        return session;
    }

    private User createUser() {
        String loginId = "nv" + UUID.randomUUID().toString().substring(0, 8);
        User user = new User(loginId, passwordEncoder.encode(password), loginId + "@example.com", loginId, SignupType.NORMAL);
        entityManager.persist(user);
        return user;
    }
}
