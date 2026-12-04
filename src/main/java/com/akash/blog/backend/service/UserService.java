package com.akash.blog.backend.service;

import com.akash.blog.backend.dto.UserDTO;
import com.akash.blog.backend.entity.User;
import com.akash.blog.backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

@Service
public class UserService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    public boolean isAdmin(User user) {
        return user != null && User.ROLE_ADMIN.equalsIgnoreCase(user.getRole());
    }

    public boolean isAdmitted(User user) {
        return isAdmin(user) || (user != null && Boolean.TRUE.equals(user.getAdmitted()));
    }

    public String resolveRole(User user) {
        return isAdmin(user) ? User.ROLE_ADMIN : User.ROLE_USER;
    }

    public UserDTO toUserDTO(User user) {
        if (user == null) {
            return null;
        }
        return new UserDTO(
            user.getId(),
            user.getUsername(),
            user.getAvatar(),
            user.getBio(),
            user.getProfileTitle(),
            resolveRole(user),
            isAdmitted(user),
            user.getCreatedAt()
        );
    }

    public User requireAuthenticatedUser(Authentication authentication) {
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken
                || authentication.getName() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        User user = userRepository.findByUsername(authentication.getName());
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found");
        }
        return user;
    }

    public User requireAdmin(Authentication authentication) {
        User user = requireAuthenticatedUser(authentication);
        if (!isAdmin(user)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Administrator access required");
        }
        return user;
    }

    public User requireAdmittedOrAdmin(Authentication authentication) {
        User user = requireAuthenticatedUser(authentication);
        if (!isAdmitted(user)) {
            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Your account is pending admin admission before you can write or submit content"
            );
        }
        return user;
    }

    public UserDTO getUserProfileByUsername(String username) {
        User user = userRepository.findByUsername(username);
        return toUserDTO(user);
    }

    public User authenticate(String username, String password) {
        User user = userRepository.findByUsername(username);
        if (user != null && passwordEncoder.matches(password, user.getPassword())) {
            return user;
        }
        return null;
    }

    public UserDTO createUser(User user) {
        // Check if username already exists
        if (userRepository.findByUsername(user.getUsername()) != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username already exists");
        }

        user.setPassword(passwordEncoder.encode(user.getPassword()));
        user.setRole(User.ROLE_USER);
        user.setAdmitted(false);
        User savedUser = userRepository.save(user);
        return toUserDTO(savedUser);
    }
    
    public UserDTO getUserProfileById(String userId) {
        Optional<User> userOpt = userRepository.findById(userId);
        return userOpt.map(this::toUserDTO).orElse(null);
    }

    public UserDTO updateUser(String id, User updatedUser) {
        Optional<User> userOpt = userRepository.findById(id);
        if (userOpt.isPresent()) {
            User user = userOpt.get();
            
            // Check if new username is already taken by another user
            if (!user.getUsername().equals(updatedUser.getUsername())) {
                User existingUser = userRepository.findByUsername(updatedUser.getUsername());
                if (existingUser != null) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Username already exists");
                }
            }
            
            user.setUsername(updatedUser.getUsername());
            if (updatedUser.getPassword() != null && !updatedUser.getPassword().isEmpty()) {
                user.setPassword(passwordEncoder.encode(updatedUser.getPassword()));
            }
            userRepository.save(user);
            return toUserDTO(user);
        }
        return null;
    }

    public UserDTO updateAvatar(String username, String avatarData) {
        User user = userRepository.findByUsername(username);
        if (user != null) {
            user.setAvatar(avatarData);
            userRepository.save(user);
            return toUserDTO(user);
        }
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
    }

    public UserDTO updateBio(String username, String bioData) {
        User user = userRepository.findByUsername(username);
        if (user != null) {
            user.setBio(bioData);
            userRepository.save(user);
            return toUserDTO(user);
        }
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
    }

    public UserDTO updateProfileTitle(String username, String profileTitle) {
        User user = userRepository.findByUsername(username);
        if (user != null) {
            user.setProfileTitle(profileTitle);
            userRepository.save(user);
            return toUserDTO(user);
        }
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
    }
}