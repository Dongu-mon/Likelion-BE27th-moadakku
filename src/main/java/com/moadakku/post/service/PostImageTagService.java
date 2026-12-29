package com.moadakku.post.service;

import com.moadakku.post.dto.ImageTagNameDto;
import com.moadakku.post.entity.ImageColor;
import com.moadakku.post.entity.ImageTheme;
import com.moadakku.post.entity.PostImage;
import com.moadakku.post.enums.PostStatus;
import com.moadakku.post.repository.ImageColorRepository;
import com.moadakku.post.repository.ImageThemeRepository;
import com.moadakku.post.repository.PostImageRepository;
import com.moadakku.post.repository.PostRepository;
import com.moadakku.product.dto.ProductColorTagDto;
import com.moadakku.product.dto.ProductColorTagRequest;
import com.moadakku.product.dto.ProductThemeTagDto;
import com.moadakku.product.service.ProductTagService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// 관리자 작품 사진 검수 (SCR-ADMIN-010). 문구 검수(ProductTagService)와 같은 규칙으로 사진의 색상·테마를 고친다
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostImageTagService {

    private final PostImageRepository postImageRepository;
    private final ImageColorRepository imageColorRepository;
    private final ImageThemeRepository imageThemeRepository;
    private final ProductTagService productTagService;
    private final PostRepository postRepository;

    // 검수 목록: 삭제하지 않은 작품의 대표 사진
    public Page<PostImage> getRepresentativeImages(boolean aiOnly, Pageable pageable) {
        return postImageRepository.findRepresentativeImages(PostStatus.DELETED, aiOnly, pageable);
    }

    // 삭제한 작품의 사진은 검수하지 않는다
    public PostImage getImage(Integer postImageId) {
        return postImageRepository.findById(postImageId)
            .filter(image -> image.getPost().getStatus() != PostStatus.DELETED)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "작품 사진을 찾을 수 없어요."));
    }

    public List<ProductColorTagDto> getColorTags(Integer postImageId) {
        getImage(postImageId);
        return imageColorRepository.findColorTags(postImageId);
    }

    public List<ProductThemeTagDto> getThemeTags(Integer postImageId) {
        getImage(postImageId);
        return imageThemeRepository.findThemeTags(postImageId);
    }

    // 사진 id별 색상·테마 이름 (목록 화면용)
    public Map<Integer, List<String>> getColorNames(List<Integer> postImageIds) {
        return postImageIds.isEmpty() ? Map.of() : group(imageColorRepository.findColorNames(postImageIds));
    }

    public Map<Integer, List<String>> getThemeNames(List<Integer> postImageIds) {
        return postImageIds.isEmpty() ? Map.of() : group(imageThemeRepository.findThemeNames(postImageIds));
    }

    // 요청 목록으로 전체 교체. 그대로 둔 AI 태그만 AI로 남고, 바꾸거나 추가한 태그는 직접 입력(false)
    @Transactional
    public void replaceTags(Integer postImageId, List<ProductColorTagRequest> colors, List<Integer> themeIds) {
        // 작품 행을 잠근다. 작성자의 작품 수정도 같은 행을 잠가서, 대표 사진 태그를 지우고 넣는 작업이 겹치지 않는다
        PostImage image = getImage(postImageId);
        postRepository.findByIdForUpdate(image.getPost().getId())
            .filter(post -> post.getStatus() != PostStatus.DELETED)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "작품 사진을 찾을 수 없어요."));
        productTagService.validateColors(colors);
        productTagService.validateThemes(themeIds);

        // 지우기 전에 기존 값을 기억해 둔다 (출처 유지 판단용)
        Map<Integer, ImageColor> oldColors = imageColorRepository.findAllByPostImageId(postImageId).stream()
            .collect(Collectors.toMap(ImageColor::getColorId, color -> color));
        Map<Integer, Boolean> oldThemes = imageThemeRepository.findAllByPostImageId(postImageId).stream()
            .collect(Collectors.toMap(ImageTheme::getThemeId, ImageTheme::isAi));

        imageColorRepository.deleteAllByPostImageIdInBulk(postImageId);
        imageThemeRepository.deleteAllByPostImageIdInBulk(postImageId);

        imageColorRepository.saveAll(colors.stream()
            .map(c -> new ImageColor(postImageId, c.colorId(), c.colorType(), c.colorRatio(),
                keepsAi(oldColors.get(c.colorId()), c)))
            .toList());
        imageThemeRepository.saveAll(themeIds.stream()
            .map(themeId -> new ImageTheme(postImageId, themeId, oldThemes.getOrDefault(themeId, false)))
            .toList());
    }

    // 색상/구분/비율이 모두 그대로인 AI 태그만 그대로 남긴다
    private boolean keepsAi(ImageColor old, ProductColorTagRequest request) {
        return old != null && old.isAi()
            && old.getColorType() == request.colorType()
            && old.getColorRatio().compareTo(request.colorRatio()) == 0;
    }

    private Map<Integer, List<String>> group(List<ImageTagNameDto> tags) {
        return tags.stream().collect(Collectors.groupingBy(
            ImageTagNameDto::postImageId,
            Collectors.mapping(ImageTagNameDto::name, Collectors.toList())));
    }
}
