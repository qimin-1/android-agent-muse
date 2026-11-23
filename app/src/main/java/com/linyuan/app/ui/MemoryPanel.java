package com.linyuan.app.ui;

import android.app.Activity;
import android.content.ContextWrapper;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.core.CommonLabels;
import com.linyuan.app.core.MemoryPanelText;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.data.AssistantMemory;
import com.linyuan.app.perception.MemoryDim;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

/** 设置页「记忆库」：用户/助手两侧列表、筛选、置顶、删除、归档。 */
public class MemoryPanel extends ContextWrapper {

    public interface Host extends UiHost {
        AppDatabase db();

        void bgExecute(Runnable task);

        double displayScore(AppDatabase.MemoryItem item);

        Button smallButton(String text);

        void showStyledListPicker(View anchor, String title, String[] items, String[] subs,
                                  int currentIndex, IntConsumer onPick);
    }

    private final Activity act;
    private final Host host;

    private boolean memoryPinnedOnly = false;
    private String memorySearch = "";
    private String memoryStoreFilter = null;
    private boolean memoryAssistantView = false;

    public MemoryPanel(Activity act, Host host) {
        super(act);
        this.act = act;
        this.host = host;
    }

    public void load() {

        final String search = memorySearch;
        final boolean pinnedOnly = memoryPinnedOnly;
        final String storeFilter = memoryStoreFilter;

        final boolean assistantView = memoryAssistantView;
        host.bgExecute(() -> {
            final List<AppDatabase.MemoryItem> items;
            try {
                if (assistantView) {

                    items = host.db().listMemoriesFiltered(search, pinnedOnly, AssistantMemory.isAssistantStore(storeFilter) ? storeFilter : null, 300, true);
                } else {
                    String dim = (storeFilter != null && MemoryDim.isUserDim(storeFilter)) ? storeFilter : null;
                    String st = "self".equals(storeFilter) ? "self" : ("memory".equals(storeFilter) ? "memory" : null);
                    items = host.db().listMemoriesFiltered(search, pinnedOnly, st, dim, 300, false);
                }
            } catch (Exception e) {
                return;
            }
            act.runOnUiThread(() -> {
                if (act.isFinishing() || act.isDestroyed()) return;
                renderMemoryUi(items, assistantView);
            });
        });
    }
    private void renderMemoryUi(List<AppDatabase.MemoryItem> items, boolean assistantView) {
        LinearLayout list = listContainer();
        if (assistantView) {
            if (list == null) return;
            list.removeAllViews();
            if (items.isEmpty()) {
                TextView emptyA = new TextView(this);
                emptyA.setText(AssistantMemory.isAssistantStore(memoryStoreFilter)
                        ? MemoryPanelText.assistantStoreEmpty(AssistantMemory.tag(memoryStoreFilter))
                        : MemoryPanelText.assistantEmpty());
                emptyA.setTextColor(host.col(R.color.faint));
                emptyA.setTextSize(13);
                emptyA.setLineSpacing(host.dp(3), 1f);
                emptyA.setPadding(host.dp(4), host.dp(8), host.dp(4), host.dp(8));
                list.addView(emptyA);
                return;
            }
            for (AppDatabase.MemoryItem item : items) addMemoryCard(item);
            return;
        }
        if (list == null) return;
        list.removeAllViews();
        if (items.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(memoryStoreFilter == null ? MemoryPanelText.userEmpty()
                    : (memoryStoreFilter.equals("self") ? MemoryPanelText.selfStoreEmpty()
                    : (MemoryDim.isUserDim(memoryStoreFilter) ? MemoryPanelText.userDimEmpty(memoryStoreFilter)
                    : MemoryPanelText.longTermEmpty())));
            empty.setTextColor(host.col(R.color.faint));
            empty.setTextSize(13);
            empty.setPadding(host.dp(4), host.dp(8), host.dp(4), host.dp(8));
            list.addView(empty);
            return;
        }
        for (AppDatabase.MemoryItem item : items) {
            addMemoryCard(item);
        }
    }

