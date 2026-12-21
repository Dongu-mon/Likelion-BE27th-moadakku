package com.moadakku.user.entity;

import com.moadakku.common.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "kakao_link_account")
public class KakaoLinkAccount extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "social_user_id", nullable = false,
            length = 50, unique = true)
    private String socialUserId;

    @Column(name = "is_linked", nullable = false)
    private boolean linked = true;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    public KakaoLinkAccount(String socialUserId, User user) {
        this.socialUserId = socialUserId;
        this.user = user;
        this.linked = true;
    }

    // 기존 연결 정보 재사용
    public void relink() {
        this.linked = true;
    }

    // 연결 정보는 삭제하지 않고 상태만 변경
    public void unlink() {
        this.linked = false;
    }
}