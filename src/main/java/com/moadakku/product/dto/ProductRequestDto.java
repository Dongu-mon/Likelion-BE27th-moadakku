package com.moadakku.product.dto;

import com.moadakku.product.enums.ProductCategory;
import com.moadakku.product.enums.UserProductStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.validator.constraints.CodePointLength;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

// 문구 직접 등록 화면에서 받는 값
@Getter
@Setter
public class ProductRequestDto {

    private MultipartFile image;

    @NotBlank(message = "문구 이름을 입력해 주세요.")
    @CodePointLength(max = 100, message = "문구 이름은 100자까지 입력할 수 있어요.")
    private String name;

    @CodePointLength(max = 30, message = "작가명은 30자까지 입력할 수 있어요.")
    private String artistName;

    @NotNull(message = "종류를 골라 주세요.")
    private ProductCategory category;

    // 고른 순서대로 들어온다. 첫 번째가 대표 색상이다
    @NotEmpty(message = "색상을 1개 이상 골라 주세요.")
    @Size(max = 5, message = "색상은 5개까지 고를 수 있어요.")
    private List<Integer> colorIds;

    @NotEmpty(message = "테마를 1개 이상 골라 주세요.")
    @Size(max = 3, message = "테마는 3개까지 고를 수 있어요.")
    private List<Integer> themeIds;

    // AI 자동 태깅을 했을 때만 들어온다. 서버에 남은 분석 결과를 찾는 번호다
    private String analysisId;

    @NotNull(message = "문구 상태를 골라 주세요.")
    private UserProductStatus status = UserProductStatus.ACTIVE;

    // 검증 전에 앞뒤 공백을 지운다
    public void setName(String name) {
        this.name = name == null ? null : name.strip();
    }

    // 작가명은 선택이다. 비워 두면 null로 저장한다
    public void setArtistName(String artistName) {
        this.artistName = artistName == null || artistName.isBlank() ? null : artistName.strip();
    }
}