    public void showArchived() {
        // 归档不分侧：它是全局概念，只列当前侧的话，另一侧的条目看着像凭空消失。
        // 侧别改为逐条标在卡片上（见下面的侧别标签）。
        int totalArchived = host.db().countArchivedMemories(false);
        List<AppDatabase.MemoryItem> items = host.db().listArchivedMemories(5000, false);
        LinearLayout box = createArchivedBox(totalArchived);

        // 勾选态：id 集合 + 每张卡的 setter。改勾选一律走 setter，保证界面和数据同步。
        final java.util.LinkedHashSet<Long> pickedIds = new java.util.LinkedHashSet<>();
        final java.util.List<Long> cardIds = new java.util.ArrayList<>();
        final java.util.List<java.util.function.Consumer<Boolean>> checkSetters
                = new java.util.ArrayList<>();
        final TextView pickCount = new TextView(this);
        final Button btnRestoreSel = host.smallButton(MemoryPanelText.restoreSelected());
        final Button btnDeleteSel = host.smallButton(MemoryPanelText.deleteSelected());
        final Runnable[] syncBar = new Runnable[1];

        // 三个批量按钮紧跟标题，不用先读一段说明才够得着。
        PickBar pickBar = addArchivedPickBar(box);

        // 计数单独占一行：跟按钮挤同一行时，右边放不下会被压成竖排。
        addPickCount(box, pickCount);
        addArchivedOverflowHint(box, totalArchived, items.size());

        LinearLayout list = addArchivedList(box);
        final android.app.Dialog dlg = new android.app.Dialog(act);
        fillArchivedList(list, dlg, items, pickedIds, cardIds, checkSetters, syncBar);

        // 顶部三个按钮：一律通过 setter 改，界面与数据不会脱节
        this.wireArchivedBulk(pickBar.all, pickBar.inv, pickBar.none, btnRestoreSel, btnDeleteSel, pickCount,
                syncBar, pickedIds, cardIds, checkSetters, items, dlg);

        Button close = addArchivedFooter(box, btnRestoreSel, btnDeleteSel);

        dlg.setContentView(box);
        this.applyArchivedWindow(dlg);
        close.setOnClickListener(v -> dlg.dismiss());
        dlg.show();
    }

    /** 归档弹窗底板与标题（标题里带总条数）。 */
    private LinearLayout createArchivedBox(int totalArchived) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(host.col(R.color.surface));
        bg.setCornerRadius(host.dp(20));
        bg.setStroke(host.dp(1), host.col(R.color.border));
        box.setBackground(bg);
        box.setPadding(host.dp(16), host.dp(16), host.dp(16), host.dp(12));

        TextView h = new TextView(this);
        h.setText(com.linyuan.app.core.MemoryPanelText.archivedTitle(totalArchived));
        h.setTextColor(host.col(R.color.text));
        h.setTextSize(16);
        h.setTypeface(null, android.graphics.Typeface.BOLD);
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

    private PickBar addArchivedPickBar(LinearLayout box) {
        LinearLayout pickBar = new LinearLayout(this);
        pickBar.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams pblp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pblp.setMargins(0, host.dp(8), 0, 0);
        pickBar.setLayoutParams(pblp);
        Button btnAll = host.smallButton(MemoryPanelText.selectAll());
        Button btnInv = host.smallButton(MemoryPanelText.invert());
        Button btnNone = host.smallButton(MemoryPanelText.clear());
        pickBar.addView(btnAll);
        pickBar.addView(btnInv);
        pickBar.addView(btnNone);
        box.addView(pickBar);
        return new PickBar(btnAll, btnInv, btnNone);
    }

    /** 选中计数行。 */
    private void addPickCount(LinearLayout box, TextView pickCount) {
        pickCount.setTextColor(host.col(R.color.muted));
        pickCount.setTextSize(11);
        pickCount.setPadding(0, host.dp(4), 0, 0);
        box.addView(pickCount);
    }

    /** 只显示最近 N 条时补一行说明。 */
    private void addArchivedOverflowHint(LinearLayout box, int totalArchived, int shown) {
        if (totalArchived > shown) {
            TextView archivedMore = new TextView(this);
            archivedMore.setText(MemoryPanelText.archivedOverflow(shown, totalArchived));
            archivedMore.setTextColor(host.col(R.color.faint));
            archivedMore.setTextSize(11);
            archivedMore.setPadding(0, host.dp(2), 0, 0);
            box.addView(archivedMore);
        }
    }

    /** 可滚动的卡片列表（占满剩余高度）。 */
    private LinearLayout addArchivedList(LinearLayout box) {
        ScrollView sv = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        sv.addView(list);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        slp.setMargins(0, host.dp(10), 0, 0);
        box.addView(sv, slp);
        return list;
    }

