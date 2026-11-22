package com.linyuan.app.tools;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ScreenshotToolHandlerTest {

    @Test
    public void onlyTakeScreenshotIsHandled() {
        assertTrue(ScreenshotToolHandler.handles("take_screenshot"));
        assertFalse(ScreenshotToolHandler.handles("generate_image"));
        assertFalse(ScreenshotToolHandler.handles(""));
    }

    @Test
    public void tempDirKeepsTwentyShots() {
        assertEquals(20, ScreenshotToolHandler.TEMP_KEEP_MAX);
    }
}
