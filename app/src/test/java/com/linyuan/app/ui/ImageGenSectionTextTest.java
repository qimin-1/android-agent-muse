package com.linyuan.app.ui;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r603：锁定图片轮播的页码与标题。 */
public class ImageGenSectionTextTest {

    @Test
    public void indicatorCarriesIndexAndTotal() {
        assertEquals("← 第 2 / 5 张，左右滑动切换 →", ImageGenSectionText.indicator(2, 5));
    }

    @Test
    public void titleCarriesCount() {
        assertEquals("🖼 图片生成（3张）", ImageGenSectionText.title(3));
    }
}