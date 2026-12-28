package com.moadakku.notification.event;

import com.moadakku.chat.entity.ChatMsg;
import com.moadakku.comment.entity.Comment;
import com.moadakku.notification.enums.NotificationTypeCode;
import com.moadakku.post.entity.PostLike;
import com.moadakku.sns.entity.Follow;
import com.moadakku.user.entity.User;
import com.moadakku.subscription.entity.Subscription;
import com.moadakku.subscription.entity.Subscription;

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

    // 팔로우 알림
    public static NotificationEvent follow(Follow follow) {
        User sender = follow.getFollower();
        return new NotificationEvent(
            follow.getFollowing().getId(),
            sender.getId(),
            NotificationTypeCode.FOLLOW,
            sender.getId(),
            sender.getNickname() + "님이 회원님을 팔로우해요."
        );
    }

    // 채팅 알림
    public static NotificationEvent chat(ChatMsg message) {
        User sender = message.getSender();
        return new NotificationEvent(
            message.getChat().getOtherMember(sender.getId()).getId(),
            sender.getId(),
            NotificationTypeCode.CHAT,
            message.getChat().getId(),
            sender.getNickname() + "님이 메시지를 보냈어요."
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
    // 구독 시작 알림. 시스템 알림이라 보낸 사람과 발생지가 없다
    public static NotificationEvent subscribe(Subscription subscription) {
        return new NotificationEvent(
            subscription.getUser().getId(),
            null,
            NotificationTypeCode.SUBSCRIBE,
            null,
            "모꾸 플러스 구독이 시작됐어요."
        );
    }

    // 구독 만료 알림
    public static NotificationEvent subscriptionExpire(Subscription subscription) {
        return new NotificationEvent(
            subscription.getUser().getId(),
            null,
            NotificationTypeCode.SUBSCRIPTION_EXPIRE,
            null,
            "모꾸 플러스 구독이 만료됐어요."
        );
    }




}
