package com.linyuan.app.groupchat;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r380：基础信息 JSON 片段改走 GmAdminJson。 */
public class GmAdminJsonStructureTest {

    private static final Path MANAGER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GroupChatManager.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GmAdminJson.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void managerDelegatesAndDropsInlineJson() throws IOException {
        String src = read(MANAGER);
        assertTrue(src.contains("GmAdminJson.basicInfo("));
        assertTrue(src.contains("GmAdminJson.demand("));
        assertTrue(src.contains("GmAdminJson.hintField()"));
        assertTrue(src.contains("GmAdminJson.missingIdsError()"));
        assertTrue(src.contains("GmAdminJson.applyBasicInfoError(e.getMessage())"));
        assertTrue(src.contains("GmAdminJson.appliedMessage(note)"));
        assertFalse(src.contains("JSONObject.quote"));
        assertFalse(src.contains("basic_info = 用户的基础事实"));
        assertFalse(src.contains("缺少 ids 参数"));
        assertFalse(src.contains("注入基础信息时出错"));
        assertFalse(src.contains("下一轮起，所有角色都会在上下文顶部看到这些事实"));
    }

    @Test
    public void helperOwnsTheJsonShapes() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("static String basicInfo(long id, String title, String content,"
                + " String category, boolean injected)"));
        assertTrue(src.contains("static String demand(long demandId, String title, int pairs, int answered)"));
        assertTrue(src.contains("static String hintField()"));
        assertTrue(src.contains("static String missingIdsError()"));
        assertTrue(src.contains("static String applyBasicInfoError(String message)"));
        assertTrue(src.contains("static String appliedMessage(String note)"));
        assertTrue(src.contains("JSONObject.quote"));
        assertTrue(src.contains("需求#"));
        assertTrue(src.contains("basic_info = 用户的基础事实"));
        assertFalse(src.contains("import android."));
    }
}