package com.moadakku.post.service;

import com.moadakku.post.dto.PostRequestDto;
import com.moadakku.post.dto.PostResponseDetailDto;
import com.moadakku.post.dto.PostSummaryDto;
import com.moadakku.post.entity.Post;
import com.moadakku.post.entity.PostImage;
import com.moadakku.post.enums.PostStatus;
import com.moadakku.post.repository.PostImageRepository;
import com.moadakku.post.repository.PostLikeRepository;
import com.moadakku.post.repository.PostRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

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
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of("image/jpeg", "image/png", "image/webp");

    private final PostRepository postRepository;
    private final PostImageRepository postImageRepository;
    private final PostLikeRepository postLikeRepository;
    private final Path uploadDir;
    private final int maxFiles;

    public PostService(
            PostRepository postRepository,
            PostImageRepository postImageRepository,
            PostLikeRepository postLikeRepository,
            @Value("${app.upload.dir:uploads/posts}") String uploadDir,
            @Value("${app.upload.max-files:10}") int maxFiles
    ) {
        this.postRepository = postRepository;
        this.postImageRepository = postImageRepository;
        this.postLikeRepository = postLikeRepository;
        this.uploadDir = Paths.get(uploadDir).toAbsolutePath().normalize();
        this.maxFiles = maxFiles;
    }

    @Transactional
    public Post createPost(PostRequestDto requestDto) {
        if (requestDto == null) {
            throw new IllegalStateException("요청 데이터가 비어 있습니다");
        }
        List<PostRequestDto.ImageItem> validItems = normalizeImageItems(requestDto.getItems());
        if (validItems.isEmpty()) {
            throw new IllegalArgumentException("작품 사진은 최소 1장 이상 업로드해야 합니다.");
        }
        validateImageItems(validItems);

        List<SavedImageAsset> savedAssets = new ArrayList<>(validItems.size());

        try {
            for (int i = 0; i < validItems.size(); i++) {
                PostRequestDto.ImageItem item = validItems.get(i);
                SavedImageAsset saved = saveImageFile(item.getFile(), i, item.getTheme(), item.getColor());
                savedAssets.add(saved);
            }

            Post post = new Post(requestDto.getContent(),PostStatus.ACTIVE);
            Post savedPost = postRepository.save(post);

            List<PostImage> postImages = savedAssets.stream()
                .map(asset -> new PostImage(
                    savedPost,
                    asset.imageUrl(),
                    asset.sortOrder(),
                    asset.theme(),
                    asset.color()
                ))
                .toList();

            postImageRepository.saveAll(postImages);
            return savedPost;
        } catch (RuntimeException e) {
            deleteAssetsQuietly(savedAssets);
            throw e;
        }
    }

    @Transactional
    public void updatePost(Integer postId, PostRequestDto requestDto) {
        if (requestDto == null) {
            throw new IllegalStateException("요청 데이터가 비어 있습니다");
        }
        Post findPost = postRepository.findById(postId)
            .orElseThrow(() -> new IllegalArgumentException("게시글이 없습니다"));
        findPost.update(requestDto.getContent());
    }

    @Transactional
    public void deletePost(Integer postId) {
        Post findPost = postRepository.findById(postId)
                .orElseThrow(() -> new IllegalArgumentException("게시글이 없습니다"));

        List<PostImage> images = postImageRepository.findAllByPostIdOrderBySortOrderAscIdAsc(postId);
        postImageRepository.deleteAllByPostId(postId);
        postRepository.delete(findPost);

        for (PostImage image : images) {
            deleteImageFileQuietly(extractFileNameFromUrl(image.getImageUrl()));
        }
    }

