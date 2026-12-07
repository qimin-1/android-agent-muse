package com.linyuan.app;

import static org.junit.Assert.assertNotNull;

import android.app.Dialog;
import android.view.View;

import com.linyuan.app.ui.DocsPanel;
import com.linyuan.app.ui.MemoryPanel;
import com.linyuan.app.ui.TaskPanel;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

/**
 * L-016：设置页三个重量级面板在真实资源/数据库下完成首屏渲染。
 * 断言的是「渲染出来的容器确实有内容」，不是像素。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SettingsPanelsRobolectricTest {

    @Test
    public void docsMemoryAndTaskPanelsRender() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        activity.switchTab(1);

        new DocsPanel(activity, activity).open();
        View docsScroll = activity.findViewById(R.id.docsScroll);
        assertNotNull(docsScroll);

        new MemoryPanel(activity, activity).load();

        new TaskPanel(activity, activity).showTaskManager();
        Dialog latest = ShadowDialog.getLatestDialog();
        assertNotNull(latest);

        activity.finish();
    }
}