    /** 空态或逐条卡片。 */
    private void fillArchivedList(LinearLayout list, final android.app.Dialog dlg,
                                  List<AppDatabase.MemoryItem> items,
                                  final java.util.LinkedHashSet<Long> pickedIds,
                                  final java.util.List<Long> cardIds,
                                  final java.util.List<java.util.function.Consumer<Boolean>> checkSetters,
                                  final Runnable[] syncBar) {
        if (items.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(MemoryPanelText.archivedEmpty());
            empty.setTextColor(host.col(R.color.muted));
            empty.setTextSize(13);
            empty.setLineSpacing(host.dp(3), 1f);
            list.addView(empty);
        } else {
            java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat("MM-dd HH:mm", Locale.CHINA);
            for (final AppDatabase.MemoryItem it : items) {
                this.buildArchivedCard(list, dlg, it, fmt, pickedIds, cardIds, checkSetters, syncBar);
            }
        }
    }

    /** 底部：恢复选中 / 删除选中 / 关闭。 */
    private Button addArchivedFooter(LinearLayout box, Button btnRestoreSel, Button btnDeleteSel) {
        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brLp.setMargins(0, host.dp(8), 0, 0);
        btnRow.setLayoutParams(brLp);
        btnRow.addView(btnRestoreSel);
        btnRow.addView(btnDeleteSel);
        btnRow.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        Button close = host.smallButton(CommonLabels.close());
        btnRow.addView(close);
        box.addView(btnRow);
        return close;
    }

    private void buildArchivedCard(LinearLayout list, final android.app.Dialog dlg,
                                    final AppDatabase.MemoryItem it, java.text.SimpleDateFormat fmt,
                                    final java.util.LinkedHashSet<Long> pickedIds,
                                    final java.util.List<Long> cardIds,
                                    final java.util.List<java.util.function.Consumer<Boolean>> checkSetters,
                                    final Runnable[] syncBar) {
        final boolean[] checked = {false};
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(host.dp(12), host.dp(12), host.dp(12), host.dp(8));

        // 勾选态用底色+描边表示（和群聊那边的可选行一致），不再塞一个复选框：
        // 卡片本身可点，少一个要精确命中的小目标。
        final Runnable paint = makeCardPainter(card, checked);
        // 唯一改勾选的地方：改状态 -> 同步 id 集合 -> 重绘 -> 刷新计数
        final java.util.function.Consumer<Boolean> setSel = makeCardSelector(checked, it, paint, pickedIds, syncBar);
        cardIds.add(it.id);
        checkSetters.add(setSel);
        paint.run();

        addArchivedContent(card, it);
        addArchivedMeta(card, it, fmt);

        card.setOnClickListener(v -> setSel.accept(!checked[0]));

        addArchivedActionRow(card, it, dlg);

        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.setMargins(0, 0, 0, host.dp(10));
        list.addView(card, clp);
    }

    private Runnable makeCardPainter(final LinearLayout card, final boolean[] checked) {
        return () -> {
            GradientDrawable cbg = new GradientDrawable();
            cbg.setColor(host.col(checked[0] ? R.color.accentSoft : R.color.surface));
            cbg.setCornerRadius(host.dp(14));
            cbg.setStroke(host.dp(1), host.col(checked[0] ? R.color.accent : R.color.border));
            card.setBackground(cbg);
        };
    }

    private java.util.function.Consumer<Boolean> makeCardSelector(final boolean[] checked,
                                                                  final AppDatabase.MemoryItem it,
                                                                  final Runnable paint,
                                                                  final java.util.LinkedHashSet<Long> pickedIds,
                                                                  final Runnable[] syncBar) {
        return value -> {
            checked[0] = value;
            if (value) pickedIds.add(it.id); else pickedIds.remove(it.id);
            paint.run();
            if (syncBar[0] != null) syncBar[0].run();
        };
    }

    private void addArchivedContent(final LinearLayout card, final AppDatabase.MemoryItem it) {
        TextView content = new TextView(this);
        content.setText(it.content);
        content.setTextColor(host.col(R.color.text));
        content.setTextSize(13);
        content.setLineSpacing(0f, 1.2f);
        card.addView(content);
    }

