package com.akash.blog.backend.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.DBRef;
import org.springframework.data.mongodb.core.mapping.Document;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Document(collection = "posts")
@Data
public class Post {
    public static final String STATUS_ARCHIVED = "ARCHIVED";
    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_REJECTED = "REJECTED";

    @Id
    private String id;
    
    private String title;
    private java.util.List<String> tags;
    
    private String subtitle;
    
    private String content;
    
    @DBRef
    private User user;
    
    private LocalDateTime createdAt;
    
    private LocalDateTime updatedAt;
    
    private Set<String> likedBy = new HashSet<>();
    
    private int likesCount = 0;
    
    @DBRef
    private Category category;
    
    private String coverImage;
    private String summary;
    private String summarySource;
    private String status = STATUS_APPROVED;
    private boolean pinned = false;
}