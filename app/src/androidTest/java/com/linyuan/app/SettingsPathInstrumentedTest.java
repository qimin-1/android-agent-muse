package com.linyuan.app;

import android.test.ActivityInstrumentationTestCase2;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.linyuan.app.core.NavigationText;

/**
 * 设备冒烟（L-006）：从主对话切到设置页，再返回。
 *
 * <p>只验证「入口存在 → 面板可见 → 返回按钮在场 → 能切回对话」这条路径；
 * CI 只编译，真机执行：{@code ./gradlew :app:connectedDebugAndroidTest}。
 */
public class SettingsPathInstrumentedTest extends ActivityInstrumentationTestCase2<MainActivity> {

    public SettingsPathInstrumentedTest() {
        super(MainActivity.class);
    }

    public void testSettingsTabOpensPanelAndBackReturns() {
        final MainActivity act = getActivity();
        final View tab = findByText(act.getWindow().getDecorView(), NavigationText.settingsPageLabel());
        assertNotNull("设置入口（标签文本）缺失", tab);
        getInstrumentation().runOnMainSync(tab::performClick);
        getInstrumentation().waitForIdleSync();

        final View panel = act.findViewById(R.id.settingsPanel);
        assertNotNull("设置面板缺失", panel);
        assertEquals("设置面板应可见", View.VISIBLE, panel.getVisibility());
        assertNotNull("设置返回按钮缺失", act.findViewById(R.id.settingsBackButton));

        final View back = act.findViewById(R.id.settingsBackButton);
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

    private static View findByText(View root, String text) {
        if (root instanceof TextView && text.contentEquals(((TextView) root).getText())) {
            return root;
        }
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                View hit = findByText(group.getChildAt(i), text);
                if (hit != null) {
                    return hit;
                }
            }
        }
        return null;
    }
}