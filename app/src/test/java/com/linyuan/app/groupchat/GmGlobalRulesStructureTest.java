package com.linyuan.app.groupchat;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/**
 * 锁住第 453 轮把三条群聊全局纪律从 GroupChatManager 搬到 GmGlobalRules：
 * 常量与长文案只能待在独立类里，使用点全部走 GmGlobalRules。
 */
public class GmGlobalRulesStructureTest {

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
    public void managerNoLongerOwnsTheRules() {
        String src = read("GroupChatManager.java");
        assertFalse(src.contains("DEV_GLOBAL_RULES"));
        assertFalse(src.contains("SCENE_GLOBAL_RULES"));
        assertFalse(src.contains("PERSONAL_GLOBAL_RULES"));
        assertFalse(src.contains("【本群目的】"));
        assertFalse(src.contains("【本群阵容】"));
    }

    @Test
    public void callersUseTheNewOwner() {
        String factory = read("GmRoomFactory.java");
        assertTrue(factory.contains("GmGlobalRules.PERSONAL"));
        assertTrue(factory.contains("GmGlobalRules.SCENE"));
        String settings = read("GmRoomSettingsPanel.java");
        assertTrue(settings.contains("GmGlobalRules.SCENE"));
        assertTrue(settings.contains("GmGlobalRules.DEV"));
        assertTrue(settings.contains("GmGlobalRules.PERSONAL"));
    }

    @Test
    public void helperStaysPureAndExposesThreeRoutes() {
        String src = read("GmGlobalRules.java");
        assertFalse(src.contains("android."));
        assertFalse(src.contains("MainActivity"));
        assertTrue(src.contains("public static final String DEV"));
        assertTrue(src.contains("public static final String SCENE"));
        assertTrue(src.contains("public static final String PERSONAL"));
    }
}