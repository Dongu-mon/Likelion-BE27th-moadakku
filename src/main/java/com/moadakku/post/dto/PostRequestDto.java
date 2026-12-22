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

    // 브라우저가 줄바꿈을 \r\n(2자)으로 보내므로 \n(1자)으로 맞춘다
    public void setContent(String content) {
        this.content = content == null ? null : content.replace("\r\n", "\n");
    }

    public void setItems(List<ImageItem> items) {
        this.items = items;
    }

    public static class ImageItem {
        private MultipartFile file;

        public ImageItem() {
        }

        public ImageItem(MultipartFile file) {
            this.file = file;
        }

        public MultipartFile getFile() {
            return file;
        }


        public void setFile(MultipartFile file) {
            this.file = file;
        }

    }
}
