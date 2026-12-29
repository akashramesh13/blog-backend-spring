package com.akash.blog.backend.controller;

import com.akash.blog.backend.entity.MediaAsset;
import com.akash.blog.backend.entity.User;
import com.akash.blog.backend.repository.MediaRepository;
import com.akash.blog.backend.service.UserService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/media")
public class MediaController {

    private static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;
    private static final Set<String> ALLOWED_MIME_TYPES = Set.of(
        "image/jpeg",
        "image/png",
        "image/webp",
        "image/gif"
    );

    private final MediaRepository mediaRepository;
    private final UserService userService;

    public MediaController(MediaRepository mediaRepository, UserService userService) {
        this.mediaRepository = mediaRepository;
        this.userService = userService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, String>> uploadImage(
        @RequestParam("file") MultipartFile file,
        Authentication authentication
    ) {
        User uploader = userService.requireAdmittedOrAdmin(authentication);

        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Image file is required");
        }
        if (file.getSize() > MAX_IMAGE_BYTES) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Image must be 5 MB or smaller");
        }

        String contentType = file.getContentType() != null ? file.getContentType().toLowerCase() : "";
        if (!ALLOWED_MIME_TYPES.contains(contentType)) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Unsupported image format");
        }

        try {
            byte[] bytes = file.getBytes();
            if (!matchesFormat(contentType, bytes)) {
                throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Invalid image data");
            }
            MediaAsset asset = new MediaAsset();
            asset.setContentType(contentType);
            asset.setData(bytes);
            asset.setSizeBytes(file.getSize());
            asset.setUploadedBy(uploader.getId());
            asset.setCreatedAt(LocalDateTime.now());

            MediaAsset saved = mediaRepository.save(asset);
            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "id", saved.getId(),
                "url", "/media/" + saved.getId()
            ));
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unable to read uploaded image");
        }
    }

    @GetMapping("/{id}")
    public ResponseEntity<byte[]> getImage(@PathVariable String id) {
        MediaAsset asset = mediaRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Image not found"));

        MediaType mediaType;
        try {
            mediaType = MediaType.parseMediaType(asset.getContentType());
        } catch (Exception e) {
            mediaType = MediaType.APPLICATION_OCTET_STREAM;
        }

        return ResponseEntity.ok()
            .contentType(mediaType)
            .cacheControl(CacheControl.maxAge(365, TimeUnit.DAYS).cachePublic().immutable())
            .header("X-Content-Type-Options", "nosniff")
            .body(asset.getData());
    }

    private static boolean matchesFormat(String type, byte[] bytes) {
        if (bytes.length < 12) return false;
        String signature = java.util.HexFormat.of().formatHex(bytes, 0, 12);
        return switch (type) {
            case "image/jpeg" -> signature.startsWith("ffd8ff");
            case "image/png" -> signature.startsWith("89504e470d0a1a0a");
            case "image/gif" -> signature.startsWith("474946383761") || signature.startsWith("474946383961");
            case "image/webp" -> signature.startsWith("52494646") && signature.endsWith("57454250");
            default -> false;
        };
    }
}
