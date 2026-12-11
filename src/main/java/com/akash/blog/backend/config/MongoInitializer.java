package com.akash.blog.backend.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

import com.akash.blog.backend.entity.Category;
import com.akash.blog.backend.entity.Post;
import com.akash.blog.backend.entity.User;

@Component
public class MongoInitializer implements CommandLineRunner {

    @Autowired
    private MongoTemplate mongoTemplate;

    @Value("${blog.admin.username:akash}")
    private String defaultAdminUsername;

    @Override
    public void run(String... args) {
        // Create indexes
        createIndexes();
        // Create default categories
        createDefaultCategories();
        // Backfill legacy posts and users cleanly without overwriting existing moderation state
        backfillLegacyPostsAndUsers();
    }

    private void createIndexes() {
        // Create indexes for better query performance
        mongoTemplate.indexOps("posts").ensureIndex(
            new Index().on("title", org.springframework.data.domain.Sort.Direction.ASC).background()
        );

        mongoTemplate.indexOps("posts").ensureIndex(
            new Index().on("status", org.springframework.data.domain.Sort.Direction.ASC).background()
        );

        mongoTemplate.indexOps("posts").ensureIndex(
            new Index().on("createdAt", org.springframework.data.domain.Sort.Direction.DESC).background()
        );

        mongoTemplate.indexOps("posts").ensureIndex(
            new Index().on("likesCount", org.springframework.data.domain.Sort.Direction.DESC).background()
        );

        mongoTemplate.indexOps("posts").ensureIndex(
            new Index().on("category.$id", org.springframework.data.domain.Sort.Direction.ASC).background()
        );

        mongoTemplate.indexOps("posts").ensureIndex(
            new Index().on("user.$id", org.springframework.data.domain.Sort.Direction.ASC).background()
        );

        mongoTemplate.indexOps("users").ensureIndex(
            new Index().on("username", org.springframework.data.domain.Sort.Direction.ASC).unique().background()
        );

        mongoTemplate.indexOps("users").ensureIndex(
            new Index().on("role", org.springframework.data.domain.Sort.Direction.ASC).background()
        );

        mongoTemplate.indexOps("users").ensureIndex(
            new Index().on("admitted", org.springframework.data.domain.Sort.Direction.ASC).background()
        );

        mongoTemplate.indexOps("categories").ensureIndex(
            new Index().on("name", org.springframework.data.domain.Sort.Direction.ASC).unique().background()
        );

        mongoTemplate.indexOps("comments").ensureIndex(
            new Index()
                .on("postId", org.springframework.data.domain.Sort.Direction.ASC)
                .on("createdAt", org.springframework.data.domain.Sort.Direction.DESC)
                .background()
        );
    }

    private void createDefaultCategories() {
        // Create default categories if they don't exist
        String[] defaultCategories = {"Technology", "Lifestyle", "Travel"};
        for (String categoryName : defaultCategories) {
            Query query = new Query(Criteria.where("name").is(categoryName));
            if (!mongoTemplate.exists(query, Category.class)) {
                Category category = new Category();
                category.setName(categoryName);
                mongoTemplate.save(category);
            }
        }
    }

    private void backfillLegacyPostsAndUsers() {
        // Existing posts created prior to post moderation default to APPROVED
        Query unstatusedPosts = new Query(new Criteria().orOperator(
            Criteria.where("status").exists(false),
            Criteria.where("status").is(null)
        ));
        mongoTemplate.updateMulti(unstatusedPosts, new Update().set("status", Post.STATUS_APPROVED), "posts");

        // Ensure at least the configured owner account has ADMIN role if no admin exists yet
        boolean hasAdmin = mongoTemplate.exists(new Query(Criteria.where("role").is(User.ROLE_ADMIN)), User.class);
        if (!hasAdmin && defaultAdminUsername != null && !defaultAdminUsername.isBlank()) {
            Query ownerQuery = new Query(Criteria.where("username").is(defaultAdminUsername.trim()));
            User owner = mongoTemplate.findOne(ownerQuery, User.class);
            if (owner != null) {
                owner.setRole(User.ROLE_ADMIN);
                owner.setAdmitted(true);
                mongoTemplate.save(owner);
            }
        }

        // Legacy users missing role or admission flag default to admitted USER so existing authors are not locked out
        Query legacyRoleQuery = new Query(new Criteria().orOperator(
            Criteria.where("role").exists(false),
            Criteria.where("role").is(null)
        ));
        mongoTemplate.updateMulti(legacyRoleQuery, new Update().set("role", User.ROLE_USER), "users");

        Query legacyAdmittedQuery = new Query(new Criteria().orOperator(
            Criteria.where("admitted").exists(false),
            Criteria.where("admitted").is(null)
        ));
        mongoTemplate.updateMulti(legacyAdmittedQuery, new Update().set("admitted", true), "users");
    }
}