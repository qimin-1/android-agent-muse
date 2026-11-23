package com.linyuan.app.dsh;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r581：锁定审批页的标题、参数区标题、说明、倒计时与三条提示。 */
public class DshApprovalTextTest {

    @Test
    public void header() {
        assertEquals("🛡 电脑端请求审批", DshApprovalText.title());
        assertEquals("操作：run_command", DshApprovalText.toolLine("run_command"));
        assertEquals("未知", DshApprovalText.unknownTool());
    }

    @Test
    public void argsAndNote() {
        assertEquals("具体参数（电脑端将执行的内容）", DshApprovalText.argsTitle());
        assertEquals("只允许这一次；任务结束后权限自动收回。手机不在线时，电脑端会一直等到超时。",
                DshApprovalText.note());
    }

    @Test
    public void countdown() {
        assertEquals("审批已超时；可以回到对话查看任务状态。", DshApprovalText.expired());
        assertEquals("剩余 29 分 5 秒（超时视为拒绝）", DshApprovalText.countdown(29 * 60 + 5));
        assertEquals("剩余 0 分 9 秒（超时视为拒绝）", DshApprovalText.countdown(9));
    }

    @Test
    public void toasts() {
        assertEquals("电脑连接已断开，暂时发不出审批结果", DshApprovalText.disconnectedToast());
        assertEquals("发送失败，请重试", DshApprovalText.sendFailedToast());
    }
}