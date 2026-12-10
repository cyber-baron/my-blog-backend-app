package com.cyberbaron.blog;

import com.cyberbaron.blog.dto.post.CreatePostRequest;
import com.cyberbaron.blog.exception.NotFoundException;
import com.cyberbaron.blog.repository.PostImageDao;
import com.cyberbaron.blog.service.PostImageService;
import com.cyberbaron.blog.service.PostService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class PostImageServiceIntegrationTest extends AbstractIntegrationTest {
    @Autowired PostService posts;
    @Autowired PostImageService images;
    @Autowired PostImageDao imageDao;

    @Test
    void replacesImageAndDeletesItWithPost() throws Exception {
        long postId = posts.create(new CreatePostRequest("Post", "Body", List.of())).id();
        images.save(postId, new MockMultipartFile("image", "old.png", "image/png", new byte[]{1}));
        byte[] replacement = {2, 3, 4};
        images.save(postId, new MockMultipartFile("image", "new.jpg", "image/jpeg", replacement));

        assertArrayEquals(replacement, images.get(postId).imageData());
        assertEquals("image/jpeg", images.get(postId).contentType());
        posts.delete(postId);
        assertTrue(imageDao.findByPostId(postId).isEmpty());
        assertThrows(NotFoundException.class, () -> images.get(postId));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidUploads")
    void rejectsInvalidUploadsWithoutReplacingExistingImage(String scenario, MockMultipartFile invalidImage)
            throws Exception {
        long postId = posts.create(new CreatePostRequest("Post", "Body", List.of())).id();
        byte[] original = {1, 2, 3};
        images.save(postId, new MockMultipartFile("image", "valid.png", "image/png", original));

        assertThrows(IllegalArgumentException.class, () -> images.save(postId, invalidImage));
        assertArrayEquals(original, images.get(postId).imageData());
        assertEquals("image/png", images.get(postId).contentType());
    }

    static Stream<Arguments> invalidUploads() {
        return Stream.of(
                Arguments.of("empty file",
                        new MockMultipartFile("image", "empty.png", "image/png", new byte[0])),
                Arguments.of("unsupported MIME type",
                        new MockMultipartFile("image", "text.txt", "text/plain", new byte[]{1, 2, 3})),
                Arguments.of("file exceeds size limit",
                        new MockMultipartFile("image", "large.png", "image/png",
                                new byte[(int) PostImageService.MAX_IMAGE_BYTES + 1])));
    }
}