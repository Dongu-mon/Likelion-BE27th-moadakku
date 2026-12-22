package com.moadakku.user.service;

import com.moadakku.user.exception.InvalidProfileImageException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProfileImageStorageTest {

    @TempDir
    private Path uploadDir;

    private ProfileImageStorage storage;

    @BeforeEach
    void setUp() {
        storage = new ProfileImageStorage(uploadDir.toString());
    }

    @Test
    @DisplayName("사진을 새 이름으로 저장하고, 지우면 파일이 사라진다")
    void storeAndDelete() {
        String url = storage.store(image("내 사진.PNG", "image/png", 10));

        Path file = uploadDir.resolve("profiles").resolve(url.substring("/uploads/profiles/".length()));
        assertThat(url).startsWith("/uploads/profiles/").endsWith(".png").doesNotContain("사진");
        assertThat(file).exists();

        storage.delete(url);

        assertThat(file).doesNotExist();
    }

    @Test
    @DisplayName("허용하지 않는 형식이거나 10MB를 넘으면 저장하지 않는다")
    void invalidImage() {
        assertInvalid(image("a.gif", "image/gif", 10));
        assertInvalid(image("a.png", "text/html", 10));
        assertInvalid(image("a.png", "image/png", 0));
        assertInvalid(image("png", "image/png", 10));
        assertInvalid(image("a.png", "image/png", 10 * 1024 * 1024 + 1));
    }

    @Test
    @DisplayName("프로필 폴더 밖의 파일은 지우지 않는다")
    void deleteOutside() throws Exception {
        Path outside = Files.createFile(uploadDir.resolve("post.png"));

        storage.delete("/uploads/profiles/../post.png");
        storage.delete("/uploads/posts/post.png");
        storage.delete(null);

        assertThat(outside).exists();
    }

    @Test
    @DisplayName("저장하다가 실패하면 일부만 저장된 파일을 남기지 않는다")
    void deletePartialFile() throws Exception {
        MockMultipartFile broken = new MockMultipartFile("profileImage", "a.png", "image/png", new byte[10]) {
            @Override
            public void transferTo(File destination) throws IOException {
                Files.write(destination.toPath(), new byte[3]);
                throw new IOException("디스크 오류");
            }

            @Override
            public void transferTo(Path destination) throws IOException {
                transferTo(destination.toFile());
            }
        };

        assertThatThrownBy(() -> storage.store(broken)).isInstanceOf(UncheckedIOException.class);

        assertThat(uploadDir.resolve("profiles")).isEmptyDirectory();
    }

    private void assertInvalid(MockMultipartFile image) {
        assertThatThrownBy(() -> storage.store(image)).isInstanceOf(InvalidProfileImageException.class);
    }

    private MockMultipartFile image(String name, String type, int size) {
        return new MockMultipartFile("profileImage", name, type, new byte[size]);
    }
}
