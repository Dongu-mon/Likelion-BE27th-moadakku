package com.moadakku.comment.repository;

import com.moadakku.comment.entity.Comment;
import com.moadakku.comment.enums.CommentStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// MySQL 대신 메모리에서만 동작하는 H2에 테스트용 테이블을 만든다.
@DataJpaTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:comment_repository;MODE=MySQL;NON_KEYWORDS=COMMENT,USER",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
// 각 테스트 전에 같은 게시글과 댓글을 넣는다.
@Sql("/comment/repository-data.sql")
class CommentRepositoryTest {

    @Autowired
    private CommentRepository repository;

    @Test
    void 게시글의_공개된_일반댓글만_작성순으로_조회한다() {
        // 준비: 1번 게시글의 일반 댓글 중 공개된 댓글은 12, 13, 11번이다.
        int postId = 1;
        PageRequest firstPage = PageRequest.of(0, 2);

        // 실행
        Page<Comment> result = repository.findAllByPost_IdAndParentIsNullAndStatusOrderByCreatedAtAscIdAsc(
            postId, CommentStatus.ACTIVE, firstPage
        );

        // 확인: 같은 시각에 쓴 12번과 13번은 번호가 작은 순서로 나온다.
        assertEquals(3, result.getTotalElements());
        assertEquals(2, result.getTotalPages());
        assertEquals(2, result.getContent().size());
        assertEquals(12, result.getContent().get(0).getId());
        assertEquals(13, result.getContent().get(1).getId());
    }

    @Test
    void 대댓글_세_개를_두_개씩_나눠서_조회한다() {
        // 준비: 페이지 번호는 0부터 시작한다.
        int parentId = 12;
        PageRequest firstPage = PageRequest.of(0, 2);
        PageRequest secondPage = PageRequest.of(1, 2);

        // 실행
        Page<Comment> first = repository.findAllByParent_IdAndStatusOrderByCreatedAtAscIdAsc(
            parentId, CommentStatus.ACTIVE, firstPage
        );
        Page<Comment> second = repository.findAllByParent_IdAndStatusOrderByCreatedAtAscIdAsc(
            parentId, CommentStatus.ACTIVE, secondPage
        );

        // 확인: 첫 페이지에는 2개, 두 번째 페이지에는 1개가 나온다.
        assertEquals(3, first.getTotalElements());
        assertEquals(2, first.getContent().size());
        assertEquals(22, first.getContent().get(0).getId());
        assertEquals(21, first.getContent().get(1).getId());
        assertEquals(1, second.getContent().size());
        assertEquals(23, second.getContent().get(0).getId());
        assertFalse(second.hasNext());
    }

    @Test
    void 부모댓글과_상태가_일치하는_대댓글만_센다() {
        // 준비
        int parentId = 12;
        int otherParentId = 13;

        // 실행
        int active = repository.countByParent_IdAndStatus(parentId, CommentStatus.ACTIVE);
        int hidden = repository.countByParent_IdAndStatus(parentId, CommentStatus.HIDDEN);
        int other = repository.countByParent_IdAndStatus(otherParentId, CommentStatus.ACTIVE);

        // 확인
        assertEquals(3, active);
        assertEquals(1, hidden);
        assertEquals(1, other);
    }

    @Test
    void 대댓글이_없으면_목록은_비어있고_개수는_0이다() {
        // 준비: 11번 댓글에는 답글이 없다.
        int parentId = 11;

        // 실행
        Page<Comment> replies = repository.findAllByParent_IdAndStatusOrderByCreatedAtAscIdAsc(
            parentId, CommentStatus.ACTIVE, PageRequest.of(0, 20)
        );
        int count = repository.countByParent_IdAndStatus(parentId, CommentStatus.ACTIVE);

        // 확인
        assertTrue(replies.getContent().isEmpty());
        assertEquals(0, replies.getTotalElements());
        assertEquals(0, count);
    }
}
