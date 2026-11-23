package com.linyuan.app.tools;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r604：锁定无障碍服务截图链路的三条日志。 */
public class AccessibilityToolTextTest {

    @Test
    public void screenshotLogsCarryCauseOrCode() {
        assertEquals("保存截图失败: java.lang.RuntimeException: boom",
                AccessibilityToolText.screenshotSaveFailed(new RuntimeException("boom")));
        assertEquals("系统拒绝截图，错误码 -1",
                AccessibilityToolText.screenshotDenied(-1));
        assertEquals("截图异常: java.lang.RuntimeException: boom",
                AccessibilityToolText.screenshotError(new RuntimeException("boom")));
    }
}