    private void addArchivedMeta(final LinearLayout card, final AppDatabase.MemoryItem it,
                                 java.text.SimpleDateFormat fmt) {
        TextView meta = new TextView(this);
        // 既然两侧混列，就逐条标清归属。
        boolean isAsstRow = it.store != null && it.store.startsWith("asst:");
        meta.setText(com.linyuan.app.core.MemoryPanelText.archivedMeta(
                isAsstRow, it.category, fmt.format(new Date(it.createdAt)), it.useCount));
        meta.setTextColor(host.col(R.color.faint));
        meta.setTextSize(11);
        meta.setPadding(0, host.dp(6), 0, 0);
        card.addView(meta);
    }

    private void addArchivedActionRow(final LinearLayout card, final AppDatabase.MemoryItem it,
                                      final android.app.Dialog dlg) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.END);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, host.dp(8), 0, 0);
        row.setLayoutParams(rlp);
        Button restore = host.smallButton(MemoryPanelText.restoreUse());
        restore.setTextColor(host.col(R.color.accent));
        restore.setOnClickListener(v -> {
            host.db().setMemoryArchived(it.id, false);
            dlg.dismiss();
            showArchived();
            load();
            host.toast(MemoryPanelText.restored());
        });
        row.addView(restore);
        Button del = host.smallButton(MemoryPanelText.deleteForever());
        del.setTextColor(host.col(R.color.danger));
        final String preview = it.content.length() > 60 ? it.content.substring(0, 60) + "…" : it.content;
        del.setOnClickListener(v -> host.showStyledConfirm(MemoryPanelText.deleteForeverTitle(),
                MemoryPanelText.deleteForeverMessage(preview),
                CommonLabels.delete(), true, () -> {
                    host.db().deleteMemory(it.id);
                    dlg.dismiss();
                    showArchived();
                }));
        row.addView(del);
        card.addView(row);
    }

    private void wireArchivedBulk(final Button btnAll, final Button btnInv, final Button btnNone,
                                  final Button btnRestoreSel, final Button btnDeleteSel, final TextView pickCount,
                                  final Runnable[] syncBar, final java.util.LinkedHashSet<Long> pickedIds,
                                  final java.util.List<Long> cardIds,
                                  final java.util.List<java.util.function.Consumer<Boolean>> checkSetters,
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
                             final java.util.List<java.util.function.Consumer<Boolean>> checkSetters) {
        btnAll.setOnClickListener(v -> {
            for (java.util.function.Consumer<Boolean> s : checkSetters) s.accept(true);
        });
        btnNone.setOnClickListener(v -> {
            for (java.util.function.Consumer<Boolean> s : checkSetters) s.accept(false);
        });
        btnInv.setOnClickListener(v -> {
            // 先算出目标集合再统一应用：边遍历边翻转会读到中间状态。
            java.util.LinkedHashSet<Long> target = new java.util.LinkedHashSet<>();
            for (Long id : cardIds) if (!pickedIds.contains(id)) target.add(id);
            for (int i = 0; i < cardIds.size(); i++) {
                checkSetters.get(i).accept(target.contains(cardIds.get(i)));
            }
        });
    }

    /** 「恢复选中」：确认后逐条取消归档，清空选择、关弹窗、重载。 */
    private void wireRestoreSelected(final Button btnRestoreSel, final java.util.LinkedHashSet<Long> pickedIds,
                                     final android.app.Dialog dlg) {
        btnRestoreSel.setTextColor(host.col(R.color.accent));
        btnRestoreSel.setEnabled(false);
        btnRestoreSel.setOnClickListener(v -> {
            if (pickedIds.isEmpty()) return;
            final int n = pickedIds.size();
            host.showStyledConfirm(MemoryPanelText.restoreSelectedTitle(n),
                    MemoryPanelText.restoreSelectedMessage(), MemoryPanelText.restoreConfirm(), false, () -> {
                        for (Long id : new java.util.ArrayList<>(pickedIds)) {
                            host.db().setMemoryArchived(id, false);
                        }
                        pickedIds.clear();
                        dlg.dismiss();
                        showArchived();
                        load();
                        host.toast(MemoryPanelText.restoredCount(n));
                    });
        });
    }

    /** 「删除选中」：确认后逐条彻底删除（红色按钮、默认不聚焦危险项）。 */
    private void wireDeleteSelected(final Button btnDeleteSel, final java.util.LinkedHashSet<Long> pickedIds,
                                    final android.app.Dialog dlg) {
        btnDeleteSel.setTextColor(host.col(R.color.danger));
        btnDeleteSel.setEnabled(false);
        btnDeleteSel.setOnClickListener(v -> {
            if (pickedIds.isEmpty()) return;
            final int n = pickedIds.size();
            host.showStyledConfirm(MemoryPanelText.deleteSelectedTitle(n),
                    MemoryPanelText.deleteSelectedMessage(), CommonLabels.delete(), true, () -> {
                        for (Long id : new java.util.ArrayList<>(pickedIds)) {
                            host.db().deleteMemory(id);
                        }
                        pickedIds.clear();
                        dlg.dismiss();
                        showArchived();
                        load();
                        host.toast(MemoryPanelText.deletedCount(n));
                    });
        });
    }

    private void applyArchivedWindow(android.app.Dialog dlg) {
        if (dlg.getWindow() == null) {
            return;
        }
        dlg.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
        android.view.WindowManager.LayoutParams lp = dlg.getWindow().getAttributes();
        lp.width = host.dialogWidthPx(0.94F);
        lp.height = (int) (getResources().getDisplayMetrics().heightPixels * 0.82f);
        dlg.getWindow().setAttributes(lp);
    }


    private void addMemoryCard(AppDatabase.MemoryItem item) {

        LinearLayout card = createMemoryCard();
        addCardContent(card, item);
        addCardMeta(card, item);
        addCardButtons(card, item);
        listContainer().addView(card);
    }

    /** 卡片外壳：竖排、面板底色、10dp 下边距、最小高 60dp，手势全部让给外层 ScrollView。 */
    private LinearLayout createMemoryCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_panel);
        card.setPadding(host.dp(12), host.dp(12), host.dp(12), host.dp(8));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 0, 0, host.dp(10));
        card.setLayoutParams(params);
        card.setMinimumHeight(host.dp(60));
        // 卡片本身不参与手势：可点击的父容器会在慢速拖动时先吃掉事件，
        // 让 ScrollView 判不出"这是在滑动"，表现为拖一小段卡住。
        card.setClickable(false);
        card.setFocusable(false);
        card.setOnTouchListener((v, ev) -> {
            // 明确不消费：手势原样交给 ScrollView 处理
            return false;
        });
        return card;
    }

    /** 正文。 */
    private void addCardContent(LinearLayout card, AppDatabase.MemoryItem item) {
        TextView content = new TextView(this);
        content.setText(item.content);
        content.setTextColor(host.col(R.color.text));
        content.setTextSize(13);
        content.setLineSpacing(0f, 1.2f);
        content.setClickable(false);
        content.setFocusable(false);
        card.addView(content);
    }

    /** 侧别标签：内置助手维度用它的短标签，用户/自述各有前缀。 */
    private String storeTagOf(AppDatabase.MemoryItem item) {
        if (AssistantMemory.isAssistantStore(item.store)) {
            return com.linyuan.app.core.MemoryPanelText.assistantStoreTag(AssistantMemory.tag(item.store));
        }
        if ("self".equals(item.store)) {
            return com.linyuan.app.core.MemoryPanelText.selfStoreTag();
        }
        if ("user".equals(item.store)) {
            return com.linyuan.app.core.MemoryPanelText.userStoreTag();
        }
        return "";
    }

    /** 元信息行：侧别 + 分类 + 时间 + 置顶 + 展示分/重要度/召回次数。 */
    private void addCardMeta(LinearLayout card, AppDatabase.MemoryItem item) {
        TextView meta = new TextView(this);
        String date = new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(new Date(item.createdAt));

        double shown = host.displayScore(item);

        String storeTag = storeTagOf(item);
        meta.setText(com.linyuan.app.core.MemoryPanelText.cardMeta(
                storeTag, item.category, date, item.pinned, shown, item.importance, item.useCount));
        meta.setTextColor(host.col(R.color.faint));
        meta.setTextSize(11);
        LinearLayout.LayoutParams metaParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        metaParams.setMargins(0, host.dp(6), 0, 0);
        meta.setLayoutParams(metaParams);
        card.addView(meta);
    }

    /** 置顶 / 删除两个按钮（删除会二次确认，正文截前 60 字做预览）。 */
    private void addCardButtons(LinearLayout card, AppDatabase.MemoryItem item) {
        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.END);
        LinearLayout.LayoutParams brParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brParams.setMargins(0, host.dp(8), 0, 0);
        btnRow.setLayoutParams(brParams);

        Button pin = host.smallButton(item.pinned ? MemoryPanelText.unpin() : MemoryPanelText.pin());
        pin.setOnClickListener(view -> {
            host.db().togglePin(item.id, !item.pinned);
            load();
        });
        btnRow.addView(pin);

        Button delete = host.smallButton(CommonLabels.delete());
        delete.setTextColor(host.col(R.color.danger));
        delete.setOnClickListener(view -> {

            String preview = item.content == null ? "" : item.content.trim();
            if (preview.length() > 60) preview = preview.substring(0, 60) + "…";
            host.showStyledConfirm(MemoryPanelText.deleteTitle(),
                    MemoryPanelText.deleteMessage(preview), CommonLabels.delete(), true, () -> {
                host.db().deleteMemory(item.id);
                load();
                host.toast(MemoryPanelText.deleted());
            });
        });
        btnRow.addView(delete);
        card.addView(btnRow);
    }

    private String memoryFilterLabel() {
        return MemoryPanelText.filterLabel(memoryPinnedOnly, memoryStoreFilter);
    }

    public void showFilterMenu() {
        Button anchor = act.findViewById(R.id.memoryFilterDropdownButton);
        final java.util.List<String> it = new java.util.ArrayList<>(
                java.util.Arrays.asList(com.linyuan.app.core.MemoryPanelText.userFilterItems(MemoryDim.USER_DIMS)));
        final java.util.List<String> sb2 = new java.util.ArrayList<>(
                java.util.Arrays.asList(com.linyuan.app.core.MemoryPanelText.userFilterSubs(MemoryDim.USER_DIMS)));
        final String[] items = it.toArray(new String[0]);
        final String[] subs = sb2.toArray(new String[0]);
        int current = 0;
        if ("self".equals(memoryStoreFilter)) current = 2;
        else if (memoryStoreFilter != null) {
            for (int i = 0; i < MemoryDim.USER_DIMS.length; i++) {
                if (MemoryDim.USER_DIMS[i].equals(memoryStoreFilter)) { current = 3 + i; break; }
            }
        } else if (memoryPinnedOnly) current = 1;
        host.showStyledListPicker(anchor, com.linyuan.app.core.MemoryPanelText.memoryFilterTitle(),
                items, subs, current, which -> {
            if (which == 0) {
                memoryPinnedOnly = false;
                memoryStoreFilter = null;
            } else if (which == 1) {
                memoryPinnedOnly = true;
                memoryStoreFilter = null;
            } else if (which == 2) {
                memoryPinnedOnly = false;
                memoryStoreFilter = "self";
            } else if (which >= 3 && which < 3 + MemoryDim.USER_DIMS.length) {
                memoryPinnedOnly = false;
                String d = MemoryDim.USER_DIMS[which - 3];
                memoryStoreFilter = d.equals(memoryStoreFilter) ? null : d;
            } else {
                showArchived();
                return;
            }
            updateFilterButtons();
            load();
        });
    }

    public void showAssistantFilterMenu() {
        Button anchor = act.findViewById(R.id.memoryFilterDropdownButton);
        final String[] items = com.linyuan.app.core.MemoryPanelText.assistantFilterItems();
        String[] subs = com.linyuan.app.core.MemoryPanelText.assistantFilterSubs();
        int current = 0;
        if (AssistantMemory.STORE_ORDER.equals(memoryStoreFilter)) current = 2;
        else if (AssistantMemory.STORE_EPISODE.equals(memoryStoreFilter)) current = 3;
        else if (AssistantMemory.STORE_JUDGE.equals(memoryStoreFilter)) current = 4;
        else if (AssistantMemory.STORE_SELF.equals(memoryStoreFilter)) current = 5;
        else if (memoryPinnedOnly) current = 1;
        host.showStyledListPicker(anchor, com.linyuan.app.core.MemoryPanelText.assistantFilterTitle(),
                items, subs, current, which -> {
            memoryAssistantView = true;
            if (which == 0) {
                memoryPinnedOnly = false;
                memoryStoreFilter = null;
            } else if (which == 1) {
                memoryPinnedOnly = true;
                memoryStoreFilter = null;
            } else if (which == 2) {
                memoryPinnedOnly = false;
                memoryStoreFilter = AssistantMemory.STORE_ORDER;
            } else if (which == 3) {
                memoryPinnedOnly = false;
                memoryStoreFilter = AssistantMemory.STORE_EPISODE;
            } else if (which == 4) {
                memoryPinnedOnly = false;
                memoryStoreFilter = AssistantMemory.STORE_JUDGE;
            } else if (which == 5) {
                memoryPinnedOnly = false;
                memoryStoreFilter = AssistantMemory.STORE_SELF;
            } else {
                showArchived();
                return;
            }
            updateFilterButtons();
            load();
        });
    }

    private void updateFilterButtons() {
        Button all = act.findViewById(R.id.allMemoryButton);
        Button pinned = act.findViewById(R.id.pinnedMemoryButton);
        Button storeMemory = act.findViewById(R.id.storeMemoryButton);

        boolean userView = !memoryAssistantView;
        if (all != null) {
            all.setText(MemoryPanelText.userTab());
            all.setBackgroundResource(userView ? R.drawable.btn_secondary : R.drawable.btn_ghost);
            all.setTextColor(userView ? host.col(R.color.text) : host.col(R.color.muted));
        }
        Button drop = act.findViewById(R.id.memoryFilterDropdownButton);
        if (drop != null) {

            drop.setText(AssistantMemory.isAssistantStore(memoryStoreFilter) ? memoryFilterLabel() : MemoryPanelText.assistantTab());
            drop.setBackgroundResource(memoryAssistantView ? R.drawable.btn_secondary : R.drawable.btn_ghost);
            drop.setTextColor(memoryAssistantView ? host.col(R.color.text) : host.col(R.color.muted));
        }

        if (pinned != null) {
            pinned.setBackgroundResource(memoryPinnedOnly ? R.drawable.btn_secondary : R.drawable.btn_ghost);
            pinned.setTextColor(memoryPinnedOnly ? host.col(R.color.text) : host.col(R.color.muted));
        }
        if (storeMemory != null) {
            boolean active = userView && (memoryStoreFilter == null || "memory".equals(memoryStoreFilter)
                    || MemoryDim.isUserDim(memoryStoreFilter));
            storeMemory.setBackgroundResource(active ? R.drawable.btn_secondary : R.drawable.btn_ghost);
            storeMemory.setTextColor(active ? host.col(R.color.text) : host.col(R.color.muted));
        }
        Button storeSelf = act.findViewById(R.id.storeSelfButton);
        if (storeSelf != null) {
            boolean active = userView && "self".equals(memoryStoreFilter);
            storeSelf.setBackgroundResource(active ? R.drawable.btn_secondary : R.drawable.btn_ghost);
            storeSelf.setTextColor(active ? host.col(R.color.text) : host.col(R.color.muted));
        }
    }

    public void bindSearchInput() {
        EditText input = act.findViewById(R.id.memorySearchInput);
        if (input == null) return;
        input.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                memorySearch = s.toString();
                load();
            }

            @Override public void afterTextChanged(android.text.Editable s) { }
        });
    }

    public void showUserTab() {
        memoryAssistantView = false;
        if (AssistantMemory.isAssistantStore(memoryStoreFilter)) memoryStoreFilter = null;
        updateFilterButtons();
        load();
        showFilterMenu();
    }

    public void showAssistantTab() {
        memoryAssistantView = true;
        if (!AssistantMemory.isAssistantStore(memoryStoreFilter)) memoryStoreFilter = null;
        memorySearch = "";
        EditText input = act.findViewById(R.id.memorySearchInput);
        if (input != null) input.setText("");
        updateFilterButtons();
        load();
        showAssistantFilterMenu();
    }

    public void togglePinned() {
        memoryPinnedOnly = true;
        memoryStoreFilter = null;
        updateFilterButtons();
        load();
    }

    public void toggleStoreMemory() {
        toggleStoreFilter("memory");
    }

    public void toggleStoreSelf() {
        toggleStoreFilter("self");
    }

    private void toggleStoreFilter(String store) {
        memoryPinnedOnly = false;
        memoryStoreFilter = store.equals(memoryStoreFilter) ? null : store;
        updateFilterButtons();
        load();
    }

    private LinearLayout listContainer() {
        return act.findViewById(R.id.memoryListContainer);
    }

}
