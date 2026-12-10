package com.cyberbaron.blog;

import com.cyberbaron.blog.dto.comment.CreateCommentRequest;
import com.cyberbaron.blog.dto.comment.UpdateCommentRequest;
import com.cyberbaron.blog.dto.post.CreatePostRequest;
import com.cyberbaron.blog.exception.NotFoundException;
import com.cyberbaron.blog.service.CommentService;
import com.cyberbaron.blog.service.PostService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.ConfigurableTransactionManager;
import org.springframework.transaction.TransactionExecution;
import org.springframework.transaction.TransactionExecutionListener;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CommentServiceIntegrationTest extends AbstractIntegrationTest {
    @Autowired PostService posts;
    @Autowired CommentService comments;
    @Autowired ConfigurableTransactionManager transactionManager;

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void commitsCommentAndUpdatesCountWithoutTestTransaction() {
        assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
        long postId = posts.create(new CreatePostRequest("Post", "Body", List.of())).id();
        List<String> committedTransactions = new ArrayList<>();
        TransactionExecutionListener listener = new TransactionExecutionListener() {
            @Override
            public void afterCommit(TransactionExecution transaction, Throwable commitFailure) {
                if (commitFailure == null) {
                    committedTransactions.add(transaction.getTransactionName());
                }
            }
        };

        try {
            assertEquals(0, posts.get(postId).commentsCount());
            transactionManager.addListener(listener);
            var created = comments.create(postId, new CreateCommentRequest("Committed comment", postId));

            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
            assertEquals(List.of(CommentService.class.getName() + ".create"), committedTransactions);
            assertEquals(created, comments.get(postId, created.id()));
            assertEquals(List.of(created), comments.list(postId));
            assertEquals(1, posts.get(postId).commentsCount());
        } finally {
            transactionManager.getTransactionExecutionListeners().remove(listener);
            posts.delete(postId);
        }
    }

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
        long commentOwnerPostId = posts.create(new CreatePostRequest("Owner", "Body", List.of())).id();
        long unrelatedPostId = posts.create(new CreatePostRequest("Other", "Body", List.of())).id();
        var comment = comments.create(commentOwnerPostId, new CreateCommentRequest("Original", commentOwnerPostId));

        assertThrows(NotFoundException.class, () -> comments.get(unrelatedPostId, comment.id()));
        assertThrows(NotFoundException.class, () -> comments.update(unrelatedPostId, comment.id(),
                new UpdateCommentRequest(comment.id(), "Changed", unrelatedPostId)));
        assertThrows(NotFoundException.class, () -> comments.delete(unrelatedPostId, comment.id()));
        assertEquals("Original", comments.get(commentOwnerPostId, comment.id()).text());
    }
}
