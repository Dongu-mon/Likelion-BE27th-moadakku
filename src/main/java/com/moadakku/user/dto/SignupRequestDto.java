package com.moadakku.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SignupRequestDto(

    @NotBlank
    @Pattern(regexp = "[a-z0-9]{4,20}")
    String loginId,

    @NotBlank
    @Size(min = 8, max = 20)
    @Pattern(regexp = "^(?=.*[a-zA-Z])(?=.*[0-9])(?=.*[!@#$%^&*])[a-zA-Z0-9!@#$%^&*]{8,20}$")
    String password,

    @NotBlank
    String passwordConfirm,

    @NotBlank
    @Size(min = 2, max = 20)
    String nickname,

    @NotBlank
    @Email
    @Size(max = 100)
    String email,

    @NotNull
    Integer verificationId,

    // 선호 색상·테마. 목록에 있는 값인지는 UserService에서 확인한다
    Integer colorId,
    Integer themeId

) {
}