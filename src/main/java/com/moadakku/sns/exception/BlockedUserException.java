package com.moadakku.sns.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

// 둘 중 한 명이라도 상대를 차단해서 이용할 수 없을 때
@Getter
public class BlockedUserException extends ResponseStatusException {

    private final Integer userId;   // 상대 회원

    public BlockedUserException(Integer userId) {
        super(HttpStatus.FORBIDDEN, "차단한 사이에서는 이용할 수 없습니다.");
        this.userId = userId;
    }
}
