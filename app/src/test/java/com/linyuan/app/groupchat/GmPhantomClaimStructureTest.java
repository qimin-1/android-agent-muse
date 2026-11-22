package com.linyuan.app.groupchat;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/**
 * 锁住第 456 轮把假完成复检的自纠提示从 GroupChatManager 搬到 GmPhantomClaim：
 * 判定与提示都由 GmPhantomClaim 负责，管理器中不得回流长文案。
 */
public class GmPhantomClaimStructureTest {

    private static final String SRC = "src/main/java/com/linyuan/app/groupchat/";

    private static File find(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) return f;
            dir = dir.getParentFile();
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
        return null;
    }

    private static String read(String name) {
        try {
            return new String(Files.readAllBytes(find(SRC + name).toPath()),
                    StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void managerDelegatesTheRepairPrompt() {
        String src = read("GroupChatManager.java");
        assertTrue(src.contains("String fix = GmPhantomClaim.repairPrompt(what);"));
        assertFalse(src.contains("【系统核对】"));
        assertFalse(src.contains("查不到对应记录"));
        assertFalse(src.contains("不要重复提交"));
    }

    @Test
    public void helperOwnsThePromptAndStaysPure() {
        String src = read("GmPhantomClaim.java");
        assertTrue(src.contains("static String repairPrompt(String what)"));
        assertTrue(src.contains("【系统核对】"));
        assertFalse(src.contains("android."));
        assertFalse(src.contains("MainActivity"));
    }
}