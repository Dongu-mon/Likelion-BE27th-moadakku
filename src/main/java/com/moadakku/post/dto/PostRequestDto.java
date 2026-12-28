package com.moadakku.post.dto;

import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public class PostRequestDto {

    private String content;
    private List<ImageItem> items;
    private List<Integer> colorIds;     // 처음 고른 색상이 대표 색상
    private List<Integer> themeIds;
    private String analysisId;          // AI 자동 태깅을 했을 때만 있다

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

    public List<Integer> getColorIds() {
        return colorIds;
    }

    public List<Integer> getThemeIds() {
        return themeIds;
    }

    public String getAnalysisId() {
        return analysisId;
    }

    // 브라우저가 줄바꿈을 \r\n(2자)으로 보내므로 \n(1자)으로 맞춘다
    public void setContent(String content) {
        this.content = content == null ? null : content.replace("\r\n", "\n");
    }

    public void setItems(List<ImageItem> items) {
        this.items = items;
    }

    public void setColorIds(List<Integer> colorIds) {
        this.colorIds = colorIds;
    }

    public void setThemeIds(List<Integer> themeIds) {
        this.themeIds = themeIds;
    }

    public void setAnalysisId(String analysisId) {
        this.analysisId = analysisId;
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
