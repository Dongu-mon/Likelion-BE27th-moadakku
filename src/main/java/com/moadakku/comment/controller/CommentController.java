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
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class CommentController {

    private static final int MAX_PAGE_SIZE = 100;

    private final CommentService commentService;
    private final UserRepository userRepository;

    public CommentController(CommentService commentService, UserRepository userRepository) {
        this.commentService = commentService;
        this.userRepository = userRepository;
    }

    @PostMapping("/posts/{postId}/comments")
    public ResponseEntity<CommentCreateResponseDto> createComment(
        @PathVariable
        Integer postId,
        @Valid
        @RequestBody
        CommentCreateRequestDto dto,
        @AuthenticationPrincipal
        UserPrincipal user
    ) {

        Integer userId = user.getUserId();

        Comment savedComment = commentService.createComment(postId, dto, userId);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(CommentCreateResponseDto.from(savedComment));
    }

    @PostMapping("/comments/{parentId}/replies")
    public ResponseEntity<ReplyResponseDto> createReply(
        @PathVariable
        Integer parentId,
        @Valid
        @RequestBody
        CommentCreateRequestDto dto,
        @AuthenticationPrincipal
        UserPrincipal user
    ) {
        Integer userId = user.getUserId();
        Comment savedReply = commentService.createReply(parentId, dto, userId);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ReplyResponseDto.from(savedReply));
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
    public ResponseEntity<CommentUpdateResponseDto> updateComment(
        @PathVariable
        Integer commentId,
        @Valid
        @RequestBody
        CommentUpdateRequestDto dto,
        @AuthenticationPrincipal
        UserPrincipal user
    ) {
        Integer userId = user.getUserId();
        Comment comment = commentService.updateComment(commentId, dto, userId);
        return ResponseEntity.ok(CommentUpdateResponseDto.from(comment));
    }

    @PatchMapping("/replies/{replyId}")
    public ResponseEntity<ReplyUpdateResponseDto> updateReply(
        @PathVariable
        Integer replyId,
        @Valid
        @RequestBody
        CommentUpdateRequestDto dto,
        @AuthenticationPrincipal
        UserPrincipal user
    ) {
        Integer userId = user.getUserId();
        Comment reply = commentService.updateComment(replyId, dto, userId);
        return ResponseEntity.ok(ReplyUpdateResponseDto.from(reply));
    }

    @GetMapping("/posts/{postId}/comments")
    public ResponseEntity<PageResponseDto<CommentResponseDto>> getComments(
        @PathVariable
        Integer postId,
        @RequestParam(defaultValue = "0")
        int page,
        @RequestParam(defaultValue = "20")
        int size,
        @AuthenticationPrincipal
        UserPrincipal user
    ) {
        Pageable pageable = toPageable(page, size);

        Page<Comment> commentPage = commentService.getComments(postId, user.getUserId(), pageable);

        List<Integer> parentIds = commentPage.getContent()
            .stream()
            .map(comment -> comment.getId())
            .toList();

        Map<Integer, Long> replyCountMap = commentService.getReplyCounts(parentIds);

        Page<CommentResponseDto> response = commentPage
            .map(comment -> CommentResponseDto
                .from(comment, CommentAuthorResponseDto
                    .from(comment.getUser()), replyCountMap.getOrDefault(comment.getId(), 0L)));

        return ResponseEntity.ok(PageResponseDto.from(response));

    }

    @GetMapping("/comments/{parentId}/replies")
    public ResponseEntity<PageResponseDto<ReplyResponseDto>> getReplies(
        @PathVariable
        Integer parentId,
        @RequestParam(defaultValue = "0")
        int page,
        @RequestParam(defaultValue = "20")
        int size,
        @AuthenticationPrincipal
        UserPrincipal user
    ) {
        Pageable pageable = toPageable(page, size);
        Page<Comment> replyPage = commentService.getReplies(parentId, user.getUserId(), pageable);

        Page<ReplyResponseDto> response = replyPage.map(ReplyResponseDto::from);
        return ResponseEntity.ok(PageResponseDto.from(response));

    }

    private Pageable toPageable(int page, int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "page는 0 이상, size는 1~" + MAX_PAGE_SIZE + " 사이로 입력하세요.");
        }
        return PageRequest.of(page, size);
    }
}
