package com.linyuan.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r598：锁定图片/文档折叠按钮的四条文案。 */
public class MessageMediaTextTest {

    @Test
    public void imageToggle() {
        assertEquals("📷 查看图片", MessageMediaText.imageView());
        assertEquals("📷 收起图片", MessageMediaText.imageCollapse());
    }

    @Test
    public void docTitleCarriesChars() {
        assertEquals("📄 周报（123 字）", MessageMediaText.docTitle("周报", 123));
        assertTrue(MessageMediaText.docTitle("x", 0).endsWith("（0 字）"));
    }

    @Test
    public void docCollapsedTitle() {
        assertEquals("📄 周报（收起）", MessageMediaText.docCollapsed("周报"));
    }

    @Test
    public void bothTitlesKeepDocIcon() {
        assertTrue(MessageMediaText.docTitle("a", 1).startsWith("📄 "));
        assertTrue(MessageMediaText.docCollapsed("a").startsWith("📄 "));
    }
}