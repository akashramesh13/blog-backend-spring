package com.akash.blog.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreateCommentRequest {
    @NotBlank(message = "Comment cannot be blank")
    @Size(max = 2000, message = "Comment cannot exceed 2000 characters")
    private String content;

    @Size(max = 60, message = "Display name cannot exceed 60 characters")
    private String authorName;

    private boolean anonymous;
}
