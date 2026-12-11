package com.akash.blog.backend.service;

import com.akash.blog.backend.dto.CommentDto;
import com.akash.blog.backend.dto.CreateCommentRequest;
import com.akash.blog.backend.entity.Comment;
import com.akash.blog.backend.entity.Post;
import com.akash.blog.backend.entity.User;
import com.akash.blog.backend.repository.CommentRepository;
import com.akash.blog.backend.repository.PostRepository;
import com.akash.blog.backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class CommentService {

    private static final String ANONYMOUS_LABEL = "Anonymous";

    @Autowired
    private CommentRepository commentRepository;

    @Autowired
    private PostRepository postRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserService userService;

    private Post loadAccessiblePost(String postId, User requester) {
        Post post = postRepository.findById(postId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Post not found"));

        String status = (post.getStatus() != null && !post.getStatus().isBlank())
            ? post.getStatus()
            : Post.STATUS_APPROVED;

        if (!Post.STATUS_APPROVED.equals(status)) {
            boolean isOwner = requester != null && post.getUser() != null
                && requester.getId().equals(post.getUser().getId());
            if (!isOwner && !userService.isAdmin(requester)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Story is not publicly visible");
            }
        }
        return post;
    }

    public List<CommentDto> getCommentsForPost(String postId, String requesterUsername) {
        User requester = resolveUser(requesterUsername);
        loadAccessiblePost(postId, requester);

        List<Comment> comments = commentRepository.findByPostIdOrderByCreatedAtDesc(postId);

        Set<String> userIds = comments.stream()
            .filter(c -> !c.isAnonymous() && c.getUserId() != null)
            .map(Comment::getUserId)
            .collect(Collectors.toSet());

        Map<String, User> usersById = userIds.isEmpty()
            ? Map.of()
            : userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, u -> u));

        return comments.stream()
            .map(c -> toDto(c, usersById.get(c.getUserId()), requester))
            .collect(Collectors.toList());
    }

    public CommentDto createComment(String postId, CreateCommentRequest request, String requesterUsername) {
        if (request == null || request.getContent() == null || request.getContent().trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Comment cannot be empty");
        }
        String trimmedContent = request.getContent().trim();
        if (trimmedContent.length() > 2000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Comment cannot exceed 2000 characters");
        }

        User requester = resolveUser(requesterUsername);
        Post post = loadAccessiblePost(postId, requester);

        String status = (post.getStatus() != null && !post.getStatus().isBlank())
            ? post.getStatus()
            : Post.STATUS_APPROVED;
        if (!Post.STATUS_APPROVED.equals(status)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Comments are disabled until story approval");
        }

        Comment comment = new Comment();
        comment.setPostId(post.getId());
        comment.setContent(trimmedContent);
        comment.setCreatedAt(LocalDateTime.now());

        // Honestly persist zero user information when commenting anonymously
        if (request.isAnonymous()) {
            comment.setAnonymous(true);
            comment.setUserId(null);
            comment.setAuthorName(ANONYMOUS_LABEL);
        } else if (requester != null) {
            comment.setAnonymous(false);
            comment.setUserId(requester.getId());
            comment.setAuthorName(requester.getUsername());
        } else {
            String cleanedGuestName = request.getAuthorName() != null ? request.getAuthorName().trim() : "";
            if (cleanedGuestName.isEmpty() || ANONYMOUS_LABEL.equalsIgnoreCase(cleanedGuestName)) {
                comment.setAnonymous(true);
                comment.setUserId(null);
                comment.setAuthorName(ANONYMOUS_LABEL);
            } else {
                if (cleanedGuestName.length() > 60) {
                    cleanedGuestName = cleanedGuestName.substring(0, 60).trim();
                }
                comment.setAnonymous(false);
                comment.setUserId(null);
                comment.setAuthorName(cleanedGuestName);
            }
        }

        Comment saved = commentRepository.save(comment);
        return toDto(saved, (!saved.isAnonymous() && saved.getUserId() != null) ? requester : null, requester);
    }

    public void deleteComment(String postId, String commentId, String requesterUsername) {
        User requester = resolveUser(requesterUsername);
        if (requester == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }

        Comment comment = commentRepository.findById(commentId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Comment not found"));

        if (!postId.equals(comment.getPostId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Comment not found for this story");
        }

        boolean isAdmin = userService.isAdmin(requester);
        boolean isOwner = !comment.isAnonymous()
            && comment.getUserId() != null
            && requester.getId().equals(comment.getUserId());

        if (!isAdmin && !isOwner) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized to delete this comment");
        }

        commentRepository.deleteById(commentId);
    }

    private User resolveUser(String username) {
        if (username == null || username.isBlank()) {
            return null;
        }
        return userRepository.findByUsername(username);
    }

    private CommentDto toDto(Comment comment, User author, User requester) {
        CommentDto dto = new CommentDto();
        dto.setId(comment.getId());
        dto.setPostId(comment.getPostId());
        dto.setContent(comment.getContent());
        dto.setAnonymous(comment.isAnonymous());
        dto.setCreatedAt(comment.getCreatedAt());

        if (comment.isAnonymous()) {
            dto.setAuthorName(ANONYMOUS_LABEL);
            dto.setAuthorAvatar(null);
        } else {
            String displayName = (author != null && author.getUsername() != null)
                ? author.getUsername()
                : (comment.getAuthorName() != null && !comment.getAuthorName().isBlank()
                    ? comment.getAuthorName()
                    : ANONYMOUS_LABEL);
            dto.setAuthorName(displayName);
            dto.setAuthorAvatar(author != null ? author.getAvatar() : null);
        }

        boolean canDelete = requester != null && (
            userService.isAdmin(requester)
                || (!comment.isAnonymous() && comment.getUserId() != null && requester.getId().equals(comment.getUserId()))
        );
        dto.setCanDelete(canDelete);
        return dto;
    }
}
