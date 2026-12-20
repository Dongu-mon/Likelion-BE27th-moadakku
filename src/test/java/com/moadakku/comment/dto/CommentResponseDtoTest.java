package com.moadakku.comment.dto;

import com.moadakku.comment.entity.Comment;
import com.moadakku.post.entity.Post;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CommentResponseDtoTest {

    @Test
    void 댓글_응답에는_작성자와_대댓글_개수가_들어간다() {
        // 준비
        Comment comment = new Comment(new Post(), "예뻐요!");
        setSavedInfo(comment, 8, "2026-12-18T10:00:00");
        CommentAuthorResponseDto author = new CommentAuthorResponseDto(12, "소담");

        // 실행
        CommentResponseDto response = CommentResponseDto.from(comment, author, 3);

        // 확인
        assertEquals(8, response.getCommentId());
        assertEquals("소담", response.getAuthor().getNickname());
        assertEquals(3, response.getReplyCount());

        checkJson(response, """
            {
                "commentId": 8,
                "author": {"memberId": 12, "nickname": "소담"},
                "content": "예뻐요!",
                "createdAt": "2026-12-18T10:00:00",
                "replyCount": 3
            }
            """);
    }

    @Test
    void 대댓글_응답에는_대댓글_번호와_부모_번호가_따로_들어간다() {
        // 준비: 8번 댓글에 9번 대댓글이 달렸다.
        Comment parent = new Comment(new Post(), "예뻐요!");
        setSavedInfo(parent, 8, "2026-12-18T10:00:00");
        Comment reply = parent.reply("감사합니다!");
        setSavedInfo(reply, 9, "2026-12-18T10:05:00");
        CommentAuthorResponseDto author = new CommentAuthorResponseDto(12, "소담");

        // 실행
        ReplyResponseDto response = ReplyResponseDto.from(reply, author);

        // 확인
        assertEquals(9, response.getReplyId());
        assertEquals(8, response.getParentId());
        assertEquals("감사합니다!", response.getContent());

        checkJson(response, """
            {
                "replyId": 9,
                "parentId": 8,
                "author": {"memberId": 12, "nickname": "소담"},
                "content": "감사합니다!",
                "createdAt": "2026-12-18T10:05:00"
            }
            """);
    }

    // 실제 DB에 저장하지 않으므로 자동으로 생기는 번호와 작성 시간을 직접 넣는다.
    private void setSavedInfo(Comment comment, int id, String time) {
        ReflectionTestUtils.setField(comment, "id", id);
        ReflectionTestUtils.setField(comment, "createdAt", LocalDateTime.parse(time));
    }

    // JSON의 공백과 필드 순서는 무시하고 이름과 값이 맞는지 비교한다.
    private void checkJson(Object response, String expected) {
        JsonMapper mapper = JsonMapper.builder().build();
        String actual = mapper.writeValueAsString(response);
        assertEquals(mapper.readTree(expected), mapper.readTree(actual));
    }
}
