package com.cyberbaron.blog;

import com.cyberbaron.blog.model.PostImage;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class PostImageTest {
    @Test
    void protectsImageContentFromChangesToInputAndReturnedArrays() {
        byte[] input = {1, 2, 3};
        var image = new PostImage(1L, input, "image/png");
        input[0] = 9;
        image.imageData()[1] = 9;

        assertArrayEquals(new byte[]{1, 2, 3}, image.imageData());
    }
}