//    @Transactional
//    public PostLikeResponseDto toggleLike(Integer postId, User user) {
//        Post post = postRepository.findByIdAndStatus(postId, PostStatus.ACTIVE)
//                .orElseThrow(() -> new IllegalArgumentException("게시글이 존재하지 않습니다"));
//
//        boolean liked;
//        Optional<PostLike> existing = postLikeRepository.findByPostIdAndUserId(postId, user.getId());
//        if (existing.isPresent()) {
//            postLikeRepository.delete(existing.get());
//            liked = false;
//        } else {
//            postLikeRepository.save(new PostLike(post, user));
//            liked = true;
//        }
//
//        int likeCount = postLikeRepository.countByPostId(postId);
//        return new PostLikeResponseDto(postId, liked, likeCount);
//    }

    public Page<Post> getPostsByMonth(int page) {
        int pageNumber = Math.max(page, 0);
        Sort sort = Sort.by(
                Sort.Order.desc("createdAt"),
                Sort.Order.desc("id")
        );

        Pageable pageable = PageRequest.of(pageNumber, PAGE_SIZE, sort);
        return postRepository.findAllByStatus(PostStatus.ACTIVE, pageable);
    }

    public PostResponseDetailDto getPostDetail(Integer postId) {
        Post post = postRepository.findByIdAndStatus(postId, PostStatus.ACTIVE)
                .orElseThrow(() -> new IllegalArgumentException("게시글이 존재하지 않습니다"));

        List<PostResponseDetailDto.PostImageResponseDto> images =
            postImageRepository.findAllByPostIdOrderBySortOrderAscIdAsc(postId)
                .stream()
                .map(img -> new PostResponseDetailDto.PostImageResponseDto(
                    img.getId(),
                    img.getImageUrl(),
                    img.getSortOrder(),
                    img.getTheme(),
                    img.getColor()
                ))
                .toList();

        int likeCount = postLikeRepository.countByPostId(postId);
        return new PostResponseDetailDto(post.getContent(), images, likeCount);
    }

    @Transactional(readOnly = true)
    public Page<PostSummaryDto> getPostSummaries(int page) {
        int pageNumber = Math.max(page, 0);
        Pageable pageable = PageRequest.of(
            pageNumber,
            20,
            Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))
        );

        Page<Post> postPage = postRepository.findAllByStatus(PostStatus.ACTIVE, pageable);
        List<Post> posts = postPage.getContent();
        if (posts.isEmpty()) {
            return Page.empty(pageable);
        }

        List<Integer> postIds = posts.stream().map(Post::getId).toList();
        Map<Integer, PostImage> thumbnailByPostId = new LinkedHashMap<>();

        for (PostImage image : postImageRepository.findAllByPostIdInOrderBySortOrderAscIdAsc(postIds)) {
            Integer postId = image.getPost().getId();
            PostImage current = thumbnailByPostId.get(postId);

            if (current == null) {
                thumbnailByPostId.put(postId, image);
            } else if (current.getSortOrder() != 0 && image.getSortOrder() == 0) {
                // sortOrder == 0이 뒤늦게 오더라도 최우선 썸네일로 교체
                thumbnailByPostId.put(postId, image);
            }
        }

        return postPage.map(post -> {
            PostImage thumb = thumbnailByPostId.get(post.getId());
            return PostSummaryDto.from(
                post,
                thumb != null ? thumb.getImageUrl() : null,
                thumb != null ? thumb.getTheme() : null,
                thumb != null ? thumb.getColor() : null
            );
        });
    }

    public DownloadedImage downloadImage(Integer postId, Integer imageId) {
        postRepository.findByIdAndStatus(postId, PostStatus.ACTIVE)
            .orElseThrow(() -> new IllegalArgumentException("게시글이 존재하지 않습니다"));

        PostImage postImage = postImageRepository.findByIdAndPostId(imageId, postId)
            .orElseThrow(() -> new IllegalArgumentException("이미지가 존재하지 않습니다"));

        String storedFileName = extractFileNameFromUrl(postImage.getImageUrl());
        if (storedFileName.isBlank()) {
            throw new IllegalStateException("잘못된 이미지 경로입니다.");
        }

        Path filePath = uploadDir.resolve(storedFileName).normalize();
        if (!filePath.startsWith(uploadDir)) {
            throw new IllegalArgumentException("접근할 수 없는 파일 경로입니다.");
        }

        if (!Files.exists(filePath) || !Files.isReadable(filePath)) {
            throw new IllegalArgumentException("파일을 찾을 수 없습니다.");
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
            throw new IllegalArgumentException("사진을 1장 이상 등록해 주세요.");
        }
        if (items.size() > maxFiles) {
            throw new IllegalArgumentException("사진은 최대 " + maxFiles + "장까지 올릴 수 있습니다.");
        }
        for (PostRequestDto.ImageItem item : items) {
            validateImage(item.getFile());
        }
    }

    private void validateImage(MultipartFile imageFile) {
        if (imageFile == null || imageFile.isEmpty()) {
            throw new IllegalArgumentException("사진을 등록해 주세요.");
        }
        if (imageFile.getSize() > MAX_IMAGE_SIZE_BYTES) {
            throw new IllegalArgumentException("10MB 이하의 jpg, png, webp만 올릴 수 있습니다.");
        }

        String extension = extractExtension(imageFile.getOriginalFilename());
        String contentType = imageFile.getContentType();
        boolean isAllowedExtension = ALLOWED_EXTENSIONS.contains(extension);
        boolean isAllowedContentType = contentType != null
                && ALLOWED_CONTENT_TYPES.contains(contentType.toLowerCase(Locale.ROOT));

        if (!isAllowedExtension || !isAllowedContentType) {
            throw new IllegalArgumentException("10MB 이하의 jpg, png, webp만 올릴 수 있습니다.");
        }
    }

    private SavedImageAsset saveImageFile(MultipartFile imageFile, int sortOrder, String theme, String color) {
        String extension = extractExtension(imageFile.getOriginalFilename());
        String savedFileName = UUID.randomUUID() + "." + extension;

        try {
            Files.createDirectories(uploadDir);
            Path targetPath = uploadDir.resolve(savedFileName).normalize();
            imageFile.transferTo(targetPath);
            return new SavedImageAsset("/uploads/posts/" + savedFileName, sortOrder, theme, color);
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
        int sortOrder,
        String theme,
        String color
    ) {
    }
}
