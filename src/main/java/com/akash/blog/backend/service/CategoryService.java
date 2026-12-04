package com.akash.blog.backend.service;

import java.util.List;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.akash.blog.backend.dto.CategoryDto;
import com.akash.blog.backend.entity.Category;
import com.akash.blog.backend.repository.CategoryRepository;

@Service
public class CategoryService {

	private static final Logger logger = LoggerFactory.getLogger(CategoryService.class);

	@Autowired
	private CategoryRepository categoryRepository;

	@Autowired(required = false)
	private MongoTemplate mongoTemplate;
	
	public List<CategoryDto> findAllCategories() {
		return categoryRepository.findAll().stream()
			.map(this::convertToDto)
			.collect(Collectors.toList());
	}
	
	public CategoryDto createCategory(CategoryDto categoryDto) {
		String name = categoryDto != null && categoryDto.getName() != null ? categoryDto.getName().trim() : "";
		if (name.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Category name cannot be blank");
		}
		if (categoryRepository.findByName(name).isPresent()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Category '" + name + "' already exists");
		}

		Category category = new Category();
		category.setName(name);
		category = categoryRepository.save(category);
		return convertToDto(category);
	}

	public CategoryDto updateCategory(String id, CategoryDto categoryDto) {
		Category category = categoryRepository.findById(id)
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found"));

		String newName = categoryDto != null && categoryDto.getName() != null ? categoryDto.getName().trim() : "";
		if (newName.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Category name cannot be blank");
		}

		if (!category.getName().equalsIgnoreCase(newName)) {
			categoryRepository.findByName(newName).ifPresent(existing -> {
				if (!existing.getId().equals(id)) {
					throw new ResponseStatusException(HttpStatus.CONFLICT, "Category '" + newName + "' already exists");
				}
			});
		}

		category.setName(newName);
		category = categoryRepository.save(category);
		return convertToDto(category);
	}

	public void deleteCategory(String id) {
		if (!categoryRepository.existsById(id)) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found");
		}
		// Unlink category reference from existing posts to avoid broken DBRefs
		if (mongoTemplate != null) {
			Query query = new Query(Criteria.where("category.$id").is(id));
			mongoTemplate.updateMulti(query, new Update().unset("category"), "posts");
		}
		logger.info("Deleted category {}", id);
		categoryRepository.deleteById(id);
	}
	
	private CategoryDto convertToDto(Category category) {
		return new CategoryDto(category.getId(), category.getName());
	}
}
