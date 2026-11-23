package com.linyuan.app.ui;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import com.linyuan.app.R;

/**
 * 设置页的平板两列布局（r607 从 MainActivity 外提）。
 *
 * <p>宽屏时把四个入口按钮排成两列、五个折叠段分到左右栏；回到窄屏时按进入前的顺序还原。
 * 只依赖 {@link Host} 提供的最小能力，方便单测时用假 View 验证布局拼装顺序。
 */
public final class TabletSettingsLayout {

    /** MainActivity 侧需要提供的最小能力。 */
    public interface Host {
        Activity activity();

        int dp(int value);

        boolean isWideLayout();

        View collapseContent(String title);

        View phoneAwarenessView();
    }

    private static final int[] ENTRY_IDS = {
            R.id.memoryEntryButton, R.id.docsEntryButton,
            R.id.gmEntryButton, R.id.providerEntryButton};
    private static final String[] SECTION_KEYS = {
            "switch", "model", "param", "persona", "voiceprint"};

    private final Host host;
    private boolean applied;
    private final java.util.List<Object[]> originalOrder = new java.util.ArrayList<>();

    public TabletSettingsLayout(Host host) {
        this.host = host;
    }

    /** 按当前宽窄屏选择进入两列或还原单列。 */
    public void applyForOrientation() {
        if (host.isWideLayout()) {
            apply();
        } else {
            restore();
        }
    }

    private LinearLayout settingsContent() {
        View sv = host.activity().findViewById(R.id.settingsContent);
        return sv instanceof LinearLayout ? (LinearLayout) sv : null;
    }

    private void restore() {
        if (!applied) {
            return;
        }
        LinearLayout content = settingsContent();
        if (content == null) {
            return;
        }
        try {
            content.removeAllViews();
            for (Object[] rec : originalOrder) {
                View v = (View) rec[0];
                ViewGroup.LayoutParams lp = (ViewGroup.LayoutParams) rec[1];
                if (v == null) {
                    continue;
                }
                if (lp != null) {
                    content.addView(v, lp);
                } else {
                    content.addView(v);
                }
            }
            applied = false;
        } catch (Throwable t) {
            android.util.Log.w("VC_TABLET", com.linyuan.app.core.PlatformLogText.settingsRestoreFailed(t));
        }
    }

