package com.akash.blog.backend.controller;

import com.akash.blog.backend.entity.MediaAsset;
import com.akash.blog.backend.entity.User;
import com.akash.blog.backend.repository.MediaRepository;
import com.akash.blog.backend.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class MediaControllerTest {

    @Test
    void uploadsValidImageForAdmittedAuthor() {
        MediaRepository mediaRepository = mock(MediaRepository.class);
        UserService userService = mock(UserService.class);
        Authentication auth = mock(Authentication.class);

        User author = new User();
        author.setId("user-1");
        when(userService.requireAdmittedOrAdmin(auth)).thenReturn(author);
        when(mediaRepository.save(any(MediaAsset.class))).thenAnswer(inv -> {
            MediaAsset asset = inv.getArgument(0);
            asset.setId("media-123");
            return asset;
        });

        MediaController controller = new MediaController(mediaRepository, userService);
        MockMultipartFile file = new MockMultipartFile("file", "photo.png", "image/png", java.util.HexFormat.of().parseHex("89504e470d0a1a0a0000000d49484452"));

        ResponseEntity<Map<String, String>> response = controller.uploadImage(file, auth);
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertEquals("media-123", response.getBody().get("id"));
        assertEquals("/media/media-123", response.getBody().get("url"));
    }

    @Test
    void rejectsUnsupportedMimeType() {
        MediaRepository mediaRepository = mock(MediaRepository.class);
        UserService userService = mock(UserService.class);
        Authentication auth = mock(Authentication.class);
        when(userService.requireAdmittedOrAdmin(auth)).thenReturn(new User());

        MediaController controller = new MediaController(mediaRepository, userService);
        MockMultipartFile file = new MockMultipartFile("file", "script.svg", "image/svg+xml", "<svg/>".getBytes());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> controller.uploadImage(file, auth));
        assertEquals(HttpStatus.UNSUPPORTED_MEDIA_TYPE, ex.getStatusCode());
        var disguised = new MockMultipartFile("file", "photo.png", "image/png", "<html>fake image</html>".getBytes());
        assertThrows(ResponseStatusException.class, () -> controller.uploadImage(disguised, auth));
    }

    @Test
    void servesStoredImageWithImmutableCaching() {
        MediaRepository mediaRepository = mock(MediaRepository.class);
        UserService userService = mock(UserService.class);

        MediaAsset asset = new MediaAsset();
        asset.setId("media-123");
        asset.setContentType("image/webp");
        asset.setData(new byte[] {7, 8, 9});
        when(mediaRepository.findById("media-123")).thenReturn(Optional.of(asset));

        MediaController controller = new MediaController(mediaRepository, userService);
        ResponseEntity<byte[]> response = controller.getImage("media-123");
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertArrayEquals(new byte[] {7, 8, 9}, response.getBody());
        assertEquals("nosniff", response.getHeaders().getFirst("X-Content-Type-Options"));
        assertTrue(response.getHeaders().getCacheControl().contains("immutable"));
    }
}
