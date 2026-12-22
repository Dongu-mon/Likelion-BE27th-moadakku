package com.moadakku.user.dto;

import jakarta.validation.constraints.NotBlank;
import org.hibernate.validator.constraints.CodePointLength;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

public record ProfileUpdateRequest(

    @NotBlank(message = "닉네임을 입력해 주세요.")
    // @Size는 이모지 1개를 2자로 세어 DB 글자 수 제약과 달라지므로 CodePointLength 사용
    @CodePointLength(min = 2, max = 20, message = "닉네임은 2~20자로 입력해 주세요.")
    String nickname,

    @CodePointLength(max = 200, message = "소개는 200자까지 입력할 수 있어요.")
    String bio,

    // 새로 고른 사진. 바꾸지 않으면 비어 있다
    MultipartFile profileImage,

    // 선호 색상·테마. 목록에 있는 값인지는 컨트롤러에서 확인한다
    Integer colorId,
    Integer themeId

) {
    // 검증 전에 앞뒤 공백을 지우고, 브라우저가 보낸 줄바꿈(\r\n)을 한 글자(\n)로 맞춘다
    public ProfileUpdateRequest {
        nickname = nickname == null ? null : nickname.strip();
        bio = bio == null || bio.isBlank() ? null : bio.strip().replace("\r\n", "\n");
    }

    public boolean hasProfileImage() {
        // 파일을 고르지 않으면 이름이 비어 있다. 0바이트 파일은 고른 것으로 보고 저장할 때 거절한다
        return profileImage != null && StringUtils.hasText(profileImage.getOriginalFilename());
    }
}
