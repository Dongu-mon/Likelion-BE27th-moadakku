package com.moadakku.post.dto;

import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public class PostRequestDto {

    private String content;
    private List<ImageItem> items;

    public PostRequestDto() {
    }

    public PostRequestDto(String content, List<ImageItem> items) {
        this.content = content;
        this.items = items;
    }

    public String getContent() {
        return content;
    }

    public List<ImageItem> getItems() {
        return items;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public void setItems(List<ImageItem> items) {
        this.items = items;
    }

    public static class ImageItem {
        private MultipartFile file;
        private String theme;
        private String color;

        public ImageItem() {
        }

        public ImageItem(MultipartFile file, String theme, String color) {
            this.file = file;
            this.theme = theme;
            this.color = color;
        }

        public MultipartFile getFile() {
            return file;
        }

        public String getTheme() {
            return theme;
        }

        public String getColor() {
            return color;
        }

        public void setFile(MultipartFile file) {
            this.file = file;
        }

        public void setTheme(String theme) {
            this.theme = theme;
        }

        public void setColor(String color) {
            this.color = color;
        }
    }
}
