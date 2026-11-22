package com.linyuan.app.groupchat;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r396：图片重新识别提示改走 GmVisionText。 */
public class GmVisionTextStructureTest {

    private static final Path MANAGER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GroupChatManager.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GmVisionText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void managerDelegatesVisionRetryTexts() throws IOException {
        String src = read(MANAGER);
        assertTrue(src.contains("GmVisionText.retrying()"));
        assertTrue(src.contains("GmVisionText.retryResult(stillFailed)"));
        assertTrue(src.contains("GmVisionText.retryError(e.getMessage())"));
        assertFalse(src.contains("\"正在重新识别图片…\""));
        assertFalse(src.contains("stillFailed == 0 ? \"图片识别完成，内容已交给群里讨论\""));
        assertFalse(src.contains("\"重新识别失败：\" + e.getMessage()"));
    }

    @Test
    public void helperOwnsTheVisionRetryTexts() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("static String retrying()"));
        assertTrue(src.contains("static String retryResult(int stillFailed)"));
        assertTrue(src.contains("static String retryError(String message)"));
        assertTrue(src.contains("正在重新识别图片…"));
        assertTrue(src.contains("识别还是失败，可以过会儿再试"));
        assertFalse(src.contains("import android."));
    }
}