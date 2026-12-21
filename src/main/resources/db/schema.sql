-- =====================================================================
-- 모아다꾸(MOKKU) 물리 스키마  schema.sql
-- 기준: ERDCloud "모아다꾸 ERD" (2026-12-18, 38개 테이블)
-- 환경: MySQL 8.0.16 이상 (CHECK 제약 동작), InnoDB, utf8mb4 / utf8mb4_0900_ai_ci
-- 규칙
--   * PK: id INT AUTO_INCREMENT / FK: 참조테이블_id INT
--   * created_at, updated_at: DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
--     (updated_at은 ON UPDATE CURRENT_TIMESTAMP)
--   * Enum 값은 VARCHAR + CHECK (MySQL ENUM 타입 사용 안 함)
--   * 이름 규칙: fk_자식_부모(같은 부모가 둘이면 컬럼명), uk_테이블_컬럼, idx_테이블_컬럼, ck_테이블_컬럼
--     (MySQL의 PK 이름은 항상 PRIMARY로 고정되어 pk_ 이름은 붙이지 않음)
--   * ON DELETE: 기본값 RESTRICT(실수로 부모를 지우면 거부됨). 회원·게시글·댓글·문구함은 소프트 딜리트
--     CASCADE는 정상 흐름에서 실제로 지워지는 부모의 상세에만 사용:
--     post_image→image_color·image_theme, product→product_color·product_theme,
--     reco_combination→reco_combination_product, usage_record→usage_record_product
-- 주의: 맨 앞의 DROP TABLE 때문에 실행하면 기존 데이터가 모두 지워짐. 운영 DB에서 실행 금지
-- =====================================================================

CREATE DATABASE IF NOT EXISTS moadakku
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_0900_ai_ci;
USE moadakku;

SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS payment_history;
DROP TABLE IF EXISTS payment;
DROP TABLE IF EXISTS subscription_history;
DROP TABLE IF EXISTS subscription;
DROP TABLE IF EXISTS payment_method;
DROP TABLE IF EXISTS usage_record_product;
DROP TABLE IF EXISTS usage_record;
DROP TABLE IF EXISTS reco_combination_product;
DROP TABLE IF EXISTS reco_combination;
DROP TABLE IF EXISTS reco_session;
DROP TABLE IF EXISTS user_product;
DROP TABLE IF EXISTS product_theme;
DROP TABLE IF EXISTS product_color;
DROP TABLE IF EXISTS report;
DROP TABLE IF EXISTS notification;
DROP TABLE IF EXISTS chat_msg;
DROP TABLE IF EXISTS chat;
DROP TABLE IF EXISTS post_scrap;
DROP TABLE IF EXISTS post_like;
DROP TABLE IF EXISTS comment;
DROP TABLE IF EXISTS image_theme;
DROP TABLE IF EXISTS image_color;
DROP TABLE IF EXISTS post_image;
DROP TABLE IF EXISTS post;
DROP TABLE IF EXISTS block;
DROP TABLE IF EXISTS follow;
DROP TABLE IF EXISTS notification_setting;
DROP TABLE IF EXISTS sleep_setting;
DROP TABLE IF EXISTS user_preference;
DROP TABLE IF EXISTS kakao_link_account;
DROP TABLE IF EXISTS scheduler_log;
DROP TABLE IF EXISTS email_verification;
DROP TABLE IF EXISTS product;
DROP TABLE IF EXISTS notification_type;
DROP TABLE IF EXISTS theme;
DROP TABLE IF EXISTS color;
DROP TABLE IF EXISTS persistent_login_token;
DROP TABLE IF EXISTS remember_me_token; -- 이전 버전의 테이블도 초기화
DROP TABLE IF EXISTS user;
SET FOREIGN_KEY_CHECKS = 1;


-- =====================================================================
-- 1. 회원
-- =====================================================================

CREATE TABLE user (
    id                INT          NOT NULL AUTO_INCREMENT COMMENT '회원 ID',
    login_id          VARCHAR(20)  NULL     COMMENT '로그인 아이디. 영소문자·숫자 4~20자, 카카오 가입은 NULL',
    password_hash     VARCHAR(60)  NULL     COMMENT '비밀번호 BCrypt 해시. 카카오 가입은 NULL',
    email             VARCHAR(100) NOT NULL COMMENT '이메일',
    nickname          VARCHAR(20)  NOT NULL COMMENT '닉네임. 2~20자',
    profile_image_url VARCHAR(255) NULL     COMMENT '프로필 이미지 경로',
    bio               VARCHAR(200) NULL     COMMENT '자기소개',
    signup_type       VARCHAR(20)  NOT NULL DEFAULT 'NORMAL' COMMENT '가입 방식: NORMAL / KAKAO',
    role              VARCHAR(20)  NOT NULL DEFAULT 'USER'   COMMENT '권한: USER / ADMIN',
    status            VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT '상태: ACTIVE / SUSPENDED / WITHDRAWN',
    created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '가입 일시',
    updated_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT uk_user_login_id UNIQUE (login_id),
    CONSTRAINT uk_user_email    UNIQUE (email),
    CONSTRAINT uk_user_nickname UNIQUE (nickname),
    CONSTRAINT ck_user_login_id    CHECK (login_id IS NULL OR REGEXP_LIKE(login_id, '^[a-z0-9]{4,20}$', 'c')),
    CONSTRAINT ck_user_email       CHECK (email LIKE '%_@_%._%'),
    CONSTRAINT ck_user_nickname    CHECK (CHAR_LENGTH(TRIM(nickname)) BETWEEN 2 AND 20),
    CONSTRAINT ck_user_signup_type CHECK (signup_type IN ('NORMAL', 'KAKAO')),
    CONSTRAINT ck_user_normal_auth CHECK (signup_type <> 'NORMAL' OR (login_id IS NOT NULL AND password_hash IS NOT NULL)),
    CONSTRAINT ck_user_role        CHECK (role IN ('USER', 'ADMIN')),
    CONSTRAINT ck_user_status      CHECK (status IN ('ACTIVE', 'SUSPENDED', 'WITHDRAWN')),
    INDEX idx_user_status_created (status, created_at)
) ENGINE = InnoDB COMMENT = '회원';

