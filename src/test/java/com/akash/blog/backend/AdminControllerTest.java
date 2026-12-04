package com.akash.blog.backend;

import com.akash.blog.backend.controller.AdminController;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminControllerTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PostRepository postRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private PostService postService;

    @Mock
    private CategoryService categoryService;

    private UserService userService;

    @InjectMocks
    private AdminController adminController;

    private User adminUser;
    private User regularUser;
    private Authentication adminAuth;
    private Authentication userAuth;

    @BeforeEach
    void setUp() {
        userService = new UserService();
        ReflectionTestUtils.setField(userService, "userRepository", userRepository);
        ReflectionTestUtils.setField(adminController, "userService", userService);

        adminUser = new User();
        adminUser.setId("a-1");
        adminUser.setUsername("akash");
        adminUser.setRole(User.ROLE_ADMIN);
        adminUser.setAdmitted(true);

        regularUser = new User();
        regularUser.setId("u-1");
        regularUser.setUsername("reader1");
        regularUser.setRole(User.ROLE_USER);
        regularUser.setAdmitted(false);

        adminAuth = new UsernamePasswordAuthenticationToken("akash", null, Collections.emptyList());
        userAuth = new UsernamePasswordAuthenticationToken("reader1", null, Collections.emptyList());
    }

    @Test
    void nonAdminCannotAccessAdminActions() {
        when(userRepository.findByUsername("reader1")).thenReturn(regularUser);

        ResponseStatusException ex1 = assertThrows(
            ResponseStatusException.class,
            () -> adminController.deleteAnyPost("p-1", userAuth)
        );
        assertEquals(HttpStatus.FORBIDDEN, ex1.getStatusCode());

        ResponseStatusException ex2 = assertThrows(
            ResponseStatusException.class,
            () -> adminController.admitUser("u-1", userAuth)
        );
        assertEquals(HttpStatus.FORBIDDEN, ex2.getStatusCode());

        ResponseStatusException ex3 = assertThrows(
            ResponseStatusException.class,
            () -> adminController.approvePost("p-1", userAuth)
        );
        assertEquals(HttpStatus.FORBIDDEN, ex3.getStatusCode());
    }

    @Test
    void adminCanAdmitAndRevokeUsersButCannotRevokeAdmin() {
        when(userRepository.findByUsername("akash")).thenReturn(adminUser);
        when(userRepository.findById("u-1")).thenReturn(Optional.of(regularUser));
        when(userRepository.findById("a-1")).thenReturn(Optional.of(adminUser));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<UserDTO> admitted = adminController.admitUser("u-1", adminAuth);
        assertEquals(Boolean.TRUE, admitted.getBody().getAdmitted());

        ResponseEntity<UserDTO> revoked = adminController.revokeUserAdmission("u-1", adminAuth);
        assertEquals(Boolean.FALSE, revoked.getBody().getAdmitted());

        ResponseStatusException selfEx = assertThrows(
            ResponseStatusException.class,
            () -> adminController.revokeUserAdmission("a-1", adminAuth)
        );
        assertEquals(HttpStatus.BAD_REQUEST, selfEx.getStatusCode());
    }

    @Test
    void adminCanApproveAndDeleteAnyPost() {
        when(userRepository.findByUsername("akash")).thenReturn(adminUser);

        PostSummaryDto approvedDto = new PostSummaryDto();
        approvedDto.setId("p-1");
        approvedDto.setStatus(Post.STATUS_APPROVED);
        when(postService.updatePostStatus("p-1", Post.STATUS_APPROVED, adminUser)).thenReturn(approvedDto);

        ResponseEntity<PostSummaryDto> approved = adminController.approvePost("p-1", adminAuth);
        assertEquals(Post.STATUS_APPROVED, approved.getBody().getStatus());

        ResponseEntity<Void> deleted = adminController.deleteAnyPost("p-1", adminAuth);
        assertEquals(HttpStatus.NO_CONTENT, deleted.getStatusCode());
        verify(postService).adminDeletePost("p-1");
    }

    @Test
    void adminCanManageRolesDeleteRegularUserAndManageCategories() {
        when(userRepository.findByUsername("akash")).thenReturn(adminUser);
        when(userRepository.findById("u-1")).thenReturn(Optional.of(regularUser));
        when(userRepository.findById("a-1")).thenReturn(Optional.of(adminUser));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(postRepository.findByUserId("u-1")).thenReturn(List.of());

        ResponseEntity<UserDTO> promoted = adminController.updateUserRole("u-1", Map.of("role", "ADMIN"), adminAuth);
        assertEquals(User.ROLE_ADMIN, promoted.getBody().getRole());
        assertEquals(Boolean.TRUE, promoted.getBody().getAdmitted());

        ResponseStatusException selfDemoteEx = assertThrows(
            ResponseStatusException.class,
            () -> adminController.updateUserRole("a-1", Map.of("role", "USER"), adminAuth)
        );
        assertEquals(HttpStatus.BAD_REQUEST, selfDemoteEx.getStatusCode());

        regularUser.setRole(User.ROLE_USER);
        ResponseEntity<Void> deletedUser = adminController.deleteUser("u-1", adminAuth);
        assertEquals(HttpStatus.NO_CONTENT, deletedUser.getStatusCode());
        verify(userRepository).deleteById("u-1");

        CategoryDto catDto = new CategoryDto("c-1", "Engineering");
        when(categoryService.createCategory(any())).thenReturn(catDto);
        ResponseEntity<CategoryDto> createdCat = adminController.createCategory(new CategoryDto(null, "Engineering"), adminAuth);
        assertEquals("Engineering", createdCat.getBody().getName());
    }
}

