package com.moadakku.notification.controller;

import com.moadakku.notification.entity.Notification;
import com.moadakku.notification.entity.NotificationType;
import com.moadakku.notification.enums.NotificationTypeCode;
import com.moadakku.notification.repository.NotificationRepository;
import com.moadakku.notification.repository.NotificationTypeRepository;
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
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 실제 로그인 세션으로 알림 API를 호출해 본다. 로컬 MySQL을 쓰고 데이터는 롤백된다.
 */
@SpringBootTest
@Transactional
class NotificationControllerTest {

    @Autowired private WebApplicationContext context;
    @Autowired private EntityManager entityManager;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private NotificationTypeRepository notificationTypeRepository;

    private MockMvc mvc;
    private User me;
    private User other;
    private String myPassword;
    private NotificationType likeType;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        // 로컬 DB에 알림 유형이 아직 없으면 테스트 안에서만 넣는다
        jdbc.update("INSERT IGNORE INTO notification_type (code, display_name, source_type) "
            + "VALUES ('LIKE', '좋아요', 'POST')");
        likeType = notificationTypeRepository.findByCode(NotificationTypeCode.LIKE).orElseThrow();

        myPassword = UUID.randomUUID().toString();
        me = createUser(myPassword);
        other = createUser(UUID.randomUUID().toString());
    }

    @Test
    void 로그인하지_않으면_401() throws Exception {
        mvc.perform(get("/api/me/notifications"))
            .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/me/notifications/stream"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void 내_알림만_최신순으로_보이고_안읽은_수가_함께_온다() throws Exception {
        Notification older = save(me, 21, "첫 번째 좋아요");
        older.markAsRead();
        Notification newer = save(me, 22, "두 번째 좋아요");
        save(other, 23, "다른 회원의 알림");
        entityManager.flush();

        mvc.perform(get("/api/me/notifications").session(login()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(2))
            .andExpect(jsonPath("$.unreadCount").value(1))
            .andExpect(jsonPath("$.size").value(20))
            .andExpect(jsonPath("$.items[0].notificationId").value(newer.getId()))
            .andExpect(jsonPath("$.items[0].type").value("LIKE"))
            .andExpect(jsonPath("$.items[0].sourceType").value("POST"))
            .andExpect(jsonPath("$.items[0].sourceId").value(22))
            .andExpect(jsonPath("$.items[0].isRead").value(false))
            .andExpect(jsonPath("$.items[1].isRead").value(true));
    }

    @Test
    void 보낸_회원의_프로필_사진이_함께_온다() throws Exception {
        other.changeProfileImage("/uploads/profiles/sender.png");
        notificationRepository.save(new Notification(me, other, likeType, 21, "좋아요"));
        entityManager.flush();
        entityManager.clear();
        MockHttpSession session = login();

        for (String category : new String[]{"", "ACTIVITY"}) {
            mvc.perform(get("/api/me/notifications").param("category", category).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].senderProfileImageUrl").value("/uploads/profiles/sender.png"));
        }
    }

    @Test
    void unreadOnly면_안읽은_알림만_보인다() throws Exception {
        save(me, 21, "읽은 알림").markAsRead();
        Notification unread = save(me, 22, "안 읽은 알림");
        entityManager.flush();

        mvc.perform(get("/api/me/notifications").param("unreadOnly", "true").session(login()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.items[0].notificationId").value(unread.getId()));
    }

    @Test
    void size만큼_나눠서_보여준다() throws Exception {
        save(me, 21, "좋아요 1");
        save(me, 22, "좋아요 2");
        save(me, 23, "좋아요 3");
        entityManager.flush();

        mvc.perform(get("/api/me/notifications").param("page", "1").param("size", "2").session(login()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.page").value(1))
            .andExpect(jsonPath("$.size").value(2))
            .andExpect(jsonPath("$.totalElements").value(3))
            .andExpect(jsonPath("$.totalPages").value(2))
            .andExpect(jsonPath("$.items.length()").value(1));
    }

    @Test
    void page나_size가_범위를_벗어나면_400() throws Exception {
        MockHttpSession session = login();

        mvc.perform(get("/api/me/notifications").param("size", "0").session(session))
            .andExpect(status().isBadRequest());
        mvc.perform(get("/api/me/notifications").param("size", "101").session(session))
            .andExpect(status().isBadRequest());
        mvc.perform(get("/api/me/notifications").param("page", "-1").session(session))
            .andExpect(status().isBadRequest());
    }

    @Test
    void 알림을_읽음_처리하면_안읽은_수가_줄어든다() throws Exception {
        Notification notification = save(me, 21, "좋아요");
        entityManager.flush();

        mvc.perform(patch("/api/me/notifications/{id}/read", notification.getId())
                .session(login()).with(csrf()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.notificationId").value(notification.getId()))
            .andExpect(jsonPath("$.isRead").value(true));

        assertThat(notificationRepository.countByReceiverIdAndReadFalse(me.getId())).isZero();
    }

    @Test
    void 다른_회원의_알림은_404() throws Exception {
        Notification othersNotification = save(other, 21, "다른 회원의 알림");
        entityManager.flush();

        mvc.perform(patch("/api/me/notifications/{id}/read", othersNotification.getId())
                .session(login()).with(csrf()))
            .andExpect(status().isNotFound());
    }

    @Test
    void 모두_읽음_후_안읽은_수는_0() throws Exception {
        save(me, 21, "좋아요 1");
        save(me, 22, "좋아요 2");
        save(other, 23, "다른 회원의 알림");
        entityManager.flush();

        mvc.perform(patch("/api/me/notifications/read-all").session(login()).with(csrf()))
            .andExpect(status().isNoContent());

        assertThat(notificationRepository.countByReceiverIdAndReadFalse(me.getId())).isZero();
        assertThat(notificationRepository.countByReceiverIdAndReadFalse(other.getId())).isEqualTo(1);
    }

    private Notification save(User receiver, Integer sourceId, String content) {
        return notificationRepository.save(new Notification(receiver, null, likeType, sourceId, content));
    }

    private User createUser(String password) {
        String loginId = "nt" + UUID.randomUUID().toString().substring(0, 8);
        User user = new User(loginId, passwordEncoder.encode(password),
            loginId + "@example.com", loginId, SignupType.NORMAL);
        entityManager.persist(user);
        return user;
    }

    // 실제 로그인 폼으로 로그인해서 세션을 받아 온다
    private MockHttpSession login() throws Exception {
        var result = mvc.perform(post("/auth/login").with(csrf())
                .param("loginId", me.getLoginId()).param("password", myPassword))
            .andReturn();
        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        assertThat(session).isNotNull();
        return session;
    }
}
