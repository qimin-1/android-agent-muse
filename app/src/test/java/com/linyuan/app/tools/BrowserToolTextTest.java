package com.linyuan.app.tools;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r560：锁定内置浏览器工具的参数校验、读页提示与操作回执。 */
public class BrowserToolTextTest {

    @Test
    public void parameterErrors() {
        assertEquals("未知浏览器工具", BrowserToolText.unknownTool());
        assertEquals("url 不能为空", BrowserToolText.urlRequired());
        assertEquals("query 不能为空", BrowserToolText.queryRequired());
        assertEquals("text 不能为空", BrowserToolText.textRequired());
        assertEquals("text 不能为空（要给页面上能看到的文字）", BrowserToolText.clickTextRequired());
    }

    @Test
    public void noPageTwoForms() {
        assertEquals("内置浏览器还没打开过网页。先用 browser_open 或 browser_search 打开一个。",
                BrowserToolText.noPage());
        assertEquals("内置浏览器还没打开过网页", BrowserToolText.noPageShort());
    }

    @Test
    public void readNotes() {
        assertEquals("读不到页面正文（页面可能还在加载，或内容不是文本）", BrowserToolText.readFailed());
        assertEquals("注意：这一页还在加载/跳转中，读到的可能是上一个页面。稍等一下再读一次更准。",
                BrowserToolText.readNoteLoading());
        assertEquals("以上是用户正在看的那个网页的可见文字。", BrowserToolText.readNoteDone());
    }

    @Test
    public void clickAndLinks() {
        assertEquals("点击没能执行（页面可能还在加载，先等它加载完或 browser_read 看一眼）",
                BrowserToolText.clickFailed());
        assertEquals("点完页面可能已经在跳转。要确认新页面内容用 browser_read。", BrowserToolText.clickNote());
        assertEquals("当前页面没有列出可点的链接（可能是还没加载完，或页面本身没有链接）。",
                BrowserToolText.noLinks());
        assertEquals("以上是当前页面可点的文字（「文字 -> 目标地址」）。用 browser_click 点其中一条。",
                BrowserToolText.linksNote());
    }

    @Test
    public void typeBackAndClose() {
        assertEquals("输入没能执行（页面可能还在加载）", BrowserToolText.typeFailed());
        assertEquals("已返回上一页。要看内容用 browser_read。", BrowserToolText.backDone());
        assertEquals("已经是第一页了，没有更早的历史可退（浏览器面板没关，内容还在）。",
                BrowserToolText.firstPage());
        assertEquals("已关闭内置浏览器", BrowserToolText.closed());
    }
}