CREATE TABLE persistent_login_token (
    id         INT          NOT NULL AUTO_INCREMENT COMMENT '자동 로그인 토큰 ID',
    user_id    INT          NOT NULL COMMENT '회원 ID',
    token_hash VARCHAR(64)  NOT NULL COMMENT '영속 토큰 SHA-256 해시',
    expires_at DATETIME     NOT NULL COMMENT '발급 시각 기준 최대 14일 만료',
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 일시',
    updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT uk_persistent_login_token_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_persistent_login_token_user FOREIGN KEY (user_id) REFERENCES user (id),
    INDEX idx_persistent_login_token_user_expires (user_id, expires_at)
) ENGINE = InnoDB COMMENT = '자동 로그인 영속 토큰';

CREATE TABLE email_verification (
    id            INT          NOT NULL AUTO_INCREMENT COMMENT '이메일 인증 ID',
    email         VARCHAR(100) NOT NULL COMMENT '인증 대상 이메일',
    code_hash     VARCHAR(60)  NOT NULL COMMENT '인증코드 BCrypt 해시',
    expires_at    DATETIME     NOT NULL COMMENT '인증 만료 일시(요청 + 5분)',
    verified_at   DATETIME     NULL     COMMENT '인증 완료 일시',
    used_at       DATETIME     NULL     COMMENT '인증 사용 일시',
    purpose       VARCHAR(20)  NOT NULL COMMENT '인증 목적: SIGNUP / FIND_ID / RESET_PASSWORD',
    attempt_count INT          NOT NULL DEFAULT 0 COMMENT '인증 시도 횟수(5회 초과 시 무효)',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 일시',
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT ck_email_verification_purpose CHECK (purpose IN ('SIGNUP', 'FIND_ID', 'RESET_PASSWORD')),
    CONSTRAINT ck_email_verification_attempt CHECK (attempt_count BETWEEN 0 AND 5),
    INDEX idx_email_verification_lookup (email, purpose, created_at)
) ENGINE = InnoDB COMMENT = '이메일 인증';

CREATE TABLE kakao_link_account (
    id             INT         NOT NULL AUTO_INCREMENT COMMENT '카카오 연동 계정 ID',
    social_user_id VARCHAR(50) NOT NULL COMMENT '카카오 회원번호',
    is_linked      TINYINT(1)  NOT NULL DEFAULT 1 COMMENT '연동 여부: 1 연결 / 0 해제(소프트 딜리트, 재연결 시 기존 행 재사용)',
    user_id        INT         NOT NULL COMMENT '회원 ID',
    created_at     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 일시',
    updated_at     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT uk_kakao_link_account_social_user_id UNIQUE (social_user_id),
    CONSTRAINT uk_kakao_link_account_user_id        UNIQUE (user_id),
    CONSTRAINT ck_kakao_link_account_is_linked      CHECK (is_linked IN (0, 1)),
    CONSTRAINT fk_kakao_link_account_user FOREIGN KEY (user_id) REFERENCES user (id)
) ENGINE = InnoDB COMMENT = '카카오 연동 계정';


-- =====================================================================
-- 2. 공통 태그 (색상·테마)
-- =====================================================================

CREATE TABLE color (
    id         INT         NOT NULL AUTO_INCREMENT COMMENT '색상 ID',
    name       VARCHAR(10) NOT NULL COMMENT '색상 이름',
    created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 일시',
    updated_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT uk_color_name UNIQUE (name),
    CONSTRAINT ck_color_name CHECK (CHAR_LENGTH(TRIM(name)) >= 1)
) ENGINE = InnoDB COMMENT = '색상';

CREATE TABLE theme (
    id         INT         NOT NULL AUTO_INCREMENT COMMENT '테마 ID',
    name       VARCHAR(10) NOT NULL COMMENT '테마 이름',
    created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 일시',
    updated_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT uk_theme_name UNIQUE (name),
    CONSTRAINT ck_theme_name CHECK (CHAR_LENGTH(TRIM(name)) >= 1)
) ENGINE = InnoDB COMMENT = '테마';

CREATE TABLE user_preference (
    id         INT      NOT NULL AUTO_INCREMENT COMMENT '회원 취향 ID',
    user_id    INT      NOT NULL COMMENT '회원 ID(회원당 1행)',
    theme_id   INT      NOT NULL COMMENT '선호 테마 ID',
    color_id   INT      NOT NULL COMMENT '선호 색상 ID',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 일시',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT uk_user_preference_user_id UNIQUE (user_id),
    CONSTRAINT fk_user_preference_user  FOREIGN KEY (user_id)  REFERENCES user (id),
    CONSTRAINT fk_user_preference_theme FOREIGN KEY (theme_id) REFERENCES theme (id),
    CONSTRAINT fk_user_preference_color FOREIGN KEY (color_id) REFERENCES color (id)
) ENGINE = InnoDB COMMENT = '회원 취향';


-- =====================================================================
-- 3. SNS (팔로우·차단)
-- =====================================================================

CREATE TABLE follow (
    id           INT      NOT NULL AUTO_INCREMENT COMMENT '팔로우 ID',
    follower_id  INT      NOT NULL COMMENT '팔로워(팔로우한 회원) ID',
    following_id INT      NOT NULL COMMENT '팔로잉(팔로우 받은 회원) ID',
    created_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록 일시',
    updated_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT uk_follow_follower_following UNIQUE (follower_id, following_id),
    CONSTRAINT ck_follow_not_self CHECK (follower_id <> following_id),
    CONSTRAINT fk_follow_follower  FOREIGN KEY (follower_id)  REFERENCES user (id),
    CONSTRAINT fk_follow_following FOREIGN KEY (following_id) REFERENCES user (id)
) ENGINE = InnoDB COMMENT = '팔로우';

