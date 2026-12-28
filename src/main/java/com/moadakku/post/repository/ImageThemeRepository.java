package com.moadakku.post.repository;

import com.moadakku.post.dto.ImageTagNameDto;
import com.moadakku.post.entity.ImageTheme;
import com.moadakku.product.dto.ProductThemeTagDto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ImageThemeRepository extends JpaRepository<ImageTheme, Integer> {

    // 사진 하나에 붙은 테마 조회
    @Query("""
            SELECT new com.moadakku.product.dto.ProductThemeTagDto(it.themeId, t.name, it.isAi)
            FROM ImageTheme it JOIN Theme t ON t.id = it.themeId
            WHERE it.postImageId = :postImageId
            ORDER BY it.id
            """)
    List<ProductThemeTagDto> findThemeTags(@Param("postImageId") Integer postImageId);

    // 피드: 여러 사진의 테마 이름을 한 번에 조회
    @Query("""
              SELECT new com.moadakku.post.dto.ImageTagNameDto(it.postImageId, t.name)
              FROM ImageTheme it JOIN Theme t ON t.id = it.themeId
              WHERE it.postImageId IN :postImageIds
              ORDER BY it.id
              """)
    List<ImageTagNameDto> findThemeNames(@Param("postImageIds") List<Integer> postImageIds);

    // 관리자 검수: 바꾸기 전 출처(AI 여부)를 알기 위해 사진의 테마를 그대로 가져온다
    List<ImageTheme> findAllByPostImageId(Integer postImageId);

    // 전체 교체용. 바로 DELETE 쿼리 실행
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM ImageTheme it WHERE it.postImageId = :postImageId")
    void deleteAllByPostImageIdInBulk(@Param("postImageId") Integer postImageId);
}
