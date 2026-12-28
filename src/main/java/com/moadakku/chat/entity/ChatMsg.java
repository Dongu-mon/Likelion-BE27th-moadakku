package com.moadakku.chat.entity;

import com.moadakku.chat.enums.ChatMsgStatus;
import com.moadakku.common.entity.BaseEntity;
import com.moadakku.user.entity.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 채팅 메시지
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "chat_msg")
public class ChatMsg extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    // TODO 1. content: 필수, 최대 500자
    @Column(nullable=false, length = 500)
    private String content;

    @Column(name = "is_read", nullable = false)
    private boolean read = false;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ChatMsgStatus status = ChatMsgStatus.ACTIVE;

    // TODO 2. chat: 이 메시지가 속한 방 (컬럼 chat_id)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "chat_id", nullable = false)
    private Chat chat;

    // TODO 3. sender: 보낸 회원 (컬럼 sender_id)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name="sender_id", nullable = false)
    private User sender;

    // TODO 4. 생성자: chat, sender, content를 받아서 저장
    public ChatMsg(Chat chat, User sender, String content) {
        this.chat = chat;
        this.sender = sender;
        this.content = content;
    }

    public void hide() {
        this.status = ChatMsgStatus.HIDDEN;
    }

    public void delete() {
        this.status = ChatMsgStatus.DELETED;
    }
}
