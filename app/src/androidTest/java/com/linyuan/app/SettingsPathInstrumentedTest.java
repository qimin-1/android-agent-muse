package com.linyuan.app;

import android.test.ActivityInstrumentationTestCase2;
import android.view.View;

/**
 * 设备冒烟（L-006）：从主对话切到设置页，再返回。
 *
 * <p>主界面的设置入口是顶部标题（点一下进设置页），没有底部标签栏；
 * 只验证「入口存在 → 面板可见 → 返回按钮在场 → 能切回对话」这条路径；
 * CI 只编译，真机执行：{@code ./gradlew :app:connectedDebugAndroidTest}。
 */
public class SettingsPathInstrumentedTest extends ActivityInstrumentationTestCase2<MainActivity> {

    public SettingsPathInstrumentedTest() {
        super(MainActivity.class);
    }

    public void testSettingsTabOpensPanelAndBackReturns() {
        final MainActivity act = getActivity();
        final View entry = act.findViewById(R.id.headerTitle);
        assertNotNull("设置入口（顶部标题）缺失", entry);
        getInstrumentation().runOnMainSync(entry::performClick);
        getInstrumentation().waitForIdleSync();

        final View panel = act.findViewById(R.id.settingsPanel);
        assertNotNull("设置面板缺失", panel);
        assertEquals("设置面板应可见", View.VISIBLE, panel.getVisibility());
        final View back = act.findViewById(R.id.settingsBackButton);
        assertNotNull("设置返回按钮缺失", back);

        getInstrumentation().runOnMainSync(back::performClick);
        getInstrumentation().waitForIdleSync();
        assertEquals("返回后设置面板应收起", View.GONE, panel.getVisibility());
    }

    /** 设置页的关键开关必须在场（深色主题 / 思考模式）。 */
    public void testSettingsKeepsCoreSwitches() {
        MainActivity act = getActivity();
        assertNotNull("深色主题开关缺失", act.findViewById(R.id.settingsDarkThemeSwitch));
        assertNotNull("思考模式开关缺失", act.findViewById(R.id.settingsThinkingSwitch));
    }
}