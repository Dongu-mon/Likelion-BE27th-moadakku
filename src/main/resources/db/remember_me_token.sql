-- 기존 로컬 DB에 토큰 테이블만 추가하는 스크립트. 기존 데이터 삭제 없음.
USE moadakku;

CREATE TABLE IF NOT EXISTS remember_me_token (
    id         INT          NOT NULL AUTO_INCREMENT COMMENT '자동 로그인 토큰 ID',
    user_id    INT          NOT NULL COMMENT '회원 ID',
    token_hash VARCHAR(64)  NOT NULL COMMENT '영속 토큰 SHA-256 해시',
    expires_at DATETIME     NOT NULL COMMENT '발급 시각 기준 최대 14일 만료',
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 일시',
    updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT uk_remember_me_token_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_remember_me_token_user FOREIGN KEY (user_id) REFERENCES user (id),
    INDEX idx_remember_me_token_user_expires (user_id, expires_at)
) ENGINE = InnoDB COMMENT = '자동 로그인 영속 토큰';
