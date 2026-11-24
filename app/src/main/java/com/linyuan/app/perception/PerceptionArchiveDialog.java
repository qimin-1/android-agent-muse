package com.linyuan.app.perception;

import com.linyuan.app.R;
import com.linyuan.app.core.CommonLabels;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.data.PerceptionStore;
import com.linyuan.app.ui.UiHost;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 「感知树 → 📦 归档」弹窗：分页列出已归档子树，恢复或彻底删除（L-010 从 PerceptionView 外提）。
 *
 * <p>只持有 Activity/UiHost/AppDatabase；刷新闭包、卡片铺设与页脚都在本类内，
 * 数据读写仍走 {@link PerceptionStore} 与 {@link AppDatabase}。
 */
public final class PerceptionArchiveDialog {

    private final Activity act;
    private final UiHost host;
    private final AppDatabase db;

    public PerceptionArchiveDialog(Activity act, UiHost host, AppDatabase db) {
        this.act = act;
        this.host = host;
        this.db = db;
    }

    void show(Runnable onChanged) {
        final Dialog dlg = new Dialog(act);

        LinearLayout box = buildArchiveBox();
        box.addView(buildArchiveTitle());
        LinearLayout list = buildArchiveList(box);
        Button closeB = buildArchiveButtonRow(box);

        final Runnable[] refresh = new Runnable[1];
        final int[] shownCount = {500};
        refresh[0] = () -> refreshArchiveList(list, shownCount, refresh, onChanged);
        refresh[0].run();

        closeB.setOnClickListener(v -> {
            dlg.dismiss();
            if (onChanged != null) onChanged.run();
        });

        dlg.setContentView(box);
        applyArchiveWindow(dlg);
        dlg.show();
    }

    /** 归档弹窗外壳：竖排、22dp 圆角、1dp 描边、18/16/18/12 内边距。 */
    private LinearLayout buildArchiveBox() {
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(host.col(R.color.surface));
        bg.setCornerRadius(host.dp(22));
        bg.setStroke(host.dp(1), host.col(R.color.border));
        box.setBackground(bg);
        box.setPadding(host.dp(18), host.dp(16), host.dp(18), host.dp(12));
        return box;
    }

    /** 标题：📦 归档，加粗 16sp。 */
    private TextView buildArchiveTitle() {
        TextView h = new TextView(act);
        h.setText(PerceptionText.archiveTitle());
        h.setTextColor(host.col(R.color.text));
        h.setTextSize(16);
        h.setTypeface(null, Typeface.BOLD);
        return h;
    }

    /** 滚动列表：占满剩余高度、上方 10dp；返回内层容器供刷新填写。 */
    private LinearLayout buildArchiveList(LinearLayout box) {
        ScrollView sv = new ScrollView(act);
        LinearLayout list = new LinearLayout(act);
        list.setOrientation(LinearLayout.VERTICAL);
        sv.addView(list);
        LinearLayout.LayoutParams svlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        svlp.topMargin = host.dp(10);
        box.addView(sv, svlp);
        return list;
    }

    /** 底部关闭行：弹性占位把按钮推到右边、上方 8dp；返回按钮供调用方接 dismiss。 */
    private Button buildArchiveButtonRow(LinearLayout box) {
        LinearLayout btnRow = new LinearLayout(act);
        btnRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams brlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brlp.topMargin = host.dp(8);
        btnRow.setLayoutParams(brlp);
        Button closeB = smallBtn(CommonLabels.close());
        btnRow.addView(new View(act), new LinearLayout.LayoutParams(0, 1, 1f));
        btnRow.addView(closeB);
        box.addView(btnRow);
        return closeB;
    }

    /** 重读归档：清空后按当前展示上限取一页；空则给空态，否则铺卡片再补页脚。 */
    private void refreshArchiveList(LinearLayout list, int[] shownCount, Runnable[] refresh,
                                    Runnable onChanged) {
        List<AppDatabase.PerceptionArchiveItem> items = db.listPerceptionArchive(shownCount[0], 0);
        list.removeAllViews();
        int total = db.countPerceptionArchive();
        if (items.isEmpty()) {
            TextView empty = new TextView(act);
            empty.setText(PerceptionText.archiveEmpty());
            empty.setTextColor(host.col(R.color.muted));
            empty.setTextSize(13);
            list.addView(empty);
            return;
        }
        for (AppDatabase.PerceptionArchiveItem a : items) {
            addArchiveCard(list, a, shownCount, refresh, onChanged);
        }

        addArchiveFooter(list, items.size(), total, shownCount, refresh);
    }

    private void addArchiveCard(LinearLayout list, AppDatabase.PerceptionArchiveItem a,
                               int[] shownCount, Runnable[] refresh, Runnable onChanged) {
        LinearLayout card = buildArchiveCardShell();
        addArchiveCardTitle(card, a);
        int nodes = PerceptionStore.countSnapshotNodes(a.subtreeJson);
        addArchiveCardMeta(card, a, nodes);
        addArchiveCardContent(card, a);
        addArchiveCardActions(card, a, nodes, refresh, onChanged);

        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = host.dp(6);
        list.addView(card, clp);
    }

    private LinearLayout buildArchiveCardShell() {
        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable cbg = new GradientDrawable();
        cbg.setColor(host.col(R.color.surfaceInput));
        cbg.setCornerRadius(host.dp(12));
        cbg.setStroke(host.dp(1), host.col(R.color.border));
        card.setBackground(cbg);
        card.setPadding(host.dp(12), host.dp(10), host.dp(12), host.dp(8));
        return card;
    }

