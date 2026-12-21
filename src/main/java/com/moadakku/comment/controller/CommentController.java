package com.moadakku.comment.controller;

import com.moadakku.comment.dto.CommentCreateRequestDto;
import com.moadakku.comment.dto.CommentResponseDto;
import com.moadakku.comment.dto.CommentUpdateRequestDto;
import com.moadakku.comment.dto.ReplyResponseDto;
import com.moadakku.comment.entity.Comment;
import com.moadakku.comment.service.CommentService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class CommentController {

    private final CommentService commentService;

    public CommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    @PostMapping("/posts/{postId}/comments")
    public ResponseEntity<Void> createComment(
        @PathVariable
        Integer postId,
        @Valid
        @RequestBody
        CommentCreateRequestDto dto) {

        commentService.createComment(postId, dto);

        return ResponseEntity.status(HttpStatus.CREATED).build();

    }

    @PostMapping("/comments/{parentId}/replies")
    public ResponseEntity<Void> createReply(
        @PathVariable
        Integer parentId,
        @Valid
        @RequestBody
        CommentCreateRequestDto dto
    ) {
        commentService.createReply(parentId, dto);

        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @DeleteMapping("/comments/{commentId}")
    public ResponseEntity<Void> deleteComment(
        @PathVariable
        Integer commentId
    ) {
        commentService.deleteComment(commentId);

        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/replies/{replyId}")
    public ResponseEntity<Void> deleteReply(
        @PathVariable
        Integer replyId
    ) {
        commentService.deleteComment(replyId);

        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/comments/{commentId}")
    public ResponseEntity<Void> updateComment(
        @PathVariable
        Integer commentId,
        @Valid
        @RequestBody
        CommentUpdateRequestDto dto) {
        commentService.updateComment(commentId, dto);
        return ResponseEntity.ok().build();
    }

    @PatchMapping("/replies/{replyId}")
    public ResponseEntity<Void> updateReply(
        @PathVariable
        Integer replyId,
        @Valid
        @RequestBody
        CommentUpdateRequestDto dto
    ) {
        commentService.updateComment(replyId, dto);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/posts/{postId}/comments")
    public ResponseEntity<Page<CommentResponseDto>> getComments(
        @PathVariable
        Integer postId,
        @RequestParam(defaultValue = "0")
        int page,
        @RequestParam(defaultValue = "20")
        int size
    ) {
        Pageable pageable = PageRequest.of(page, size);

        Page<Comment> commentPage = commentService.getComments(postId, pageable);

        List<Integer> parentIds = commentPage.getContent()
            .stream()
            .map(comment -> comment.getId())
            .toList();

        Map<Integer, Long> replyCountMap = commentService.getReplyCounts(parentIds);

        Page<CommentResponseDto> response = commentPage
            .map(comment -> CommentResponseDto
                // 회원 연동하고 null 매개변수 변경
                .from(comment, null, replyCountMap.getOrDefault(comment.getId(), 0L)));

        return ResponseEntity.ok(response);

    }

    @GetMapping("/comments/{parentId}/replies")
    public ResponseEntity<Page<ReplyResponseDto>> getReplies(
        @PathVariable
        Integer parentId,
        @RequestParam(defaultValue = "0")
        int page,
        @RequestParam(defaultValue = "20")
        int size
    ) {
        Pageable pageable = PageRequest.of(page, size);
        Page<Comment> replyPage = commentService.getReplies(parentId, pageable);

        Page<ReplyResponseDto> response = replyPage
            .map(reply -> ReplyResponseDto
                // 회원 연동 시 변경
                .from(reply, null));

        return ResponseEntity.ok(response);

    }


}
