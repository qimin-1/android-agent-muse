package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r423：发送按钮三态描述与旋转角改走 SendButtonMode。 */
public class SendButtonModeStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    private static final Path HELPER = Path.of("src/main/java/com/linyuan/app/core/SendButtonMode.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesSendButtonTexts() throws IOException {
        String src = read(ACTIVITY);
        assertTrue(src.contains("sendButton.setContentDescription("
                + "com.linyuan.app.core.SendButtonMode.pauseDescription());"));
        assertTrue(src.contains("sendButton.setContentDescription("
                + "com.linyuan.app.core.SendButtonMode.sendDescription());"));
        assertTrue(src.contains("sendButton.setContentDescription("
                + "com.linyuan.app.core.SendButtonMode.moreDescription());"));
        assertTrue(src.contains("sendButton.setRotation("
                + "com.linyuan.app.core.SendButtonMode.moreRotation("));

        assertFalse(src.contains("\"暂停生成\""));
        assertFalse(src.contains("setContentDescription(\"发送\")"));
        assertFalse(src.contains("setContentDescription(\"更多\")"));
        assertFalse(src.contains("? 45f : 0f"));
    }

    @Test
    public void helperOwnsSendButtonRules() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String pauseDescription()"));
        assertTrue(src.contains("public static String sendDescription()"));
        assertTrue(src.contains("public static String moreDescription()"));
        assertTrue(src.contains("public static float moreRotation(boolean plusPanelOpen)"));
        assertTrue(src.contains("45f"));
        assertFalse(src.contains("import android."));
    }
}