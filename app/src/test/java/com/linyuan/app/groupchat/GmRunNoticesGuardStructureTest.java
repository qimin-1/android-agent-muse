package com.linyuan.app.groupchat;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r391：上下文硬停与崩溃提示改走 GmRunNotices。 */
public class GmRunNoticesGuardStructureTest {

    private static final Path MANAGER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GroupChatManager.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GmRunNotices.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void managerDelegatesGuardChecksAndNotices() throws IOException {
        String src = read(MANAGER);
        assertTrue(src.contains("GmRunNotices.hitsContextLimit(this.estimateRoomTokens(roomId), ctxHardStop)"));
        assertTrue(src.contains("GmRunNotices.contextLimitNotice(ctxBudget)"));
        assertTrue(src.contains("GmRunNotices.crashNotice(String.valueOf(t))"));
        assertTrue(src.contains("GmRunNotices.crashNotice(msg)"));
        assertFalse(src.contains("this.estimateRoomTokens(roomId) < ctxHardStop"));
        assertFalse(src.contains("上下文已接近上限（约 "));
        assertFalse(src.contains("\"讨论异常结束：\" +"));
    }

    @Test
    public void helperOwnsGuardAndNotices() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("static boolean hitsContextLimit(int usedTokens, int hardStop)"));
        assertTrue(src.contains("static String contextLimitNotice(int ctxBudget)"));
        assertTrue(src.contains("static String crashNotice(String message)"));
        assertTrue(src.contains("上下文已接近上限（约 "));
        assertTrue(src.contains("讨论异常结束："));
        assertFalse(src.contains("import android."));
    }
}