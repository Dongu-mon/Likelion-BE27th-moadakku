package com.moadakku.user.dto;

public record LoginIdRecoveryResponse(String loginId, boolean kakaoAccount) {
    public static LoginIdRecoveryResponse normal(String loginId) {
        return new LoginIdRecoveryResponse(loginId, false);
    }

    public static LoginIdRecoveryResponse kakao() {
        return new LoginIdRecoveryResponse(null, true);
    }
}
