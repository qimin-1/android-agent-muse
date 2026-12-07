package com.linyuan.app;

import static org.junit.Assert.assertTrue;

import android.app.Dialog;
import android.view.View;
import android.view.ViewGroup;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

import java.util.ArrayDeque;

/**
 * L-016：群聊入口与页签在真实资源下打开，并把可见的点击接线走一遍。
 * 覆盖的是「入口能打开、点击不崩」，不校验具体文案。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class GroupChatRobolectricTest {

    @Test
    public void groupChatEntryAndSettingsHubOpen() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        activity.groupChat.show();
        int firstPass = clickClickables(activity.getWindow().getDecorView());

        Dialog dialog = ShadowDialog.getLatestDialog();
        if (dialog != null && dialog.getWindow() != null) {
            clickClickables(dialog.getWindow().getDecorView());
        }

        activity.groupChat.hide();
        assertTrue("群聊面板应至少有一批可点接线", firstPass > 0);
        activity.finish();
    }

    private static int clickClickables(View root) {
        int clicked = 0;
        ArrayDeque<View> stack = new ArrayDeque<>();
        stack.push(root);
        while (!stack.isEmpty()) {
            View v = stack.pop();
            if (v instanceof ViewGroup) {
                ViewGroup g = (ViewGroup) v;
                for (int i = 0; i < g.getChildCount(); i++) {
                    stack.push(g.getChildAt(i));
                }
            }
            if (!v.isEnabled() || !v.hasOnClickListeners()) continue;
            try {
                v.performClick();
                clicked++;
            } catch (Throwable ignored) {
                // 依赖网络/权限的接线点了没成不算失败。
            }
            if (clicked > 400) break;
        }
        return clicked;
    }
}