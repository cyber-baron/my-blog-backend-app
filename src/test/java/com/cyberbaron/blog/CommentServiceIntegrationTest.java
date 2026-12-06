package com.cyberbaron.blog;

import com.cyberbaron.blog.dto.comment.CreateCommentRequest;
import com.cyberbaron.blog.dto.comment.UpdateCommentRequest;
import com.cyberbaron.blog.dto.post.CreatePostRequest;
import com.cyberbaron.blog.exception.NotFoundException;
import com.cyberbaron.blog.service.CommentService;
import com.cyberbaron.blog.service.PostService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CommentServiceIntegrationTest extends AbstractIntegrationTest {
    @Autowired PostService posts;
    @Autowired CommentService comments;

    @Test
    void updatesAndDeletesCommentAndRecalculatesCount() {
        long postId = posts.create(new CreatePostRequest("Post", "Body", List.of())).id();
        var created = comments.create(postId, new CreateCommentRequest("Original", postId));
        var updated = comments.update(postId, created.id(),
                new UpdateCommentRequest(created.id(), "Edited", postId));

        assertEquals("Edited", updated.text());
        assertEquals(List.of(updated), comments.list(postId));
        assertEquals(1, posts.get(postId).commentsCount());

        comments.delete(postId, created.id());
        assertTrue(comments.list(postId).isEmpty());
        assertEquals(0, posts.get(postId).commentsCount());
        assertThrows(NotFoundException.class, () -> comments.get(postId, created.id()));
    }

    @Test
    void cannotReadOrMutateCommentThroughAnotherPost() {
        long owner = posts.create(new CreatePostRequest("Owner", "Body", List.of())).id();
        long other = posts.create(new CreatePostRequest("Other", "Body", List.of())).id();
        var comment = comments.create(owner, new CreateCommentRequest("Original", owner));

        assertThrows(NotFoundException.class, () -> comments.get(other, comment.id()));
        assertThrows(NotFoundException.class, () -> comments.update(other, comment.id(),
                new UpdateCommentRequest(comment.id(), "Changed", other)));
        assertThrows(NotFoundException.class, () -> comments.delete(other, comment.id()));
        assertEquals("Original", comments.get(owner, comment.id()).text());
    }
}