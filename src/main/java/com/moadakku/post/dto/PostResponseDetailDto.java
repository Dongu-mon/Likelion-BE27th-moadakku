package com.moadakku.post.dto;

import com.moadakku.product.dto.ProductColorTagDto;
import com.moadakku.product.dto.ProductThemeTagDto;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

public class PostResponseDetailDto {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy. M. d.");

    private final Integer id;
    private final String content;
    private final String authorNickname;
    private final String authorProfileImageUrl; // 작성자 프로필 사진, 없으면 null
    private final String timeAgo;
    private final List<PostImageResponseDto> images;
    private final List<ProductColorTagDto> colors;    // 대표 사진의 색상 태그. 대표 색상이 맨 앞
    private final List<ProductThemeTagDto> themes;    // 대표 사진의 테마 태그
    private final int likeCount;
    private final boolean liked;
    private final boolean scrapped;     // 내가 스크랩했는지
    private final boolean editable;     // 작성자 본인(또는 관리자)인지 - 수정/삭제 버튼 표시용
    private final long commentCount;    // 댓글 수(대댓글 포함)

    public PostResponseDetailDto(
        Integer id,
        String content,
        String authorNickname,
        String authorProfileImageUrl,
        LocalDateTime createdAt,
        List<PostImageResponseDto> images,
        List<ProductColorTagDto> colors,
        List<ProductThemeTagDto> themes,
        int likeCount,
        boolean liked,
        boolean scrapped,
        boolean editable,
        long commentCount
    ) {
        this.id = id;
        this.content = content;
        this.authorNickname = authorNickname;
        this.authorProfileImageUrl = authorProfileImageUrl;
        this.timeAgo = toTimeAgo(createdAt);
        this.images = images;
        this.colors = colors;
        this.themes = themes;
        this.likeCount = likeCount;
        this.liked = liked;
        this.scrapped = scrapped;
        this.editable = editable;
        this.commentCount = commentCount;
    }

    private static String toTimeAgo(LocalDateTime createdAt) {
        if (createdAt == null) {
            return "";
        }
        Duration d = Duration.between(createdAt, LocalDateTime.now());
        long minutes = d.toMinutes();
        if (minutes < 1) return "방금 전";
        if (minutes < 60) return minutes + "분 전";
        long hours = d.toHours();
        if (hours < 24) return hours + "시간 전";
        long days = d.toDays();
        if (days < 7) return days + "일 전";
        return createdAt.format(DATE_FORMAT);
    }

    public Integer getId() { return id; }
    public String getContent() { return content; }
    public String getAuthorNickname() { return authorNickname; }
    public String getAuthorProfileImageUrl() { return authorProfileImageUrl; }
    public String getTimeAgo() { return timeAgo; }
    public List<PostImageResponseDto> getImages() { return images; }
    public List<ProductColorTagDto> getColors() { return colors; }
    public List<ProductThemeTagDto> getThemes() { return themes; }
    public int getLikeCount() { return likeCount; }
    public boolean isLiked() { return liked; }
    public boolean isScrapped() { return scrapped; }
    public boolean isEditable() { return editable; }
    public long getCommentCount() { return commentCount; }

    // 템플릿(SpEL)에서 img.imageUrl 로 읽을 수 있도록 getter 가 있는 클래스로 둔다.
    public static class PostImageResponseDto {
        private final Integer id;
        private final String imageUrl;
        private final int sortOrder;

        public PostImageResponseDto(Integer id, String imageUrl, int sortOrder) {
            this.id = id;
            this.imageUrl = imageUrl;
            this.sortOrder = sortOrder;
        }

        public Integer getId() { return id; }
        public String getImageUrl() { return imageUrl; }
        public int getSortOrder() { return sortOrder; }
    }
}
