package com.moadakku.notification.entity;

import com.moadakku.common.entity.BaseEntity;
import com.moadakku.user.entity.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 회원이 받은 알림. 이동할 주소는 저장하지 않고 유형의 sourceType과 sourceId로 만든다.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "notification")
public class Notification extends BaseEntity {

    public static final int CONTENT_MAX_LENGTH = 255;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "receiver_id", nullable = false)
    private User receiver;

    // 구독·결제·주간 추천 같은 시스템 알림은 발신자가 없다.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sender_id")
    private User sender;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "notification_type_id", nullable = false)
    private NotificationType notificationType;

    // 발생지 ID. 종류는 notificationType.sourceType을 따른다(댓글 알림은 댓글 ID).
    @Column(name = "source_id")
    private Integer sourceId;

    @Column(name = "content", nullable = false, length = CONTENT_MAX_LENGTH)
    private String content;

    @Column(name = "is_read", nullable = false)
    private boolean read = false;

    public Notification(User receiver, User sender, NotificationType notificationType,
                        Integer sourceId, String content) {
        this.receiver = receiver;
        this.sender = sender;
        this.notificationType = notificationType;
        this.sourceId = sourceId;
        this.content = content;
    }

    public void markAsRead() {
        this.read = true;
    }

    public boolean isUnread() {
        return !read;
    }
}
