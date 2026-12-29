package com.akash.blog.backend;

import com.akash.blog.backend.dto.PostDto;
import com.akash.blog.backend.entity.Post;
import com.akash.blog.backend.entity.User;
import com.akash.blog.backend.repository.CategoryRepository;
import com.akash.blog.backend.repository.PostRepository;
import com.akash.blog.backend.repository.UserRepository;
import com.akash.blog.backend.service.PostService;
import com.akash.blog.backend.service.SummaryService;
import com.akash.blog.backend.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PostServiceModerationTest {

    @Mock
    private PostRepository postRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CategoryRepository categoryRepository;

    private UserService userService;

    @InjectMocks
    private PostService postService;

    private User pendingUser;
    private User admittedUser;
    private User adminUser;

    @BeforeEach
    void setUp() {
        userService = new UserService();
        ReflectionTestUtils.setField(userService, "userRepository", userRepository);
        ReflectionTestUtils.setField(postService, "userService", userService);
        ReflectionTestUtils.setField(
            postService,
            "summaryService",
            new SummaryService(new ObjectMapper(), "", "", "", "", "")
        );

        pendingUser = new User();
        pendingUser.setId("u-pending");
        pendingUser.setUsername("pendingUser");
        pendingUser.setRole(User.ROLE_USER);
        pendingUser.setAdmitted(false);

        admittedUser = new User();
        admittedUser.setId("u-admitted");
        admittedUser.setUsername("admittedUser");
        admittedUser.setRole(User.ROLE_USER);
        admittedUser.setAdmitted(true);

        adminUser = new User();
        adminUser.setId("u-admin");
        adminUser.setUsername("akash");
        adminUser.setRole(User.ROLE_ADMIN);
        adminUser.setAdmitted(true);
    }

    @Test
    void unadmittedUserCannotCreatePost() {
        when(userRepository.findByUsername("pendingUser")).thenReturn(pendingUser);

        PostDto dto = new PostDto();
        dto.setTitle("Test");
        dto.setContent("Content");

        ResponseStatusException ex = assertThrows(
            ResponseStatusException.class,
            () -> postService.createPost(dto, "pendingUser")
        );
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verify(postRepository, never()).save(any());
    }

    @Test
    void admittedUserCreatePostDefaultsToPendingStatus() {
        when(userRepository.findByUsername("admittedUser")).thenReturn(admittedUser);
        when(postRepository.save(any(Post.class))).thenAnswer(inv -> {
            Post p = inv.getArgument(0);
            p.setId("post-1");
            return p;
        });

        PostDto dto = new PostDto();
        dto.setTitle("Submitted Essay");
        dto.setContent("Body");

        PostDto created = postService.createPost(dto, "admittedUser");
        assertEquals(Post.STATUS_PENDING, created.getStatus());
    }

    @Test
    void adminCreatePostIsApprovedImmediately() {
        when(userRepository.findByUsername("akash")).thenReturn(adminUser);
        when(postRepository.save(any(Post.class))).thenAnswer(inv -> {
            Post p = inv.getArgument(0);
            p.setId("post-2");
            return p;
        });

        PostDto dto = new PostDto();
        dto.setTitle("Admin Essay");
        dto.setContent("Body");

        PostDto created = postService.createPost(dto, "akash");
        assertEquals(Post.STATUS_APPROVED, created.getStatus());
    }

    @Test
    void pendingPostVisibleToAuthorAndAdminButForbiddenToOthers() {
        Post pendingPost = new Post();
        pendingPost.setId("post-p");
        pendingPost.setTitle("Secret Draft");
        pendingPost.setContent("Body");
        pendingPost.setUser(admittedUser);
        pendingPost.setStatus(Post.STATUS_PENDING);

        when(postRepository.findById("post-p")).thenReturn(Optional.of(pendingPost));
        when(userRepository.findByUsername("pendingUser")).thenReturn(pendingUser);
        when(userRepository.findByUsername("admittedUser")).thenReturn(admittedUser);
        when(userRepository.findByUsername("akash")).thenReturn(adminUser);

        // Anonymous cannot read pending post
        assertThrows(ResponseStatusException.class, () -> postService.getPostById("post-p", ""));
        // Other user cannot read pending post
        assertThrows(ResponseStatusException.class, () -> postService.getPostById("post-p", "pendingUser"));
        // Author can view own pending post
        assertEquals(Post.STATUS_PENDING, postService.getPostById("post-p", "admittedUser").getStatus());
        // Admin can view pending post
        assertEquals(Post.STATUS_PENDING, postService.getPostById("post-p", "akash").getStatus());
    }

    @Test
    void adminCanDeleteAnyPostWhileOtherNonOwnersAreForbidden() {
        Post post = new Post();
        post.setId("post-x");
        post.setUser(admittedUser);
        post.setStatus(Post.STATUS_APPROVED);

        when(postRepository.findById("post-x")).thenReturn(Optional.of(post));
        when(userRepository.findByUsername("pendingUser")).thenReturn(pendingUser);
        when(userRepository.findByUsername("akash")).thenReturn(adminUser);

        assertThrows(ResponseStatusException.class, () -> postService.deletePost("post-x", "pendingUser"));
        verify(postRepository, never()).deleteById("post-x");

        postService.deletePost("post-x", "akash");
        verify(postRepository, times(1)).deleteById("post-x");
    }

    @Test
    void publicFeedQueriesOnlyApprovedPosts() {
        Post approved = new Post();
        approved.setId("p-ok");
        approved.setTitle("Published");
        approved.setStatus(Post.STATUS_APPROVED);
        approved.setUser(admittedUser);

        when(postRepository.findAllApprovedSummaries(any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of(approved)));

        Page<?> page = postService.getPostsByCategory(null, null, 0, 5, "latest", "");
        assertEquals(1, page.getTotalElements());
        verify(postRepository).findAllApprovedSummaries(any(Pageable.class));
    }
}

