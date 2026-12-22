package com.moadakku.post.controller;

import com.moadakku.common.security.UserPrincipal;
import com.moadakku.post.dto.PostLikeResponseDto;
import com.moadakku.post.dto.PostRequestDto;
import com.moadakku.post.dto.PostResponseDetailDto;
import com.moadakku.post.dto.PostSummaryDto;
import com.moadakku.post.service.PostService;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;

import java.nio.charset.StandardCharsets;

@Controller
public class PostController {

    private final PostService postService;

    public PostController(PostService postService) {
        this.postService = postService;
    }

    @GetMapping("/posts")
    public String getPosts(@RequestParam(name = "page", defaultValue = "0") int page,
                           Model model) {
        Page<PostSummaryDto> posts = postService.getPostSummaries(page);
        model.addAttribute("posts", posts);
        return "redirect:/";
    }

    @GetMapping("/posts/me")
    public String getMyPosts(@RequestParam(name = "page", defaultValue = "0") int page,
                             Authentication authentication,
                             Model model) {
        Page<PostSummaryDto> posts = postService.getMyPostSummaries(requireUserId(authentication), page);
        model.addAttribute("posts", posts);
        return "post/list";
    }

    @GetMapping("/posts/{postId}")
    public String getPost(@PathVariable Integer postId,
                          Authentication authentication,
                          Model model) {
        // 비로그인도 조회 가능, 로그인 시 좋아요 여부 반영
        PostResponseDetailDto post = postService.getPostDetail(postId, findUserId(authentication));
        model.addAttribute("post", post);
        return "post/detail";
    }

    @GetMapping("/posts/new")
    public String writeForm(Model model) {
        if (!model.containsAttribute("postRequestDto")) {
            model.addAttribute("postRequestDto", new PostRequestDto());
        }
        return "post/write";
    }

    @PostMapping("/posts")
    public String createPost(@ModelAttribute PostRequestDto dto, Authentication authentication) {
        postService.createPost(requireUserId(authentication), dto);
        return "redirect:/";
    }

    @PostMapping("/posts/{postId}/edit")
    public String updatePost(@PathVariable Integer postId,
                             @ModelAttribute PostRequestDto dto,
                             Authentication authentication) {
        postService.updatePost(postId, requireUserId(authentication), dto);
        return "redirect:/posts/" + postId;
    }

    @PostMapping("/posts/{postId}/delete")
    public String deletePost(@PathVariable Integer postId, Authentication authentication) {
        postService.deletePost(postId, requireUserId(authentication));
        return "redirect:/";
    }

    @PostMapping("/posts/{postId}/like")
    @ResponseBody
    public PostLikeResponseDto toggleLike(@PathVariable Integer postId, Authentication authentication) {
        return postService.toggleLike(postId, requireUserId(authentication));
    }

    @GetMapping("posts/{postId}/images/{imageId}/download")
    public ResponseEntity<Resource> downloadImage(
        @PathVariable Integer postId,
        @PathVariable Integer imageId
    ) {
        PostService.DownloadedImage downloaded = postService.downloadImage(postId, imageId);

        ContentDisposition disposition = ContentDisposition.attachment()
            .filename(downloaded.downloadFilename(), StandardCharsets.UTF_8)
            .build();

        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(downloaded.contentType()))
            .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
            .body(downloaded.resource());
    }

    // 로그인 필수: 로그인한 본인의 회원 ID만 사용
    private Integer requireUserId(Authentication authentication) {
        Integer userId = findUserId(authentication);
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        return userId;
    }

    // 로그인 선택: 비로그인이면 null
    private Integer findUserId(Authentication authentication) {
        if (authentication != null
                && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof UserPrincipal principal) {
            return principal.getUserId();
        }
        return null;
    }
}