CREATE TABLE block (
    id         INT      NOT NULL AUTO_INCREMENT COMMENT '차단 ID',
    blocker_id INT      NOT NULL COMMENT '차단한 회원 ID',
    blocked_id INT      NOT NULL COMMENT '차단된 회원 ID',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록 일시',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT uk_block_blocker_blocked UNIQUE (blocker_id, blocked_id),
    CONSTRAINT ck_block_not_self CHECK (blocker_id <> blocked_id),
    CONSTRAINT fk_block_blocker FOREIGN KEY (blocker_id) REFERENCES user (id),
    CONSTRAINT fk_block_blocked FOREIGN KEY (blocked_id) REFERENCES user (id)
) ENGINE = InnoDB COMMENT = '차단';


-- =====================================================================
-- 4. 게시글
-- =====================================================================

CREATE TABLE post (
    id         INT           NOT NULL AUTO_INCREMENT COMMENT '게시글 ID',
    user_id    INT           NOT NULL COMMENT '작성자 회원 ID',
    content    VARCHAR(1000) NULL     COMMENT '작품 설명(최대 1,000자)',
    status     VARCHAR(20)   NOT NULL DEFAULT 'ACTIVE' COMMENT '상태: ACTIVE / HIDDEN / DELETED',
    created_at DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '작성 일시',
    updated_at DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT ck_post_status CHECK (status IN ('ACTIVE', 'HIDDEN', 'DELETED')),
    CONSTRAINT fk_post_user FOREIGN KEY (user_id) REFERENCES user (id),
    INDEX idx_post_status_created (status, created_at),
    INDEX idx_post_user_created   (user_id, created_at)
) ENGINE = InnoDB COMMENT = '게시글';

CREATE TABLE post_image (
    id         INT          NOT NULL AUTO_INCREMENT COMMENT '게시글 이미지 ID',
    post_id    INT          NOT NULL COMMENT '게시글 ID',
    image_url  VARCHAR(255) NOT NULL COMMENT '이미지 저장 경로',
    sort_order INT          NOT NULL DEFAULT 0 COMMENT '순서(0 = 대표 이미지, 중복 없음은 서버에서 보장)',
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '작성 일시',
    updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT ck_post_image_sort_order CHECK (sort_order >= 0),
    CONSTRAINT fk_post_image_post FOREIGN KEY (post_id) REFERENCES post (id),
    INDEX idx_post_image_post_order (post_id, sort_order)
) ENGINE = InnoDB COMMENT = '게시글 이미지';

CREATE TABLE image_color (
    id            INT          NOT NULL AUTO_INCREMENT COMMENT '이미지별 색상 ID',
    color_type    VARCHAR(10)  NOT NULL COMMENT '색상 유형: MAIN / SUB',
    post_image_id INT          NOT NULL COMMENT '게시글 이미지 ID',
    color_id      INT          NOT NULL COMMENT '색상 ID',
    color_ratio   DECIMAL(4,3) NOT NULL COMMENT '색상 비율(0~1)',
    is_ai         TINYINT(1)   NOT NULL DEFAULT 0 COMMENT 'AI 태그 여부: 1 AI / 0 직접 입력',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 일시',
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT uk_image_color_image_color UNIQUE (post_image_id, color_id),
    CONSTRAINT ck_image_color_type  CHECK (color_type IN ('MAIN', 'SUB')),
    CONSTRAINT ck_image_color_ratio CHECK (color_ratio BETWEEN 0 AND 1),
    CONSTRAINT ck_image_color_is_ai CHECK (is_ai IN (0, 1)),
    CONSTRAINT fk_image_color_post_image FOREIGN KEY (post_image_id) REFERENCES post_image (id) ON DELETE CASCADE,
    CONSTRAINT fk_image_color_color      FOREIGN KEY (color_id)      REFERENCES color (id)     ,
    INDEX idx_image_color_ai (is_ai)
) ENGINE = InnoDB COMMENT = '이미지별 색상';

CREATE TABLE image_theme (
    id            INT        NOT NULL AUTO_INCREMENT COMMENT '이미지별 테마 ID',
    theme_id      INT        NOT NULL COMMENT '테마 ID',
    post_image_id INT        NOT NULL COMMENT '게시글 이미지 ID',
    is_ai         TINYINT(1) NOT NULL DEFAULT 0 COMMENT 'AI 태그 여부: 1 AI / 0 직접 입력',
    created_at    DATETIME   NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 일시',
    updated_at    DATETIME   NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT uk_image_theme_image_theme UNIQUE (post_image_id, theme_id),
    CONSTRAINT ck_image_theme_is_ai CHECK (is_ai IN (0, 1)),
    CONSTRAINT fk_image_theme_theme      FOREIGN KEY (theme_id)      REFERENCES theme (id)     ,
    CONSTRAINT fk_image_theme_post_image FOREIGN KEY (post_image_id) REFERENCES post_image (id) ON DELETE CASCADE,
    INDEX idx_image_theme_ai (is_ai)
) ENGINE = InnoDB COMMENT = '이미지별 테마';

CREATE TABLE comment (
    id         INT          NOT NULL AUTO_INCREMENT COMMENT '댓글 ID',
    content    VARCHAR(300) NOT NULL COMMENT '내용(최대 300자)',
    status     VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT '상태: ACTIVE / HIDDEN / DELETED',
    post_id    INT          NOT NULL COMMENT '게시글 ID',
    user_id    INT          NOT NULL COMMENT '작성자 회원 ID',
    parent_id  INT          NULL     COMMENT '부모 댓글 ID(대댓글만, 1단계까지)',
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '작성 일시',
    updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT ck_comment_content CHECK (CHAR_LENGTH(TRIM(content)) >= 1),
    CONSTRAINT ck_comment_status  CHECK (status IN ('ACTIVE', 'HIDDEN', 'DELETED')),
    CONSTRAINT fk_comment_post   FOREIGN KEY (post_id)   REFERENCES post (id),
    CONSTRAINT fk_comment_user   FOREIGN KEY (user_id)   REFERENCES user (id),
    CONSTRAINT fk_comment_parent FOREIGN KEY (parent_id) REFERENCES comment (id),
    INDEX idx_comment_post_created (post_id, created_at)
) ENGINE = InnoDB COMMENT = '댓글';

