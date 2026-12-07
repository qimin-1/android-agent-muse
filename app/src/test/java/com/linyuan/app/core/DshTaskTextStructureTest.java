package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r420：电脑任务发送文案改走 DshTaskText。 */
public class DshTaskTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** V3-030：相关实现已外提。 */
    private static final Path DSH = Path.of("src/main/java/com/linyuan/app/DshBridge.java");
    private static final Path HELPER = Path.of("src/main/java/com/linyuan/app/core/DshTaskText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesDshTaskTexts() throws IOException {
        String src = read(ACTIVITY) + read(DSH);
        assertTrue(src.contains("return com.linyuan.app.core.DshTaskText.notPaired();"));
        assertTrue(src.contains("return com.linyuan.app.core.DshTaskText.disabled();"));
        assertTrue(src.contains("if (text.isEmpty()) {")
                && src.contains("return com.linyuan.app.core.DshTaskText.emptyTask();"));
        assertTrue(src.contains("if (conv <= 0) {")
                && src.contains("return com.linyuan.app.core.DshTaskText.noConversation();"));
        assertTrue(src.contains("com.linyuan.app.core.DshTaskText.disconnected("
                + "dshControl().dshStateLabel(client.state()))"));
        assertTrue(src.contains("client.failTaskLocally(requestId, "
                + "com.linyuan.app.core.DshTaskText.droppedLocally());"));
        assertTrue(src.contains("return com.linyuan.app.core.DshTaskText.droppedReply();"));
        assertTrue(src.contains("return com.linyuan.app.core.DshTaskText.delivered(requestId);"));
        assertTrue(src.contains("cb.onResult(false, null, "
                + "com.linyuan.app.core.DshTaskText.rpcDisconnected());"));
        assertTrue(src.contains("new IllegalStateException("
                + "com.linyuan.app.core.DshTaskText.rpcMainThread());"));
        assertTrue(src.contains("new Exception(com.linyuan.app.core.DshTaskText.rpcTimeout())"));
        assertTrue(src.contains("? com.linyuan.app.core.DshTaskText.rpcFailed() : err[0]"));

        assertFalse(src.contains("\"手机还没连接电脑"));
        assertFalse(src.contains("\"手机上的电脑连接已关闭"));
        assertFalse(src.contains("\"任务内容是空的"));
        assertFalse(src.contains("\"当前没有有效对话"));
        assertFalse(src.contains("\"电脑端当前未连接"));
        assertFalse(src.contains("\"连接在发送瞬间断开"));
        assertFalse(src.contains("\"任务没有发出去"));
        assertFalse(src.contains("\"已投递到电脑"));
        assertFalse(src.contains("\"电脑连接断了\""));
        assertFalse(src.contains("\"电脑 RPC 不能在主线程同步调用\""));
        assertFalse(src.contains("\"电脑端没有响应（超时）\""));
        assertFalse(src.contains("\"电脑端返回失败\""));
    }

    @Test
    public void helperOwnsDshTaskTexts() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String notPaired()"));
        assertTrue(src.contains("public static String disabled()"));
        assertTrue(src.contains("public static String emptyTask()"));
        assertTrue(src.contains("public static String noConversation()"));
        assertTrue(src.contains("public static String disconnected(String stateLabel)"));
        assertTrue(src.contains("public static String droppedLocally()"));
        assertTrue(src.contains("public static String droppedReply()"));
        assertTrue(src.contains("public static String delivered(String requestId)"));
        assertTrue(src.contains("public static String rpcDisconnected()"));
        assertTrue(src.contains("public static String rpcMainThread()"));
        assertTrue(src.contains("public static String rpcTimeout()"));
        assertTrue(src.contains("public static String rpcFailed()"));
        assertTrue(src.contains("action=task_status"));
        assertFalse(src.contains("import android."));
    }
}