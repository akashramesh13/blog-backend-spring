package com.akash.blog.backend.repository;

import com.akash.blog.backend.entity.MediaAsset;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface MediaRepository extends MongoRepository<MediaAsset, String> {
}
