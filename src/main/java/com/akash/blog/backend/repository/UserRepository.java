package com.akash.blog.backend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import com.akash.blog.backend.entity.User;

@Repository
public interface UserRepository extends MongoRepository<User, String> {
    User findByUsername(String username);
    Optional<User> findById(String id);
    List<User> findByRole(String role);
    Page<User> findByAdmitted(Boolean admitted, Pageable pageable);
    List<User> findByUsernameContainingIgnoreCase(String username);
    Page<User> findByUsernameContainingIgnoreCase(String username, Pageable pageable);
    Page<User> findByAdmittedAndUsernameContainingIgnoreCase(Boolean admitted, String username, Pageable pageable);
    long countByAdmitted(Boolean admitted);
}
