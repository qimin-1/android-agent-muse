package com.linyuan.app.ui;

import android.app.Activity;
import android.content.ContextWrapper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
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
    private final MemoryArchivedDialog archived;

    private boolean memoryPinnedOnly = false;
    private String memorySearch = "";
    private String memoryStoreFilter = null;
    private boolean memoryAssistantView = false;

    public MemoryPanel(Activity act, Host host) {
        super(act);
        this.act = act;
        this.host = host;
        this.archived = new MemoryArchivedDialog(this);
    }

    Host host() {
        return host;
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
        this.archived.show();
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
