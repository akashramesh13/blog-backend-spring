package com.akash.blog.backend.service;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

class PostTagsTest {
    @Test void acceptsMultipleTagsAndRemovesDuplicates() {
        assertEquals(List.of("ios", "design", "தமிழ்"), PostService.normalizeTags(List.of("#iOS #design", "ios,தமிழ்")));
        assertEquals(List.of(), PostService.normalizeTags(List.of(" # ")));
    }

    @Test void rejectsInvalidTags() {
        for (String invalid : List.of("a.b", "x".repeat(33), "a b c d e f g h i j k")) {
            assertThrows(ResponseStatusException.class, () -> PostService.normalizeTags(List.of(invalid)));
        }
    }
}
