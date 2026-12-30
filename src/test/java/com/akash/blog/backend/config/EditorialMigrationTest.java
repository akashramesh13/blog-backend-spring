package com.akash.blog.backend.config;

import com.akash.blog.backend.entity.Post;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import static org.mockito.Mockito.*;

class EditorialMigrationTest {
    private final MongoTemplate mongo = mock(MongoTemplate.class);
    private final EditorialMigration migration = new EditorialMigration(mongo);

    @Test
    void onlyArchivesThreeAndReplacesCoverAndSubtitle() throws Exception {
        migration.run();
        verify(mongo, times(3)).updateFirst(any(Query.class),
            eq(Update.update("status", Post.STATUS_ARCHIVED)), eq(Post.class));
        verify(mongo).updateFirst(argThat((Query q) ->
            "Voice of the Voiceless".equals(q.getQueryObject().get("title"))),
            argThat((Update update) -> update.modifies("coverImage") && update.modifies("subtitle")
                && !update.modifies("content")), eq(Post.class));
        verify(mongo).upsert(any(Query.class), any(Update.class), eq("editorialMigrations"));
    }

    @Test
    void neverRearchivesRestoredPosts() throws Exception {
        when(mongo.exists(any(Query.class), eq("editorialMigrations"))).thenReturn(true);
        migration.run();
        verify(mongo).updateFirst(argThat((Query q) ->
            q.getQueryObject().get("subtitle").toString().contains("What is life like for our four pawed companions ?")),
            argThat((Update u) -> u.modifies("coverImage") && !u.modifies("status") && !u.modifies("content")),
            eq(Post.class));
        verify(mongo, times(1)).updateFirst(any(Query.class), any(Update.class), eq(Post.class));
    }
}
