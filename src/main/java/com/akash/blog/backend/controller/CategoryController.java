package com.akash.blog.backend.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.akash.blog.backend.dto.CategoryDto;
import com.akash.blog.backend.service.CategoryService;
import com.akash.blog.backend.service.UserService;

@RestController
@RequestMapping("/category")
public class CategoryController {
	
    @Autowired
    private CategoryService categoryService;

    @Autowired
    private UserService userService;

    @GetMapping("/")
    public ResponseEntity<List<CategoryDto>> findAllCategories() {
        return ResponseEntity.ok()
            .header(HttpHeaders.CACHE_CONTROL, "public, max-age=300")
            .body(categoryService.findAllCategories());
    }

    @PostMapping("/")
    public ResponseEntity<CategoryDto> createCategory(@RequestBody CategoryDto categoryDto, Authentication authentication) {
        userService.requireAdmittedOrAdmin(authentication);
        return ResponseEntity.ok(categoryService.createCategory(categoryDto));
    }
}
