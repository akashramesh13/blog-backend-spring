package com.akash.blog.backend.config;

import com.akash.blog.backend.entity.Post;
import java.io.IOException;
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
        // The original archive marker was written even when the subtitle did not match.
        var cover = new ClassPathResource("editorial/voice-of-the-voiceless.jpg");
        var original = approved("6a643f81c61e4436de96bcd6", "Voice of the Voiceless")
            .and("subtitle").in("The silent struggle of stray animals in urban environments.",
                "What is life like for our four pawed companions ?");
        mongo.updateFirst(Query.query(original), new Update()
            .set("subtitle", "Who gets heard in a democracy, and whose stories are left out?")
            .set("coverImage", Base64.getEncoder().encodeToString(cover.getContentAsByteArray())),
            Post.class);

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
