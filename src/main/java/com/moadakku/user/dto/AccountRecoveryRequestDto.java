package com.moadakku.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public final class AccountRecoveryRequestDto {

    private AccountRecoveryRequestDto() {}

    private static final String LOGIN_ID = "[a-z0-9]{4,20}";
    private static final String CODE = "[0-9]{6}";
    private static final String PASSWORD =
        "^(?=.*[a-zA-Z])(?=.*[0-9])(?=.*[!@#$%^&*])[a-zA-Z0-9!@#$%^&*]{8,20}$";

    public record FindIdRequest(
        @NotBlank @Email @Size(max = 100) String email
    ) {}

    public record FindIdVerifyRequest(
        @NotBlank @Email @Size(max = 100) String email,
        @NotNull @Positive Integer verificationId,
        @NotBlank @Pattern(regexp = CODE) String code
    ) {}

    public record PasswordResetRequest(
        @NotBlank @Pattern(regexp = LOGIN_ID) String loginId,
        @NotBlank @Email @Size(max = 100) String email
    ) {}

    public record PasswordResetVerifyRequest(
        @NotBlank @Pattern(regexp = LOGIN_ID) String loginId,
        @NotBlank @Email @Size(max = 100) String email,
        @NotNull @Positive Integer verificationId,
        @NotBlank @Pattern(regexp = CODE) String code
    ) {}

    public record PasswordResetConfirmRequest(
        @NotBlank @Pattern(regexp = LOGIN_ID) String loginId,
        @NotBlank @Email @Size(max = 100) String email,
        @NotNull @Positive Integer verificationId,
        @NotBlank @Pattern(regexp = PASSWORD) String newPassword,
        @NotBlank String passwordConfirm
    ) {}
}
