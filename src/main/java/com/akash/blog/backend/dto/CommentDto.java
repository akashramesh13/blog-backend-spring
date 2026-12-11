package com.akash.blog.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class CommentDto {
    private String id;
    private String postId;
    private String content;
    private String authorName;
    private String authorAvatar;
    private boolean anonymous;
    private LocalDateTime createdAt;
    private boolean canDelete;
}
