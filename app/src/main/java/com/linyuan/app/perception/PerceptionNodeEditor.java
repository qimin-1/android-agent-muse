package com.linyuan.app.perception;

import android.app.Activity;
import android.app.Dialog;

import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.core.CommonLabels;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.data.PerceptionStore;
import com.linyuan.app.ui.MaxHeightScrollView;
import com.linyuan.app.ui.UiHost;

/** 感知树节点编辑弹窗（V3-021 从 PerceptionView 外提，字段与保存规则不变）。 */
final class PerceptionNodeEditor {

    private final Activity act;
    private final UiHost host;
    private final AppDatabase db;

    PerceptionNodeEditor(Activity act, UiHost host, AppDatabase db) {
        this.act = act;
        this.host = host;
        this.db = db;
    }

    void show(long nodeId, long parentId, String initTitle, String initContent, Runnable onDone) {
        final boolean isNew = nodeId <= 0;

        LinearLayout box = buildBox();
        box.addView(buildHeader(isNew, parentId, initTitle));
        buildFieldLabel(box, PerceptionText.titleLabel(), 12);
        final EditText titleEd = addTitleField(box, initTitle);
        buildFieldLabel(box, PerceptionText.contentLabel(), 10);
        final EditText contentEd = addContentField(box, initContent);

        final Dialog dlg = new Dialog(act);
        Button save = addFooter(box, dlg);
        wireSave(dlg, save, titleEd, contentEd, nodeId, parentId, isNew, onDone);

        dlg.setContentView(box);
        applyWindow(dlg);
        dlg.show();
    }

    private LinearLayout buildBox() {
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(host.col(R.color.surface));
        bg.setCornerRadius(host.dp(20));
        bg.setStroke(host.dp(1), host.col(R.color.border));
        box.setBackground(bg);
        box.setPadding(host.dp(18), host.dp(16), host.dp(18), host.dp(12));
        return box;
    }

    private TextView buildHeader(boolean isNew, long parentId, String initTitle) {
        TextView h = new TextView(act);
        if (isNew) {
            if (parentId > 0) {
                h.setText(PerceptionText.newChildHeader(PerceptionStore.pathOfId(db, parentId)));
            } else {
                h.setText(PerceptionText.newRootHeader());
            }
        } else {
            h.setText(PerceptionText.editHeader(initTitle));
        }
        h.setTextColor(host.col(R.color.text));
        h.setTextSize(15);
        h.setTypeface(null, Typeface.BOLD);
        return h;
    }

    private TextView buildFieldLabel(LinearLayout box, String label, int topMarginDp) {
        TextView lt = new TextView(act);
        lt.setText(label);
        lt.setTextColor(host.col(R.color.muted));
        lt.setTextSize(11);
        LinearLayout.LayoutParams ltlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ltlp.topMargin = host.dp(topMarginDp);
        lt.setLayoutParams(ltlp);
        box.addView(lt);
        return lt;
    }

    private EditText addTitleField(LinearLayout box, String initTitle) {
        final EditText titleEd = new EditText(act);
        titleEd.setText(initTitle == null ? "" : initTitle);
        titleEd.setTextColor(host.col(R.color.text));
        titleEd.setTextSize(14);
        titleEd.setBackgroundResource(R.drawable.bg_edit);
        titleEd.setPadding(host.dp(12), host.dp(9), host.dp(12), host.dp(9));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = host.dp(6);
        box.addView(titleEd, tlp);
        return titleEd;
    }

    private EditText addContentField(LinearLayout box, String initContent) {
        final EditText contentEd = new EditText(act);
        contentEd.setText(initContent == null ? "" : initContent);
        contentEd.setTextColor(host.col(R.color.text));
        contentEd.setTextSize(13);
        contentEd.setGravity(Gravity.TOP | Gravity.START);
        contentEd.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        contentEd.setBackgroundResource(R.drawable.bg_edit);
        contentEd.setPadding(host.dp(12), host.dp(9), host.dp(12), host.dp(9));
        contentEd.setMinLines(4);
        MaxHeightScrollView cs = new MaxHeightScrollView(act);
        cs.setMaxHeightPx((int) (act.getResources().getDisplayMetrics().heightPixels * 0.30f));
        cs.addView(contentEd, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = host.dp(6);
        box.addView(cs, clp);
        return contentEd;
    }

    private Button addFooter(LinearLayout box, final Dialog dlg) {
        Button cancel = smallBtn(CommonLabels.cancel());
        Button save = smallBtn(CommonLabels.save());
        save.setTextColor(host.col(R.color.onAccent));
        save.setBackgroundResource(R.drawable.btn_primary);
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.END);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = host.dp(12);
        row.setLayoutParams(rlp);
        row.addView(cancel);
        row.addView(save);
        box.addView(row);
        cancel.setOnClickListener(v -> dlg.dismiss());
        return save;
    }

    private Button smallBtn(String text) {
        Button b = new Button(act);
        b.setText(text);
        b.setTextColor(host.col(R.color.text2));
        b.setTextSize(11);
        b.setAllCaps(false);
        b.setBackgroundResource(R.drawable.btn_ghost);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setPadding(host.dp(10), host.dp(5), host.dp(10), host.dp(5));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(host.dp(6), 0, 0, 0);
        b.setLayoutParams(p);
        return b;
    }

    private void wireSave(final Dialog dlg, Button save, final EditText titleEd,
                          final EditText contentEd, final long nodeId, final long parentId,
                          final boolean isNew, final Runnable onDone) {
        save.setOnClickListener(v -> {
            String ttl = titleEd.getText() == null ? "" : titleEd.getText().toString().trim();
            String body = contentEd.getText() == null ? "" : contentEd.getText().toString().trim();
            if (ttl.isEmpty()) {
                host.toast(PerceptionText.needTitle());
                return;
            }
            // 固定标准节点的标题是保留名：新建/改名都不允许占用，否则会出现重名根
            if (parentId == 0 && PerceptionStore.FRAMEWORK_TITLE.equalsIgnoreCase(ttl)
                    && !PerceptionStore.isFrameworkNode(db, nodeId)) {
                host.toast(PerceptionText.reservedName(PerceptionStore.FRAMEWORK_TITLE));
                return;
            }
            if (isNew) {
                long nid = db.insertPerceptionNode(parentId, ttl, body);
                if (nid <= 0) {
                    host.toast(PerceptionText.saveFailed());
                    return;
                }
                host.toast(PerceptionText.savedNew());
            } else {
                db.updatePerceptionNode(nodeId, ttl, body);
                host.toast(PerceptionText.saved());
            }
            dlg.dismiss();
            if (onDone != null) { onDone.run(); }
        });
    }

    private void applyWindow(final Dialog dlg) {
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            WindowManager.LayoutParams lp = dlg.getWindow().getAttributes();
            lp.width = host.dialogWidthPx(0.92F);
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            dlg.getWindow().setAttributes(lp);
        }
    }
}