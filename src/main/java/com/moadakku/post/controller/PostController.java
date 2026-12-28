package com.moadakku.post.controller;

import com.moadakku.common.security.UserPrincipal;
import com.moadakku.post.dto.PostLikeResponseDto;
import com.moadakku.post.dto.PostRequestDto;
import com.moadakku.post.dto.PostResponseDetailDto;
import com.moadakku.post.entity.Post;
import com.moadakku.post.exception.InvalidPostImageException;
import com.moadakku.post.exception.InvalidPostTagException;
import com.moadakku.post.service.PostService;
import com.moadakku.sns.exception.BlockedUserException;
import com.moadakku.tag.service.TagAnalysisService;
import com.moadakku.user.service.PreferenceService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.core.io.Resource;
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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.nio.charset.StandardCharsets;

@Controller
public class PostController {

    private static final int MAX_CONTENT_LENGTH = 1000;
    private static final String CONTENT_TOO_LONG_MESSAGE = "작품 설명은 1,000자 이하로 입력해 주세요.";

    private final PostService postService;
    private final TagAnalysisService tagAnalysisService;
    private final PreferenceService preferenceService;

    public PostController(PostService postService, TagAnalysisService tagAnalysisService,
                          PreferenceService preferenceService) {
        this.postService = postService;
        this.tagAnalysisService = tagAnalysisService;
        this.preferenceService = preferenceService;
    }

    @GetMapping("/posts")
    public String getPosts() {
        return "redirect:/";
    }

    @GetMapping("/posts/{postId}")
    public String getPost(@PathVariable Integer postId, Authentication authentication, Model model) {
        Integer loginUserId = findUserId(authentication);
        try {
            model.addAttribute("post", postService.getPostDetail(postId, loginUserId));
        } catch (BlockedUserException exception) {
            // 차단한 사이면 작품 대신 안내가 있는 프로필로 보낸다
            return "redirect:/profile/" + exception.getUserId();
        }
        model.addAttribute("loginUserId", loginUserId);
        return "post/detail";
    }

    @GetMapping("/posts/new")
    public String writeForm(Model model) {
        if (!model.containsAttribute("postRequestDto")) {
            model.addAttribute("postRequestDto", new PostRequestDto());
        }
        return writeView(model);
    }

    @PostMapping("/posts")
    public String createPost(@ModelAttribute PostRequestDto dto, Authentication authentication,
                             Model model, HttpSession session, HttpServletResponse response) {
        if (isContentTooLong(dto)) {
            model.addAttribute("errorMessage", CONTENT_TOO_LONG_MESSAGE);
            return writeView(model);
        }
        try {
            Post post = postService.createPost(requireUserId(authentication), dto,
                tagAnalysisService.getAnalyzedTags(dto.getAnalysisId(), session));
            return "redirect:/posts/" + post.getId();
        } catch (InvalidPostImageException | InvalidPostTagException exception) {
            response.setStatus(HttpStatus.BAD_REQUEST.value());
            model.addAttribute("errorMessage", exception.getMessage());
            return writeView(model);
        }
    }

    @GetMapping("/posts/{postId}/edit")
    public String editForm(@PathVariable Integer postId, Authentication authentication, Model model) {
        PostResponseDetailDto post = postService.getPostDetail(postId, requireUserId(authentication));
        if (!post.isEditable()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        model.addAttribute("post", post);
        model.addAttribute("options", preferenceService.getOptions());
        return "post/edit";
    }

    @PostMapping("/posts/{postId}/edit")
    public String updatePost(@PathVariable Integer postId,
                             @ModelAttribute PostRequestDto dto,
                             Authentication authentication,
                             RedirectAttributes redirectAttributes) {
        if (dto.getContent() == null || dto.getContent().isBlank()) {
            redirectAttributes.addFlashAttribute("error", "작품 설명을 입력해 주세요.");
            return "redirect:/posts/" + postId + "/edit";
        }
        if (isContentTooLong(dto)) {
            redirectAttributes.addFlashAttribute("error", CONTENT_TOO_LONG_MESSAGE);
            return "redirect:/posts/" + postId + "/edit";
        }
        try {
            postService.updatePost(postId, requireUserId(authentication), dto);
        } catch (InvalidPostTagException exception) {
            redirectAttributes.addFlashAttribute("error", exception.getMessage());
            return "redirect:/posts/" + postId + "/edit";
        }
        return "redirect:/posts/" + postId;
    }

    @PostMapping("/posts/{postId}/delete")
    public String deletePost(@PathVariable Integer postId, Authentication authentication) {
        postService.deletePost(postId, requireUserId(authentication));
        return "redirect:/";
    }

    @PutMapping("/api/posts/{postId}/likes/me")
    @ResponseBody
    public PostLikeResponseDto like(@PathVariable Integer postId, Authentication authentication) {
        return postService.like(postId, requireUserId(authentication));
    }

    @DeleteMapping("/api/posts/{postId}/likes/me")
    @ResponseBody
    public PostLikeResponseDto unlike(@PathVariable Integer postId, Authentication authentication) {
        return postService.unlike(postId, requireUserId(authentication));
    }

    @GetMapping("posts/{postId}/images/{imageId}/download")
    public ResponseEntity<Resource> downloadImage(
        @PathVariable Integer postId,
        @PathVariable Integer imageId,
        Authentication authentication
    ) {
        PostService.DownloadedImage downloaded = postService.downloadImage(postId, imageId, requireUserId(authentication));

        ContentDisposition disposition = ContentDisposition.attachment()
            .filename(downloaded.downloadFilename(), StandardCharsets.UTF_8)
            .build();

        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(downloaded.contentType()))
            .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
            .body(downloaded.resource());
    }

    // 작품 등록 화면에는 고를 수 있는 색상·테마 목록이 필요하다
    private String writeView(Model model) {
        model.addAttribute("options", preferenceService.getOptions());
        return "post/write";
    }

    private boolean isContentTooLong(PostRequestDto dto) {
        return dto.getContent() != null && dto.getContent().length() > MAX_CONTENT_LENGTH;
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
