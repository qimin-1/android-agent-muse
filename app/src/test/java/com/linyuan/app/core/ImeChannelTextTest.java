package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Behavior tests for the keyboard-channel status text. */
public class ImeChannelTextTest {

    @Test
    public void allReadyShowsEveryCheckAndTheFooter() {
        assertEquals("系统里已启用：✅\n"
                        + "能全自动切换输入法：✅\n"
                        + "现在是当前输入法：是\n"
                        + "打完自动切回：是\n"
                        + "\n一切就绪 ✅",
                ImeChannelText.summary(true, true, true, true));
    }

    @Test
    public void disabledChannelShowsCrossAndNoFooter() {
        String text = ImeChannelText.summary(false, true, true, true);
        assertTrue(text.startsWith("系统里已启用：❌"));
        assertFalse(text.contains("一切就绪"));
    }

    @Test
    public void noSilentSwitchShowsCrossAndNoFooter() {
        String text = ImeChannelText.summary(true, false, true, true);
        assertTrue(text.contains("能全自动切换输入法：❌"));
        assertFalse(text.contains("一切就绪"));
    }

    @Test
    public void notCurrentIsReportedButDoesNotBlockReadiness() {
        String text = ImeChannelText.summary(true, true, false, true);
        assertTrue(text.contains("现在是当前输入法：否"));
        assertTrue(text.contains("一切就绪 ✅"));
    }

    @Test
    public void restoreFlagIsReportedButDoesNotBlockReadiness() {
        String text = ImeChannelText.summary(true, true, true, false);
        assertTrue(text.contains("打完自动切回：否"));
        assertTrue(text.contains("一切就绪 ✅"));
    }

    @Test
    public void bothMissingShowsTwoCrossesAndNoFooter() {
        String text = ImeChannelText.summary(false, false, false, false);
        assertTrue(text.startsWith("系统里已启用：❌"));
        assertTrue(text.contains("能全自动切换输入法：❌"));
        assertFalse(text.contains("一切就绪"));
    }
}