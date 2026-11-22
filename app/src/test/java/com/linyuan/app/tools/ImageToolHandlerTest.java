package com.linyuan.app.tools;

import com.linyuan.app.ai.ImageGen;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ImageToolHandlerTest {

    @Test
    public void onlyImageToolsAreHandled() {
        assertTrue(ImageToolHandler.handles("generate_image"));
        assertTrue(ImageToolHandler.handles("list_image_models"));
        assertFalse(ImageToolHandler.handles("take_screenshot"));
    }

    @Test
    public void countIsClampedToOneToSix() {
        assertEquals(1, ImageToolHandler.clampCount(0));
        assertEquals(1, ImageToolHandler.clampCount(-3));
        assertEquals(1, ImageToolHandler.clampCount(1));
        assertEquals(3, ImageToolHandler.clampCount(3));
        assertEquals(6, ImageToolHandler.clampCount(7));
    }

    @Test
    public void unknownSizeFallsBackToSquare() {
        assertEquals(ImageGen.SIZE_SQUARE, ImageToolHandler.normalizeSize("nonsense"));
        assertEquals(ImageGen.SIZE_SQUARE, ImageToolHandler.normalizeSize(""));
        assertEquals(ImageGen.SIZE_LANDSCAPE, ImageToolHandler.normalizeSize(ImageGen.SIZE_LANDSCAPE));
        assertEquals(ImageGen.SIZE_PORTRAIT, ImageToolHandler.normalizeSize(ImageGen.SIZE_PORTRAIT));
    }

    @Test
    public void unknownModelFallsBackToConfigured() {
        assertEquals("configured-model", ImageToolHandler.normalizeModel("bogus", "configured-model"));
        assertEquals(ImageGen.MODEL_FAST, ImageToolHandler.normalizeModel(ImageGen.MODEL_FAST, "configured-model"));
        assertEquals(ImageGen.MODEL_PRO, ImageToolHandler.normalizeModel(ImageGen.MODEL_PRO, "configured-model"));
    }
}
