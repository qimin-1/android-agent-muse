package com.linyuan.app.ui;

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

import com.linyuan.app.R;
import com.linyuan.app.core.CommonLabels;
import com.linyuan.app.core.MemoryPanelText;
import com.linyuan.app.data.AppDatabase;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** 记忆库的「已归档」弹窗：全选/反选、逐条恢复与彻底删除。 */
final class MemoryArchivedDialog {

    private final MemoryPanel p;

    MemoryArchivedDialog(MemoryPanel p) {
        this.p = p;
    }

    void show() {
        // 归档不分侧：它是全局概念，只列当前侧的话，另一侧的条目看着像凭空消失。
        // 侧别改为逐条标在卡片上（见下面的侧别标签）。
        int totalArchived = p.host().db().countArchivedMemories(false);
        List<AppDatabase.MemoryItem> items = p.host().db().listArchivedMemories(5000, false);
        LinearLayout box = createBox(totalArchived);

        // 勾选态：id 集合 + 每张卡的 setter。改勾选一律走 setter，保证界面和数据同步。
        final java.util.LinkedHashSet<Long> pickedIds = new java.util.LinkedHashSet<>();
        final java.util.List<Long> cardIds = new java.util.ArrayList<>();
        final java.util.List<Consumer<Boolean>> checkSetters = new java.util.ArrayList<>();
        final TextView pickCount = new TextView(p);
        final Button btnRestoreSel = p.host().smallButton(MemoryPanelText.restoreSelected());
        final Button btnDeleteSel = p.host().smallButton(MemoryPanelText.deleteSelected());
        final Runnable[] syncBar = new Runnable[1];

        // 三个批量按钮紧跟标题，不用先读一段说明才够得着。
        PickBar pickBar = addPickBar(box);

        // 计数单独占一行：跟按钮挤同一行时，右边放不下会被压成竖排。
        addPickCount(box, pickCount);
        addOverflowHint(box, totalArchived, items.size());

        LinearLayout list = addList(box);
        final android.app.Dialog dlg = new android.app.Dialog(p);
        fillList(list, dlg, items, pickedIds, cardIds, checkSetters, syncBar);

        // 顶部三个按钮：一律通过 setter 改，界面与数据不会脱节
        this.wireBulk(pickBar.all, pickBar.inv, pickBar.none, btnRestoreSel, btnDeleteSel, pickCount,
                syncBar, pickedIds, cardIds, checkSetters, items, dlg);

        Button close = addFooter(box, btnRestoreSel, btnDeleteSel);

        dlg.setContentView(box);
        this.applyWindow(dlg);
        close.setOnClickListener(v -> dlg.dismiss());
        dlg.show();
    }

    /** 归档弹窗底板与标题（标题里带总条数）。 */
    private LinearLayout createBox(int totalArchived) {
        LinearLayout box = new LinearLayout(p);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(p.host().col(R.color.surface));
        bg.setCornerRadius(p.host().dp(20));
        bg.setStroke(p.host().dp(1), p.host().col(R.color.border));
        box.setBackground(bg);
        box.setPadding(p.host().dp(16), p.host().dp(16), p.host().dp(16), p.host().dp(12));

        TextView h = new TextView(p);
        h.setText(MemoryPanelText.archivedTitle(totalArchived));
        h.setTextColor(p.host().col(R.color.text));
        h.setTextSize(16);
        h.setTypeface(null, Typeface.BOLD);
        box.addView(h);
        return box;
    }

    /** 全选 / 反选 / 清空三个按钮。 */
    private static final class PickBar {
        final Button all;
        final Button inv;
        final Button none;

        PickBar(Button all, Button inv, Button none) {
            this.all = all;
            this.inv = inv;
            this.none = none;
        }
    }

    private PickBar addPickBar(LinearLayout box) {
        LinearLayout pickBar = new LinearLayout(p);
        pickBar.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams pblp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pblp.setMargins(0, p.host().dp(8), 0, 0);
        pickBar.setLayoutParams(pblp);
        Button btnAll = p.host().smallButton(MemoryPanelText.selectAll());
        Button btnInv = p.host().smallButton(MemoryPanelText.invert());
        Button btnNone = p.host().smallButton(MemoryPanelText.clear());
        pickBar.addView(btnAll);
        pickBar.addView(btnInv);
        pickBar.addView(btnNone);
        box.addView(pickBar);
        return new PickBar(btnAll, btnInv, btnNone);
    }

