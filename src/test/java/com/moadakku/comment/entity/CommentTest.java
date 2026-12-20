package com.moadakku.comment.entity;

import com.moadakku.comment.enums.CommentStatus;
import com.moadakku.post.entity.Post;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CommentTest {

    @Test
    void 일반댓글은_부모없이_ACTIVE로_생성된다() {
        // 준비
        Post post = new Post();

        // 실행
        Comment comment = new Comment(post, "예뻐요!");

        // 확인
        assertEquals("예뻐요!", comment.getContent());
        assertEquals(CommentStatus.ACTIVE, comment.getStatus());
        assertSame(post, comment.getPost());
        assertNull(comment.getParent());
    }

    @Test
    void 댓글을_수정하면_내용이_바뀐다() {
        // 준비
        Comment comment = new Comment(new Post(), "수정 전");

        // 실행
        comment.edit("수정 후");

        // 확인
        assertEquals("수정 후", comment.getContent());
    }

    @Test
    void 댓글을_삭제하면_상태가_DELETED로_바뀐다() {
        // 준비
        Comment comment = new Comment(new Post(), "댓글");

        // 실행
        comment.delete();

        // 확인
        assertEquals(CommentStatus.DELETED, comment.getStatus());
    }

    @Test
    void 대댓글은_원댓글과_같은_게시글에_달린다() {
        // 준비
        Post post = new Post();
        Comment parent = new Comment(post, "예뻐요!");

        // 실행
        Comment reply = parent.reply("감사합니다!");

        // 확인
        assertSame(parent, reply.getParent());
        assertSame(post, reply.getPost());
        assertEquals("감사합니다!", reply.getContent());
        assertEquals(CommentStatus.ACTIVE, reply.getStatus());

        // 원댓글은 그대로 남아 있어야 한다.
        assertEquals("예뻐요!", parent.getContent());
        assertNull(parent.getParent());
    }

    @Test
    void 대댓글에는_다시_답글을_달_수_없다() {
        // 준비
        Comment parent = new Comment(new Post(), "댓글");
        Comment reply = parent.reply("대댓글");

        // 실행 및 확인: 답글을 한 번 더 달면 예외가 발생해야 한다.
        assertThrows(IllegalStateException.class, () -> reply.reply("대대댓글"));
    }
}
