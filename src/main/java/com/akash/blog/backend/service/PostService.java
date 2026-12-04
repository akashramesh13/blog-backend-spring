package com.akash.blog.backend.service;

import com.akash.blog.backend.dto.CategoryDto;
import com.akash.blog.backend.dto.PostDto;
import com.akash.blog.backend.dto.PostSummaryDto;
import com.akash.blog.backend.dto.UserDTO;
import com.akash.blog.backend.entity.Category;
import com.akash.blog.backend.entity.Post;
import com.akash.blog.backend.entity.User;
import com.akash.blog.backend.repository.CategoryRepository;
import com.akash.blog.backend.repository.PostRepository;
import com.akash.blog.backend.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class PostService {

    private static final Logger logger = LoggerFactory.getLogger(PostService.class);

    @Autowired
    private PostRepository postRepository;

    @Autowired
    private UserRepository userRepository;
    
    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private UserService userService;

    private String resolvePostStatus(Post post) {
        return (post != null && post.getStatus() != null && !post.getStatus().isBlank())
            ? post.getStatus()
            : Post.STATUS_APPROVED;
    }

    public List<PostDto> getAllPosts(String username) {
        return postRepository.findAll().stream()
            .filter(post -> Post.STATUS_APPROVED.equals(resolvePostStatus(post)))
            .map(post -> convertToDto(post, username))
            .collect(Collectors.toList());
    }
    
    public Page<PostSummaryDto> getPostsByCategory(String categoryName, String search, int page, int size, String sortBy, String username) {
        String sortProperty = "likes".equalsIgnoreCase(sortBy) ? "likesCount" : "createdAt";
        Pageable pageable = PageRequest.of(page, size, Sort.by(sortProperty).descending());
        Page<Post> postPage;

        boolean hasCategory = categoryName != null && !categoryName.isEmpty();
        boolean hasSearch = search != null && !search.isEmpty();

        if (hasCategory) {
            Category category = categoryRepository.findByName(categoryName)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found: " + categoryName));
            
            logger.info("Found category: {} with id: {}", categoryName, category.getId());
            if (hasSearch) {
                postPage = postRepository.findByStatusAndCategoryIdAndTitleContainingIgnoreCase(
                    Post.STATUS_APPROVED, category.getId(), search, pageable);
            } else {
                postPage = postRepository.findByStatusAndCategoryId(Post.STATUS_APPROVED, category.getId(), pageable);
            }
            logger.info("Fetching approved posts for category: {}", categoryName);
        } else {
            if (hasSearch) {
                postPage = postRepository.findByStatusAndTitleContainingIgnoreCase(Post.STATUS_APPROVED, search, pageable);
            } else {
                postPage = postRepository.findAllApprovedSummaries(pageable);
            }
            logger.info("Fetching all approved posts");
        }

        User currentUser = (username != null && !username.isEmpty()) ? userRepository.findByUsername(username) : null;
        return postPage.map(post -> convertToSummaryDto(post, currentUser));
    }

    public PostDto getPostById(String id, String username) {
        Post post = postRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Post not found"));

        String status = resolvePostStatus(post);
        if (!Post.STATUS_APPROVED.equals(status)) {
            User requester = (username != null && !username.isEmpty()) ? userRepository.findByUsername(username) : null;
            boolean isOwner = requester != null && post.getUser() != null && requester.getId().equals(post.getUser().getId());
            boolean isAdmin = userService.isAdmin(requester);
            if (!isOwner && !isAdmin) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This story is awaiting admin approval");
            }
        }

        return convertToDto(post, username);
    }

    public PostDto createPost(PostDto postDto, String username) {
        User user = userRepository.findByUsername(username);
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found");
        }

        if (!userService.isAdmitted(user)) {
            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Your account must be admitted by an admin before you can write or submit posts"
            );
        }

        Category category = null;
        if (postDto.getCategory() != null && postDto.getCategory().getId() != null) {
            category = categoryRepository.findById(postDto.getCategory().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found"));
        }

        Post post = new Post();
        post.setTitle(postDto.getTitle());
        post.setSubtitle(postDto.getSubtitle());
        post.setContent(postDto.getContent());
        post.setUser(user);
        post.setCategory(category);
        post.setCreatedAt(LocalDateTime.now());
        post.setUpdatedAt(LocalDateTime.now());
        post.setStatus(userService.isAdmin(user) ? Post.STATUS_APPROVED : Post.STATUS_PENDING);

        if (postDto.getCoverImage() != null && !postDto.getCoverImage().isEmpty()) {
            post.setCoverImage(extractBase64Data(postDto.getCoverImage()));
        }

        post = postRepository.save(post);
        return convertToDto(post, username);
    }

    public PostDto updatePost(String id, PostDto postDto, String username) {
        Post post = postRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Post not found"));

        User requester = userRepository.findByUsername(username);
        if (requester == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found");
        }

        if (!userService.isAdmitted(requester)) {
            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Your account must be admitted by an admin before you can edit posts"
            );
        }

        boolean isOwner = post.getUser() != null && post.getUser().getId().equals(requester.getId());
        if (!isOwner && !userService.isAdmin(requester)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Unauthorized to update this post");
        }

        Category category = null;
        if (postDto.getCategory() != null && postDto.getCategory().getId() != null) {
            category = categoryRepository.findById(postDto.getCategory().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found"));
        }

        post.setTitle(postDto.getTitle());
        post.setSubtitle(postDto.getSubtitle());
        post.setContent(postDto.getContent());
        post.setCategory(category);
        post.setUpdatedAt(LocalDateTime.now());
        // Edits by regular users require re-approval before appearing on the public feed
        post.setStatus(userService.isAdmin(requester) ? Post.STATUS_APPROVED : Post.STATUS_PENDING);

        if (postDto.getCoverImage() != null && !postDto.getCoverImage().isEmpty()) {
            post.setCoverImage(extractBase64Data(postDto.getCoverImage()));
        }

        post = postRepository.save(post);
        return convertToDto(post, username);
    }

    public void deletePost(String id, String username) {
        Post post = postRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Post not found"));

        User requester = (username != null && !username.isEmpty()) ? userRepository.findByUsername(username) : null;
        if (requester == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found");
        }

        boolean isOwner = post.getUser() != null && post.getUser().getId().equals(requester.getId());
        if (!isOwner && !userService.isAdmin(requester)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Unauthorized to delete this post");
        }

        postRepository.deleteById(id);
    }
    
    public PostDto toggleLike(String id, String username) {
        Post post = postRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Post not found"));

        if (!Post.STATUS_APPROVED.equals(resolvePostStatus(post))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot like a post that has not been approved");
        }
        
        User user = userRepository.findByUsername(username);
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found");
        }
        
        if (post.getLikedBy() == null) {
            post.setLikedBy(new java.util.HashSet<>());
        }
        
        if (post.getLikedBy().contains(user.getId())) {
            post.getLikedBy().remove(user.getId());
            post.setLikesCount(Math.max(0, post.getLikesCount() - 1));
        } else {
            post.getLikedBy().add(user.getId());
            post.setLikesCount(post.getLikesCount() + 1);
        }
        
        post = postRepository.save(post);
        return convertToDto(post, username);
    }
    
    public Page<PostSummaryDto> getPostsByUserId(String userId, int page, int size, String username) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        User currentUser = (username != null && !username.isEmpty()) ? userRepository.findByUsername(username) : null;
        boolean canViewUnapproved = currentUser != null && (userService.isAdmin(currentUser) || userId.equals(currentUser.getId()));
        Page<Post> postPage = canViewUnapproved
            ? postRepository.findByUserId(userId, pageable)
            : postRepository.findByUserIdAndStatus(userId, Post.STATUS_APPROVED, pageable);
        return postPage.map(post -> convertToSummaryDto(post, currentUser));
    }
    
    public Page<PostSummaryDto> getLikedPostsByUserId(String userId, int page, int size, String username) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        User currentUser = (username != null && !username.isEmpty()) ? userRepository.findByUsername(username) : null;
        return postRepository.findByLikedByContainingAndStatus(userId, Post.STATUS_APPROVED, pageable)
            .map(post -> convertToSummaryDto(post, currentUser));
    }

    public Page<PostSummaryDto> getAdminPosts(String statusFilter, String search, int page, int size, User admin) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        boolean hasStatus = statusFilter != null && !statusFilter.isBlank() && !"ALL".equalsIgnoreCase(statusFilter);
        boolean hasSearch = search != null && !search.isBlank();

        Page<Post> postPage;
        if (hasStatus) {
            String normalizedStatus = statusFilter.trim().toUpperCase();
            postPage = hasSearch
                ? postRepository.findByStatusAndTitleContainingIgnoreCase(normalizedStatus, search.trim(), pageable)
                : postRepository.findAdminSummariesByStatus(normalizedStatus, pageable);
        } else {
            postPage = hasSearch
                ? postRepository.findByTitleContainingIgnoreCase(search.trim(), pageable)
                : postRepository.findAllAdminSummaries(pageable);
        }

        return postPage.map(post -> convertToSummaryDto(post, admin));
    }

    public PostSummaryDto updatePostStatus(String id, String status, User admin) {
        Post post = postRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Post not found"));
        post.setStatus(status);
        post = postRepository.save(post);
        return convertToSummaryDto(post, admin);
    }

    public void adminDeletePost(String id) {
        if (!postRepository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Post not found");
        }
        postRepository.deleteById(id);
    }
    
    private String extractBase64Data(String base64Image) {
        if (base64Image == null || base64Image.isEmpty()) {
            return null;
        }
        int commaIndex = base64Image.indexOf(",");
        if (commaIndex != -1 && commaIndex < base64Image.length() - 1) {
            return base64Image.substring(commaIndex + 1).trim();
        }
        return base64Image.trim();
    }

    private PostSummaryDto convertToSummaryDto(Post post, User currentUser) {
        PostSummaryDto dto = new PostSummaryDto();
        dto.setId(post.getId());
        dto.setTitle(post.getTitle());
        dto.setSubtitle(post.getSubtitle());
        dto.setUser(convertUserToSummaryUserDto(post.getUser()));
        dto.setCreatedAt(post.getCreatedAt());
        dto.setUpdatedAt(post.getUpdatedAt());
        dto.setLikesCount(post.getLikesCount());
        dto.setStatus(resolvePostStatus(post));

        if (post.getCategory() != null) {
            dto.setCategory(new CategoryDto(post.getCategory().getId(), post.getCategory().getName()));
        }

        if (currentUser != null) {
            dto.setOwner(post.getUser() != null && post.getUser().getId().equals(currentUser.getId()));
            if (post.getLikedBy() != null) {
                dto.setLiked(post.getLikedBy().contains(currentUser.getId()));
            }
        }

        return dto;
    }

    private UserDTO convertUserToSummaryUserDto(User user) {
        if (user == null) {
            return null;
        }
        // Lightweight DTO for feed summaries: strictly excludes avatar base64 data, bio, and profileTitle
        return new UserDTO(user.getId(), user.getUsername());
    }

    private PostDto convertToDto(Post post, String username) {
        PostDto dto = convertToDto(post);
        if (username != null && !username.isEmpty()) {
            dto.setOwner(post.getUser() != null && post.getUser().getUsername().equals(username));
            User user = userRepository.findByUsername(username);
            if (user != null && post.getLikedBy() != null) {
                dto.setLiked(post.getLikedBy().contains(user.getId()));
            }
        }
        return dto;
    }

    private UserDTO convertUserToUserDto(User user) {
        return userService.toUserDTO(user);
    }

    private PostDto convertToDto(Post post) {
        PostDto dto = new PostDto();
        dto.setId(post.getId());
        dto.setTitle(post.getTitle());
        dto.setSubtitle(post.getSubtitle());
        dto.setContent(post.getContent());
        dto.setUser(convertUserToUserDto(post.getUser()));
        dto.setCreatedAt(post.getCreatedAt());
        dto.setUpdatedAt(post.getUpdatedAt());
        dto.setStatus(resolvePostStatus(post));
        
        if (post.getCategory() != null) {
            dto.setCategory(new CategoryDto(post.getCategory().getId(), post.getCategory().getName()));
        }
        
        if (post.getCoverImage() != null) {
            String base64Image = post.getCoverImage();
            if (!base64Image.startsWith("data:image")) {
                base64Image = "data:image/jpeg;base64," + base64Image;
            }
            dto.setCoverImage(base64Image);
        }
        
        if (post.getThumbnail() != null) {
            String base64Thumb = post.getThumbnail();
            if (!base64Thumb.startsWith("data:image")) {
                base64Thumb = "data:image/jpeg;base64," + base64Thumb;
            }
            dto.setThumbnail(base64Thumb);
        }
        
        dto.setLikesCount(post.getLikesCount());
        
        return dto;
    }
}
