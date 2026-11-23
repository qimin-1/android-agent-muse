package com.linyuan.app.dsh;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class DshClientTextTest {

    @Test
    public void connectionDetailsCopy() {
        assertEquals("还没有配对电脑", DshClientText.unpairedDetail());
        assertEquals("电脑连接已在手机上关闭", DshClientText.disabledDetail());
        assertEquals("已断开", DshClientText.idleDetail());
        assertEquals("连接断开，3 秒后重连", DshClientText.reconnecting(3));
        assertEquals("正在连接 https://example.test", DshClientText.connecting("https://example.test"));
        assertEquals("电脑端已移除这台手机的配对，请重新扫码", DshClientText.revokedDetail());
    }

    @Test
    public void pairingErrorsCopy() {
        assertEquals("只允许 HTTPS 连接：http://example.test", DshClientText.httpsOnly("http://example.test"));
        assertEquals("配对令牌读取失败，请重新配对", DshClientText.tokenReadFailed());
        assertEquals("连接失败", DshClientText.connectFailed());
        assertEquals("配对已失效（HTTP 401），请重新扫码", DshClientText.pairExpired(401));
        assertEquals("连接失败: timeout code=0", DshClientText.connectFailedLog("timeout", 0));
    }

    @Test
    public void rpcAndFrameCopy() {
        assertEquals("电脑端没有响应（超时）", DshClientText.rpcTimeout());
        assertEquals("发送失败：socket closed", DshClientText.sendFailed("socket closed"));
        assertEquals("处理帧失败 task.event: boom", DshClientText.frameFailed("task.event", "boom"));
        assertEquals("电脑端返回错误", DshClientText.remoteError());
    }

    @Test
    public void taskTerminalCopy() {
        assertEquals("任务失败", DshClientText.taskFailed());
        assertEquals("任务已取消", DshClientText.taskCancelled());
        assertEquals("任务已完成", DshClientText.taskDone());
    }
}