    private void addArchiveCardTitle(LinearLayout card, AppDatabase.PerceptionArchiveItem a) {
        TextView t = new TextView(act);
        t.setText(PerceptionText.cardTitle(a.path, a.title));
        t.setTextColor(host.col(R.color.text));
        t.setTextSize(13);
        t.setTypeface(null, Typeface.BOLD);
        card.addView(t);
    }

    private void addArchiveCardMeta(LinearLayout card, AppDatabase.PerceptionArchiveItem a,
                                    int nodes) {
        TextView meta = new TextView(act);
        meta.setText(PerceptionText.cardMeta(fmt(a.deletedAt), nodes));
        meta.setTextColor(host.col(R.color.faint));
        meta.setTextSize(10);
        meta.setPadding(0, host.dp(4), 0, 0);
        card.addView(meta);
    }

    private void addArchiveCardContent(LinearLayout card, AppDatabase.PerceptionArchiveItem a) {
        if (a.content != null && !a.content.trim().isEmpty()) {
            TextView c = new TextView(act);
            String txt = a.content.trim();
            c.setText(txt.length() > 160 ? txt.substring(0, 160) + PerceptionText.ellipsis() : txt);
            c.setTextColor(host.col(R.color.muted));
            c.setTextSize(12);
            c.setLineSpacing(host.dp(2), 1f);
            c.setPadding(0, host.dp(6), 0, 0);
            card.addView(c);
        }
    }

    private void addArchiveCardActions(final LinearLayout card,
                                       final AppDatabase.PerceptionArchiveItem a, int nodes,
                                       final Runnable[] refresh, final Runnable onChanged) {
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.END);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = host.dp(8);
        row.setLayoutParams(rlp);

        addArchiveRestoreOrNotice(row, card, a, nodes, refresh, onChanged);
        addArchivePurge(row, a, refresh, onChanged);

        card.addView(row);
    }

    private void addArchiveRestoreOrNotice(final LinearLayout row, final LinearLayout card,
                                           final AppDatabase.PerceptionArchiveItem a, int nodes,
                                           final Runnable[] refresh, final Runnable onChanged) {
        final int nodesFinal = nodes;
        final boolean fixedCopy = a.parentId == 0 && PerceptionStore.FRAMEWORK_TITLE.equals(
                a.title == null ? "" : a.title.trim());
        if (fixedCopy) {
            // 固定标准节点的旧拷贝：树里永远有一份，没有"恢复"的意义（工具侧恢复也明确拒绝），
            // 只留用户手动彻底删除这一条路。
            TextView fx = new TextView(act);
            fx.setText(PerceptionText.fixedCopy());
            fx.setTextColor(host.col(R.color.faint));
            fx.setTextSize(10);
            fx.setPadding(0, host.dp(6), 0, 0);
            card.addView(fx);
        } else {
            Button restore = smallBtn(PerceptionText.restore());
            restore.setTextColor(host.col(R.color.accent));
            restore.setOnClickListener(v -> {
                // 恢复 = 移回档案树（内容回到树里，归档这条相应移出）——数据不丢，只是换了地方。
                String r = PerceptionStore.restoreFromArchive(db, a.id);
                if (r == null) { host.toast(PerceptionText.unreadable()); return; }
                host.toast(PerceptionText.restored(nodesFinal));
                refresh[0].run();
                if (onChanged != null) onChanged.run();
            });
            row.addView(restore);
        }
    }

    private void addArchivePurge(final LinearLayout row,
                                 final AppDatabase.PerceptionArchiveItem a,
                                 final Runnable[] refresh, final Runnable onChanged) {
        Button purge = smallBtn(PerceptionText.purge());
        purge.setTextColor(host.col(R.color.danger));
        purge.setOnClickListener(v -> host.showStyledConfirm(
                PerceptionText.purgeTitle(),
                PerceptionText.purgeMessage(a.path),
                PerceptionText.purge(), true, () -> {
                    db.deletePerceptionArchiveRow(a.id);
                    host.toast(PerceptionText.purged());
                    refresh[0].run();
                    if (onChanged != null) onChanged.run();
                }));
        row.addView(purge);
    }

    private void addArchiveFooter(LinearLayout list, int itemCount, int total,
                                int[] shownCount, Runnable[] refresh) {
        // 归档无上限：超过当前渲染量时给一个"载入更早"，并明说库里还完整保留。
        if (total > itemCount) {
            TextView more = new TextView(act);
            more.setText(PerceptionText.loadMore(
                    Math.min(500, total - itemCount), itemCount, total));
            more.setTextColor(host.col(R.color.accent));
            more.setTextSize(12);
            more.setGravity(Gravity.CENTER);
            more.setPadding(0, host.dp(12), 0, host.dp(6));
            LinearLayout.LayoutParams mlp2 = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            mlp2.topMargin = host.dp(6);
            more.setLayoutParams(mlp2);
            more.setOnClickListener(v -> {
                shownCount[0] += 500;
                refresh[0].run();
            });
            list.addView(more);
        } else if (total > 500) {
            TextView all = new TextView(act);
            all.setText(PerceptionText.allListed(total));
            all.setTextColor(host.col(R.color.faint));
            all.setTextSize(11);
            all.setGravity(Gravity.CENTER);
            all.setPadding(0, host.dp(10), 0, 0);
            list.addView(all);
        }
    }

    private void applyArchiveWindow(Dialog dlg) {
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            WindowManager.LayoutParams lp = dlg.getWindow().getAttributes();
            lp.width = host.dialogWidthPx(0.94F);
            lp.height = (int) (act.getResources().getDisplayMetrics().heightPixels * 0.84f);
            dlg.getWindow().setAttributes(lp);
        }
    }
    /** 归档卡片/行内的小幽灵按钮（与 PerceptionView.smallBtn 同款样式）。 */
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

    private static String fmt(long ms) {
        return new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(new Date(ms));
    }
}
