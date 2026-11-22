package com.linyuan.app.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/**
 * 锁住第 183 轮把 {@link AsstTurn} 从根包搬进 assistant/ 的落位：
 * 后台「让主助手跑一轮」的入口不再占根包，但访问主助手壳子的两条通道（current / wake）
 * 必须保持 public —— 搬家的前提就是它们已经对外可见。
 */
public class AsstTurnPlacementTest {

    private static File repoRoot() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            if (new File(dir, "app/src/main/java/com/linyuan/app").isDirectory()) return dir;
            dir = dir.getParentFile();
        }
        fail("repo root not found from " + new File("").getAbsolutePath());
        return null;
    }

    private static String text(String rel) {
        try {
            return new String(Files.readAllBytes(new File(repoRoot(), rel).toPath()),
                    StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void asstTurnNowLivesInAssistantPackage() {
        String s = text("app/src/main/java/com/linyuan/app/assistant/AsstTurn.java");
        assertTrue("AsstTurn must declare the assistant package",
                s.startsWith("package com.linyuan.app.assistant;"));
        assertTrue("AsstTurn must import the activity shell",
                s.contains("import com.linyuan.app.MainActivity;"));
        assertTrue("AsstTurn must still be a final utility class",
                s.contains("public final class AsstTurn"));
    }

    @Test
    public void rootCopyIsGone() {
        assertFalse("old root-package AsstTurn must be deleted",
                new File(repoRoot(), "app/src/main/java/com/linyuan/app/AsstTurn.java").exists());
    }

    @Test
    public void mainActivityKeepsTheTwoEntryPointsPublic() {
        String s = text("app/src/main/java/com/linyuan/app/MainActivity.java");
        assertTrue("current() must stay public for assistant/",
                s.contains("public static MainActivity current()"));
        assertTrue("wake(Context) must stay public for assistant/",
                s.contains("public static MainActivity wake(Context ctx)"));
    }

    @Test
    public void asstTurnStillSerializesBackgroundRounds() {
        String s = text("app/src/main/java/com/linyuan/app/assistant/AsstTurn.java");
        int lock = s.indexOf("private static final Object LOCK = new Object();");
        int run = s.indexOf("public static AiClient.ChatResult run(");
        assertTrue("serialization lock must exist", lock >= 0);
        assertTrue("background entry must still be run(...)", run > lock);
        assertEquals("run() must still synchronize on LOCK", true,
                s.substring(run, Math.min(s.length(), run + 900)).contains("synchronized (LOCK)"));
    }
}