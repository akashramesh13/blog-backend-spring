package com.akash.blog.backend.entity;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Document(collection = "media")
@Data
public class MediaAsset {
    @Id
    private String id;
    private String contentType;
    private byte[] data;
    private long sizeBytes;
    private String uploadedBy;
    private LocalDateTime createdAt;
}
