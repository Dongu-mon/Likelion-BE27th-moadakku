package com.moadakku.user.dto;

public record EmailVerificationResponse(

    Integer verificationId,
    int expiresIn

) {
}
