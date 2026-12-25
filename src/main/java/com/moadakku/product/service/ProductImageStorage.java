package com.moadakku.product.service;

import com.moadakku.product.exception.InvalidProductImageException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

// 직접 등록한 문구 사진 저장·삭제. 저장 위치는 {app.upload.dir}/products
@Slf4j
@Component
public class ProductImageStorage {

    private static final String URL_PREFIX = "/uploads/products/";
    private static final long MAX_SIZE = 10L * 1024 * 1024;
    private static final Map<String, String> ALLOWED_TYPES = Map.of(
        "jpg", "image/jpeg",
        "jpeg", "image/jpeg",
        "png", "image/png",
        "webp", "image/webp"
    );

    private final Path directory;

    public ProductImageStorage(@Value("${app.upload.dir}") String uploadDir) {
        this.directory = Path.of(uploadDir, "products").toAbsolutePath().normalize();
    }

    // 파일을 저장하고 화면에서 쓸 주소를 돌려준다
    public String store(MultipartFile image) {
        // 원래 파일명은 쓰지 않는다. 이름이 겹치거나 경로가 조작되는 것을 막기 위해서다
        String imageUrl = URL_PREFIX + UUID.randomUUID() + "." + extractExtension(image);

        try {
            Files.createDirectories(directory);
            image.transferTo(toFile(imageUrl));
        } catch (IOException exception) {
            // 쓰다가 실패하면 일부만 저장된 파일이 남을 수 있다
            delete(imageUrl);
            throw new UncheckedIOException("문구 사진을 저장하지 못했습니다.", exception);
        }
        return imageUrl;
    }

    // store가 돌려준 주소의 파일을 지운다
    public void delete(String imageUrl) {
        try {
            Files.deleteIfExists(toFile(imageUrl));
        } catch (IOException exception) {
            log.warn("문구 사진 파일을 지우지 못했습니다: {}", imageUrl, exception);
        }
    }

    private Path toFile(String imageUrl) {
        return directory.resolve(imageUrl.substring(URL_PREFIX.length()));
    }

    // 확장자와 파일 형식을 함께 검사한다
    private String extractExtension(MultipartFile image) {
        if (image == null || image.isEmpty() || image.getSize() > MAX_SIZE) {
            throw new InvalidProductImageException();
        }

        String extension = StringUtils.getFilenameExtension(image.getOriginalFilename());
        extension = extension == null ? "" : extension.toLowerCase(Locale.ROOT);
        String expectedType = ALLOWED_TYPES.get(extension);
        if (expectedType == null || !expectedType.equalsIgnoreCase(image.getContentType())) {
            throw new InvalidProductImageException();
        }
        return extension;
    }
}
