package com.linyuan.app.tools;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r590：锁定「我做的网页」工具的四类回执与三条错误。 */
public class WebLinkToolTextTest {

    @Test
    public void argumentErrors() {
        assertEquals("url 是空的 —— 用户给的地址要放进来", WebLinkToolText.urlRequired());
        assertEquals("remove 要带上 title（先用 list 看看有哪些）", WebLinkToolText.removeNeedsTitle());
        assertEquals("写入失败", WebLinkToolText.writeFailed());
        assertEquals("action 只能是 save / list / remove", WebLinkToolText.actionInvalid());
    }

    @Test
    public void saveReceipts() {
        assertEquals("这个地址之前就存过，已更新成「主页」（＋ 面板 → 我做的网页 里能看到）",
                WebLinkToolText.updated("主页"));
        assertEquals("已加好「主页」（＋ 面板 → 我做的网页，点一下就能打开）",
                WebLinkToolText.saved("主页"));
    }

    @Test
    public void removeReceipts() {
        assertEquals("已从「我做的网页」里删掉：主页", WebLinkToolText.removed("主页"));
        assertEquals("没有名字正好叫「主页」的网页；先 list 看看", WebLinkToolText.missing("主页"));
    }
}