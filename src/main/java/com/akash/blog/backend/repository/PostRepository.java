package com.akash.blog.backend.repository;

import com.akash.blog.backend.entity.Post;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import org.springframework.data.mongodb.repository.Update;
import java.time.LocalDateTime;
import java.util.List;

public interface PostRepository extends MongoRepository<Post, String> {
    @Query("{ '_id': ?0, 'updatedAt': ?1 }")
    @Update("{ '$set': { 'summary': ?2, 'summarySource': ?3 } }")
    void updateSummary(String id, LocalDateTime updatedAt, String summary, String source);


    @Query(value = "{ 'status': 'APPROVED' }", fields = "{ 'content': 0, 'coverImage': 0, 'thumbnail': 0 }")
    Page<Post> findAllApprovedSummaries(Pageable pageable);

    @Query(value = "{}", fields = "{ 'content': 0, 'coverImage': 0, 'thumbnail': 0 }")
    Page<Post> findAllAdminSummaries(Pageable pageable);

    @Query(value = "{ 'status': ?0 }", fields = "{ 'content': 0, 'coverImage': 0, 'thumbnail': 0 }")
    Page<Post> findAdminSummariesByStatus(String status, Pageable pageable);

    @Query(
        value = "{ 'status': ?0, '$or': [ " +
                "{ 'title': { '$regex': ?1, '$options': 'i' } }, " +
                "{ 'subtitle': { '$regex': ?1, '$options': 'i' } }, " +
                "{ 'tags': { '$regex': ?1, '$options': 'i' } }, " +
                "{ 'content': { '$regex': ?1, '$options': 'i' } }, " +
                "{ 'category.$id': { '$in': ?2 } }, " +
                "{ 'user.$id': { '$in': ?3 } } " +
                "] }",
        fields = "{ 'content': 0, 'coverImage': 0, 'thumbnail': 0 }"
    )
    Page<Post> searchByStatusAcrossAllFields(String status, String regex, List<Object> categoryIds, List<Object> userIds, Pageable pageable);

    @Query(
        value = "{ 'status': ?0, 'category.$id': ?1, '$or': [ " +
                "{ 'title': { '$regex': ?2, '$options': 'i' } }, " +
                "{ 'subtitle': { '$regex': ?2, '$options': 'i' } }, " +
                "{ 'tags': { '$regex': ?2, '$options': 'i' } }, " +
                "{ 'content': { '$regex': ?2, '$options': 'i' } }, " +
                "{ 'user.$id': { '$in': ?3 } } " +
                "] }",
        fields = "{ 'content': 0, 'coverImage': 0, 'thumbnail': 0 }"
    )
    Page<Post> searchByStatusAndCategoryAcrossAllFields(String status, Object categoryId, String regex, List<Object> userIds, Pageable pageable);

    @Query(
        value = "{ '$or': [ " +
                "{ 'title': { '$regex': ?0, '$options': 'i' } }, " +
                "{ 'subtitle': { '$regex': ?0, '$options': 'i' } }, " +
                "{ 'tags': { '$regex': ?0, '$options': 'i' } }, " +
                "{ 'content': { '$regex': ?0, '$options': 'i' } }, " +
                "{ 'category.$id': { '$in': ?1 } }, " +
                "{ 'user.$id': { '$in': ?2 } } " +
                "] }",
        fields = "{ 'content': 0, 'coverImage': 0, 'thumbnail': 0 }"
    )
    Page<Post> searchAllAdminAcrossAllFields(String regex, List<Object> categoryIds, List<Object> userIds, Pageable pageable);

    @Query(value = "{ 'status': ?0, 'tags': { '$all': ?1 } }",
           fields = "{ 'content': 0, 'coverImage': 0, 'thumbnail': 0 }")
    Page<Post> findTagged(String status, List<String> tags, Pageable pageable);

    @Query(value = "{ 'status': ?0, 'category.$id': ?1, 'tags': { '$all': ?2 } }",
           fields = "{ 'content': 0, 'coverImage': 0, 'thumbnail': 0 }")
    Page<Post> findTaggedInCategory(String status, Object categoryId, List<String> tags, Pageable pageable);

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
