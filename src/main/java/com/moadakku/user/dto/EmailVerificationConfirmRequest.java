package com.moadakku.user.dto;

import com.moadakku.user.enums.VerificationPurpose;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record EmailVerificationConfirmRequest(

    @NotBlank
    @Email
    @Size(max = 100)
    String email,

    @NotNull
    @Positive
    Integer verificationId,

    @NotBlank
    @Pattern(regexp = "[0-9]{6}")
    String code,

    @NotNull
    VerificationPurpose purpose

) {
}
