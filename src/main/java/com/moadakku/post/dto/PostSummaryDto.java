package com.moadakku.post.dto;

import com.moadakku.post.entity.Post;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;


public class PostSummaryDto {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy. M. d.");

    private final Integer id;
    private final String content;
    private final Integer authorId;         // 작성자 회원 id (프로필 화면 이동용)
    private final String thumbnailUrl;     // 대표 이미지(sortOrder 가 가장 작은 사진), 없으면 null
    private final String authorNickname;
    private final String authorProfileImageUrl; // 작성자 프로필 사진, 없으면 null
    private final LocalDateTime createdAt;
    private final String timeAgo;
    private final long likeCount;
    private final long commentCount;
    private final boolean liked;          // 로그인한 사람이 좋아요를 눌렀는지(비로그인이면 false)
    private final boolean scrapped;       // 로그인한 사람이 스크랩했는지(비로그인이면 false)
    private final List<String> colorNames; // 대표 사진의 색상 태그 이름. 대표 색상이 먼저
    private final List<String> themeNames; // 대표 사진의 테마 태그 이름

    public PostSummaryDto(Integer id, String content, Integer authorId, String thumbnailUrl, String authorNickname,
                          String authorProfileImageUrl, LocalDateTime createdAt, long likeCount, long commentCount, boolean liked, boolean scrapped,
                          List<String> colorNames, List<String> themeNames) {
        this.id = id;
        this.content = content;
        this.authorId = authorId;
        this.thumbnailUrl = thumbnailUrl;
        this.authorNickname = authorNickname;
        this.authorProfileImageUrl = authorProfileImageUrl;
        this.createdAt = createdAt;
        this.timeAgo = toTimeAgo(createdAt);
        this.likeCount = likeCount;
        this.commentCount = commentCount;
        this.liked = liked;
        this.scrapped = scrapped;
        this.colorNames = colorNames;
        this.themeNames = themeNames;
    }

    public static PostSummaryDto from(Post post, String thumbnailUrl, long likeCount, long commentCount, boolean liked, boolean scrapped,
                                      List<String> colorNames, List<String> themeNames) {
        String nickname = post.getUser() != null ? post.getUser().getNickname() : "알 수 없음";
        Integer authorId = post.getUser() != null ? post.getUser().getId() : null;
        String profileImageUrl = post.getUser() != null ? post.getUser().getProfileImageUrl() : null;
        return new PostSummaryDto(
            post.getId(),
            post.getContent(),
            authorId,
            thumbnailUrl,
            nickname,
            profileImageUrl,
            post.getCreatedAt(),
            likeCount,
            commentCount,
            liked,
            scrapped,
            colorNames,
            themeNames
        );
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
    public Integer getAuthorId() {return authorId;}
    public String getThumbnailUrl() { return thumbnailUrl; }
    public String getAuthorNickname() { return authorNickname; }
    public String getAuthorProfileImageUrl() { return authorProfileImageUrl; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public String getTimeAgo() { return timeAgo; }
    public long getLikeCount() { return likeCount; }
    public long getCommentCount() { return commentCount; }
    public boolean isLiked() { return liked; }
    public boolean isScrapped() {return scrapped;}
    public List<String> getColorNames() { return colorNames; }
    public List<String> getThemeNames() { return themeNames; }
}
