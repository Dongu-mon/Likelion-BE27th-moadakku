package com.moadakku.common.support;

import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.Locale;
import java.util.Map;

public final class UploadImageValidation {

    private static final long MAX_SIZE = 10L * 1024 * 1024;
    private static final Map<String, String> ALLOWED_TYPES = Map.of(
        "jpg", "image/jpeg",
        "jpeg", "image/jpeg",
        "png", "image/png",
        "webp", "image/webp"
    );

    private UploadImageValidation() {
    }

    public static String validatedExtension(MultipartFile image) {
        if (image == null || image.isEmpty() || image.getSize() > MAX_SIZE) {
            return null;
        }

        String extension = StringUtils.getFilenameExtension(image.getOriginalFilename());
        extension = extension == null ? "" : extension.toLowerCase(Locale.ROOT);
        String expectedType = ALLOWED_TYPES.get(extension);
        if (expectedType == null || !expectedType.equalsIgnoreCase(image.getContentType())) {
            return null;
        }
        return extension;
    }
}
