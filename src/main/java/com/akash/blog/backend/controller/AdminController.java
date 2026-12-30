package com.akash.blog.backend.controller;

import com.akash.blog.backend.dto.CategoryDto;
import com.akash.blog.backend.dto.PostSummaryDto;
import com.akash.blog.backend.dto.UserDTO;
import com.akash.blog.backend.entity.Post;
import com.akash.blog.backend.entity.User;
import com.akash.blog.backend.repository.CategoryRepository;
import com.akash.blog.backend.repository.PostRepository;
import com.akash.blog.backend.repository.UserRepository;
import com.akash.blog.backend.service.CategoryService;
import com.akash.blog.backend.service.PostService;
import com.akash.blog.backend.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/admin")
public class AdminController {

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PostService postService;

    @Autowired
    private PostRepository postRepository;

    @Autowired
    private CategoryService categoryService;

    @Autowired
    private CategoryRepository categoryRepository;

    @GetMapping("/stats")
    public ResponseEntity<Map<String, Long>> getAdminStats(Authentication authentication) {
        userService.requireAdmin(authentication);

        Map<String, Long> stats = new HashMap<>();
        stats.put("pendingPostsCount", postRepository.countByStatus(Post.STATUS_PENDING));
        stats.put("totalPostsCount", postRepository.count());
        stats.put("pendingUsersCount", userRepository.countByAdmitted(false));
        stats.put("totalUsersCount", userRepository.count());
        stats.put("totalCategoriesCount", categoryRepository.count());
        return ResponseEntity.ok(stats);
    }

    @GetMapping("/posts")
    public ResponseEntity<Page<PostSummaryDto>> getAllPostsForAdmin(
        @RequestParam(required = false, defaultValue = "ALL") String status,
        @RequestParam(required = false) String search,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        Authentication authentication
    ) {
        User admin = userService.requireAdmin(authentication);
        return ResponseEntity.ok(postService.getAdminPosts(status, search, page, size, admin));
    }

    @PutMapping("/posts/{id}/approve")
    public ResponseEntity<PostSummaryDto> approvePost(@PathVariable String id, Authentication authentication) {
        User admin = userService.requireAdmin(authentication);
        return ResponseEntity.ok(postService.updatePostStatus(id, Post.STATUS_APPROVED, admin));
    }

    @PutMapping("/posts/{id}/archive")
    public ResponseEntity<PostSummaryDto> archivePost(@PathVariable String id, Authentication authentication) {
        User admin = userService.requireAdmin(authentication);
        return ResponseEntity.ok(postService.updatePostStatus(id, Post.STATUS_ARCHIVED, admin));
    }

    @PutMapping("/posts/{id}/reject")
    public ResponseEntity<PostSummaryDto> rejectPost(@PathVariable String id, Authentication authentication) {
        User admin = userService.requireAdmin(authentication);
        return ResponseEntity.ok(postService.updatePostStatus(id, Post.STATUS_REJECTED, admin));
    }

    @PutMapping("/posts/{id}/pin")
    public ResponseEntity<PostSummaryDto> setPostPinned(
        @PathVariable String id,
        @RequestParam(defaultValue = "true") boolean pinned,
        Authentication authentication
    ) {
        User admin = userService.requireAdmin(authentication);
        return ResponseEntity.ok(postService.updatePostPinned(id, pinned, admin));
    }

