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
                        ? (AssistantMemory.tag(memoryStoreFilter) + " 还没有东西")
                        : "助手记忆：还没有东西");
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
            empty.setText(memoryStoreFilter == null ? "没有符合条件的记忆"
                    : (memoryStoreFilter.equals("self") ? "它的记忆：还没有写东西"
                    : ((MemoryDim.isUserDim(memoryStoreFilter) ? memoryStoreFilter : "长期记忆") + "：没有符合条件的条目")));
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
        final Button btnRestoreSel = host.smallButton("恢复选中");
        final Button btnDeleteSel = host.smallButton("删除选中");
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
        h.setText("📦 已归档的记忆（" + totalArchived + " 条）");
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
        Button btnAll = host.smallButton("全选");
        Button btnInv = host.smallButton("反选");
        Button btnNone = host.smallButton("清空");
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
            archivedMore.setText("列表显示最近 " + shown + " 条，共 " + totalArchived + " 条");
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
            empty.setText("还没有归档的记忆。");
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
        Button close = host.smallButton("关闭");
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
        meta.setText((isAsstRow ? "🤖 助手·" : "👤 用户·")
                + (it.category == null ? "其他" : it.category)
                + " · " + fmt.format(new Date(it.createdAt))
                + " · 召回 " + it.useCount + " 次");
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
        Button restore = host.smallButton("恢复使用");
        restore.setTextColor(host.col(R.color.accent));
        restore.setOnClickListener(v -> {
            host.db().setMemoryArchived(it.id, false);
            dlg.dismiss();
            showArchived();
            load();
            host.toast("已恢复到记忆库");
        });
        row.addView(restore);
        Button del = host.smallButton("永久删除");
        del.setTextColor(host.col(R.color.danger));
        final String preview = it.content.length() > 60 ? it.content.substring(0, 60) + "…" : it.content;
        del.setOnClickListener(v -> host.showStyledConfirm("永久删除这条记忆？",
                preview + "\n\n这是从归档里彻底删除，无法恢复。",
                "删除", true, () -> {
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
            pickCount.setText("已选 " + pickedIds.size() + " / 共 " + items.size());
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
            host.showStyledConfirm("恢复选中的 " + n + " 条记忆？",
                    "它们会回到记忆库、重新参与对话注入。", "恢复", false, () -> {
                        for (Long id : new java.util.ArrayList<>(pickedIds)) {
                            host.db().setMemoryArchived(id, false);
                        }
                        pickedIds.clear();
                        dlg.dismiss();
                        showArchived();
                        load();
                        host.toast("已恢复 " + n + " 条到记忆库");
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
            host.showStyledConfirm("永久删除选中的 " + n + " 条记忆？",
                    "这是从归档里彻底删除，无法恢复。", "删除", true, () -> {
                        for (Long id : new java.util.ArrayList<>(pickedIds)) {
                            host.db().deleteMemory(id);
                        }
                        pickedIds.clear();
                        dlg.dismiss();
                        showArchived();
                        load();
                        host.toast("已永久删除 " + n + " 条");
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
        String storeTag = "";
        if (AssistantMemory.isAssistantStore(item.store)) {
            String tg = AssistantMemory.tag(item.store);
            if (!tg.isEmpty()) storeTag = tg + " · ";
        } else if ("self".equals(item.store)) {
            storeTag = "🪞 它的 · ";
        } else if ("user".equals(item.store)) {
            storeTag = "👤 用户 · ";
        }
        return storeTag;
    }

    /** 元信息行：侧别 + 分类 + 时间 + 置顶 + 展示分/重要度/召回次数。 */
    private void addCardMeta(LinearLayout card, AppDatabase.MemoryItem item) {
        TextView meta = new TextView(this);
        String date = new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(new Date(item.createdAt));

        double shown = host.displayScore(item);

        String storeTag = storeTagOf(item);
        meta.setText(storeTag + (item.category == null ? "其他" : item.category) + " · " + date
                + (item.pinned ? " · 已置顶" : "")
                + " · ⭐ " + String.format(java.util.Locale.CHINA, "%.2f", shown)
                + "（重要 " + String.format(java.util.Locale.CHINA, "%.1f", item.importance)
                + " · 召回 " + item.useCount + " 次）");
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

        Button pin = host.smallButton(item.pinned ? "取消置顶" : "置顶");
        pin.setOnClickListener(view -> {
            host.db().togglePin(item.id, !item.pinned);
            load();
        });
        btnRow.addView(pin);

        Button delete = host.smallButton("删除");
        delete.setTextColor(host.col(R.color.danger));
        delete.setOnClickListener(view -> {

            String preview = item.content == null ? "" : item.content.trim();
            if (preview.length() > 60) preview = preview.substring(0, 60) + "…";
            host.showStyledConfirm("删除这条记忆？", preview + "\n\n删除后无法恢复。", "删除", true, () -> {
                host.db().deleteMemory(item.id);
                load();
                host.toast("已删除");
            });
        });
        btnRow.addView(delete);
        card.addView(btnRow);
    }

    private String memoryFilterLabel() {
        if (memoryPinnedOnly) return "📌 只看置顶";
        if ("memory".equals(memoryStoreFilter)) return "🧠 这一侧的";
        if (memoryStoreFilter != null && MemoryDim.isUserDim(memoryStoreFilter)) return "· " + memoryStoreFilter;
        if (AssistantMemory.STORE_ORDER.equals(memoryStoreFilter)) return "🗂 序";
        if (AssistantMemory.STORE_EPISODE.equals(memoryStoreFilter)) return "📋 事";
        if (AssistantMemory.STORE_JUDGE.equals(memoryStoreFilter)) return "⚖️ 判";
        if (AssistantMemory.STORE_SELF.equals(memoryStoreFilter)) return "🪞 自述";
        if ("self".equals(memoryStoreFilter)) return "🪞 自述";
        return "🧠 这一侧的";
    }

    public void showFilterMenu() {
        Button anchor = act.findViewById(R.id.memoryFilterDropdownButton);
        final java.util.List<String> it = new ArrayList<>();
        final java.util.List<String> sb2 = new ArrayList<>();
        it.add("📋 全部"); sb2.add("不筛选，把所有记忆都列出来");
        it.add("📌 只看置顶"); sb2.add("只列出我标记为置顶的记忆");
        it.add("🪞 它的记忆（自述）"); sb2.add("AI 给自己写的私人笔记，按十维归类");
        for (String d : MemoryDim.USER_DIMS) {
            it.add("· " + d);
            sb2.add(userDimHint(d));
        }
        it.add("📦 已归档"); sb2.add("很久没用、已被自动归档的记忆（可恢复）");
        final String[] items = it.toArray(new String[0]);
        final String[] subs = sb2.toArray(new String[0]);
        int current = 0;
        if ("self".equals(memoryStoreFilter)) current = 2;
        else if (memoryStoreFilter != null) {
            for (int i = 0; i < MemoryDim.USER_DIMS.length; i++) {
                if (MemoryDim.USER_DIMS[i].equals(memoryStoreFilter)) { current = 3 + i; break; }
            }
        } else if (memoryPinnedOnly) current = 1;
        host.showStyledListPicker(anchor, "记忆（筛选）", items, subs, current, which -> {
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

    private String userDimHint(String dim) {
        if ("称呼".equals(dim)) return "该叫他什么、他让你怎么自称";
        if ("身份".equals(dim)) return "他是谁：职业、背景、本事、经历";
        if ("性格".equals(dim)) return "他的性格、思维方式、做决定的路子";
        if ("沟通".equals(dim)) return "他喜欢你怎么跟他说话";
        if ("偏好".equals(dim)) return "他喜欢什么、讨厌什么、忌讳什么";
        if ("学习".equals(dim)) return "他想学什么、正在学什么";
        if ("工作方式".equals(dim)) return "他希望你怎么办事、要报告到什么程度";
        if ("目标".equals(dim)) return "他想要什么、在做什么东西";
        if ("环境".equals(dim)) return "他的设备、网络、在用的服务和工具";
        if ("纠正".equals(dim)) return "他纠正过你的事（最重要）";
        if ("安全".equals(dim)) return "他强调过的安全底线、不能碰的东西";
        if ("重要".equals(dim)) return "重要的日子、重要的人、要替他办的事";
        return "你替他记下的结论";
    }

    public void showAssistantFilterMenu() {
        Button anchor = act.findViewById(R.id.memoryFilterDropdownButton);
        final String[] items = {"📋 全部", "📌 只看置顶", "🗂 序", "📋 事", "⚖️ 判", "🪞 自述", "📦 已归档"};
        String[] subs = {
                "助手全部的长期记忆",
                "只列出置顶的条目",
                "偏好 / 惯例 / 规则 / 技能——长期成立、每次开工必读",
                "做过的事与结果——需要时检索",
                "关键判断与规则变更史——改规则前先查",
                "它给自己写的私人笔记",
                "很久没用、已被自动归档的记忆（可恢复）"};
        int current = 0;
        if (AssistantMemory.STORE_ORDER.equals(memoryStoreFilter)) current = 2;
        else if (AssistantMemory.STORE_EPISODE.equals(memoryStoreFilter)) current = 3;
        else if (AssistantMemory.STORE_JUDGE.equals(memoryStoreFilter)) current = 4;
        else if (AssistantMemory.STORE_SELF.equals(memoryStoreFilter)) current = 5;
        else if (memoryPinnedOnly) current = 1;
        host.showStyledListPicker(anchor, "助手记忆（筛选）", items, subs, current, which -> {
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
            all.setText("用户");
            all.setBackgroundResource(userView ? R.drawable.btn_secondary : R.drawable.btn_ghost);
            all.setTextColor(userView ? host.col(R.color.text) : host.col(R.color.muted));
        }
        Button drop = act.findViewById(R.id.memoryFilterDropdownButton);
        if (drop != null) {

            drop.setText(AssistantMemory.isAssistantStore(memoryStoreFilter) ? memoryFilterLabel() : "助手记忆");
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
