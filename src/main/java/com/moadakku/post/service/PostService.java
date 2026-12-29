package com.moadakku.post.service;

import com.moadakku.comment.enums.CommentStatus;
import com.moadakku.comment.repository.CommentRepository;
import com.moadakku.notification.event.NotificationEvent;
import com.moadakku.post.dto.*;
import com.moadakku.post.entity.ImageColor;
import com.moadakku.post.entity.ImageTheme;
import com.moadakku.post.entity.Post;
import com.moadakku.post.entity.PostImage;
import com.moadakku.post.entity.PostLike;
import com.moadakku.post.enums.PostStatus;
import com.moadakku.post.exception.InvalidPostImageException;
import com.moadakku.post.exception.InvalidPostTagException;
import com.moadakku.post.repository.ImageColorRepository;
import com.moadakku.post.repository.ImageThemeRepository;
import com.moadakku.post.repository.PostImageRepository;
import com.moadakku.post.repository.PostLikeRepository;
import com.moadakku.post.repository.PostRepository;
import com.moadakku.product.dto.ProductColorTagDto;
import com.moadakku.product.dto.ProductThemeTagDto;
import com.moadakku.product.enums.ProductColorType;
import com.moadakku.sns.entity.PostScrap;
import com.moadakku.sns.exception.BlockedUserException;
import com.moadakku.sns.repository.BlockRepository;
import com.moadakku.sns.repository.PostScrapRepository;
import com.moadakku.tag.dto.TagResponseDto;
import com.moadakku.tag.enums.TagType;
import com.moadakku.tag.service.TagService;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.UserStatus;
import com.moadakku.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class PostService {

    public record DownloadedImage(
        Resource resource,
        String contentType,
        String downloadFilename
    ) {
    }

    private static final int PAGE_SIZE = 20;
    private static final long MAX_IMAGE_SIZE_BYTES = 10L * 1024 * 1024; // 10MB
    private static final int MAX_COLOR_COUNT = 5;
    private static final int MAX_THEME_COUNT = 3;
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of("image/jpeg", "image/png", "image/webp");

    private final PostRepository postRepository;
    private final PostImageRepository postImageRepository;
    private final ImageColorRepository imageColorRepository;
    private final ImageThemeRepository imageThemeRepository;
    private final PostLikeRepository postLikeRepository;
    private final UserRepository userRepository;
    private final CommentRepository commentRepository;
    private final PostScrapRepository scrapRepository;
    private final BlockRepository blockRepository;
    private final TagService tagService;
    private final ApplicationEventPublisher eventPublisher;
    private final Path uploadDir;
    private final int maxFiles;

    public PostService(
        PostRepository postRepository,
        PostImageRepository postImageRepository,
        ImageColorRepository imageColorRepository,
        ImageThemeRepository imageThemeRepository,
        PostLikeRepository postLikeRepository,
        UserRepository userRepository,
        CommentRepository commentRepository,
        PostScrapRepository scrapRepository,
        BlockRepository blockRepository,
        TagService tagService,
        ApplicationEventPublisher eventPublisher,
        @Value("${app.upload.dir:uploads/posts}") String uploadDir,
        @Value("${app.upload.max-files:10}") int maxFiles
    ) {
        this.postRepository = postRepository;
        this.postImageRepository = postImageRepository;
        this.imageColorRepository = imageColorRepository;
        this.imageThemeRepository = imageThemeRepository;
        this.postLikeRepository = postLikeRepository;
        this.userRepository = userRepository;
        this.commentRepository = commentRepository;
        this.scrapRepository = scrapRepository;
        this.blockRepository = blockRepository;
        this.tagService = tagService;
        this.eventPublisher = eventPublisher;
        this.uploadDir = Paths.get(uploadDir).toAbsolutePath().normalize();
        this.maxFiles = maxFiles;
    }

    // analyzedTags는 AI가 추천한 태그다. AI 자동 태깅을 하지 않았으면 비어 있다
    @Transactional
    public Post createPost(Integer userId, PostRequestDto requestDto, List<TagResponseDto> analyzedTags) {
        if (requestDto == null) {
            throw new IllegalStateException("요청 데이터가 비어 있습니다");
        }
        User author = findActiveUser(userId);
        List<PostRequestDto.ImageItem> validItems = normalizeImageItems(requestDto.getItems());
        if (validItems.isEmpty()) {
            throw new InvalidPostImageException("작품 사진은 최소 1장 이상 업로드해야 합니다.");
        }
        validateImageItems(validItems);
        List<Integer> colorIds = distinctIds(requestDto.getColorIds());
        List<Integer> themeIds = distinctIds(requestDto.getThemeIds());
        validateTags(colorIds, themeIds);

        List<SavedImageAsset> savedAssets = new ArrayList<>(validItems.size());

        try {
            for (int i = 0; i < validItems.size(); i++) {
                PostRequestDto.ImageItem item = validItems.get(i);
                SavedImageAsset saved = saveImageFile(item.getFile(), i);
                savedAssets.add(saved);
            }

            Post post = new Post(author, requestDto.getContent(), PostStatus.ACTIVE);
            Post savedPost = postRepository.save(post);

            List<PostImage> postImages = savedAssets.stream()
                .map(asset -> new PostImage(
                    savedPost,
                    asset.imageUrl(),
                    asset.sortOrder()
                ))
                .toList();

            postImageRepository.saveAll(postImages);
            saveTags(postImages.getFirst().getId(), colorIds, themeIds, analyzedTags);
            return savedPost;
        } catch (RuntimeException e) {
            deleteAssetsQuietly(savedAssets);
            throw e;
        }
    }

    // 대표 사진(첫 번째 사진)에 태그를 저장한다. 처음 고른 색상이 대표 색상이다
    private void saveTags(Integer postImageId, List<Integer> colorIds, List<Integer> themeIds,
                          List<TagResponseDto> analyzedTags) {
        Map<Integer, BigDecimal> ratios = tagService.getColorRatios(colorIds, analyzedTags);
        imageColorRepository.saveAll(colorIds.stream().map(colorId -> new ImageColor(postImageId, colorId,
            colorId.equals(colorIds.getFirst()) ? ProductColorType.MAIN : ProductColorType.SUB,
            ratios.get(colorId), tagService.isAnalyzed(analyzedTags, TagType.COLOR, colorId))).toList());
        imageThemeRepository.saveAll(themeIds.stream().map(themeId -> new ImageTheme(postImageId, themeId,
            tagService.isAnalyzed(analyzedTags, TagType.THEME, themeId))).toList());
    }

    // 대표 사진의 태그를 새로 고른 태그로 바꾼다. 그대로 둔 AI 태그는 비율과 AI 표시를 지킨다
    private void updateTags(Integer postImageId, List<Integer> colorIds, List<Integer> themeIds) {
        List<ProductColorTagDto> colors = imageColorRepository.findColorTags(postImageId);
        List<ProductThemeTagDto> themes = imageThemeRepository.findThemeTags(postImageId);
        if (colorIds.equals(colors.stream().map(ProductColorTagDto::colorId).toList())
            && themeIds.equals(themes.stream().map(ProductThemeTagDto::themeId).toList())) {
            return;
        }

        List<TagResponseDto> analyzedTags = new ArrayList<>();
        colors.stream().filter(ProductColorTagDto::isAi).forEach(color -> analyzedTags.add(
            new TagResponseDto(color.colorId(), color.name(), TagType.COLOR, color.colorType(), color.colorRatio())));
        themes.stream().filter(ProductThemeTagDto::isAi).forEach(theme -> analyzedTags.add(
            new TagResponseDto(theme.themeId(), theme.name(), TagType.THEME, null, null)));

        imageColorRepository.deleteAllByPostImageIdInBulk(postImageId);
        imageThemeRepository.deleteAllByPostImageIdInBulk(postImageId);
        saveTags(postImageId, colorIds, themeIds, analyzedTags);
    }

    private void validateTags(List<Integer> colorIds, List<Integer> themeIds) {
        if (colorIds.isEmpty() || themeIds.isEmpty()) {
            throw new InvalidPostTagException("색상과 테마를 각각 1개 이상 골라 주세요.");
        }
        if (colorIds.size() > MAX_COLOR_COUNT || themeIds.size() > MAX_THEME_COUNT) {
            throw new InvalidPostTagException(
                "색상은 " + MAX_COLOR_COUNT + "개, 테마는 " + MAX_THEME_COUNT + "개까지 고를 수 있습니다.");
        }
        if (!tagService.existsAll(colorIds, themeIds)) {
            throw new InvalidPostTagException("목록에 없는 색상이나 테마입니다.");
        }
    }

    // 고르지 않았으면 null이 오므로 빈 목록으로 바꾸고, 빈 값과 같은 태그를 뺀다
    private List<Integer> distinctIds(List<Integer> ids) {
        return ids == null ? List.of() : ids.stream().filter(Objects::nonNull).distinct().toList();
    }

    @Transactional
    public void updatePost(Integer postId, Integer userId, PostRequestDto requestDto) {
        if (requestDto == null) {
            throw new IllegalStateException("요청 데이터가 비어 있습니다");
        }
        // 작품 행을 잠근다. 수정이 동시에 두 번 들어오면 대표 사진 태그를 둘 다 지우고 둘 다 넣어 500이 났다
        Post findPost = postRepository.findByIdForUpdate(postId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "존재하지 않는 작품입니다."));
        assertCanModify(findPost, userId);
        findPost.update(requestDto.getContent());

        // 태그는 대표 사진에 붙으므로 사진이 없는 예전 작품은 내용만 고친다
        List<PostImage> images = postImageRepository.findAllByPostIdOrderBySortOrderAscIdAsc(postId);
        if (!images.isEmpty()) {
            List<Integer> colorIds = distinctIds(requestDto.getColorIds());
            List<Integer> themeIds = distinctIds(requestDto.getThemeIds());
            validateTags(colorIds, themeIds);
            updateTags(images.getFirst().getId(), colorIds, themeIds);
        }
    }

    @Transactional
    public void deletePost(Integer postId, Integer userId) {
        Post findPost = postRepository.findById(postId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "존재하지 않는 작품입니다."));
        assertCanModify(findPost, userId);
        findPost.delete();
    }

    // 좋아요 등록. 이미 눌렀으면 그대로 둔다
    @Transactional
    public PostLikeResponseDto like(Integer postId, Integer userId) {
        User user = lockUser(userId);
        Post post = findViewablePost(postId, userId);

        if (!postLikeRepository.existsByPostIdAndUserId(postId, userId)) {
            PostLike postLike = postLikeRepository.save(new PostLike(post, user));
            // 작품 작성자에게 좋아요 알림. 이미 누른 상태면 다시 알리지 않는다
            eventPublisher.publishEvent(NotificationEvent.like(postLike));
        }
        return new PostLikeResponseDto(postId, true, postLikeRepository.countByPostId(postId));
    }

    // 좋아요 취소. 누르지 않은 상태면 그대로 둔다
    @Transactional
    public PostLikeResponseDto unlike(Integer postId, Integer userId) {
        lockUser(userId);
        findActivePost(postId);

        postLikeRepository.findByPostIdAndUserId(postId, userId).ifPresent(postLikeRepository::delete);
        return new PostLikeResponseDto(postId, false, postLikeRepository.countByPostId(postId));
    }

    // 같은 회원의 좋아요 요청이 동시에 오면 차례로 처리하도록 회원을 먼저 잠근다
    private User lockUser(Integer userId) {
        userRepository.findByIdForUpdate(userId);
        return findActiveUser(userId);
    }

    private Post findActivePost(Integer postId) {
        return postRepository.findByIdAndStatusAndUser_Status(postId, PostStatus.ACTIVE, UserStatus.ACTIVE)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "존재하지 않는 작품입니다."));
    }

    // 차단한 사이인 회원의 작품은 볼 수 없고 좋아요도 누를 수 없다
    private Post findViewablePost(Integer postId, Integer userId) {
        Post post = findActivePost(postId);
        Integer authorId = post.getUser().getId();
        if (blockRepository.existsBetween(userId, authorId)) {
            throw new BlockedUserException(authorId);
        }
        return post;
    }

    public Page<Post> getPostsByMonth(int page) {
        int pageNumber = Math.max(page, 0);
        Sort sort = Sort.by(
            Sort.Order.desc("createdAt"),
            Sort.Order.desc("id")
        );

        Pageable pageable = PageRequest.of(pageNumber, PAGE_SIZE, sort);
        return postRepository.findAllByStatusAndUser_Status(PostStatus.ACTIVE, UserStatus.ACTIVE, pageable);
    }

    public PostResponseDetailDto getPostDetail(Integer postId, Integer userId) {
        Post post = findViewablePost(postId, userId);

        List<PostResponseDetailDto.PostImageResponseDto> images =
            postImageRepository.findAllByPostIdOrderBySortOrderAscIdAsc(postId)
                .stream()
                .map(img -> new PostResponseDetailDto.PostImageResponseDto(
                    img.getId(), img.getImageUrl(), img.getSortOrder()))
                .toList();

        // 태그는 대표 사진(첫 번째 사진)에만 있다
        List<ProductColorTagDto> colors = images.isEmpty() ? List.of()
            : imageColorRepository.findColorTags(images.getFirst().getId());
        List<ProductThemeTagDto> themes = images.isEmpty() ? List.of()
            : imageThemeRepository.findThemeTags(images.getFirst().getId());

        int likeCount = postLikeRepository.countByPostId(postId);
        boolean liked = userId != null && postLikeRepository.existsByPostIdAndUserId(postId, userId);
        boolean scrapped = userId != null && scrapRepository.existsByPostIdAndUserId(postId, userId);   // ← 추가

        // 작성자 본인 또는 관리자만 수정/삭제 (assertCanModify 와 같은 기준)
        boolean editable = userId != null && (post.isOwnedBy(userId)
            || userRepository.findById(userId).map(User::isAdmin).orElse(false));

        long commentCount = commentRepository.countByPost_IdAndStatus(postId, CommentStatus.ACTIVE);

        String nickname = post.getUser() != null ? post.getUser().getNickname() : "알 수 없음";
        String profileImageUrl = post.getUser() != null ? post.getUser().getProfileImageUrl() : null;
        return new PostResponseDetailDto(
            post.getId(), post.getContent(), nickname, profileImageUrl, post.getCreatedAt(),
            images, colors, themes, likeCount, liked, scrapped, editable, commentCount
        );
    }

    @Transactional(readOnly = true)
    public Page<PostSummaryDto> getPostSummaries(int page, Integer userId, String keyword, Integer colorId, Integer themeId) {
        int pageNumber = Math.max(page, 0);
        Pageable pageable = PageRequest.of(
            pageNumber,
            20,
            Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))
        );

        Page<Post> postPage = postRepository.findFeed(PostStatus.ACTIVE, UserStatus.ACTIVE, userId,
            normalizeKeyword(keyword), colorId, themeId, pageable);
        return toSummaryPage(postPage, pageable, userId);
    }

    @Transactional(readOnly = true)
    public Page<PostSummaryDto> getUserProfileSummaries(Integer authorId, Integer viewerId, int page) {
        Pageable pageable = PageRequest.of(
            Math.max(page, 0),
            PAGE_SIZE,
            Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))
        );
        Page<Post> postPage = postRepository.findAllByUserIdAndStatus(authorId, PostStatus.ACTIVE, pageable);
        return toSummaryPage(postPage, pageable, viewerId);
    }

    @Transactional(readOnly = true)
    public Page<PostSummaryDto> getMyPostSummaries(Integer userId, int page) {
        Pageable pageable = PageRequest.of(
            Math.max(page, 0),
            PAGE_SIZE,
            Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))
        );
        Page<Post> postPage = postRepository.findAllByUserIdAndStatus(userId, PostStatus.ACTIVE, pageable);
        return toSummaryPage(postPage, pageable, userId);
    }

    @Transactional(readOnly = true)
    public Page<PostSummaryDto> getFollowingPostSummaries(Integer userId, int page, String keyword, Integer colorId, Integer themeId) {
        Pageable pageable = PageRequest.of(
            Math.max(page, 0),
            PAGE_SIZE,
            Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))
        );
        Page<Post> postPage = postRepository.findFollowingFeed(
            PostStatus.ACTIVE, UserStatus.ACTIVE, userId, normalizeKeyword(keyword), colorId, themeId, pageable);
        return toSummaryPage(postPage, pageable, userId);
    }

    // 검색어가 없거나 공백뿐이면 검색하지 않고 전체 목록을 보여 준다
    private String normalizeKeyword(String keyword) {
        return keyword == null || keyword.isBlank() ? null : keyword.strip();
    }


    // PostService
    @Transactional(readOnly = true)
    public Page<PostSummaryDto> getScrappedPostSummaries(Integer userId, int page) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), PAGE_SIZE);
        Page<Post> postPage = scrapRepository
            .findMyScraps(userId, PostStatus.ACTIVE, UserStatus.ACTIVE, pageable)
            .map(PostScrap::getPost);
        return toSummaryPage(postPage, pageable, userId);
    }

    private Page<PostSummaryDto> toSummaryPage(Page<Post> postPage, Pageable pageable, Integer userId) {
        List<Post> posts = postPage.getContent();
        if (posts.isEmpty()) {
            return Page.empty(pageable);
        }

        List<Integer> postIds = posts.stream().map(Post::getId).toList();
        Map<Integer, PostImage> thumbnailByPostId = new LinkedHashMap<>();

        for (PostImage image : postImageRepository.findAllByPostIdInOrderBySortOrderAscIdAsc(postIds)) {
            thumbnailByPostId.putIfAbsent(image.getPost().getId(), image);
        }

        // 좋아요 수: 한 번에 조회
        Map<Integer, Long> likeCountByPostId = new HashMap<>();
        for (PostLikeRepository.LikeCount row : postLikeRepository.countByPostIds(postIds)) {
            likeCountByPostId.put(row.getPostId(), row.getCnt());
        }

        Set<Integer> likedPostIds = userId == null
            ? Set.of()
            : new HashSet<>(postLikeRepository.findLikedPostIds(userId, postIds));

        Set<Integer> scrappedPostIds = userId == null
            ? Set.of()
            : new HashSet<>(scrapRepository.findScrappedPostIds(userId, postIds));

        Map<Integer, Long> commentCountByPostId = new HashMap<>();
        for (CommentRepository.CommentCount row :
            commentRepository.countByPostIds(postIds, CommentStatus.ACTIVE)) {
            commentCountByPostId.put(row.getPostId(), row.getCnt());
        }

        List<Integer> thumbnailIds = thumbnailByPostId.values().stream().map(PostImage::getId).toList();
        Map<Integer, List<String>> colorNamesByImageId = thumbnailIds.isEmpty() ? Map.of()
            : groupByImage(imageColorRepository.findColorNames(thumbnailIds));
        Map<Integer, List<String>> themeNamesByImageId = thumbnailIds.isEmpty() ? Map.of()
            : groupByImage(imageThemeRepository.findThemeNames(thumbnailIds));


        return postPage.map(post -> {
            PostImage thumb = thumbnailByPostId.get(post.getId());
            return PostSummaryDto.from(
                post,
                thumb != null ? thumb.getImageUrl() : null,
                likeCountByPostId.getOrDefault(post.getId(), 0L),
                commentCountByPostId.getOrDefault(post.getId(), 0L),
                likedPostIds.contains(post.getId()),
                scrappedPostIds.contains(post.getId()),
                thumb != null ? colorNamesByImageId.getOrDefault(thumb.getId(), List.of()) : List.of(),
                thumb != null ? themeNamesByImageId.getOrDefault(thumb.getId(), List.of()) : List.of()
            );
        });
    }

    private Map<Integer, List<String>> groupByImage(List<ImageTagNameDto> tags) {
        return tags.stream().collect(Collectors.groupingBy(
            ImageTagNameDto::postImageId,
            Collectors.mapping(ImageTagNameDto::name, Collectors.toList())));
    }

    public DownloadedImage downloadImage(Integer postId, Integer imageId, Integer userId) {
        findViewablePost(postId, userId);

        PostImage postImage = postImageRepository.findByIdAndPostId(imageId, postId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "이미지가 존재하지 않습니다"));

        String storedFileName = extractFileNameFromUrl(postImage.getImageUrl());
        if (storedFileName.isBlank()) {
            throw new IllegalStateException("잘못된 이미지 경로입니다.");
        }

        Path filePath = uploadDir.resolve(storedFileName).normalize();
        if (!filePath.startsWith(uploadDir)) {
            throw new IllegalArgumentException("접근할 수 없는 파일 경로입니다.");
        }

        // DB에는 있는데 서버에 사진 파일이 없으면 500이 아니라 404로 응답한다
        if (!Files.exists(filePath) || !Files.isReadable(filePath)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "사진 파일을 찾을 수 없습니다.");
        }

        try {
            Resource resource = new UrlResource(filePath.toUri());
            if (!resource.exists() || !resource.isReadable()) {
                throw new IllegalStateException("이미지 파일을 읽을 수 없습니다.");
            }

            String contentType = Files.probeContentType(filePath);
            if (contentType == null || contentType.isBlank()) {
                contentType = resolveContentTypeByExtension(extractExtension(storedFileName));
            }

            String downloadFilename = "post-" + postId + "-image-" + postImage.getSortOrder()
                + "." + extractExtension(storedFileName);
            return new DownloadedImage(resource, contentType, downloadFilename);
        } catch (IOException e) {
            throw new IllegalStateException("이미지 다운로드 준비에 실패했습니다.", e);
        }
    }

    private User findActiveUser(Integer userId) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new IllegalArgumentException("회원 정보를 찾을 수 없습니다"));
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new IllegalStateException("이용할 수 없는 회원 상태입니다");
        }
        return user;
    }

    // 작성자 본인 또는 관리자만 수정/삭제 가능
    private void assertCanModify(Post post, Integer userId) {
        if (post.isOwnedBy(userId)) {
            return;
        }
        User requester = userRepository.findById(userId)
            .orElseThrow(() -> new IllegalArgumentException("회원 정보를 찾을 수 없습니다"));
        if (!requester.isAdmin()) {
            throw new AccessDeniedException("본인이 작성한 게시글만 수정/삭제할 수 있습니다");
        }
    }

    private String resolveContentTypeByExtension(String extension) {
        return switch (extension) {
            case "jpg", "jpeg" -> "image/jpeg";
            case "png" -> "image/png";
            case "webp" -> "image/webp";
            default -> "application/octet-stream";
        };
    }

    private List<PostRequestDto.ImageItem> normalizeImageItems(List<PostRequestDto.ImageItem> items) {
        if (items == null) {
            return List.of();
        }
        return items.stream()
            .filter(item -> item != null && item.getFile() != null
                && !(item.getFile().isEmpty()
                && (item.getFile().getOriginalFilename() == null
                || item.getFile().getOriginalFilename().isBlank())))
            .toList();
    }

    private void validateImageItems(List<PostRequestDto.ImageItem> items) {
        if (items.isEmpty()) {
            throw new InvalidPostImageException("사진을 1장 이상 등록해 주세요.");
        }
        if (items.size() > maxFiles) {
            throw new InvalidPostImageException("사진은 최대 " + maxFiles + "장까지 올릴 수 있습니다.");
        }
        for (PostRequestDto.ImageItem item : items) {
            validateImage(item.getFile());
        }
    }

    private void validateImage(MultipartFile imageFile) {
        if (imageFile == null || imageFile.isEmpty()) {
            throw new InvalidPostImageException("사진을 등록해 주세요.");
        }
        if (imageFile.getSize() > MAX_IMAGE_SIZE_BYTES) {
            throw new InvalidPostImageException("10MB 이하의 jpg, png, webp만 올릴 수 있습니다.");
        }

        String extension = extractExtension(imageFile.getOriginalFilename());
        String contentType = imageFile.getContentType();
        boolean isAllowedExtension = ALLOWED_EXTENSIONS.contains(extension);
        boolean isAllowedContentType = contentType != null
            && ALLOWED_CONTENT_TYPES.contains(contentType.toLowerCase(Locale.ROOT));

        if (!isAllowedExtension || !isAllowedContentType) {
            throw new InvalidPostImageException("10MB 이하의 jpg, png, webp만 올릴 수 있습니다.");
        }
    }

    private SavedImageAsset saveImageFile(MultipartFile imageFile, int sortOrder) {
        String extension = extractExtension(imageFile.getOriginalFilename());
        String savedFileName = UUID.randomUUID() + "." + extension;

        try {
            Files.createDirectories(uploadDir);
            Path targetPath = uploadDir.resolve(savedFileName).normalize();
            imageFile.transferTo(targetPath);
            return new SavedImageAsset("/uploads/posts/" + savedFileName, sortOrder);
        } catch (IOException e) {
            deleteImageFileQuietly(savedFileName);
            throw new IllegalStateException("이미지 파일 저장에 실패했습니다.", e);
        }
    }

    private void deleteAssetsQuietly(List<SavedImageAsset> assets) {
        for (SavedImageAsset asset : assets) {
            deleteImageFileQuietly(extractFileNameFromUrl(asset.imageUrl()));
        }
    }

    private void deleteImageFileQuietly(String savedFileName) {
        if (savedFileName == null || savedFileName.isBlank()) {
            return;
        }
        try {
            Files.deleteIfExists(uploadDir.resolve(savedFileName).normalize());
        } catch (IOException ignored) {
            // 롤백 예외가 원본 예외를 덮지 않도록 무시
        }
    }

    private String extractExtension(String originalFilename) {
        if (originalFilename == null || !originalFilename.contains(".")) {
            return "";
        }
        return originalFilename.substring(originalFilename.lastIndexOf('.') + 1)
            .toLowerCase(Locale.ROOT);
    }

    private String extractFileNameFromUrl(String imageUrl) {
        if (imageUrl == null || !imageUrl.contains("/")) {
            return "";
        }
        return imageUrl.substring(imageUrl.lastIndexOf('/') + 1);
    }

    private record SavedImageAsset(
        String imageUrl,
        int sortOrder
    ) {
    }

    // 관리자 대시보드용: 게시글 수 반환
    public long countPosts() {
        return postRepository.countByStatusNot(PostStatus.DELETED);
    }
}
