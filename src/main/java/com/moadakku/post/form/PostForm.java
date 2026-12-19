package com.moadakku.post.form;


public class PostForm {
    private String imageUrl;
    private String content;
    private String tag;

    public PostForm(String imageUrl, String content, String tag) {
        this.imageUrl = imageUrl;
        this.content = content;
        this.tag = tag;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getTag() {
        return tag;
    }

    public void setTag(String tag) {
        this.tag = tag;
    }
}
