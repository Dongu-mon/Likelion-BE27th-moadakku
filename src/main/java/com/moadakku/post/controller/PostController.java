package com.moadakku.post.controller;

import com.moadakku.post.form.PostForm;
import com.moadakku.post.service.PostService;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

@Controller
public class PostController {

    private final PostService postService;

    public PostController(PostService postService) {
        this.postService = postService;
    }

    @GetMapping("/posts/{page}")
    public String getPosts(@PathVariable(name = "page") int page) {
        postService.getPostsByMonth(page);
        return "";
    }

    @GetMapping("/posts/{postId}")
    public String getPost(@PathVariable Long postId) {
        postService.getPostDetail(postId);
        return "";
    }

//    @PostMapping("/posts")
//    public String createPost(@ModelAttribute PostForm form) {
//        PostForm newPost = new PostForm(form.getImageUrl(), form.getContent(), form.getTag());
//        postService.createPost()
//
//    }
}
