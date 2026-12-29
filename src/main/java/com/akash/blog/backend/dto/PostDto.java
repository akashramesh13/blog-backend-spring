package com.akash.blog.backend.dto;

import jakarta.validation.constraints.NotBlank;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class PostDto {
    private String id;
    
    @NotBlank(message = "Title cannot be blank")
    private String title;
    private java.util.List<String> tags;
    
    private String subtitle;
    
    @NotBlank(message = "Content cannot be blank")
    private String content;
    private UserDTO user;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private boolean isOwner;
    private CategoryDto category;
    private String coverImage;
    private String summary;
    private String summarySource;
    private boolean aiSummaryAvailable;
    private int likesCount;
    private boolean isLiked;
    private String status;
    private boolean pinned;
}
