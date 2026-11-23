package com.linyuan.app.ai;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r599：锁定执行校验的界面提示与三类日志。 */
public class ReplyNudgeTextTest {

    @Test
    public void labelAndDiscardNote() {
        assertEquals("（只写了结论，没调工具）", ReplyNudgeText.labelFallback());
        assertEquals("这条操作没有真的执行，正在重新执行…", ReplyNudgeText.discardNote());
    }

    @Test
    public void fabricatedLogCarriesCountAndLabel() {
        assertEquals("检测到谎报完成（第 2 次）: make_call → 要求真正调用工具",
                ReplyNudgeText.fabricatedLog(2, "make_call"));
    }

    @Test
    public void announcementLogCarriesCountAndSnippet() {
        assertEquals("检测到『只说不做』(第 1 次)，追加执行提醒: 我这就去办",
                ReplyNudgeText.announcementLog(1, "我这就去办"));
    }

    @Test
    public void claimedSendLogCarriesSnippet() {
        String msg = ReplyNudgeText.claimedSendLog("已经发出去了");
        assertTrue(msg.startsWith("检测到『谎报已发送』"));
        assertTrue(msg.endsWith("已经发出去了"));
    }

    @Test
    public void logsAreDistinct() {
        String a = ReplyNudgeText.fabricatedLog(1, "x");
        String b = ReplyNudgeText.announcementLog(1, "x");
        String c = ReplyNudgeText.claimedSendLog("x");
        assertTrue(!a.equals(b) && !b.equals(c) && !a.equals(c));
    }
}