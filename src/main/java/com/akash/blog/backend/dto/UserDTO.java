package com.akash.blog.backend.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class UserDTO {
    private String id;
    
    @NotBlank(message = "Username cannot be blank")
    private String username;
    private String avatar;
    private String bio;
    private String profileTitle;
    private String role;
    private Boolean admitted;
    private LocalDateTime createdAt;
    
    public UserDTO(String id, String username) {
        this.id = id;
        this.username = username;
    }

    public UserDTO(String id, String username, String avatar, String bio, String profileTitle) {
        this.id = id;
        this.username = username;
        this.avatar = avatar;
        this.bio = bio;
        this.profileTitle = profileTitle;
    }
}