CREATE TABLE post_like (
    id         INT      NOT NULL AUTO_INCREMENT COMMENT '좋아요 ID',
    post_id    INT      NOT NULL COMMENT '게시글 ID',
    user_id    INT      NOT NULL COMMENT '회원 ID',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록 일시',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT uk_post_like_post_user UNIQUE (post_id, user_id),
    CONSTRAINT fk_post_like_post FOREIGN KEY (post_id) REFERENCES post (id),
    CONSTRAINT fk_post_like_user FOREIGN KEY (user_id) REFERENCES user (id)
) ENGINE = InnoDB COMMENT = '좋아요';

CREATE TABLE post_scrap (
    id         INT      NOT NULL AUTO_INCREMENT COMMENT '스크랩 ID',
    user_id    INT      NOT NULL COMMENT '회원 ID',
    post_id    INT      NOT NULL COMMENT '게시글 ID',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록 일시',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT uk_post_scrap_user_post UNIQUE (user_id, post_id),
    CONSTRAINT fk_post_scrap_user FOREIGN KEY (user_id) REFERENCES user (id),
    CONSTRAINT fk_post_scrap_post FOREIGN KEY (post_id) REFERENCES post (id)
) ENGINE = InnoDB COMMENT = '스크랩';


-- =====================================================================
-- 5. 채팅·알림·신고
-- =====================================================================

CREATE TABLE chat (
    id         INT          NOT NULL AUTO_INCREMENT COMMENT '채팅 ID',
    last_msg   VARCHAR(500) NULL     COMMENT '마지막 메시지(목록 표시용)',
    user_1_id  INT          NOT NULL COMMENT '회원 1 ID(항상 user_1_id < user_2_id)',
    user_2_id  INT          NOT NULL COMMENT '회원 2 ID',
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 일시',
    updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT uk_chat_users UNIQUE (user_1_id, user_2_id),
    CONSTRAINT ck_chat_user_order CHECK (user_1_id < user_2_id),
    CONSTRAINT fk_chat_user_1 FOREIGN KEY (user_1_id) REFERENCES user (id),
    CONSTRAINT fk_chat_user_2 FOREIGN KEY (user_2_id) REFERENCES user (id)
) ENGINE = InnoDB COMMENT = '채팅';

CREATE TABLE chat_msg (
    id         INT          NOT NULL AUTO_INCREMENT COMMENT '채팅 메시지 ID',
    content    VARCHAR(500) NOT NULL COMMENT '내용(최대 500자)',
    is_read    TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '읽음 여부: 0 안 읽음 / 1 읽음',
    status     VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT '상태: ACTIVE / HIDDEN / DELETED',
    chat_id    INT          NOT NULL COMMENT '채팅 ID',
    sender_id  INT          NOT NULL COMMENT '보낸 회원 ID',
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '작성 일시',
    updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT ck_chat_msg_content CHECK (CHAR_LENGTH(TRIM(content)) >= 1),
    CONSTRAINT ck_chat_msg_is_read CHECK (is_read IN (0, 1)),
    CONSTRAINT ck_chat_msg_status  CHECK (status IN ('ACTIVE', 'HIDDEN', 'DELETED')),
    CONSTRAINT fk_chat_msg_chat   FOREIGN KEY (chat_id)   REFERENCES chat (id),
    CONSTRAINT fk_chat_msg_sender FOREIGN KEY (sender_id) REFERENCES user (id),
    INDEX idx_chat_msg_chat_created (chat_id, created_at)
) ENGINE = InnoDB COMMENT = '채팅 메시지';

CREATE TABLE notification_type (
    id           INT         NOT NULL AUTO_INCREMENT COMMENT '알림 유형 ID',
    code         VARCHAR(30) NOT NULL COMMENT '알림 유형 코드(목록은 ERD 메모 참고)',
    display_name VARCHAR(30) NOT NULL COMMENT '화면 표시 이름',
    source_type  VARCHAR(20) NULL     COMMENT '발생지 종류(이동할 곳이 없으면 NULL)',
    created_at   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 일시',
    updated_at   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT uk_notification_type_code UNIQUE (code),
    CONSTRAINT ck_notification_type_source_type CHECK (source_type IS NULL OR source_type IN ('POST', 'COMMENT', 'CHAT_ROOM', 'USER', 'PAYMENT', 'RECO_SESSION'))
) ENGINE = InnoDB COMMENT = '알림 유형';

CREATE TABLE notification_setting (
    id                   INT        NOT NULL AUTO_INCREMENT COMMENT '알림 설정 ID',
    user_id              INT        NOT NULL COMMENT '회원 ID',
    notification_type_id INT        NOT NULL COMMENT '알림 유형 ID',
    is_enabled           TINYINT(1) NOT NULL DEFAULT 1 COMMENT '수신 여부: 1 받음 / 0 안 받음(행이 없으면 받음)',
    created_at           DATETIME   NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 일시',
    updated_at           DATETIME   NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT uk_notification_setting_user_type UNIQUE (user_id, notification_type_id),
    CONSTRAINT ck_notification_setting_is_enabled CHECK (is_enabled IN (0, 1)),
    CONSTRAINT fk_notification_setting_user FOREIGN KEY (user_id) REFERENCES user (id),
    CONSTRAINT fk_notification_setting_notification_type FOREIGN KEY (notification_type_id) REFERENCES notification_type (id)
) ENGINE = InnoDB COMMENT = '알림 설정';

