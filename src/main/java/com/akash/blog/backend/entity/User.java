package com.akash.blog.backend.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import lombok.Data;

import java.time.LocalDateTime;

@Document(collection = "users")
@Data
public class User {

    public static final String ROLE_USER = "USER";
    public static final String ROLE_ADMIN = "ADMIN";

    @Id
    private String id;

    private String username;
    private String password;
    private String avatar;
    private String bio;
    private String profileTitle;
    private String role = ROLE_USER;
    private Boolean admitted = false;
    private LocalDateTime createdAt;
}
