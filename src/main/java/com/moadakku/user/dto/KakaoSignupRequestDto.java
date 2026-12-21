package com.moadakku.user.dto;

import jakarta.validation.constraints.*;

public record KakaoSignupRequestDto(

    @NotBlank
    @Pattern(regexp = "[a-z0-9]{4,20}")
    String loginId,

    @NotBlank
    @Size(min = 2, max = 20)
    String nickname,

    @NotBlank
    @Email
    @Size(max = 100)
    String email,

    Integer verificationId

) {
    public KakaoSignupRequestDto {
        if (nickname != null) {
            nickname = nickname.strip();
        }
    }
}