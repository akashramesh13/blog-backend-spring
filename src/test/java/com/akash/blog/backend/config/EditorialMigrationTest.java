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
    void leavesLaterArticleEditsAlone() throws Exception {
        migration.run();
        verify(mongo, times(3)).updateFirst(any(Query.class),
            eq(Update.update("status", Post.STATUS_ARCHIVED)), eq(Post.class));
        verify(mongo, times(3)).updateFirst(any(Query.class), any(Update.class), eq(Post.class));
    }

    @Test
    void replacesOnlyTheKnownArticleRevisionWithoutRearchiving() throws Exception {
        when(mongo.exists(any(Query.class), eq("editorialMigrations"))).thenReturn(true);
        when(mongo.exists(any(Query.class), eq(Post.class))).thenReturn(true);
        migration.run();
        verify(mongo).updateFirst(argThat((Query q) ->
            "6a643f81c61e4436de96bcd6".equals(q.getQueryObject().get("_id"))
                && q.getQueryObject().containsKey("updatedAt")
                && "Voice of the Voiceless".equals(q.getQueryObject().get("title"))),
            argThat((Update u) -> !u.modifies("coverImage") && u.modifies("content")
                && !u.modifies("subtitle")
                && u.getUpdateObject().toString().contains("The Silent Struggle of Stray Cats")
                && u.getUpdateObject().toString().contains("Every paw fed is a life saved")
                && u.modifies("summary") && u.modifies("summarySource")
                && !u.modifies("status") && !u.modifies("likedBy")), eq(Post.class));
        verify(mongo, times(1)).updateFirst(any(Query.class), any(Update.class), eq(Post.class));
    }
}
