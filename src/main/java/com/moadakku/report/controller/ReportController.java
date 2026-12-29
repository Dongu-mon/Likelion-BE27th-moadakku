package com.moadakku.report.controller;

import com.moadakku.common.security.UserPrincipal;   // CommentController의 import와 같게
import com.moadakku.report.dto.ReportCreateRequestDto;
import com.moadakku.report.dto.ReportCreateResponseDto;
import com.moadakku.report.enums.ReportTargetType;
import com.moadakku.report.service.ReportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    //작품 신고
    @PostMapping("/posts/{postId}/reports")
    public ResponseEntity<ReportCreateResponseDto> reportPost(
        @PathVariable Integer postId,
        @Valid @RequestBody ReportCreateRequestDto dto,
        @AuthenticationPrincipal UserPrincipal user) {
        return created(ReportTargetType.POST, postId, dto, user);
    }

    //댓글 신고
    @PostMapping("/comments/{commentId}/reports")
    public ResponseEntity<ReportCreateResponseDto> reportComment(
        @PathVariable Integer commentId,
        @Valid @RequestBody ReportCreateRequestDto dto,
        @AuthenticationPrincipal UserPrincipal user) {
        return created(ReportTargetType.COMMENT, commentId, dto, user);
    }

    //채팅 메시지 신고
    @PostMapping("/chat/messages/{messageId}/reports")
    public ResponseEntity<ReportCreateResponseDto> reportChatMessage(
        @PathVariable Integer messageId,
        @Valid @RequestBody ReportCreateRequestDto dto,
        @AuthenticationPrincipal UserPrincipal user) {
        return created(ReportTargetType.CHAT_MSG, messageId, dto, user);
    }

    //문구 신고 (회원이 등록한 문구만)
    @PostMapping("/products/{productId}/reports")
    public ResponseEntity<ReportCreateResponseDto> reportProduct(
        @PathVariable Integer productId,
        @Valid @RequestBody ReportCreateRequestDto dto,
        @AuthenticationPrincipal UserPrincipal user) {
        return created(ReportTargetType.PRODUCT, productId, dto, user);
    }

    private ResponseEntity<ReportCreateResponseDto> created(ReportTargetType type, Integer targetId,
                                                            ReportCreateRequestDto dto, UserPrincipal user) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ReportCreateResponseDto.from(reportService.report(type, targetId, dto, user.getUserId())));
    }
}