CREATE TABLE notification (
    id                   INT          NOT NULL AUTO_INCREMENT COMMENT '알림 ID',
    receiver_id          INT          NOT NULL COMMENT '수신 회원 ID',
    sender_id            INT          NULL     COMMENT '발신 회원 ID(시스템 알림은 NULL)',
    notification_type_id INT          NOT NULL COMMENT '알림 유형 ID',
    source_id            INT          NULL     COMMENT '발생지 ID(종류는 notification_type.source_type)',
    content              VARCHAR(255) NOT NULL COMMENT '알림 문구',
    is_read              TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '읽음 여부: 0 안 읽음 / 1 읽음',
    created_at           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 일시',
    updated_at           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT ck_notification_is_read CHECK (is_read IN (0, 1)),
    CONSTRAINT fk_notification_receiver FOREIGN KEY (receiver_id) REFERENCES user (id),
    CONSTRAINT fk_notification_sender   FOREIGN KEY (sender_id)   REFERENCES user (id),
    CONSTRAINT fk_notification_notification_type FOREIGN KEY (notification_type_id) REFERENCES notification_type (id),
    INDEX idx_notification_receiver_read (receiver_id, is_read, created_at)
) ENGINE = InnoDB COMMENT = '알림';

CREATE TABLE report (
    id            INT          NOT NULL AUTO_INCREMENT COMMENT '신고 ID',
    target_type   VARCHAR(20)  NOT NULL COMMENT '대상 유형: POST / COMMENT / CHAT_MSG',
    target_id     INT          NOT NULL COMMENT '대상 ID',
    reason_type   VARCHAR(20)  NOT NULL COMMENT '신고 사유: SPAM / ABUSE / OBSCENE / COPYRIGHT / PRIVACY / ETC',
    content       VARCHAR(500) NULL     COMMENT '상세 내용(ETC일 때 필수)',
    reporter_id   INT          NOT NULL COMMENT '신고자 회원 ID',
    handle_status VARCHAR(20)  NOT NULL DEFAULT 'PENDING' COMMENT '처리 상태: PENDING / HIDDEN / DELETED / REJECTED',
    handler_id    INT          NULL     COMMENT '처리 관리자 회원 ID',
    memo          VARCHAR(500) NULL     COMMENT '관리자 처리 메모',
    handled_at    DATETIME     NULL     COMMENT '처리 일시',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 일시',
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT uk_report_reporter_target UNIQUE (reporter_id, target_type, target_id),
    CONSTRAINT ck_report_target_type   CHECK (target_type IN ('POST', 'COMMENT', 'CHAT_MSG')),
    CONSTRAINT ck_report_reason_type   CHECK (reason_type IN ('SPAM', 'ABUSE', 'OBSCENE', 'COPYRIGHT', 'PRIVACY', 'ETC')),
    CONSTRAINT ck_report_etc_content   CHECK (reason_type <> 'ETC' OR (content IS NOT NULL AND CHAR_LENGTH(TRIM(content)) >= 1)),
    CONSTRAINT ck_report_handle_status CHECK (handle_status IN ('PENDING', 'HIDDEN', 'DELETED', 'REJECTED')),
    CONSTRAINT fk_report_reporter FOREIGN KEY (reporter_id) REFERENCES user (id),
    CONSTRAINT fk_report_handler  FOREIGN KEY (handler_id)  REFERENCES user (id),
    INDEX idx_report_status_type (handle_status, target_type, created_at),
    INDEX idx_report_target      (target_type, target_id)
) ENGINE = InnoDB COMMENT = '신고';


-- =====================================================================
-- 6. 문구·문구함
-- =====================================================================

CREATE TABLE product (
    id             INT          NOT NULL AUTO_INCREMENT COMMENT '문구 ID',
    category       VARCHAR(20)  NOT NULL COMMENT '문구 종류(11종)',
    name           VARCHAR(100) NOT NULL COMMENT '문구명',
    image_url      VARCHAR(255) NULL     COMMENT '문구 사진 경로',
    artist_name    VARCHAR(30)  NOT NULL COMMENT '작가명',
    source         VARCHAR(10)  NOT NULL COMMENT '출처: TWENTY / TENBYTEN / ADMIN / USER',
    source_item_id VARCHAR(40)  NULL     COMMENT '크롤링 원본 상품 번호(직접 등록은 NULL)',
    register_id    INT          NULL     COMMENT '등록 회원 ID(크롤링 상품은 NULL)',
    status         VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT '상태: ACTIVE / HIDDEN',
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록 일시',
    updated_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT uk_product_source_item UNIQUE (source, source_item_id),
    CONSTRAINT ck_product_category CHECK (category IN ('STICKER', 'SEAL_STICKER', 'KISSCUT', 'MASKING_TAPE', 'MEMO', 'DIARY_NOTE', 'PAPER', 'DECO_TOOL', 'STAMP', 'POSTCARD', 'ETC')),
    CONSTRAINT ck_product_name     CHECK (CHAR_LENGTH(TRIM(name)) >= 1),
    CONSTRAINT ck_product_artist   CHECK (CHAR_LENGTH(TRIM(artist_name)) >= 1),
    CONSTRAINT ck_product_source   CHECK (source IN ('TWENTY', 'TENBYTEN', 'ADMIN', 'USER')),
    CONSTRAINT ck_product_crawled_item CHECK (source NOT IN ('TWENTY', 'TENBYTEN') OR source_item_id IS NOT NULL),
    CONSTRAINT ck_product_status   CHECK (status IN ('ACTIVE', 'HIDDEN')),
    CONSTRAINT fk_product_register FOREIGN KEY (register_id) REFERENCES user (id),
    INDEX idx_product_category_status (category, status),
    FULLTEXT INDEX ft_product_name_artist (name, artist_name) WITH PARSER ngram
) ENGINE = InnoDB COMMENT = '문구';

