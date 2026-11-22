package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 群聊启停/重试直操作文案的行为测试。 */
public class GmControlTextTest {

    @Test
    public void pausedNoticeIsExact() {
        assertEquals("已暂停讨论（重新打开「▶ 讨论」后才能继续）。",
                GmControlText.pausedNotice());
    }

    @Test
    public void startedNoticeWithoutAskIgnoresHistory() {
        assertEquals("已开启讨论：说出你的需求，成员们就会开始讨论。",
                GmControlText.startedNotice(false, false));
        assertEquals("已开启讨论：说出你的需求，成员们就会开始讨论。",
                GmControlText.startedNotice(false, true));
    }

    @Test
    public void startedNoticeWithAskAndHistory() {
        assertEquals("已开启讨论：接着之前的内容继续。",
                GmControlText.startedNotice(true, true));
    }

    @Test
    public void startedNoticeWithAskAndNoHistory() {
        assertEquals("已开启讨论：开始讨论你说的需求。",
                GmControlText.startedNotice(true, false));
    }

    @Test
    public void startedToastIsExact() {
        assertEquals("已开启讨论：说出你的需求，他们就会开始",
                GmControlText.startedToast());
    }

    @Test
    public void retryNeedsStartIsExact() {
        assertEquals("先打开「▶ 讨论」开关，再点重试",
                GmControlText.retryNeedsStart());
    }

    @Test
    public void retryRestartIsExact() {
        assertEquals("重新开始讨论（从断掉的角色继续）",
                GmControlText.retryRestart());
    }

    @Test
    public void seqNotFoundKeepsTheNumber() {
        assertEquals("找不到 #0", GmControlText.seqNotFound(0));
        assertEquals("找不到 #42", GmControlText.seqNotFound(42));
    }
}