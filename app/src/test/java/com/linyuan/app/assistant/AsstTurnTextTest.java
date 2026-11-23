package com.linyuan.app.assistant;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r602：锁定后台触发主助手的拉起文案。 */
public class AsstTurnTextTest {

    @Test
    public void wakeTexts() {
        assertEquals("主助手不在，拉起它", AsstTurnText.wakingUp());
        assertEquals("主助手起不来（后台拉 Activity 被拦），这一轮没跑",
                AsstTurnText.wakeFailed());
    }

    @Test
    public void fullToolsetCarriesCount() {
        assertEquals("走主助手完整工具集（7 个工具）", AsstTurnText.fullToolset(7));
    }
}