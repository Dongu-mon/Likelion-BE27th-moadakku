package com.moadakku.notification.event;

import com.moadakku.comment.dto.CommentCreateRequestDto;
import com.moadakku.comment.entity.Comment;
import com.moadakku.comment.service.CommentService;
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
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * 커밋 뒤에 실행되는 리스너를 확인하므로 @Transactional 롤백을 쓰지 않는다.
 * 로컬 MySQL에 실제로 저장하고, 만든 데이터는 끝나면 지운다.
 */
@SpringBootTest
class ActivityNotificationIntegrationTest {

    @Autowired @Qualifier("notificationExecutor") private ThreadPoolTaskExecutor notificationExecutor;
    @Autowired private CommentService commentService;
    @Autowired private PostService postService;
    @Autowired private EntityManager entityManager;
    @Autowired private TransactionTemplate transaction;
    @Autowired private JdbcTemplate jdbc;

    private User author;
    private User reader;
    private Post post;
    private final List<String> insertedTypes = new ArrayList<>();

    @BeforeEach
    void setUp() {
        // 로컬 DB에 알림 유형이 없을 때만 넣고, 넣은 것만 끝나고 지운다
        insertType("COMMENT", "댓글", "COMMENT");
        insertType("REPLY", "대댓글", "COMMENT");
        insertType("LIKE", "좋아요", "POST");
        transaction.executeWithoutResult(status -> {
            author = createUser();
            reader = createUser();
            post = new Post(author, "활동 알림 테스트", PostStatus.ACTIVE);
            entityManager.persist(post);
        });
    }

    @AfterEach
    void cleanUp() {
        if (post != null && post.getId() != null) {
            jdbc.update("DELETE FROM notification WHERE receiver_id IN (?, ?)", author.getId(), reader.getId());
            jdbc.update("DELETE FROM post_like WHERE post_id = ?", post.getId());
            // 답글이 원댓글을 참조하므로 답글부터 지운다
            jdbc.update("DELETE FROM comment WHERE post_id = ? AND parent_id IS NOT NULL", post.getId());
            jdbc.update("DELETE FROM comment WHERE post_id = ?", post.getId());
            jdbc.update("DELETE FROM post WHERE id = ?", post.getId());
            jdbc.update("DELETE FROM user WHERE id IN (?, ?)", author.getId(), reader.getId());
        }
        for (String code : insertedTypes) {
            jdbc.update("DELETE FROM notification_type WHERE code = ?", code);
        }
    }

    @Test
    void 댓글을_달면_작품_작성자에게_알림이_저장된다() {
        Comment comment = commentService.createComment(post.getId(), request(), reader.getId());
        waitForNotifications();

        assertNotification(author, reader, "COMMENT", comment.getId(), "님이 회원님의 작품에 댓글을 남겼어요.");
    }

    @Test
    void 내_작품에_내가_댓글을_달면_알림이_없다() {
        commentService.createComment(post.getId(), request(), author.getId());
        waitForNotifications();

        assertThat(countNotifications()).isZero();
    }

    @Test
    void 댓글이_롤백되면_알림도_없다() {
        transaction.executeWithoutResult(status -> {
            commentService.createComment(post.getId(), request(), reader.getId());
            status.setRollbackOnly();
        });

        assertThat(countNotifications()).isZero();
    }

    @Test
    void 답글을_달면_원댓글_작성자에게만_알림이_저장된다() {
        // reader의 댓글에 작품 작성자가 답글을 단다
        Comment parent = commentService.createComment(post.getId(), request(), reader.getId());
        waitForNotifications();
        jdbc.update("DELETE FROM notification WHERE receiver_id = ?", author.getId());

        Comment reply = commentService.createReply(parent.getId(), request(), author.getId());
        waitForNotifications();

        assertNotification(reader, author, "REPLY", reply.getId(), "님이 회원님의 댓글에 답글을 남겼어요.");
        assertThat(countNotifications()).isZero();
    }

    @Test
    void 내_댓글에_내가_답글을_달면_알림이_없다() {
        Comment parent = commentService.createComment(post.getId(), request(), author.getId());

        commentService.createReply(parent.getId(), request(), author.getId());
        waitForNotifications();

        assertThat(countNotifications()).isZero();
    }

    @Test
    void 좋아요를_두_번_눌러도_알림은_한_번만_저장된다() {
        postService.like(post.getId(), reader.getId());
        postService.like(post.getId(), reader.getId());
        waitForNotifications();

        assertNotification(author, reader, "LIKE", post.getId(), "님이 회원님의 작품을 좋아해요.");
    }

    @Test
    void 내_작품에_내가_좋아요를_누르면_알림이_없다() {
        postService.like(post.getId(), author.getId());
        waitForNotifications();

        assertThat(countNotifications()).isZero();
    }

    // 받은 알림이 딱 한 건이고 내용이 맞는지 확인한다. 0건이거나 2건 이상이면 queryForMap이 실패한다
    private void assertNotification(User receiver, User sender, String code, Integer sourceId, String message) {
        Map<String, Object> row = jdbc.queryForMap("""
            SELECT n.sender_id, n.source_id, n.content, t.code
            FROM notification n JOIN notification_type t ON t.id = n.notification_type_id
            WHERE n.receiver_id = ?
            """, receiver.getId());
        assertThat(row.get("sender_id")).isEqualTo(sender.getId());
        assertThat(row.get("source_id")).isEqualTo(sourceId);
        assertThat(row.get("code")).isEqualTo(code);
        assertThat(row.get("content")).isEqualTo(sender.getNickname() + message);
    }

    private Integer countNotifications() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM notification WHERE receiver_id = ?",
            Integer.class, author.getId());
    }

    private void insertType(String code, String displayName, String sourceType) {
        int inserted = jdbc.update("INSERT IGNORE INTO notification_type (code, display_name, source_type) "
            + "VALUES (?, ?, ?)", code, displayName, sourceType);
        if (inserted == 1) {
            insertedTypes.add(code);
        }
    }

    private CommentCreateRequestDto request() {
        CommentCreateRequestDto dto = new CommentCreateRequestDto();
        ReflectionTestUtils.setField(dto, "content", "예뻐요!");
        return dto;
    }

    private User createUser() {
        String loginId = "cn" + UUID.randomUUID().toString().substring(0, 8);
        User user = new User(loginId, "hash", loginId + "@example.com", loginId, SignupType.NORMAL);
        entityManager.persist(user);
        return user;
    }
    // 알림은 따로 만든 스레드에서 저장되므로, 그 스레드의 일이 다 끝날 때까지 기다린 뒤 확인한다
    private void waitForNotifications() {
        await().atMost(Duration.ofSeconds(5)).until(() ->
            notificationExecutor.getActiveCount() == 0
                && notificationExecutor.getThreadPoolExecutor().getQueue().isEmpty());
    }
}
