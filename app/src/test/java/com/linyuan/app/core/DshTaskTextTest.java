package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r420：电脑任务发送文案的行为用例。 */
public class DshTaskTextTest {

    @Test
    public void notPairedExplainsHowToPair() {
        assertEquals("手机还没连接电脑。请让用户在输入框「＋」→「连电脑」里扫码配对后再试。",
                DshTaskText.notPaired());
    }

    @Test
    public void disabledExplainsHowToReconnect() {
        assertEquals("手机上的电脑连接已关闭。请用户在「＋」→「连电脑」里重新连接。",
                DshTaskText.disabled());
    }

    @Test
    public void emptyTaskSaysNothingSent() {
        assertEquals("任务内容是空的，没有发送。", DshTaskText.emptyTask());
    }

    @Test
    public void noConversationExplainsBindingFailure() {
        assertEquals("当前没有有效对话，无法绑定电脑会话。", DshTaskText.noConversation());
    }

    @Test
    public void disconnectedIncludesStateLabel() {
        assertEquals("电脑端当前未连接（未连接）。已经让它在后台重连，请稍后再发一次。",
                DshTaskText.disconnected("未连接"));
    }

    @Test
    public void disconnectedKeepsNullAsLiteral() {
        assertEquals("电脑端当前未连接（null）。已经让它在后台重连，请稍后再发一次。",
                DshTaskText.disconnected(null));
    }

    @Test
    public void droppedLocallyIsExact() {
        assertEquals("连接在发送瞬间断开，任务没有送到电脑", DshTaskText.droppedLocally());
    }

    @Test
    public void droppedReplyMentionsResend() {
        assertEquals("任务没有发出去：连接刚好断了。任务卡显示为失败，可以点「重发」。",
                DshTaskText.droppedReply());
    }

    @Test
    public void deliveredCarriesRequestIdAndGuidance() {
        String text = DshTaskText.delivered("req-42");
        assertEquals("已投递到电脑（任务卡已插入当前对话，request_id=req-42）。"
                + "电脑端会异步执行，完成后会自动通知用户；不要在回复里编造执行结果。"
                + "用户问进度或结果时，用 action=task_status 读取。", text);
        assertTrue(text.contains("action=task_status"));
    }

    @Test
    public void deliveredKeepsNullRequestIdAsLiteral() {
        assertTrue(DshTaskText.delivered(null).contains("request_id=null"));
    }

    @Test
    public void rpcDisconnectedIsExact() {
        assertEquals("电脑连接断了", DshTaskText.rpcDisconnected());
    }

    @Test
    public void rpcMainThreadIsExact() {
        assertEquals("电脑 RPC 不能在主线程同步调用", DshTaskText.rpcMainThread());
    }

    @Test
    public void rpcTimeoutIsExact() {
        assertEquals("电脑端没有响应（超时）", DshTaskText.rpcTimeout());
    }

    @Test
    public void rpcFailedIsExact() {
        assertEquals("电脑端返回失败", DshTaskText.rpcFailed());
    }
}