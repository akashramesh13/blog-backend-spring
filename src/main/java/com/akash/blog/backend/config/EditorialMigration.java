package com.akash.blog.backend.config;

import com.akash.blog.backend.entity.Post;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Map;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

@Component
public class EditorialMigration implements CommandLineRunner {
    private static final String MIGRATIONS = "editorialMigrations";
    private static final String VERSION = "voice-cover-and-selected-essays-v1";
    private static final Map<String, String> ARCHIVE = Map.of(
        "6b1b66934d37b53b3521603b", "Listening at the Speed of Light",
        "6b1b66904d37b53b3521603a", "Against the Myth of Effortless Taste",
        "6b1b668c4d37b53b35216039", "Why Boredom Disappeared—and What It Took With It"
    );

    private final MongoTemplate mongo;

    public EditorialMigration(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    @Override
    public void run(String... args) throws IOException {
        var previous = approved("6a643f81c61e4436de96bcd6", "Voice of the Voiceless")
            .and("subtitle").is("Who gets heard in a democracy, and whose stories are left out?")
            .and("updatedAt").is(LocalDateTime.parse("2026-12-30T13:01:07.903"));
        Query article = Query.query(previous);
        if (mongo.exists(article, Post.class)) {
            var cover = new ClassPathResource("editorial/voice-of-the-voiceless.jpg");
            var essay = new ClassPathResource("editorial/voice-of-the-voiceless.md");
            mongo.updateFirst(article, new Update()
                .set("subtitle", "What is life like for our four-pawed companions?")
                .set("coverImage", Base64.getEncoder().encodeToString(cover.getContentAsByteArray()))
                .set("content", essay.getContentAsString(StandardCharsets.UTF_8).strip())
                .unset("summary").unset("summarySource")
                .currentDate("updatedAt"), Post.class);
        }

        Query version = Query.query(Criteria.where("_id").is(VERSION));
        if (mongo.exists(version, MIGRATIONS)) return;

        ARCHIVE.forEach((id, title) -> mongo.updateFirst(Query.query(approved(id, title)),
            Update.update("status", Post.STATUS_ARCHIVED), Post.class));

        mongo.upsert(version, new Update().currentDate("completedAt"), MIGRATIONS);
    }

    private static Criteria approved(String id, String title) {
        return Criteria.where("_id").is(id).and("title").is(title).and("status").is(Post.STATUS_APPROVED);
    }
}
