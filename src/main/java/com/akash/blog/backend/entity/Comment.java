package com.akash.blog.backend.entity;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

/**
 * MongoDB document representing a comment on a post in the `comments` collection.
 * When posted anonymously, no user identifier or identifying metadata is stored.
 */
@Document(collection = "comments")
@Data
public class Comment {
    @Id
    private String id;

    @Indexed
    private String postId;

    private String content;

    /**
     * Set only when a signed-in user chooses to comment publicly under their account.
     * Strictly null for anonymous comments and guest visitors.
     */
    private String userId;

    /**
     * Public display name. Always "Anonymous" when anonymous == true.
     */
    private String authorName;

    private boolean anonymous;

    private LocalDateTime createdAt;
}
