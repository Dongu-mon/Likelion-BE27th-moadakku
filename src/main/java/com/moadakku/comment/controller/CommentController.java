package com.moadakku.comment.controller;

import com.moadakku.comment.dto.CommentCreateRequestDto;
import com.moadakku.comment.dto.CommentResponseDto;
import com.moadakku.comment.dto.CommentUpdateRequestDto;
import com.moadakku.comment.entity.Comment;
import com.moadakku.comment.service.CommentService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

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
    ){
        commentService.deleteComment(commentId);

        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/replies/{replyId}")
    public ResponseEntity<Void> deleteReply(
        @PathVariable
        Integer replyId
    ){
        commentService.deleteComment(replyId);

        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/comments/{commentId}")
    public ResponseEntity<Void> updateComment(
        @PathVariable
        Integer commentId,
        @Valid
        @RequestBody
        CommentUpdateRequestDto dto){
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
    ){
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
    ){
       Pageable pageable = PageRequest.of(page, size);
       Page<Comment> commentPage = commentService.getComments(postId, pageable);

       // 회원 연동하고 from 매개변수 변경
       Page<CommentResponseDto> response = commentPage
           .map(comment -> CommentResponseDto.from(comment, null, 0));

       return ResponseEntity.ok(response);

    }



}