    /** 选中计数行。 */
    private void addPickCount(LinearLayout box, TextView pickCount) {
        pickCount.setTextColor(p.host().col(R.color.muted));
        pickCount.setTextSize(11);
        pickCount.setPadding(0, p.host().dp(4), 0, 0);
        box.addView(pickCount);
    }

    /** 只显示最近 N 条时补一行说明。 */
    private void addOverflowHint(LinearLayout box, int totalArchived, int shown) {
        if (totalArchived > shown) {
            TextView archivedMore = new TextView(p);
            archivedMore.setText(MemoryPanelText.archivedOverflow(shown, totalArchived));
            archivedMore.setTextColor(p.host().col(R.color.faint));
            archivedMore.setTextSize(11);
            archivedMore.setPadding(0, p.host().dp(2), 0, 0);
            box.addView(archivedMore);
        }
    }

    /** 可滚动的卡片列表（占满剩余高度）。 */
    private LinearLayout addList(LinearLayout box) {
        ScrollView sv = new ScrollView(p);
        LinearLayout list = new LinearLayout(p);
        list.setOrientation(LinearLayout.VERTICAL);
        sv.addView(list);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        slp.setMargins(0, p.host().dp(10), 0, 0);
        box.addView(sv, slp);
        return list;
    }

    /** 空态或逐条卡片。 */
    private void fillList(LinearLayout list, final android.app.Dialog dlg,
                          List<AppDatabase.MemoryItem> items,
                          final java.util.LinkedHashSet<Long> pickedIds,
                          final java.util.List<Long> cardIds,
                          final java.util.List<Consumer<Boolean>> checkSetters,
                          final Runnable[] syncBar) {
        if (items.isEmpty()) {
            TextView empty = new TextView(p);
            empty.setText(MemoryPanelText.archivedEmpty());
            empty.setTextColor(p.host().col(R.color.muted));
            empty.setTextSize(13);
            empty.setLineSpacing(p.host().dp(3), 1f);
            list.addView(empty);
        } else {
            SimpleDateFormat fmt = new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA);
            for (final AppDatabase.MemoryItem it : items) {
                this.buildCard(list, dlg, it, fmt, pickedIds, cardIds, checkSetters, syncBar);
            }
        }
    }

    /** 底部：恢复选中 / 删除选中 / 关闭。 */
    private Button addFooter(LinearLayout box, Button btnRestoreSel, Button btnDeleteSel) {
        LinearLayout btnRow = new LinearLayout(p);
        btnRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brLp.setMargins(0, p.host().dp(8), 0, 0);
        btnRow.setLayoutParams(brLp);
        btnRow.addView(btnRestoreSel);
        btnRow.addView(btnDeleteSel);
        btnRow.addView(new View(p), new LinearLayout.LayoutParams(0, 1, 1f));
        Button close = p.host().smallButton(CommonLabels.close());
        btnRow.addView(close);
        box.addView(btnRow);
        return close;
    }

    private void buildCard(LinearLayout list, final android.app.Dialog dlg,
                           final AppDatabase.MemoryItem it, SimpleDateFormat fmt,
                           final java.util.LinkedHashSet<Long> pickedIds,
                           final java.util.List<Long> cardIds,
                           final java.util.List<Consumer<Boolean>> checkSetters,
                           final Runnable[] syncBar) {
        final boolean[] checked = {false};
        LinearLayout card = new LinearLayout(p);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(p.host().dp(12), p.host().dp(12), p.host().dp(12), p.host().dp(8));

        // 勾选态用底色+描边表示（和群聊那边的可选行一致），不再塞一个复选框：
        // 卡片本身可点，少一个要精确命中的小目标。
        final Runnable paint = makePainter(card, checked);
        // 唯一改勾选的地方：改状态 -> 同步 id 集合 -> 重绘 -> 刷新计数
        final Consumer<Boolean> setSel = makeSelector(checked, it, paint, pickedIds, syncBar);
        cardIds.add(it.id);
        checkSetters.add(setSel);
        paint.run();

        addContent(card, it);
        addMeta(card, it, fmt);

        card.setOnClickListener(v -> setSel.accept(!checked[0]));

        addActionRow(card, it, dlg);

        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.setMargins(0, 0, 0, p.host().dp(10));
        list.addView(card, clp);
    }

    private Runnable makePainter(final LinearLayout card, final boolean[] checked) {
        return () -> {
            GradientDrawable cbg = new GradientDrawable();
            cbg.setColor(p.host().col(checked[0] ? R.color.accentSoft : R.color.surface));
            cbg.setCornerRadius(p.host().dp(14));
            cbg.setStroke(p.host().dp(1), p.host().col(checked[0] ? R.color.accent : R.color.border));
            card.setBackground(cbg);
        };
    }

    private Consumer<Boolean> makeSelector(final boolean[] checked,
                                           final AppDatabase.MemoryItem it,
                                           final Runnable paint,
                                           final java.util.LinkedHashSet<Long> pickedIds,
                                           final Runnable[] syncBar) {
        return value -> {
            checked[0] = value;
            if (value) {
                pickedIds.add(it.id);
            } else {
                pickedIds.remove(it.id);
            }
            paint.run();
            if (syncBar[0] != null) {
                syncBar[0].run();
            }
        };
    }

    private void addContent(final LinearLayout card, final AppDatabase.MemoryItem it) {
        TextView content = new TextView(p);
        content.setText(it.content);
        content.setTextColor(p.host().col(R.color.text));
        content.setTextSize(13);
        content.setLineSpacing(0f, 1.2f);
        card.addView(content);
    }

    private void addMeta(final LinearLayout card, final AppDatabase.MemoryItem it, SimpleDateFormat fmt) {
        TextView meta = new TextView(p);
        // 既然两侧混列，就逐条标清归属。
        boolean isAsstRow = it.store != null && it.store.startsWith("asst:");
        meta.setText(MemoryPanelText.archivedMeta(
                isAsstRow, it.category, fmt.format(new Date(it.createdAt)), it.useCount));
        meta.setTextColor(p.host().col(R.color.faint));
        meta.setTextSize(11);
        meta.setPadding(0, p.host().dp(6), 0, 0);
        card.addView(meta);
    }

    private void addActionRow(final LinearLayout card, final AppDatabase.MemoryItem it,
                              final android.app.Dialog dlg) {
        LinearLayout row = new LinearLayout(p);
        row.setGravity(Gravity.END);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, p.host().dp(8), 0, 0);
        row.setLayoutParams(rlp);
        Button restore = p.host().smallButton(MemoryPanelText.restoreUse());
        restore.setTextColor(p.host().col(R.color.accent));
        restore.setOnClickListener(v -> {
            p.host().db().setMemoryArchived(it.id, false);
            dlg.dismiss();
            p.showArchived();
            p.load();
            p.host().toast(MemoryPanelText.restored());
        });
        row.addView(restore);
        Button del = p.host().smallButton(MemoryPanelText.deleteForever());
        del.setTextColor(p.host().col(R.color.danger));
        final String preview = it.content.length() > 60 ? it.content.substring(0, 60) + "…" : it.content;
        del.setOnClickListener(v -> p.host().showStyledConfirm(MemoryPanelText.deleteForeverTitle(),
                MemoryPanelText.deleteForeverMessage(preview),
                CommonLabels.delete(), true, () -> {
                    p.host().db().deleteMemory(it.id);
                    dlg.dismiss();
                    p.showArchived();
                }));
        row.addView(del);
        card.addView(row);
    }

    private void wireBulk(final Button btnAll, final Button btnInv, final Button btnNone,
                          final Button btnRestoreSel, final Button btnDeleteSel, final TextView pickCount,
                          final Runnable[] syncBar, final java.util.LinkedHashSet<Long> pickedIds,
                          final java.util.List<Long> cardIds,
                          final java.util.List<Consumer<Boolean>> checkSetters,
                          final List<AppDatabase.MemoryItem> items, final android.app.Dialog dlg) {
        syncBar[0] = () -> {
            pickCount.setText(MemoryPanelText.pickCount(pickedIds.size(), items.size()));
            btnRestoreSel.setEnabled(!pickedIds.isEmpty());
            btnDeleteSel.setEnabled(!pickedIds.isEmpty());
        };
        wirePickBar(btnAll, btnInv, btnNone, pickedIds, cardIds, checkSetters);
        wireRestoreSelected(btnRestoreSel, pickedIds, dlg);
        wireDeleteSelected(btnDeleteSel, pickedIds, dlg);
    }

    /** 选择条：全选 / 全不选 / 反选（反选先算目标集合再统一应用）。 */
    private void wirePickBar(final Button btnAll, final Button btnInv, final Button btnNone,
                             final java.util.LinkedHashSet<Long> pickedIds,
                             final java.util.List<Long> cardIds,
                             final java.util.List<Consumer<Boolean>> checkSetters) {
        btnAll.setOnClickListener(v -> {
            for (Consumer<Boolean> s : checkSetters) {
                s.accept(true);
            }
        });
        btnNone.setOnClickListener(v -> {
            for (Consumer<Boolean> s : checkSetters) {
                s.accept(false);
            }
        });
        btnInv.setOnClickListener(v -> {
            // 先算出目标集合再统一应用：边遍历边翻转会读到中间状态。
            java.util.LinkedHashSet<Long> target = new java.util.LinkedHashSet<>();
            for (Long id : cardIds) {
                if (!pickedIds.contains(id)) {
                    target.add(id);
                }
            }
            for (int i = 0; i < cardIds.size(); i++) {
                checkSetters.get(i).accept(target.contains(cardIds.get(i)));
            }
        });
    }

    /** 「恢复选中」：确认后逐条取消归档，清空选择、关弹窗、重载。 */
    private void wireRestoreSelected(final Button btnRestoreSel,
                                     final java.util.LinkedHashSet<Long> pickedIds,
                                     final android.app.Dialog dlg) {
        btnRestoreSel.setTextColor(p.host().col(R.color.accent));
        btnRestoreSel.setEnabled(false);
        btnRestoreSel.setOnClickListener(v -> {
            if (pickedIds.isEmpty()) {
                return;
            }
            final int n = pickedIds.size();
            p.host().showStyledConfirm(MemoryPanelText.restoreSelectedTitle(n),
                    MemoryPanelText.restoreSelectedMessage(), MemoryPanelText.restoreConfirm(), false, () -> {
                        for (Long id : new java.util.ArrayList<>(pickedIds)) {
                            p.host().db().setMemoryArchived(id, false);
                        }
                        pickedIds.clear();
                        dlg.dismiss();
                        p.showArchived();
                        p.load();
                        p.host().toast(MemoryPanelText.restoredCount(n));
                    });
        });
    }

    /** 「删除选中」：确认后逐条彻底删除（红色按钮、默认不聚焦危险项）。 */
    private void wireDeleteSelected(final Button btnDeleteSel,
                                    final java.util.LinkedHashSet<Long> pickedIds,
                                    final android.app.Dialog dlg) {
        btnDeleteSel.setTextColor(p.host().col(R.color.danger));
        btnDeleteSel.setEnabled(false);
        btnDeleteSel.setOnClickListener(v -> {
            if (pickedIds.isEmpty()) {
                return;
            }
            final int n = pickedIds.size();
            p.host().showStyledConfirm(MemoryPanelText.deleteSelectedTitle(n),
                    MemoryPanelText.deleteSelectedMessage(), CommonLabels.delete(), true, () -> {
                        for (Long id : new java.util.ArrayList<>(pickedIds)) {
                            p.host().db().deleteMemory(id);
                        }
                        pickedIds.clear();
                        dlg.dismiss();
                        p.showArchived();
                        p.load();
                        p.host().toast(MemoryPanelText.deletedCount(n));
                    });
        });
    }

    private void applyWindow(android.app.Dialog dlg) {
        if (dlg.getWindow() == null) {
            return;
        }
        dlg.getWindow().setBackgroundDrawable(new ColorDrawable(0));
        WindowManager.LayoutParams lp = dlg.getWindow().getAttributes();
        lp.width = p.host().dialogWidthPx(0.94F);
        lp.height = (int) (p.getResources().getDisplayMetrics().heightPixels * 0.82f);
        dlg.getWindow().setAttributes(lp);
    }
}