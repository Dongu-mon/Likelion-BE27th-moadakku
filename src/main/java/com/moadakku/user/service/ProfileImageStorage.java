package com.moadakku.user.service;

import com.moadakku.user.exception.InvalidProfileImageException;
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

// 프로필 사진 파일 저장·삭제. 저장 위치는 {app.upload.dir}/profiles
@Slf4j
@Component
public class ProfileImageStorage {

    private static final String URL_PREFIX = "/uploads/profiles/";
    private static final long MAX_SIZE = 10L * 1024 * 1024;
    private static final Map<String, String> ALLOWED_TYPES = Map.of(
        "jpg", "image/jpeg",
        "jpeg", "image/jpeg",
        "png", "image/png",
        "webp", "image/webp"
    );

    private final Path directory;

    public ProfileImageStorage(@Value("${app.upload.dir}") String uploadDir) {
        this.directory = Path.of(uploadDir, "profiles").toAbsolutePath().normalize();
    }

    // 파일을 저장하고 화면에서 쓸 주소를 돌려준다
    public String store(MultipartFile image) {
        String extension = extractExtension(image);
        // 원래 파일명은 쓰지 않는다. 이름이 겹치거나 경로가 조작되는 것을 막기 위해서다
        String fileName = UUID.randomUUID() + "." + extension;

        try {
            Files.createDirectories(directory);
            image.transferTo(directory.resolve(fileName));
        } catch (IOException exception) {
            // 쓰다가 실패하면 일부만 저장된 파일이 남을 수 있다
            delete(URL_PREFIX + fileName);
            throw new UncheckedIOException("프로필 사진을 저장하지 못했습니다.", exception);
        }
        return URL_PREFIX + fileName;
    }

    // 우리가 저장한 프로필 사진만 지운다. 지우지 못해도 프로필 수정은 실패시키지 않는다
    public void delete(String imageUrl) {
        if (imageUrl == null || !imageUrl.startsWith(URL_PREFIX)) {
            return;
        }
        Path file = directory.resolve(imageUrl.substring(URL_PREFIX.length())).normalize();
        if (!file.startsWith(directory)) {
            return;
        }
        try {
            Files.deleteIfExists(file);
        } catch (IOException exception) {
            log.warn("프로필 사진 파일을 지우지 못했습니다: {}", file, exception);
        }
    }

    private String extractExtension(MultipartFile image) {
        String extension = StringUtils.getFilenameExtension(image.getOriginalFilename());
        extension = extension == null ? "" : extension.toLowerCase(Locale.ROOT);
        String expectedType = ALLOWED_TYPES.get(extension);

        if (expectedType == null
                || !expectedType.equalsIgnoreCase(image.getContentType())
                || image.isEmpty()
                || image.getSize() > MAX_SIZE) {
            throw new InvalidProfileImageException();
        }
        return extension;
    }
}