CREATE TABLE product_color (
    id          INT          NOT NULL AUTO_INCREMENT COMMENT '문구별 색상 ID',
    product_id  INT          NOT NULL COMMENT '문구 ID',
    color_id    INT          NOT NULL COMMENT '색상 ID',
    color_type  VARCHAR(10)  NOT NULL COMMENT '색상 유형: MAIN / SUB',
    color_ratio DECIMAL(4,3) NOT NULL COMMENT '색상 비율(0~1)',
    is_ai       TINYINT(1)   NOT NULL DEFAULT 0 COMMENT 'AI 태그 여부: 1 AI / 0 직접 입력',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 일시',
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT uk_product_color_product_color UNIQUE (product_id, color_id),
    CONSTRAINT ck_product_color_type  CHECK (color_type IN ('MAIN', 'SUB')),
    CONSTRAINT ck_product_color_ratio CHECK (color_ratio BETWEEN 0 AND 1),
    CONSTRAINT ck_product_color_is_ai CHECK (is_ai IN (0, 1)),
    CONSTRAINT fk_product_color_product FOREIGN KEY (product_id) REFERENCES product (id) ON DELETE CASCADE,
    CONSTRAINT fk_product_color_color   FOREIGN KEY (color_id)   REFERENCES color (id)  ,
    INDEX idx_product_color_color_type (color_id, color_type),
    INDEX idx_product_color_ai (is_ai)
) ENGINE = InnoDB COMMENT = '문구별 색상';

CREATE TABLE product_theme (
    id         INT        NOT NULL AUTO_INCREMENT COMMENT '문구별 테마 ID',
    product_id INT        NOT NULL COMMENT '문구 ID(구조상 여러 개, 실제로는 문구당 1개)',
    theme_id   INT        NOT NULL COMMENT '테마 ID',
    is_ai      TINYINT(1) NOT NULL DEFAULT 0 COMMENT 'AI 태그 여부: 1 AI / 0 직접 입력',
    created_at DATETIME   NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 일시',
    updated_at DATETIME   NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT uk_product_theme_product_theme UNIQUE (product_id, theme_id),
    CONSTRAINT ck_product_theme_is_ai CHECK (is_ai IN (0, 1)),
    CONSTRAINT fk_product_theme_product FOREIGN KEY (product_id) REFERENCES product (id) ON DELETE CASCADE,
    CONSTRAINT fk_product_theme_theme   FOREIGN KEY (theme_id)   REFERENCES theme (id)  ,
    INDEX idx_product_theme_ai (is_ai)
) ENGINE = InnoDB COMMENT = '문구별 테마';

CREATE TABLE user_product (
    id             INT         NOT NULL AUTO_INCREMENT COMMENT '보유 문구 ID',
    status         VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' COMMENT '상태: ACTIVE / WISH / EXHAUSTED / DELETED',
    quantity       INT         NOT NULL DEFAULT 1 COMMENT '보유 수량',
    usage_count    INT         NOT NULL DEFAULT 0 COMMENT '누적 사용 횟수',
    last_used_date DATE        NULL     COMMENT '마지막 사용일(잠자는 문구 기준, 사용 전 NULL)',
    user_id        INT         NOT NULL COMMENT '회원 ID',
    product_id     INT         NOT NULL COMMENT '문구 ID',
    created_at     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '문구함 등록 일시',
    updated_at     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT uk_user_product_user_product UNIQUE (user_id, product_id),
    CONSTRAINT ck_user_product_status      CHECK (status IN ('ACTIVE', 'WISH', 'EXHAUSTED', 'DELETED')),
    CONSTRAINT ck_user_product_quantity    CHECK (quantity >= 1),
    CONSTRAINT ck_user_product_usage_count CHECK (usage_count >= 0),
    CONSTRAINT fk_user_product_user    FOREIGN KEY (user_id)    REFERENCES user (id),
    CONSTRAINT fk_user_product_product FOREIGN KEY (product_id) REFERENCES product (id),
    INDEX idx_user_product_user_status (user_id, status, last_used_date)
) ENGINE = InnoDB COMMENT = '문구함';

CREATE TABLE sleep_setting (
    id            INT         NOT NULL AUTO_INCREMENT COMMENT '잠자는 문구 설정 ID',
    user_id       INT         NOT NULL COMMENT '회원 ID(회원당 1행)',
    inactive_days INT         NOT NULL DEFAULT 30 COMMENT '미사용 판정 일수(7~180)',
    reco_weekday  VARCHAR(10) NOT NULL DEFAULT 'SUNDAY' COMMENT '주간 추천 요일(java.time.DayOfWeek)',
    created_at    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 일시',
    updated_at    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT uk_sleep_setting_user_id UNIQUE (user_id),
    CONSTRAINT ck_sleep_setting_inactive_days CHECK (inactive_days BETWEEN 7 AND 180),
    CONSTRAINT ck_sleep_setting_reco_weekday  CHECK (reco_weekday IN ('MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY')),
    CONSTRAINT fk_sleep_setting_user FOREIGN KEY (user_id) REFERENCES user (id),
    INDEX idx_sleep_setting_weekday (reco_weekday)
) ENGINE = InnoDB COMMENT = '잠자는 문구 설정';


-- =====================================================================
-- 7. 조합 추천·사용 기록
-- =====================================================================

CREATE TABLE reco_session (
    id                   INT         NOT NULL AUTO_INCREMENT COMMENT '추천 세션 ID',
    reco_type            VARCHAR(20) NOT NULL COMMENT '추천 유형: COMBINATION / SLEEP',
    is_paid_feature_used TINYINT(1)  NOT NULL DEFAULT 0 COMMENT '유료 횟수 사용 여부: 0 무료 / 1 유료',
    user_id              INT         NOT NULL COMMENT '회원 ID',
    user_product_id      INT         NOT NULL COMMENT '기준 문구(보유 문구) ID',
    created_at           DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 일시',
    updated_at           DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT ck_reco_session_type CHECK (reco_type IN ('COMBINATION', 'SLEEP')),
    CONSTRAINT ck_reco_session_paid CHECK (is_paid_feature_used IN (0, 1)),
    CONSTRAINT fk_reco_session_user         FOREIGN KEY (user_id)         REFERENCES user (id),
    CONSTRAINT fk_reco_session_user_product FOREIGN KEY (user_product_id) REFERENCES user_product (id),
    INDEX idx_reco_session_user_type_created (user_id, reco_type, created_at)
) ENGINE = InnoDB COMMENT = '문구 조합 추천';

