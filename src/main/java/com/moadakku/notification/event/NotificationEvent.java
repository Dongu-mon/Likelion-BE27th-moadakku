package com.moadakku.notification.event;

import com.moadakku.comment.entity.Comment;
import com.moadakku.notification.enums.NotificationTypeCode;
import com.moadakku.post.entity.PostLike;
import com.moadakku.user.entity.User;

// 알림 생성에 필요한 데이터 전달
public record NotificationEvent(
    Integer receiverId,
    Integer senderId,
    NotificationTypeCode code,
    Integer sourceId,
    String content
) {
    // 댓글 알림. 받는 사람은 작품 작성자, 발생지는 댓글이다
    public static NotificationEvent comment(Comment comment) {
        User sender = comment.getUser();
        return new NotificationEvent(
            comment.getPost().getUser().getId(),
            sender.getId(),
            NotificationTypeCode.COMMENT,
            comment.getId(),
            sender.getNickname() + "님이 회원님의 작품에 댓글을 남겼어요."
        );
    }

    // 답글 알림. 받는 사람은 원댓글 작성자, 발생지는 답글이다
    public static NotificationEvent reply(Comment reply) {
        User sender = reply.getUser();
        return new NotificationEvent(
            reply.getParent().getUser().getId(),
            sender.getId(),
            NotificationTypeCode.REPLY,
            reply.getId(),
            sender.getNickname() + "님이 회원님의 댓글에 답글을 남겼어요."
        );
    }

    // 좋아요 알림. 받는 사람은 작품 작성자, 발생지는 작품이다
    public static NotificationEvent like(PostLike postLike) {
        User sender = postLike.getUser();
        return new NotificationEvent(
            postLike.getPost().getUser().getId(),
            sender.getId(),
            NotificationTypeCode.LIKE,
            postLike.getPost().getId(),
            sender.getNickname() + "님이 회원님의 작품을 좋아해요."
        );
    }
}
