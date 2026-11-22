package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;

import java.util.Arrays;
import java.util.List;

import org.junit.Test;

/** 打字通道动作按钮文案的行为测试。 */
public class ImeChannelTextActionsTest {

    @Test
    public void missingPermissionsShowBothSetupActionsFirst() {
        List<String> out = ImeChannelText.actions(false, false, false);
        assertEquals(Arrays.asList(
                "去开启打字通道",
                "重新尝试自动切换授权",
                "改成：打完自动切回",
                "立即切回我的输入法",
                "测试一下能不能打进去"), out);
    }

    @Test
    public void enabledChannelHidesTheOpenSettingsAction() {
        List<String> out = ImeChannelText.actions(true, false, false);
        assertFalse(out.contains("去开启打字通道"));
        assertEquals("重新尝试自动切换授权", out.get(0));
        assertEquals(4, out.size());
    }

    @Test
    public void silentSwitchPermissionHidesTheRetryGrantAction() {
        List<String> out = ImeChannelText.actions(false, true, false);
        assertFalse(out.contains("重新尝试自动切换授权"));
        assertEquals("去开启打字通道", out.get(0));
        assertEquals(4, out.size());
    }

    @Test
    public void fullyReadyShowsOnlyTheThreeCommonActions() {
        List<String> out = ImeChannelText.actions(true, true, false);
        assertEquals(Arrays.asList(
                "改成：打完自动切回",
                "立即切回我的输入法",
                "测试一下能不能打进去"), out);
    }

    @Test
    public void restoreAfterTypingFlipsTheToggleLabel() {
        assertEquals("改成：打完不切回", ImeChannelText.actions(true, true, true).get(0));
    }

    @Test
    public void toggleLabelDefaultsToAutoSwitchBack() {
        assertEquals("改成：打完自动切回", ImeChannelText.actions(true, true, false).get(0));
    }

    @Test
    public void eachCallReturnsAFreshList() {
        List<String> a = ImeChannelText.actions(true, true, false);
        List<String> b = ImeChannelText.actions(true, true, false);
        assertNotSame(a, b);
        a.add("mutated");
        assertEquals(3, b.size());
    }

    @Test
    public void commonActionsAreAlwaysLast() {
        List<String> out = ImeChannelText.actions(false, false, true);
        assertEquals("立即切回我的输入法", out.get(out.size() - 2));
        assertEquals("测试一下能不能打进去", out.get(out.size() - 1));
    }

    @Test
    public void chromeTextIsExact() {
        assertEquals("⌨️ 打字通道", ImeChannelText.panelTitle());
        assertEquals("关闭", ImeChannelText.closeButton());
    }

    @Test
    public void selfTestTextIsExact() {
        assertEquals("lin渊打字通道测试", ImeChannelText.selfTestText());
    }
}
