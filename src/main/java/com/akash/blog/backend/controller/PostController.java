package com.akash.blog.backend.controller;

import com.akash.blog.backend.dto.PostDto;
import com.akash.blog.backend.dto.PostSummaryDto;
import com.akash.blog.backend.entity.Post;
import com.akash.blog.backend.service.PostService;

import jakarta.annotation.Nullable;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;

import java.util.List;

@RestController
@RequestMapping("/posts")
public class PostController {

    private static final Logger logger = LoggerFactory.getLogger(PostController.class);

    @Autowired
    private PostService postService;

    private String resolveUsername(Authentication authentication) {
        if (authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)) {
            return authentication.getName();
        }
        return "";
    }

    @GetMapping("/")
    public Page<PostSummaryDto> getPosts(
        @RequestParam(required = false) String category, 
        @RequestParam(required = false) String search,
        @RequestParam(defaultValue = "0") int page, 
        @RequestParam(defaultValue = "10") int size,
        @RequestParam(defaultValue = "latest") String sortBy,
        Authentication authentication
    ) {
        return postService.getPostsByCategory(category, search, page, size, sortBy, resolveUsername(authentication));
    }

    @GetMapping("/{id}")
    public ResponseEntity<PostDto> getPostById(@PathVariable String id, Authentication authentication) {
        PostDto post = postService.getPostById(id, resolveUsername(authentication));
        if (post.getCoverImage() != null) {
            logger.info("Sending post with cover image that starts with: {}", 
                post.getCoverImage().substring(0, Math.min(50, post.getCoverImage().length())));
        }
        return ResponseEntity.ok(post);
    }

    @PostMapping
    public ResponseEntity<PostDto> createPost(@Valid @RequestBody PostDto postDto, Authentication authentication) {
        return ResponseEntity.ok(postService.createPost(postDto, authentication.getName()));
    }

    @PutMapping("/{id}")
    public ResponseEntity<PostDto> updatePost(@PathVariable String id, @Valid @RequestBody PostDto postDto, Authentication authentication) {
        return ResponseEntity.ok(postService.updatePost(id, postDto, authentication.getName()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletePost(@PathVariable String id, Authentication authentication) {
        postService.deletePost(id, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/like")
    public ResponseEntity<PostDto> toggleLike(@PathVariable String id, Authentication authentication) {
        return ResponseEntity.ok(postService.toggleLike(id, authentication.getName()));
    }

    @GetMapping("/user/{userId}")
    public Page<PostSummaryDto> getPostsByUser(
        @PathVariable String userId,
        @RequestParam(defaultValue = "0") int page, 
        @RequestParam(defaultValue = "10") int size,
        Authentication authentication
    ) {
        return postService.getPostsByUserId(userId, page, size, resolveUsername(authentication));
    }

    @GetMapping("/liked/{userId}")
    public Page<PostSummaryDto> getLikedPostsByUser(
        @PathVariable String userId,
        @RequestParam(defaultValue = "0") int page, 
        @RequestParam(defaultValue = "10") int size,
        Authentication authentication
    ) {
        return postService.getLikedPostsByUserId(userId, page, size, resolveUsername(authentication));
    }
}
