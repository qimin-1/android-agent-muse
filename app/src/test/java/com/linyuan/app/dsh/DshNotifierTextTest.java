package com.linyuan.app.dsh;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r577：锁定电脑端通知的三个渠道、任务三态、审批标题与按钮。 */
public class DshNotifierTextTest {

    @Test
    public void channels() {
        assertEquals("电脑连接（常驻）", DshNotifierText.connectionChannel());
        assertEquals("手机与笔记本 dsh 智能体保持连接；断开期间会显示重连状态",
                DshNotifierText.connectionChannelDesc());
        assertEquals("电脑任务结果", DshNotifierText.taskChannel());
        assertEquals("电脑端任务完成、失败或被取消时提醒", DshNotifierText.taskChannelDesc());
        assertEquals("电脑端审批请求", DshNotifierText.approvalChannel());
        assertEquals("电脑端要执行有风险的操作时，在这里允许或拒绝（30 分钟内有效）",
                DshNotifierText.approvalChannelDesc());
    }

    @Test
    public void taskTitles() {
        assertEquals("✅ 电脑任务完成", DshNotifierText.taskDone());
        assertEquals("⏹ 电脑任务已取消", DshNotifierText.taskCancelled());
        assertEquals("⚠️ 电脑任务失败", DshNotifierText.taskFailed());
    }

    @Test
    public void approvalWording() {
        assertEquals("未知操作", DshNotifierText.unknownAction());
        assertEquals("工具：run", DshNotifierText.toolLine("run"));
        assertEquals("🛡 电脑端请求审批 · run", DshNotifierText.approvalTitle("run"));
        assertEquals("✅ 允许一次", DshNotifierText.allowOnce());
        assertEquals("⛔ 拒绝", DshNotifierText.deny());
    }

    @Test
    public void failureLogs() {
        assertEquals("任务通知失败: denied", DshNotifierText.taskNotifyFailLog("denied"));
        assertEquals("审批通知失败: denied", DshNotifierText.approvalNotifyFailLog("denied"));
    }
}