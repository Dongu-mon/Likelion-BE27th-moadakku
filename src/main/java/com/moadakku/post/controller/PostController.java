package com.moadakku.post.controller;

import com.moadakku.post.dto.PostRequestDto;
import com.moadakku.post.service.PostService;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;

@Controller
public class PostController {

    private final PostService postService;

    public PostController(PostService postService) {
        this.postService = postService;
    }

    @GetMapping("/posts")
    public String getPosts(@RequestParam(name = "page") int page) {
        postService.getPostsByMonth(page);
        return "post/list";
    }

    @GetMapping("/posts/{postId}")
    public String getPost(@PathVariable Integer postId) {
        postService.getPostDetail(postId);
        return "post/detail";
    }

    @PostMapping("/posts")
    public String createPost(@ModelAttribute PostRequestDto dto) {
        postService.createPost(dto);
        return "post/create";
    }

    @PostMapping("/posts/{postId}/edit")
    public String updatePost(@PathVariable Integer postId, @ModelAttribute PostRequestDto dto) {
        postService.updatePost(postId, dto);
        return "post/update";
    }

    @PostMapping("/posts/{postId}/delete")
    public String deletePost(@PathVariable Integer postId) {
        postService.deletePost(postId);
        return "post/delete";
    }



    @GetMapping("/{postId}/images/{imageId}/download")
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
}