    private void apply() {
        if (!host.isWideLayout() || applied) {
            return;
        }
        LinearLayout content = settingsContent();
        if (content == null) {
            return;
        }
        try {
            Parts parts = collect(content);
            if (parts == null) {
                return;
            }

            originalOrder.clear();
            for (int i = 0; i < content.getChildCount(); i++) {
                View c = content.getChildAt(i);
                originalOrder.add(new Object[]{c, c.getLayoutParams()});
            }
            content.removeAllViews();

            addEntryRows(content, parts.entries);
            addColumns(content, parts.sections, parts.phone);

            if (parts.hint != null) {
                content.addView(parts.hint);
            }
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, heightOf(parts.save));
            slp.topMargin = host.dp(14);
            content.addView(parts.save, slp);
            for (View o : parts.others) {
                content.addView(o);
            }

            applied = true;
        } catch (Throwable t) {
            android.util.Log.w("VC_TABLET", com.linyuan.app.core.PlatformLogText.settingsTwoColumnFailed(t));
        }
    }

    private Parts collect(LinearLayout content) {
        Activity act = host.activity();
        java.util.List<View> entries = new java.util.ArrayList<>();
        java.util.Set<View> claimed = new java.util.HashSet<>();
        for (int id : ENTRY_IDS) {
            View x = content.findViewById(id);
            if (x != null && x.getParent() == content) {
                entries.add(x);
                claimed.add(x);
            }
        }
        String[] titles = com.linyuan.app.core.SettingsSectionText.titles();
        java.util.List<View[]> sections = new java.util.ArrayList<>();
        for (int i = 0; i < SECTION_KEYS.length; i++) {
            String k = SECTION_KEYS[i];
            View h = content.findViewById(act.getResources().getIdentifier(
                    "collapseHeader_" + k, "id", act.getPackageName()));
            View shell = host.collapseContent(titles[i]);
            if (h != null && shell != null && h.getParent() == content && shell.getParent() == content) {
                sections.add(new View[]{h, shell});
                claimed.add(h);
                claimed.add(shell);
            }
        }
        View phone = host.phoneAwarenessView();
        if (phone != null && phone.getParent() != content) {
            phone = null;
        }
        if (phone != null) {
            claimed.add(phone);
        }
        View hint = content.findViewById(R.id.settingsHint);
        if (hint != null && hint.getParent() == content) {
            claimed.add(hint);
        }
        View save = content.findViewById(R.id.saveSettingsButton);
        if (save != null && save.getParent() == content) {
            claimed.add(save);
        }

        if (entries.size() < 4 || sections.size() < 5 || save == null) {
            return null;
        }

        java.util.List<View> others = new java.util.ArrayList<>();
        for (int i = 0; i < content.getChildCount(); i++) {
            View c = content.getChildAt(i);
            if (!claimed.contains(c)) {
                others.add(c);
            }
        }
        return new Parts(entries, sections, phone, hint, save, others);
    }

    private void addEntryRows(LinearLayout content, java.util.List<View> entries) {
        Activity act = host.activity();
        for (int i = 0; i < entries.size(); i += 2) {
            LinearLayout row = new LinearLayout(act);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) {
                rlp.topMargin = host.dp(8);
            }
            row.setLayoutParams(rlp);

            int h0 = heightOf(entries.get(i));
            LinearLayout.LayoutParams c1 = new LinearLayout.LayoutParams(0, h0, 1F);
            row.addView(entries.get(i), c1);
            if (i + 1 < entries.size()) {
                LinearLayout.LayoutParams c2 = new LinearLayout.LayoutParams(
                        0, heightOf(entries.get(i + 1)), 1F);
                c2.setMarginStart(host.dp(8));
                row.addView(entries.get(i + 1), c2);
            } else {
                View spacer = new View(act);
                LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, h0, 1F);
                sp.setMarginStart(host.dp(8));
                row.addView(spacer, sp);
            }
            content.addView(row);
        }
    }

    private void addColumns(LinearLayout content, java.util.List<View[]> sections, View phone) {
        Activity act = host.activity();
        LinearLayout cols = new LinearLayout(act);
        cols.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = host.dp(10);
        cols.setLayoutParams(clp);
        LinearLayout colL = new LinearLayout(act);
        colL.setOrientation(LinearLayout.VERTICAL);
        LinearLayout colR = new LinearLayout(act);
        colR.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lpL = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1F);
        LinearLayout.LayoutParams lpR = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1F);
        lpR.setMarginStart(host.dp(10));
        cols.addView(colL, lpL);
        cols.addView(colR, lpR);

        LinearLayout[] target = {colL, colR, colL, colR, colL};
        for (int i = 0; i < sections.size(); i++) {
            LinearLayout col = target[Math.min(i, target.length - 1)];
            col.addView(sections.get(i)[0]);
            col.addView(sections.get(i)[1]);
        }
        if (phone != null) {
            colR.addView(phone);
        }
        content.addView(cols);
    }

    private int heightOf(View v) {
        ViewGroup.LayoutParams lp = v == null ? null : v.getLayoutParams();
        return lp == null ? ViewGroup.LayoutParams.WRAP_CONTENT : lp.height;
    }

    private static final class Parts {
        final java.util.List<View> entries;
        final java.util.List<View[]> sections;
        final View phone;
        final View hint;
        final View save;
        final java.util.List<View> others;

        Parts(java.util.List<View> entries, java.util.List<View[]> sections,
              View phone, View hint, View save, java.util.List<View> others) {
            this.entries = entries;
            this.sections = sections;
            this.phone = phone;
            this.hint = hint;
            this.save = save;
            this.others = others;
        }
    }
}