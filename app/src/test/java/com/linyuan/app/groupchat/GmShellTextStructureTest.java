package com.linyuan.app.groupchat;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r387：群聊壳层文案改走 GmShellText。 */
public class GmShellTextStructureTest {

    private static final Path MANAGER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GroupChatManager.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GmShellText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void managerDelegatesAllShellText() throws IOException {
        String src = read(MANAGER);
        assertTrue(src.contains("GmShellText.adminBadge(n)"));
        assertTrue(src.contains("GmShellText.startStop(on)"));
        assertTrue(src.contains("GmShellText.waitingTitle(mem.name, paceWaitMs)"));
        assertTrue(src.contains("GmShellText.speakingTitle(mName, retrying)"));
        assertTrue(src.contains("GmShellText.roomTitle("));
        assertTrue(src.contains("GmShellText.memberName("));
        assertTrue(src.contains("GmShellText.systemRole()"));
        assertTrue(src.contains("GmShellText.inquiryBody(count)"));
        assertFalse(src.contains("🧑‍✈️ 管理员 \""));
        assertFalse(src.contains("群聊（\" +"));
        assertFalse(src.contains("有 \" + count + \" 个问题"));
        assertFalse(src.contains("? \"群聊\" :"));
        assertFalse(src.contains("? \"成员\" :"));
        assertFalse("manager must delegate the system role", src.contains("\"系统\""));
    }

    @Test
    public void helperOwnsAllShellText() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("static String adminBadge(int unread)"));
        assertTrue(src.contains("static String startStop(boolean started)"));
        assertTrue(src.contains("static String waitingTitle(String name, long waitMs)"));
        assertTrue(src.contains("static String speakingTitle(String name, boolean retrying)"));
        assertTrue(src.contains("static String roomTitle(String title)"));
        assertTrue(src.contains("static String memberName(String name)"));
        assertTrue(src.contains("static String systemRole()"));
        assertTrue(src.contains("static String selfRole()"));
        assertTrue(src.contains("static String settingsTitle()"));
        assertTrue(src.contains("static String[] hubTabs()"));
        assertTrue(src.contains("static String inquiryBody(int count)"));
        assertTrue(src.contains("🧑‍✈️ 管理员"));
        assertTrue(src.contains("有 \" + count + \" 个问题需要你确认"));
        assertFalse(src.contains("import android."));
    }
}