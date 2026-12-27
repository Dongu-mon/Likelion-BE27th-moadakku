package com.moadakku.profile.dto;

// 다른 회원 프로필 화면에 필요한 값
public record ProfileDto(
    Integer id,
    String nickname,
    String bio,
    String profileImageUrl,   // 없으면 null → 기본 아이콘
    long followerCount,       // 이 회원을 팔로우하는 사람 수
    long followingCount,      // 이 회원이 팔로우하는 사람 수
    boolean following,        // 내가 이 회원을 팔로우 중인지
    boolean blocked,          // 내가 이 회원을 차단 했는지
    boolean blockedMe,        // 이 회원이 나를 차단 했는지
    boolean me                // 내 프로필이면 true → 팔로우 버튼 대신 내 작품 관리 링크
) {
    // 차단한 사이면 작품과 팔로우·채팅 버튼을 보여주지 않는다
    public boolean hidden() {
        return blocked || blockedMe;
    }
}
