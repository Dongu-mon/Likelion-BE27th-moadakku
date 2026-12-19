package com.moadakku.post.service;

import com.moadakku.post.entity.Post;
import com.moadakku.post.entity.PostImage;
import com.moadakku.post.entity.PostLike;
import com.moadakku.post.enums.PostStatus;
import com.moadakku.post.dto.PostLikeResponseDto;
import com.moadakku.post.dto.PostResponseDetailDto;
import com.moadakku.post.repository.PostImageRepository;
import com.moadakku.post.repository.PostLikeRepository;
import com.moadakku.post.repository.PostRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@Transactional(readOnly = true)
public class PostService {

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
    public Post createPost(Post post, List<MultipartFile> imageFiles) {
        List<MultipartFile> validFiles = normalizeImageFiles(imageFiles);
        validateImages(validFiles);

        List<SavedImageAsset> savedAssets = new ArrayList<>(validFiles.size());
        try {
            for (int i = 0; i < validFiles.size(); i++) {
                savedAssets.add(saveImageFile(validFiles.get(i), i));
            }

            Post savedPost = postRepository.save(post);
            List<PostImage> postImages = savedAssets.stream()
                    .map(asset -> new PostImage(savedPost, asset.imageUrl(), asset.sortOrder()))
                    .toList();

            postImageRepository.saveAll(postImages);
            return savedPost;
        } catch (RuntimeException e) {
            deleteAssetsQuietly(savedAssets);
            throw e;
        }
    }

    @Transactional
    public void updatePost(Integer postId, String content, String tag) {
        Post findPost = postRepository.findById(postId)
                .orElseThrow(() -> new IllegalArgumentException("게시글이 없습니다"));
        findPost.update(content, tag);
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

        List<String> imageUrls = postImageRepository.findAllByPostIdOrderBySortOrderAscIdAsc(postId)
                .stream()
                .map(PostImage::getImageUrl)
                .toList();

        int likeCount = postLikeRepository.countByPostId(postId);
        return new PostResponseDetailDto(post.getContent(), imageUrls, likeCount);
    }

    private List<MultipartFile> normalizeImageFiles(List<MultipartFile> imageFiles) {
        if (imageFiles == null) {
            return List.of();
        }
        return imageFiles.stream()
                .filter(file -> file != null
                        && !(file.isEmpty() && (file.getOriginalFilename() == null || file.getOriginalFilename().isBlank())))
                .toList();
    }

    private void validateImages(List<MultipartFile> imageFiles) {
        if (imageFiles.isEmpty()) {
            throw new IllegalArgumentException("사진을 1장 이상 등록해 주세요.");
        }
        if (imageFiles.size() > maxFiles) {
            throw new IllegalArgumentException("사진은 최대 " + maxFiles + "장까지 올릴 수 있습니다.");
        }
        for (MultipartFile file : imageFiles) {
            validateImage(file);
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

    private record SavedImageAsset(String imageUrl, int sortOrder) {
    }
}