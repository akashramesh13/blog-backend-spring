package com.akash.blog.backend.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import com.akash.blog.backend.entity.User;
import com.akash.blog.backend.repository.UserRepository;

import java.time.LocalDateTime;
import java.util.regex.Pattern;

@RestController
public class RegistrationController {

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z][a-zA-Z0-9_-]{2,19}$");

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @PostMapping("/register")
    public ResponseEntity<String> register(@RequestBody User reqUser) {
        String username = reqUser != null && reqUser.getUsername() != null
            ? reqUser.getUsername().trim()
            : "";

        if (!USERNAME_PATTERN.matcher(username).matches() || "anonymousUser".equalsIgnoreCase(username)) {
            return ResponseEntity.badRequest().body(
                "Username must be 3-20 characters, start with a letter, and contain only letters, numbers, underscores, or hyphens"
            );
        }

        if (userRepository.findByUsername(username) != null) {
            return ResponseEntity.badRequest().body("Username already exists");
        }

        String rawPassword = reqUser.getPassword();
        String passwordValidationMessage = validatePassword(rawPassword);
        if (passwordValidationMessage != null) {
            return ResponseEntity.badRequest().body(passwordValidationMessage);
        }

        // Construct a fresh entity to prevent mass-assignment of role/admission/profile fields
        User newUser = new User();
        newUser.setUsername(username);
        newUser.setPassword(passwordEncoder.encode(rawPassword));
        newUser.setRole(User.ROLE_USER);
        newUser.setAdmitted(false);
        newUser.setCreatedAt(LocalDateTime.now());

        userRepository.save(newUser);
        return ResponseEntity.ok("Account created. An administrator will admit your account before you can write posts.");
    }

    private String validatePassword(String password) {
        if (password == null || password.isEmpty()) {
            return "Password is required";
        }
        if (password.length() < 8) {
            return "Password must be at least 8 characters long";
        }
        if (!Pattern.compile("[A-Z]").matcher(password).find()) {
            return "Password must contain at least one uppercase letter";
        }
        if (!Pattern.compile("[a-z]").matcher(password).find()) {
            return "Password must contain at least one lowercase letter";
        }
        if (!Pattern.compile("[0-9]").matcher(password).find()) {
            return "Password must contain at least one number";
        }
        if (!Pattern.compile("[!@#$%^&*(),.?\":{}|<>]").matcher(password).find()) {
            return "Password must contain at least one special character";
        }
        return null; // Password is valid
    }
}
