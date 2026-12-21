package com.moadakku.admin.dto;

/*
전체 회원 수(탈퇴 제외), 오늘 가입한 회원 수, 작품 수, 모꾸 플러스 구독자 수를 보여준다.
 */

public record AdminDashboardResponse (
    long totalMember,
    long todaySignups,
    long totalPosts,
    long activeSubscribers
){

}