    @DeleteMapping("/posts/{id}")
    public ResponseEntity<Void> deleteAnyPost(@PathVariable String id, Authentication authentication) {
        userService.requireAdmin(authentication);
        postService.adminDeletePost(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/users")
    public ResponseEntity<Page<UserDTO>> getUsers(
        @RequestParam(required = false, defaultValue = "ALL") String filter,
        @RequestParam(required = false) String search,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        Authentication authentication
    ) {
        userService.requireAdmin(authentication);
        Pageable pageable = PageRequest.of(page, size, Sort.by("username").ascending());

        boolean hasSearch = search != null && !search.isBlank();
        String normalizedFilter = filter != null ? filter.trim().toUpperCase() : "ALL";

        Page<User> usersPage;
        if ("PENDING".equals(normalizedFilter)) {
            usersPage = hasSearch
                ? userRepository.findByAdmittedAndUsernameContainingIgnoreCase(false, search.trim(), pageable)
                : userRepository.findByAdmitted(false, pageable);
        } else if ("ADMITTED".equals(normalizedFilter)) {
            usersPage = hasSearch
                ? userRepository.findByAdmittedAndUsernameContainingIgnoreCase(true, search.trim(), pageable)
                : userRepository.findByAdmitted(true, pageable);
        } else {
            usersPage = hasSearch
                ? userRepository.findByUsernameContainingIgnoreCase(search.trim(), pageable)
                : userRepository.findAll(pageable);
        }

        return ResponseEntity.ok(usersPage.map(userService::toUserDTO));
    }

    @PutMapping("/users/{id}/admit")
    public ResponseEntity<UserDTO> admitUser(@PathVariable String id, Authentication authentication) {
        userService.requireAdmin(authentication);
        User target = userRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        target.setAdmitted(true);
        target = userRepository.save(target);
        return ResponseEntity.ok(userService.toUserDTO(target));
    }

    @PutMapping("/users/{id}/revoke")
    public ResponseEntity<UserDTO> revokeUserAdmission(@PathVariable String id, Authentication authentication) {
        User admin = userService.requireAdmin(authentication);
        User target = userRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        if (userService.isAdmin(target) || target.getId().equals(admin.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot revoke admission for an administrator");
        }

        target.setAdmitted(false);
        target = userRepository.save(target);
        return ResponseEntity.ok(userService.toUserDTO(target));
    }

    @PutMapping("/users/{id}/role")
    public ResponseEntity<UserDTO> updateUserRole(
        @PathVariable String id,
        @RequestBody Map<String, String> body,
        Authentication authentication
    ) {
        User admin = userService.requireAdmin(authentication);
        User target = userRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        String requestedRole = body != null && body.get("role") != null
            ? body.get("role").trim().toUpperCase()
            : "";

        if (!User.ROLE_ADMIN.equals(requestedRole) && !User.ROLE_USER.equals(requestedRole)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Role must be ADMIN or USER");
        }

        if (target.getId().equals(admin.getId()) && User.ROLE_USER.equals(requestedRole)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot demote your own administrator account");
        }

        target.setRole(requestedRole);
        if (User.ROLE_ADMIN.equals(requestedRole)) {
            target.setAdmitted(true);
        }
        target = userRepository.save(target);
        return ResponseEntity.ok(userService.toUserDTO(target));
    }

    @DeleteMapping("/users/{id}")
    public ResponseEntity<Void> deleteUser(@PathVariable String id, Authentication authentication) {
        User admin = userService.requireAdmin(authentication);
        User target = userRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        if (target.getId().equals(admin.getId()) || userService.isAdmin(target)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot delete an administrator account");
        }

        // Remove all posts authored by this user to avoid orphan DBRefs
        List<Post> userPosts = postRepository.findByUserId(id);
        if (userPosts != null && !userPosts.isEmpty()) {
            postRepository.deleteAll(userPosts);
        }
        userRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/categories")
    public ResponseEntity<CategoryDto> createCategory(@RequestBody CategoryDto categoryDto, Authentication authentication) {
        userService.requireAdmin(authentication);
        return ResponseEntity.ok(categoryService.createCategory(categoryDto));
    }

    @PutMapping("/categories/{id}")
    public ResponseEntity<CategoryDto> updateCategory(
        @PathVariable String id,
        @RequestBody CategoryDto categoryDto,
        Authentication authentication
    ) {
        userService.requireAdmin(authentication);
        return ResponseEntity.ok(categoryService.updateCategory(id, categoryDto));
    }

    @DeleteMapping("/categories/{id}")
    public ResponseEntity<Void> deleteCategory(@PathVariable String id, Authentication authentication) {
        userService.requireAdmin(authentication);
        categoryService.deleteCategory(id);
        return ResponseEntity.noContent().build();
    }
}

