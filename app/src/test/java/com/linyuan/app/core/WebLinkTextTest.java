package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 网页链接列表文案的行为测试。 */
public class WebLinkTextTest {

    @Test
    public void emptyHintIsExact() {
        assertEquals("还没有。把你的网页地址发给我，我就加到这里。",
                WebLinkText.emptyHint());
    }

    @Test
    public void rowKeepsTitle() {
        assertEquals("\ud83c\udf10 百度", WebLinkText.row("百度"));
    }

    @Test
    public void rowKeepsNullAsText() {
        assertEquals("\ud83c\udf10 null", WebLinkText.row(null));
    }

    @Test
    public void rowKeepsEmptyTitle() {
        assertEquals("\ud83c\udf10 ", WebLinkText.row(""));
    }

    @Test
    public void footerHintIsExact() {
        assertEquals("长按可改名或删除 · 发给助手就能继续加",
                WebLinkText.footerHint());
    }

    @Test
    public void openFailedKeepsMessage() {
        assertEquals("无法打开链接：boom", WebLinkText.openFailed("boom"));
    }

    @Test
    public void openFailedKeepsNullAsText() {
        assertEquals("无法打开链接：null", WebLinkText.openFailed(null));
    }
}