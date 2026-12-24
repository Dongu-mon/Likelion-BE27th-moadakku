package com.moadakku.chat.entity;

import com.moadakku.common.entity.BaseEntity;
import com.moadakku.user.entity.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 1:1 채팅방
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "chat")
public class Chat extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "last_msg", length = 500)
    private String lastMsg;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_1_id", nullable = false)
    private User user1;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_2_id", nullable = false)
    private User user2;

    // ID가 작은 회원을 항상 user1에 둔다
    public Chat(User userA, User userB) {
        boolean ordered = userA.getId() < userB.getId();
        this.user1 = ordered ? userA : userB;
        this.user2 = ordered ? userB : userA;
    }

    // 나 말고 상대 회원
    public User getOtherMember(Integer userId) {
        return user1.getId().equals(userId) ? user2 : user1;
    }

    // 이 방에 참여한 회원인지
    public boolean hasMember(Integer userId) {
        return user1.getId().equals(userId) || user2.getId().equals(userId);
    }


}
