package com.moadakku.user.entity;

import com.moadakku.common.entity.BaseEntity;
import com.moadakku.user.enums.Role;
import com.moadakku.user.enums.SignupType;
import com.moadakku.user.enums.UserStatus;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter //Lombok을 활용한 Getter 생성
@NoArgsConstructor(access = AccessLevel.PROTECTED) //JPA에서 사용할 기본 생성자 생성
@Entity //JPA가 관리하는 Entity로 지정
@Table(name = "user") //실제 DB의 user 테이블과 연결
public class User extends BaseEntity { // 생성일·수정일 자동 관리 기능 상속

    @Id //기본키 지정
    @GeneratedValue(strategy = GenerationType.IDENTITY) //MySQL AUTO_INCREMENT 사용
    private Integer id;

    @Column(name = "login_id", length = 20, unique = true) //	SQL 컬럼명, 길이, NULL 및 중복 제약 매핑
    private String loginId;

    @Column(name = "password_hash", length = 60)
    private String passwordHash;

    @Column(nullable = false, length = 100, unique = true)
    private String email;

    @Column(nullable = false, length = 20, unique = true)
    private String nickname;

    public User(String loginId, String passwordHash, String nickname, String email) {
        this.loginId = loginId;
        this.passwordHash = passwordHash;
        this.nickname = nickname;
        this.email = email;
    }

    @Column(name = "profile_image_url", length = 255)
    private String profileImageUrl;

    @Column(length = 200)
    private String bio;

    @Enumerated(EnumType.STRING) //	Enum 값을 문자열로 저장
    @Column(name = "signup_type", nullable = false, length = 20)
    private SignupType signupType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role = Role.USER;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserStatus status = UserStatus.ACTIVE;

    public User(String loginId, String passwordHash,
                String email, String nickname,
                SignupType signupType) {
        this.loginId = loginId;
        this.passwordHash = passwordHash;
        this.email = email;
        this.nickname = nickname;
        this.signupType = signupType;
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    // 비밀번호 재설정
    public void changePassword(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    // 프로필 수정
    public void updateProfile(String nickname, String bio) {
        this.nickname = nickname;
        this.bio = bio;
    }

    // 프로필 사진 변경
    public void changeProfileImage(String profileImageUrl) {
        this.profileImageUrl = profileImageUrl;
    }

    // 회원 탈퇴 처리
    public void withdraw() {
        this.status = UserStatus.WITHDRAWN;
    }

    // 관리자: 회원 정지
    public void suspend() {
        this.status = UserStatus.SUSPENDED;
    }

    // 관리자: 정지 해제
    public void activate() {
        this.status = UserStatus.ACTIVE;
    }

}
