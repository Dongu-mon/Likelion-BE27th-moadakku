package com.moadakku.user.dto;

import com.moadakku.user.enums.VerificationPurpose;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record EmailVerificationRequest(

    @NotBlank
    @Email
    @Size(max = 100)
    String email,

    @NotNull
    VerificationPurpose purpose

) {
}
