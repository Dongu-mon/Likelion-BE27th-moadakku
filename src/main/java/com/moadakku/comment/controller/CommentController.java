package com.moadakku.comment.controller;

import com.moadakku.comment.dto.*;
import com.moadakku.comment.entity.Comment;
import com.moadakku.comment.service.CommentService;
import com.moadakku.common.security.UserPrincipal;
import com.moadakku.user.repository.UserRepository;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class CommentController {

    private final CommentService commentService;
    private final UserRepository userRepository;

    public CommentController(CommentService commentService, UserRepository userRepository) {
        this.commentService = commentService;
        this.userRepository = userRepository;
    }

    @PostMapping("/posts/{postId}/comments")
    public ResponseEntity<Void> createComment(
        @PathVariable
        Integer postId,
        @Valid
        @RequestBody
        CommentCreateRequestDto dto,
        @AuthenticationPrincipal
        UserPrincipal user
    ) {

        Integer userId = user.getUserId();

        commentService.createComment(postId, dto, userId);

        return ResponseEntity.status(HttpStatus.CREATED).build();

    }

    @PostMapping("/comments/{parentId}/replies")
    public ResponseEntity<Void> createReply(
        @PathVariable
        Integer parentId,
        @Valid
        @RequestBody
        CommentCreateRequestDto dto,
        @AuthenticationPrincipal
        UserPrincipal user
    ) {
        Integer userId = user.getUserId();
        commentService.createReply(parentId, dto, userId);

        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @DeleteMapping("/comments/{commentId}")
    public ResponseEntity<Void> deleteComment(
        @PathVariable
        Integer commentId,
        @AuthenticationPrincipal
        UserPrincipal user
    ) {
        Integer userId = user.getUserId();

        commentService.deleteComment(commentId, userId);

        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/replies/{replyId}")
    public ResponseEntity<Void> deleteReply(
        @PathVariable
        Integer replyId,
        @AuthenticationPrincipal
        UserPrincipal user
    ) {
        Integer userId = user.getUserId();
        commentService.deleteComment(replyId, userId);

        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/comments/{commentId}")
    public ResponseEntity<Void> updateComment(
        @PathVariable
        Integer commentId,
        @Valid
        @RequestBody
        CommentUpdateRequestDto dto,
        @AuthenticationPrincipal
        UserPrincipal user
    ) {
        Integer userId = user.getUserId();
        commentService.updateComment(commentId, dto, userId);
        return ResponseEntity.ok().build();
    }

    @PatchMapping("/replies/{replyId}")
    public ResponseEntity<Void> updateReply(
        @PathVariable
        Integer replyId,
        @Valid
        @RequestBody
        CommentUpdateRequestDto dto,
        @AuthenticationPrincipal
        UserPrincipal user
    ) {
        Integer userId = user.getUserId();
        commentService.updateComment(replyId, dto, userId);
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
                .from(comment, CommentAuthorResponseDto
                    .from(comment.getUser()), replyCountMap.getOrDefault(comment.getId(), 0L)));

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
                .from(reply, CommentAuthorResponseDto.from((reply.getUser()))));

        return ResponseEntity.ok(response);

    }


}
