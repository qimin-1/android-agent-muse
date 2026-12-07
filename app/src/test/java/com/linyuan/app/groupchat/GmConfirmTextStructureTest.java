package com.linyuan.app.groupchat;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/**
 * 锁住 r379 + r676：定稿按钮/确认清单文案改走 GmConfirmText。
 *
 * <p>r676 把清单装配搬到 GmConfirmListOps，所以「管理器里出现 pending/confirmed」不再成立；
 * 改为：管理器只留按钮与标题，清单行文案归 GmConfirmListOps，整组源码仍不许内联中文文案。
 */
public class GmConfirmTextStructureTest {

    private static final Path MANAGER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GroupChatManager.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GmConfirmText.java");
    private static final Path LIST_OPS =
            Path.of("src/main/java/com/linyuan/app/groupchat/GmConfirmListOps.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void managerDelegatesAndKeepsNoInlineCopy() throws IOException {
        String src = read(MANAGER);
        assertTrue(src.contains("GmConfirmText.button("));
        assertTrue(src.contains("GmConfirmText.title("));
        assertTrue("清单装配走 Ops", src.contains("GmConfirmListOps.build("));
        assertFalse(src.contains("（还没确认）"));
        assertFalse(src.contains("（已确认）"));
        assertFalse(src.contains("（全员已确认，讨论可以结束）"));
        assertFalse(src.contains("（还差 "));
        assertFalse(src.contains("\"定稿 \" +"));
    }

    @Test
    public void listOpsOwnsTheRowLabels() throws IOException {
        String src = read(LIST_OPS);
        assertTrue(src.contains("GmConfirmText.pending("));
        assertTrue(src.contains("GmConfirmText.confirmed("));
        assertFalse("行文案不许内联", src.contains("（还没确认）"));
        assertFalse("行文案不许内联", src.contains("（已确认）"));
    }

    @Test
    public void helperOwnsAllLabels() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("static String button(int confirmed, int active)"));
        assertTrue(src.contains("static String pending(String name)"));
        assertTrue(src.contains("static String confirmed(String name)"));
        assertTrue(src.contains("static String title(int confirmed, int active, int waiting)"));
        assertTrue(src.contains("（还没确认）"));
        assertTrue(src.contains("（已确认）"));
        assertTrue(src.contains("（全员已确认，讨论可以结束）"));
        assertTrue(src.contains("（还差 "));
        assertFalse(src.contains("import android."));
    }
}