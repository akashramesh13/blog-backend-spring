package com.akash.blog.backend.controller;

import com.akash.blog.backend.dto.CommentDto;
import com.akash.blog.backend.dto.CreateCommentRequest;
import com.akash.blog.backend.service.CommentService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/posts/{postId}/comments")
public class CommentController {

    @Autowired
    private CommentService commentService;

    private String resolveUsername(Authentication authentication) {
        if (authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)) {
            return authentication.getName();
        }
        return "";
    }

    @GetMapping
    public ResponseEntity<List<CommentDto>> getComments(
        @PathVariable String postId,
        Authentication authentication
    ) {
        return ResponseEntity.ok(commentService.getCommentsForPost(postId, resolveUsername(authentication)));
    }

    @PostMapping
    public ResponseEntity<CommentDto> createComment(
        @PathVariable String postId,
        @Valid @RequestBody CreateCommentRequest request,
        Authentication authentication
    ) {
        CommentDto created = commentService.createComment(postId, request, resolveUsername(authentication));
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @DeleteMapping("/{commentId}")
    public ResponseEntity<Void> deleteComment(
        @PathVariable String postId,
        @PathVariable String commentId,
        Authentication authentication
    ) {
        commentService.deleteComment(postId, commentId, resolveUsername(authentication));
        return ResponseEntity.noContent().build();
    }
}
