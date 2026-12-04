package com.akash.blog.backend.repository;

import com.akash.blog.backend.entity.Post;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.util.List;

public interface PostRepository extends MongoRepository<Post, String> {
    @Query(value = "{ 'status': 'APPROVED' }", fields = "{ 'content': 0, 'coverImage': 0, 'thumbnail': 0 }")
    Page<Post> findAllApprovedSummaries(Pageable pageable);

    @Query(value = "{}", fields = "{ 'content': 0, 'coverImage': 0, 'thumbnail': 0 }")
    Page<Post> findAllAdminSummaries(Pageable pageable);

    @Query(value = "{ 'status': ?0 }", fields = "{ 'content': 0, 'coverImage': 0, 'thumbnail': 0 }")
    Page<Post> findAdminSummariesByStatus(String status, Pageable pageable);

    Page<Post> findByStatusAndCategoryId(String status, String categoryId, Pageable pageable);

    Page<Post> findByStatusAndTitleContainingIgnoreCase(String status, String title, Pageable pageable);

    Page<Post> findByStatusAndCategoryIdAndTitleContainingIgnoreCase(String status, String categoryId, String title, Pageable pageable);

    Page<Post> findByUserId(String userId, Pageable pageable);

    Page<Post> findByUserIdAndStatus(String userId, String status, Pageable pageable);

    Page<Post> findByLikedByContaining(String userId, Pageable pageable);

    Page<Post> findByLikedByContainingAndStatus(String userId, String status, Pageable pageable);

    List<Post> findByUserId(String userId);

    Page<Post> findByCategoryId(String categoryId, Pageable pageable);

    Page<Post> findByTitleContainingIgnoreCase(String title, Pageable pageable);

    Page<Post> findByCategoryIdAndTitleContainingIgnoreCase(String categoryId, String title, Pageable pageable);

    long countByStatus(String status);
}