CREATE TABLE reco_combination (
    id              INT          NOT NULL AUTO_INCREMENT COMMENT '추천 조합 ID',
    internal_score  DECIMAL(5,4) NOT NULL COMMENT '조합 점수(0~1, 화면 비노출)',
    reco_session_id INT          NOT NULL COMMENT '추천 세션 ID',
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 일시',
    updated_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT ck_reco_combination_score CHECK (internal_score BETWEEN 0 AND 1),
    CONSTRAINT fk_reco_combination_reco_session FOREIGN KEY (reco_session_id) REFERENCES reco_session (id)
) ENGINE = InnoDB COMMENT = '추천 조합';

CREATE TABLE reco_combination_product (
    id                  INT      NOT NULL AUTO_INCREMENT COMMENT '조합 문구 상세 ID',
    reco_combination_id INT      NOT NULL COMMENT '추천 조합 ID',
    user_product_id     INT      NOT NULL COMMENT '보유 문구 ID',
    created_at          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 일시',
    updated_at          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT uk_reco_combination_product UNIQUE (reco_combination_id, user_product_id),
    CONSTRAINT fk_reco_combination_product_reco_combination FOREIGN KEY (reco_combination_id) REFERENCES reco_combination (id) ON DELETE CASCADE,
    CONSTRAINT fk_reco_combination_product_user_product     FOREIGN KEY (user_product_id)     REFERENCES user_product (id)    ,
    INDEX idx_reco_combination_product_created (user_product_id, created_at)
) ENGINE = InnoDB COMMENT = '조합 문구 상세';

CREATE TABLE usage_record (
    id                  INT      NOT NULL AUTO_INCREMENT COMMENT '사용 기록 ID',
    used_date           DATE     NOT NULL COMMENT '사용일(캘린더 기준)',
    user_id             INT      NOT NULL COMMENT '회원 ID',
    reco_combination_id INT      NULL     COMMENT '추천 조합 ID(직접 기록은 NULL)',
    created_at          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록 일시',
    updated_at          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT fk_usage_record_user             FOREIGN KEY (user_id)             REFERENCES user (id),
    CONSTRAINT fk_usage_record_reco_combination FOREIGN KEY (reco_combination_id) REFERENCES reco_combination (id),
    INDEX idx_usage_record_user_date (user_id, used_date)
) ENGINE = InnoDB COMMENT = '문구 사용 기록';

CREATE TABLE usage_record_product (
    id              INT      NOT NULL AUTO_INCREMENT COMMENT '사용 문구 상세 ID',
    usage_record_id INT      NOT NULL COMMENT '사용 기록 ID',
    user_product_id INT      NOT NULL COMMENT '보유 문구 ID',
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 일시',
    updated_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT uk_usage_record_product UNIQUE (usage_record_id, user_product_id),
    CONSTRAINT fk_usage_record_product_usage_record FOREIGN KEY (usage_record_id) REFERENCES usage_record (id) ON DELETE CASCADE,
    CONSTRAINT fk_usage_record_product_user_product FOREIGN KEY (user_product_id) REFERENCES user_product (id)
) ENGINE = InnoDB COMMENT = '사용 문구 상세';


-- =====================================================================
-- 8. 결제·구독
-- =====================================================================

CREATE TABLE payment_method (
    id           INT          NOT NULL AUTO_INCREMENT COMMENT '결제 수단 ID',
    user_id      INT          NOT NULL COMMENT '회원 ID',
    customer_key VARCHAR(50)  NOT NULL COMMENT '토스 고객 키',
    billing_key  VARCHAR(200) NOT NULL COMMENT '토스 빌링 키',
    card_company VARCHAR(20)  NULL     COMMENT '카드사',
    card_number  VARCHAR(20)  NULL     COMMENT '마스킹된 카드 번호(예: 4330****1234)',
    status       VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT '상태: ACTIVE / DELETED(회원당 ACTIVE 1개는 서버에서 보장)',
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 일시',
    updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT ck_payment_method_status CHECK (status IN ('ACTIVE', 'DELETED')),
    CONSTRAINT fk_payment_method_user FOREIGN KEY (user_id) REFERENCES user (id),
    INDEX idx_payment_method_user_status (user_id, status)
) ENGINE = InnoDB COMMENT = '결제 수단';

CREATE TABLE subscription (
    id                INT         NOT NULL AUTO_INCREMENT COMMENT '구독 ID',
    user_id           INT         NOT NULL COMMENT '회원 ID(회원당 1행)',
    status            VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT '상태: PENDING / ACTIVE / CANCEL_SCHEDULED / GRACE / EXPIRED',
    start_at          DATETIME    NULL     COMMENT '구독 시작(첫 결제) 일시. 이 날짜의 일이 매달 결제일',
    end_at            DATETIME    NULL     COMMENT '이용 종료 일시',
    is_auto_renew     TINYINT(1)  NOT NULL DEFAULT 1 COMMENT '자동 갱신 여부: 1 갱신 / 0 해지·탈퇴',
    next_payment_date DATE        NULL     COMMENT '자동 결제 예정일(10시 결제)',
    first_used_at     DATETIME    NULL     COMMENT '유료 기능 첫 사용 일시(6시간 환불 판단)',
    grace_end_at      DATETIME    NULL     COMMENT '유예 종료 일시(실패 시 +3일)',
    created_at        DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 일시',
    updated_at        DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT uk_subscription_user_id UNIQUE (user_id),
    CONSTRAINT ck_subscription_status CHECK (status IN ('PENDING', 'ACTIVE', 'CANCEL_SCHEDULED', 'GRACE', 'EXPIRED')),
    CONSTRAINT ck_subscription_period CHECK (status = 'PENDING' OR (start_at IS NOT NULL AND end_at IS NOT NULL)),
    CONSTRAINT ck_subscription_auto_renew CHECK (is_auto_renew IN (0, 1)),
    CONSTRAINT fk_subscription_user FOREIGN KEY (user_id) REFERENCES user (id),
    INDEX idx_subscription_status_next (status, next_payment_date),
    INDEX idx_subscription_status_end  (status, end_at),
    INDEX idx_subscription_status_grace (status, grace_end_at)
) ENGINE = InnoDB COMMENT = '구독';

