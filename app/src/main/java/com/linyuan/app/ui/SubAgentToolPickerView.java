package com.linyuan.app.ui;

import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.core.CommonLabels;
import com.linyuan.app.data.SubAgentStore;

import java.util.ArrayList;
import java.util.List;

/**
 * 工具授权弹层（按分组列出全部工具，可多选）（L-010 从 SubAgentManagerPanel 外提）。
 */
final class SubAgentToolPickerView {

    private final SubAgentManagerPanel p;

    private SubAgentToolPickerView(SubAgentManagerPanel p) { this.p = p; }

    static void show(SubAgentManagerPanel p, final List<String> sel, final boolean forSubAgent,
                     final Runnable onDone) {
        new SubAgentToolPickerView(p).open(sel, forSubAgent, onDone);
    }

    private void open(final List<String> sel, final boolean forSubAgent,
                      final Runnable onDone) {
        final Dialog d = new Dialog(p.act);
        LinearLayout root = new LinearLayout(p.act);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(p.host.col(R.color.surface));
        bg.setCornerRadius(p.host.dp(18));
        bg.setStroke(p.host.dp(1), p.host.col(R.color.border));
        root.setBackground(bg);
        root.setPadding(p.host.dp(14), p.host.dp(12), p.host.dp(14), p.host.dp(10));

        TextView title = new TextView(p.act);
        title.setText(SubAgentManagerText.toolsTitle());
        title.setTextColor(p.host.col(R.color.text));
        title.setTextSize(15);
        title.setTypeface(null, Typeface.BOLD);
        root.addView(title);

        MaxHeightScrollView sc = new MaxHeightScrollView(p.act);
        sc.setMaxHeightPx((int) (p.act.getResources().getDisplayMetrics().heightPixels * 0.52f));
        LinearLayout list = new LinearLayout(p.act);
        list.setOrientation(LinearLayout.VERTICAL);
        sc.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sc, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final List<android.widget.CheckBox> boxes = new ArrayList<>();
        final List<String> shown = new ArrayList<>();
        buildToolRows(list, sel, forSubAgent, boxes, shown);
        wireToolChecks(sel, boxes, shown);

        addToolFooter(root, sel, boxes, shown, d, onDone);

        d.setContentView(root);
        applyToolWindow(d);
        d.show();
    }

    void buildToolRows(LinearLayout list, final List<String> sel, boolean forSubAgent,
                               List<android.widget.CheckBox> boxes, List<String> shown) {
        String lastGroup = null;
        for (final String[] row : p.host.toolCatalog()) {
            if (forSubAgent && p.host.asstOnly(row[0])) continue;
            if (!forSubAgent && p.host.isMainChatOnly(row[0])) continue;
            shown.add(row[0]);
            if (!row[2].equals(lastGroup)) {
                lastGroup = row[2];
                addToolGroupHeader(list, lastGroup);
            }
            addToolCard(list, row, sel, boxes);
        }
    }

    void addToolGroupHeader(LinearLayout list, String group) {
        TextView gl = new TextView(p.act);
        gl.setText(group);
        gl.setTextColor(p.host.col(R.color.accent));
        gl.setTextSize(11);
        gl.setTypeface(null, Typeface.BOLD);
        gl.setPadding(p.host.dp(2), p.host.dp(10), 0, p.host.dp(4));
        list.addView(gl);
    }

    void addToolCard(LinearLayout list, final String[] row, final List<String> sel,
                             List<android.widget.CheckBox> boxes) {
        LinearLayout card = new LinearLayout(p.act);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable cb = new GradientDrawable();
        cb.setColor(p.host.col(R.color.bg));
        cb.setCornerRadius(p.host.dp(10));
        cb.setStroke(p.host.dp(1), sel.contains(row[0])
                ? p.host.col(R.color.accent) : p.host.col(R.color.border));
        card.setBackground(cb);
        card.setPadding(p.host.dp(10), p.host.dp(7), p.host.dp(10), p.host.dp(7));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.setMargins(0, 0, 0, p.host.dp(5));
        card.setLayoutParams(cp);

        final android.widget.CheckBox cbx = new android.widget.CheckBox(p.act);
        cbx.setText(row[1]);
        cbx.setTextColor(p.host.col(R.color.text));
        cbx.setTextSize(12.5f);
        cbx.setChecked(sel.contains(row[0]));
        cbx.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        boxes.add(cbx);

        card.setOnClickListener(v -> cbx.setChecked(!cbx.isChecked()));
        card.addView(cbx);
        list.addView(card);
    }

    void wireToolChecks(final List<String> sel, List<android.widget.CheckBox> boxes,
                                List<String> shown) {
        for (int i = 0; i < boxes.size(); i++) {
            final android.widget.CheckBox cb = boxes.get(i);
            final String name = shown.get(i);
            final View parent = (View) cb.getParent();
            Runnable sync = () -> {
                GradientDrawable bg2 = new GradientDrawable();
                bg2.setColor(p.host.col(R.color.bg));
                bg2.setCornerRadius(p.host.dp(10));
                bg2.setStroke(p.host.dp(1), sel.contains(name)
                        ? p.host.col(R.color.accent) : p.host.col(R.color.border));
                parent.setBackground(bg2);
            };
            cb.setOnCheckedChangeListener((b, checked) -> {
                if (checked) {
                    if (!sel.contains(name)) sel.add(name);
                } else {
                    sel.remove(name);
                }
                sync.run();
            });
        }
    }

    void addToolFooter(final LinearLayout root, final List<String> sel,
                               final List<android.widget.CheckBox> boxes,
                               final List<String> shown, final Dialog d,
                               final Runnable onDone) {
        LinearLayout row = new LinearLayout(p.act);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, p.host.dp(10), 0, 0);
        row.setLayoutParams(rlp);
        TextView onlyWeb = p.mkSheetBtn(SubAgentManagerText.onlyWeb());
        onlyWeb.setOnClickListener(v -> {
            final List<String> web = SubAgentStore.subList(SubAgentStore.DEFAULT_TOOLS);
            sel.clear();
            for (int i = 0; i < boxes.size(); i++) {
                boolean want = web.contains(shown.get(i));
                if (boxes.get(i).isChecked() != want) boxes.get(i).setChecked(want);
                else if (want) sel.add(shown.get(i));
            }
        });
        row.addView(onlyWeb);
        row.addView(new View(p.act), new LinearLayout.LayoutParams(0, 1, 1f));
        TextView done = p.mkSheetBtn(CommonLabels.done());
        done.setTextColor(p.host.col(R.color.onAccent));
        done.setBackgroundResource(R.drawable.btn_primary);
        done.setPadding(p.host.dp(18), p.host.dp(6), p.host.dp(18), p.host.dp(6));
        done.setOnClickListener(v -> {
            d.dismiss();
            if (onDone != null) onDone.run();
        });
        row.addView(done);
        root.addView(row);
    }

    void applyToolWindow(final Dialog d) {
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            WindowManager.LayoutParams lp = d.getWindow().getAttributes();
            lp.width = p.host.dialogWidthPx(0.92F);
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            d.getWindow().setAttributes(lp);
        }
    }
}
