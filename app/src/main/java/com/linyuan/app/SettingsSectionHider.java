package com.linyuan.app;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

/**
 * V3-030：设置页里「按标题把一段折叠区整体隐藏」的工具。
 *
 * <p>原来五个小方法散在 MainActivity 里，靠 `settingsContentGroup` 之外的容器 id 逐个找节点；
 * 外提后只剩一个入口，Activity 只转发一次。逻辑与切分点完全照搬：先按标题定位起止，
 * 找不到就记日志并原样返回，中间每个子节点递归置 GONE。
 */
final class SettingsSectionHider {

    private SettingsSectionHider() {
    }

    static void hideBasicFeatureSettings(Activity activity) {
        try {

            hideNode(activity, R.id.settingsWebSearchSwitch);
            hideNode(activity, R.id.settingsMemoryUseVectorSwitch);

            hideSection(activity, R.id.collapseContent_switch,
                    com.linyuan.app.core.SettingsSectionText.searchApiTitle(),
                    com.linyuan.app.core.SettingsSectionText.backgroundTitle());

            android.util.Log.i("VC_SETTINGS", com.linyuan.app.core.SettingsLogText.basicSettingsHidden());
        } catch (Throwable t) {
            android.util.Log.w("VC_SETTINGS", com.linyuan.app.core.SettingsLogText.basicSettingsHideFailed(t.getMessage()));
        }
    }

    private static void hideNode(Activity activity, int viewId) {
        View v = activity.findViewById(viewId);
        if (v != null) {
            hideTree(v);
        }
    }

    private static void hideSection(Activity activity, int containerId, String startTitle, String endTitle) {
        View c = activity.findViewById(containerId);
        if (!(c instanceof ViewGroup)) {
            return;
        }
        ViewGroup g = (ViewGroup) c;
        int start = -1;
        int end = g.getChildCount();
        for (int i = 0; i < g.getChildCount(); i++) {
            String t = childText(g.getChildAt(i));
            if (start < 0 && t.startsWith(startTitle)) {
                start = i;
                continue;
            }
            if (start >= 0 && !endTitle.isEmpty() && t.startsWith(endTitle)) {
                end = i;
                break;
            }
        }
        if (start < 0) {
            android.util.Log.w("VC_SETTINGS", com.linyuan.app.core.SettingsLogText.sectionTitleMissing(startTitle));
            return;
        }

        for (int i = start; i < end; i++) {
            hideTree(g.getChildAt(i));
        }
        android.util.Log.i("VC_SETTINGS", com.linyuan.app.core.SettingsLogText.sectionHidden(startTitle, start, end - 1));
    }

    private static void hideTree(View v) {
        if (v == null) {
            return;
        }
        v.setVisibility(View.GONE);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                hideTree(g.getChildAt(i));
            }
        }
    }

    private static String childText(View v) {
        if (v instanceof TextView) {
            CharSequence t = ((TextView) v).getText();
            return t == null ? "" : t.toString();
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                CharSequence t = null;
                View ch = g.getChildAt(i);
                if (ch instanceof TextView) {
                    t = ((TextView) ch).getText();
                }
                if (t != null && t.length() > 0) {
                    return t.toString();
                }
            }
        }
        return "";
    }
}