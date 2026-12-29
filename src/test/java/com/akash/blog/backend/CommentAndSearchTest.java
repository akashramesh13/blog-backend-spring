package com.akash.blog.backend;

import com.akash.blog.backend.dto.CommentDto;
import com.akash.blog.backend.dto.CreateCommentRequest;
import com.akash.blog.backend.entity.Category;
import com.akash.blog.backend.entity.Comment;
import com.akash.blog.backend.entity.Post;
import com.akash.blog.backend.entity.User;
import com.akash.blog.backend.repository.CategoryRepository;
import com.akash.blog.backend.repository.CommentRepository;
import com.akash.blog.backend.repository.PostRepository;
import com.akash.blog.backend.repository.UserRepository;
import com.akash.blog.backend.service.CommentService;
import com.akash.blog.backend.service.PostService;
import com.akash.blog.backend.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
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
class CommentAndSearchTest {

    @Mock
    private CommentRepository commentRepository;

    @Mock
    private PostRepository postRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CategoryRepository categoryRepository;

    private UserService userService;

    @InjectMocks
    private CommentService commentService;

    @InjectMocks
    private PostService postService;

    private User signedInUser;
    private User adminUser;
    private Post approvedPost;

    @BeforeEach
    void setUp() {
        userService = new UserService();
        ReflectionTestUtils.setField(userService, "userRepository", userRepository);
        ReflectionTestUtils.setField(commentService, "userService", userService);
        ReflectionTestUtils.setField(postService, "userService", userService);

        signedInUser = new User();
        signedInUser.setId("u-reader");
        signedInUser.setUsername("reader1");
        signedInUser.setRole(User.ROLE_USER);
        signedInUser.setAdmitted(true);

        adminUser = new User();
        adminUser.setId("u-admin");
        adminUser.setUsername("akash");
        adminUser.setRole(User.ROLE_ADMIN);
        adminUser.setAdmitted(true);

        approvedPost = new Post();
        approvedPost.setId("post-1");
        approvedPost.setTitle("Test Essay");
        approvedPost.setStatus(Post.STATUS_APPROVED);
        approvedPost.setUser(adminUser);
    }

    @Test
    void signedInUserPostingAnonymouslyPersistsZeroUserIdentity() {
        when(postRepository.findById("post-1")).thenReturn(Optional.of(approvedPost));
        when(userRepository.findByUsername("reader1")).thenReturn(signedInUser);
        when(commentRepository.save(any(Comment.class))).thenAnswer(inv -> {
            Comment c = inv.getArgument(0);
            c.setId("c-anon");
            return c;
        });

        CreateCommentRequest req = new CreateCommentRequest();
        req.setContent("  Honest anonymous feedback  ");
        req.setAnonymous(true);
        req.setAuthorName("ShouldBeIgnored");

        CommentDto dto = commentService.createComment("post-1", req, "reader1");

        ArgumentCaptor<Comment> captor = ArgumentCaptor.forClass(Comment.class);
        verify(commentRepository).save(captor.capture());
        Comment saved = captor.getValue();

        assertNull(saved.getUserId(), "Anonymous comment must never persist userId");
        assertTrue(saved.isAnonymous());
        assertEquals("Anonymous", saved.getAuthorName());
        assertEquals("Honest anonymous feedback", saved.getContent());

        assertEquals("Anonymous", dto.getAuthorName());
        assertNull(dto.getAuthorAvatar());
        assertTrue(dto.isAnonymous());
        assertFalse(dto.isCanDelete(), "Non-admin cannot claim ownership of anonymous comment");
    }

    @Test
    void unauthenticatedGuestCanCommentAnonymouslyWithoutAccount() {
        when(postRepository.findById("post-1")).thenReturn(Optional.of(approvedPost));
        when(commentRepository.save(any(Comment.class))).thenAnswer(inv -> {
            Comment c = inv.getArgument(0);
            c.setId("c-guest");
            return c;
        });

        CreateCommentRequest req = new CreateCommentRequest();
        req.setContent("Great read!");
        req.setAnonymous(false);
        req.setAuthorName("");

        CommentDto dto = commentService.createComment("post-1", req, "");

        assertTrue(dto.isAnonymous());
        assertEquals("Anonymous", dto.getAuthorName());
        assertFalse(dto.isCanDelete());
    }

    @Test
    void nonOwnerCannotDeleteNamedCommentButAdminCan() {
        Comment named = new Comment();
        named.setId("c-1");
        named.setPostId("post-1");
        named.setUserId("u-admin");
        named.setAuthorName("akash");
        named.setAnonymous(false);
        named.setContent("Hello");

        when(commentRepository.findById("c-1")).thenReturn(Optional.of(named));
        when(userRepository.findByUsername("reader1")).thenReturn(signedInUser);
        when(userRepository.findByUsername("akash")).thenReturn(adminUser);

        ResponseStatusException ex = assertThrows(
            ResponseStatusException.class,
            () -> commentService.deleteComment("post-1", "c-1", "reader1")
        );
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verify(commentRepository, never()).deleteById("c-1");

        commentService.deleteComment("post-1", "c-1", "akash");
        verify(commentRepository, times(1)).deleteById("c-1");
    }

    @Test
    void searchQueriesAcrossTitleSubtitleContentCategoryAndAuthor() {
        Category cat = new Category();
        cat.setId("66f000000000000000000001");
        cat.setName("Science");

        when(categoryRepository.findByNameContainingIgnoreCase("scien(ce)")).thenReturn(List.of(cat));
        when(userRepository.findByUsernameContainingIgnoreCase("scien(ce)")).thenReturn(List.of());
        when(postRepository.searchByStatusAcrossAllFields(
            eq(Post.STATUS_APPROVED),
            eq("scien\\(ce\\)"),
            anyList(),
            anyList(),
            any(Pageable.class)
        )).thenReturn(new PageImpl<>(List.of(approvedPost)));

        var page = postService.getPostsByCategory(null, "scien(ce)", 0, 5, "latest", "");
        assertEquals(1, page.getTotalElements());
        verify(postRepository).searchByStatusAcrossAllFields(
            eq(Post.STATUS_APPROVED),
            eq("scien\\(ce\\)"),
            anyList(),
            anyList(),
            any(Pageable.class)
        );
    }

    @Test
    void hashtagSearchRequiresAllTagsAndApprovedStatus() {
        var tags = List.of("design", "android");
        when(postRepository.findTagged(eq(Post.STATUS_APPROVED), eq(tags), any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of()));
        postService.getPostsByCategory(null, "#Design #android", 0, 5, "latest", "");
        verify(postRepository).findTagged(eq(Post.STATUS_APPROVED), eq(tags), any(Pageable.class));
    }
}