CREATE TABLE subscription_history (
    id                  INT         NOT NULL AUTO_INCREMENT COMMENT '구독 이력 ID',
    subscription_id     INT         NOT NULL COMMENT '구독 ID',
    subscription_status VARCHAR(20) NOT NULL COMMENT '바뀐 뒤 상태(subscription.status와 같은 값)',
    created_at          DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 일시',
    updated_at          DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT ck_subscription_history_status CHECK (subscription_status IN ('PENDING', 'ACTIVE', 'CANCEL_SCHEDULED', 'GRACE', 'EXPIRED')),
    CONSTRAINT fk_subscription_history_subscription FOREIGN KEY (subscription_id) REFERENCES subscription (id),
    INDEX idx_subscription_history_sub_created (subscription_id, created_at)
) ENGINE = InnoDB COMMENT = '구독 이력';

CREATE TABLE payment (
    id                INT          NOT NULL AUTO_INCREMENT COMMENT '결제 ID',
    subscription_id   INT          NOT NULL COMMENT '구독 ID(회원은 구독에서 조회)',
    payment_method_id INT          NOT NULL COMMENT '결제 수단 ID',
    order_id          VARCHAR(64)  NOT NULL COMMENT '주문 번호(토스 요청 전 서버 생성)',
    payment_key       VARCHAR(200) NULL     COMMENT '토스 결제 키(READY일 때 NULL)',
    amount            INT          NOT NULL COMMENT '결제 금액(원)',
    status            VARCHAR(20)  NOT NULL DEFAULT 'READY' COMMENT '결제 상태: READY / PAID / FAILED / REFUNDED',
    approved_at       DATETIME     NULL     COMMENT '승인 일시(환불 6시간 기준)',
    billing_date      DATE         NOT NULL COMMENT '결제 대상일(같은 주기 중복 결제 방지)',
    created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 일시',
    updated_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT uk_payment_order_id     UNIQUE (order_id),
    CONSTRAINT uk_payment_billing_date UNIQUE (subscription_id, billing_date),
    CONSTRAINT ck_payment_amount CHECK (amount > 0),
    CONSTRAINT ck_payment_status CHECK (status IN ('READY', 'PAID', 'FAILED', 'REFUNDED')),
    CONSTRAINT fk_payment_subscription   FOREIGN KEY (subscription_id)   REFERENCES subscription (id),
    CONSTRAINT fk_payment_payment_method FOREIGN KEY (payment_method_id) REFERENCES payment_method (id),
    INDEX idx_payment_status_created (status, created_at)
) ENGINE = InnoDB COMMENT = '결제';

CREATE TABLE payment_history (
    id         INT          NOT NULL AUTO_INCREMENT COMMENT '결제 이력 ID',
    payment_id INT          NOT NULL COMMENT '결제 ID',
    status     VARCHAR(20)  NOT NULL COMMENT '결제 상태: PAID / FAILED / REFUNDED(READY는 쌓지 않음)',
    amount     INT          NOT NULL COMMENT '금액(원). 환불이면 환불 금액',
    content    VARCHAR(255) NULL     COMMENT '실패·환불 사유',
    fail_code  VARCHAR(50)  NULL     COMMENT '토스 실패 코드',
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 일시',
    updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT ck_payment_history_status CHECK (status IN ('PAID', 'FAILED', 'REFUNDED')),
    CONSTRAINT ck_payment_history_amount CHECK (amount >= 0),
    CONSTRAINT fk_payment_history_payment FOREIGN KEY (payment_id) REFERENCES payment (id),
    INDEX idx_payment_history_status_created (status, created_at)
) ENGINE = InnoDB COMMENT = '결제 이력';


-- =====================================================================
-- 9. 운영
-- =====================================================================

CREATE TABLE scheduler_log (
    id            INT          NOT NULL AUTO_INCREMENT COMMENT '스케줄러 실행 기록 ID',
    job_name      VARCHAR(50)  NOT NULL COMMENT '작업 이름: RECURRING_PAYMENT / PAYMENT_RETRY / SUBSCRIPTION_EXPIRE / WEEKLY_SLEEP_RECO',
    started_at    DATETIME     NOT NULL COMMENT '시작 일시',
    ended_at      DATETIME     NULL     COMMENT '종료 일시(실행 중이면 NULL)',
    status        VARCHAR(20)  NOT NULL DEFAULT 'RUNNING' COMMENT '실행 상태: RUNNING / SUCCESS / FAILED',
    success_count INT          NOT NULL DEFAULT 0 COMMENT '성공 건수',
    fail_count    INT          NOT NULL DEFAULT 0 COMMENT '실패 건수',
    message       VARCHAR(500) NULL     COMMENT '오류 요약',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 일시',
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT ck_scheduler_log_job_name CHECK (job_name IN ('RECURRING_PAYMENT', 'PAYMENT_RETRY', 'SUBSCRIPTION_EXPIRE', 'WEEKLY_SLEEP_RECO')),
    CONSTRAINT ck_scheduler_log_status   CHECK (status IN ('RUNNING', 'SUCCESS', 'FAILED')),
    CONSTRAINT ck_scheduler_log_counts   CHECK (success_count >= 0 AND fail_count >= 0),
    CONSTRAINT ck_scheduler_log_period   CHECK (ended_at IS NULL OR ended_at >= started_at),
    INDEX idx_scheduler_log_job_started (job_name, started_at)
) ENGINE = InnoDB COMMENT = '스케줄러 실행 기록';
