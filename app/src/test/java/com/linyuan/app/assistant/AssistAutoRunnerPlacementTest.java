package com.linyuan.app.assistant;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/**
 * 锁住第 184 轮把 {@link AssistAutoRunner} 从根包搬进 assistant/ 的落位：
 * 定时激活（无界面跑一轮主助手）不再占根包，但它依赖的三条根包通道必须保持 public ——
 * {@code MainActivity.current/wake}、{@code MainActivity.DEFAULT_SYSTEM_PROMPT}、
 * {@code AutoReplyService.loadSettingsHeadless}。
 */
public class AssistAutoRunnerPlacementTest {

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
    public void runnerNowLivesInAssistantPackage() {
        String s = text("app/src/main/java/com/linyuan/app/assistant/AssistAutoRunner.java");
        assertTrue("must declare the assistant package",
                s.startsWith("package com.linyuan.app.assistant;"));
        assertTrue("must import the activity shell", s.contains("import com.linyuan.app.MainActivity;"));
        assertTrue("must keep the public timer entry", s.contains("public static void run(Context ctx, String src)"));
    }

    @Test
    public void rootCopyIsGone() {
        assertFalse("old root-package AssistAutoRunner must be deleted",
                new File(repoRoot(), "app/src/main/java/com/linyuan/app/AssistAutoRunner.java").exists());
    }

    @Test
    public void rootChannelsStayedPublic() {
        String main = text("app/src/main/java/com/linyuan/app/MainActivity.java");
        assertTrue("DEFAULT_SYSTEM_PROMPT must stay public",
                main.contains("public static final String DEFAULT_SYSTEM_PROMPT"));
        String auto = text("app/src/main/java/com/linyuan/app/AutoReplyService.java");
        assertTrue("loadSettingsHeadless must stay public",
                auto.contains("public static AppSettings loadSettingsHeadless(Context ctx)"));
    }

    @Test
    public void timerToolStillHasItsFiveSteps() {
        String s = text("app/src/main/java/com/linyuan/app/assistant/AssistAutoRunner.java");
        String[] steps = {"selfListResult", "selfRemove", "parseSelfTimes", "selfAddRejected", "selfAddOk"};
        int from = 0;
        for (String step : steps) {
            int at = s.indexOf(step, from);
            assertTrue(step + " must still exist", at > from);
            from = at;
        }
    }
}