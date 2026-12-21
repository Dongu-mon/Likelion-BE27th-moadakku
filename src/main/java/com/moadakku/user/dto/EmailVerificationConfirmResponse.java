package com.moadakku.user.dto;

public record EmailVerificationConfirmResponse(

    boolean verified,
    Integer verificationId

) {
}
