package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 上下文硬停与崩溃提示的行为测试。 */
public class GmRunNoticesGuardTest {

    @Test
    public void belowTheHardStopDoesNotTrigger() {
        assertFalse(GmRunNotices.hitsContextLimit(9999, 10000));
    }

    @Test
    public void exactlyAtTheHardStopTriggers() {
        assertTrue(GmRunNotices.hitsContextLimit(10000, 10000));
    }

    @Test
    public void aboveTheHardStopTriggers() {
        assertTrue(GmRunNotices.hitsContextLimit(10001, 10000));
    }

    @Test
    public void zeroBudgetTriggersImmediately() {
        assertTrue(GmRunNotices.hitsContextLimit(0, 0));
    }

    @Test
    public void contextNoticeRoundsBudgetToTenThousands() {
        assertEquals("上下文已接近上限（约 10 万 token 预算），为安全起见结束讨论。"
                + "若还需继续，请导出方案后另开新群继续。",
                GmRunNotices.contextLimitNotice(100000));
    }

    @Test
    public void contextNoticeTruncatesSmallBudgets() {
        assertEquals("上下文已接近上限（约 0 万 token 预算），为安全起见结束讨论。"
                + "若还需继续，请导出方案后另开新群继续。",
                GmRunNotices.contextLimitNotice(9999));
    }

    @Test
    public void crashNoticeKeepsTheMessage() {
        assertEquals("讨论异常结束：boom", GmRunNotices.crashNotice("boom"));
    }

    @Test
    public void crashNoticeKeepsEmptyMessage() {
        assertEquals("讨论异常结束：", GmRunNotices.crashNotice(""));
    }
}