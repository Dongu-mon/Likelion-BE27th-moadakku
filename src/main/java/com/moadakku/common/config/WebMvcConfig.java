package com.moadakku.common.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 업로드한 작품 사진을 /uploads/posts/{파일명} 주소로 볼 수 있게 연결한다.
 * PostService 가 저장 위치로 쓰는 app.upload.dir 와 같은 값을 사용한다.
 * (이미 같은 매핑이 있다면 이 파일은 필요 없다.)
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private final String uploadDir;

    public WebMvcConfig(@Value("${app.upload.dir:uploads/posts}") String uploadDir) {
        this.uploadDir = uploadDir;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path dir = Paths.get(uploadDir).toAbsolutePath().normalize();
        String location = dir.toUri().toString();
        if (!location.endsWith("/")) {
            location += "/";     // 폴더 경로는 반드시 / 로 끝나야 한다
        }
        registry.addResourceHandler("/uploads/posts/**")
                .addResourceLocations(location);
        // 프로필 사진은 업로드 폴더 안의 profiles 폴더에 저장한다
        registry.addResourceHandler("/uploads/profiles/**")
                .addResourceLocations(location + "profiles/");
    }
}
