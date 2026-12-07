package com.linyuan.app.ui;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.core.CommonLabels;
import com.linyuan.app.data.SubAgentStore;

import java.util.List;

/** 主助手面板的「子智能体」管理：列表、编辑器、提示词、工具授权、任务记录。 */
public class SubAgentManagerPanel {

    public interface Host extends UiHost {
        void showAsstProviderModelPicker(String[] modelOut, String[] baseOut, String[] keyOut,
                                         Runnable onDone);

        void showStyledListPicker(View anchor, String title, String[] items, String[] subs,
                                  int currentIndex, java.util.function.IntConsumer onPick);

        String agentName(String id);

        String callerName(String id);

        String[][] toolCatalog();

        boolean asstOnly(String tool);

        boolean isMainChatOnly(String tool);

        String toolLabel(String tool);

        int defaultCtxTokens();
    }

    final Activity act;
    final Host host;
    private final SubAgentEditorSheet editor;

    public SubAgentManagerPanel(Activity act, Host host) {
        this.act = act;
        this.host = host;
        this.editor = new SubAgentEditorSheet(this);
    }

    TextView mkSheetBtn(String text) {
        return AsstFormKit.sheetButton(act, host, text);
    }

    Button mkRowBtn(String text, int color) {
        return AsstFormKit.rowButton(act, host, text, color);
    }

    private TextView logLine(String label, String body) {
        TextView v = new TextView(act);
        v.setText(SubAgentManagerText.logLine(label, body));
        v.setTextColor(host.col(R.color.muted));
        v.setTextSize(11);
        v.setPadding(host.dp(14), host.dp(3), 0, 0);
        v.setLineSpacing(host.dp(2), 1f);
        return v;
    }

    public void showManager(final String agentId, final Runnable onChanged) {
        final Dialog d = new Dialog(act);
        LinearLayout root = SubAgentLogSheet.buildSheetRoot(act, logSheetHost);

        final Runnable[] refresh = new Runnable[1];

        root.addView(buildSubAgentManagerHead(agentId, refresh, onChanged));
        addSubAgentManagerScroll(root, refresh, agentId, onChanged);
        root.addView(buildSubAgentManagerCloseRow(d, onChanged));

        SubAgentLogSheet.showSheetDialog(d, root, logSheetHost);
    }

    /** 头部：🧩 子智能体（吃满剩余宽度）+ 「＋ 新建」，新建完成后刷新列表并回调。 */
    private LinearLayout buildSubAgentManagerHead(final String agentId, final Runnable[] refresh,
                                                  final Runnable onChanged) {
        LinearLayout head = new LinearLayout(act);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = new TextView(act);
        t.setText(SubAgentManagerText.title());
        t.setTextColor(host.col(R.color.text));
        t.setTextSize(15);
        t.setTypeface(null, Typeface.BOLD);
        head.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView add = mkSheetBtn(SubAgentManagerText.newButton());
        add.setOnClickListener(v -> editor.show(agentId, null, () -> {
            if (refresh[0] != null) refresh[0].run();
            if (onChanged != null) onChanged.run();
        }));
        head.addView(add);
        return head;
    }

    /** 列表区：限高 62% 屏高减 140dp；挂好后把刷新闭包写进 refresh 并立即跑一次。 */
    private void addSubAgentManagerScroll(LinearLayout root, final Runnable[] refresh,
                                          final String agentId, final Runnable onChanged) {
        final LinearLayout listBox = new LinearLayout(act);
        listBox.setOrientation(LinearLayout.VERTICAL);
        MaxHeightScrollView sc = new MaxHeightScrollView(act);
        sc.setMaxHeightPx((int) (act.getResources().getDisplayMetrics().heightPixels * 0.62f)
                - host.dp(140));
        sc.addView(listBox);
        root.addView(sc, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        refresh[0] = () -> buildSubAgentList(listBox, agentId, refresh[0], onChanged);
        refresh[0].run();
    }

    /** 底部关闭行：右对齐、上方 8dp；关闭时通知调用方。 */
    private LinearLayout buildSubAgentManagerCloseRow(final Dialog d, final Runnable onChanged) {
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.END);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, host.dp(8), 0, 0);
        row.setLayoutParams(rlp);
        TextView close = mkSheetBtn(CommonLabels.close());
        close.setTextColor(host.col(R.color.muted));
        close.setBackgroundResource(R.drawable.btn_ghost);
        close.setOnClickListener(v -> {
            d.dismiss();
            if (onChanged != null) onChanged.run();
        });
        row.addView(close);
        return row;
    }

    private void buildSubAgentList(LinearLayout list, final String agentId,
                                   final Runnable refresh, final Runnable onChanged) {
        SubAgentListView.build(this, list, agentId, refresh, onChanged);
    }

    void editSubAgent(final String agentId, final SubAgentStore.Sub existing,
                      final Runnable onSaved) {
        editor.show(agentId, existing, onSaved);
    }

    
    
    
    
    
    void showSubAgentPromptEditor(final EditText target, final Runnable onDone) {
        showSubAgentPromptEditor(target, false, onDone);
    }

    void showSubAgentPromptEditor(final EditText target, boolean readOnly,
                                  final Runnable onDone) {
        final Dialog fd = new Dialog(act, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        LinearLayout fr = new LinearLayout(act);
        fr.setOrientation(LinearLayout.VERTICAL);
        fr.setBackgroundColor(host.col(R.color.bg));
        fr.setPadding(host.dp(16), host.dp(16), host.dp(16), host.dp(16));

        final TextView cnt = addPromptHead(fr, readOnly);

        final EditText big = makeBigEditor(target);
        addPromptBody(fr, big, readOnly);
        cnt.setText(SubAgentManagerText.charCount(big.getText().length()));
        watchPromptCount(big, cnt);

        addPromptActions(fr, fd, target, big, readOnly, onDone);

        fd.setContentView(fr);
        applyPromptWindow(fd);
        fd.show();
    }

    private TextView addPromptHead(LinearLayout fr, boolean readOnly) {
        LinearLayout head = new LinearLayout(act);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView ht = new TextView(act);
        ht.setText(SubAgentManagerText.promptEditorTitle(readOnly));
        ht.setTextColor(host.col(R.color.text));
        ht.setTextSize(17);
        ht.setTypeface(null, Typeface.BOLD);
        head.addView(ht, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView cnt = new TextView(act);
        cnt.setTextColor(host.col(R.color.muted));
        cnt.setTextSize(12);
        head.addView(cnt);
        fr.addView(head);
        return cnt;
    }

    private EditText makeBigEditor(EditText target) {
        final EditText big = new EditText(act);
        big.setText(target.getText() == null ? "" : target.getText().toString());
        big.setSelection(big.getText().length());
        big.setHint(target.getHint() == null ? "" : target.getHint());
        big.setBackgroundResource(R.drawable.bg_edit);
        big.setPadding(host.dp(12), host.dp(12), host.dp(12), host.dp(12));
        big.setTextColor(host.col(R.color.text));
        big.setHintTextColor(host.col(R.color.muted));
        big.setTextSize(14);
        big.setGravity(Gravity.TOP | Gravity.START);
        big.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        big.setVerticalScrollBarEnabled(true);
        return big;
    }

    private void addPromptBody(LinearLayout fr, EditText big, boolean readOnly) {
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        blp.setMargins(0, host.dp(10), 0, host.dp(10));
        if (readOnly) {
            // 只读展示不用 EditText：它被禁用后仍会吃掉手势。
            // TextView 不消费触摸，套 ScrollView 由父容器滚 —— 这是标准做法。
            TextView tv = new TextView(act);
            tv.setText(big.getText() == null ? "" : big.getText().toString());
            tv.setBackgroundResource(R.drawable.bg_edit);
            tv.setPadding(host.dp(12), host.dp(12), host.dp(12), host.dp(12));
            tv.setTextColor(host.col(R.color.text));
            tv.setTextSize(14);
            tv.setGravity(Gravity.TOP | Gravity.START);
            tv.setLineSpacing(host.dp(2), 1f);
            ScrollView vs = new ScrollView(act);
            vs.addView(tv);
            fr.addView(vs, blp);
        } else {
            fr.addView(big, blp);
        }
    }

    private void watchPromptCount(final EditText big, final TextView cnt) {
        big.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(android.text.Editable s) {
                cnt.setText(SubAgentManagerText.charCount(s.length()));
            }
        });
    }

    private void addPromptActions(LinearLayout fr, final Dialog fd, final EditText target,
                                  final EditText big, final boolean readOnly,
                                  final Runnable onDone) {
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView cancel = mkSheetBtn(CommonLabels.cancel());
        cancel.setOnClickListener(v -> fd.dismiss());
        row.addView(cancel);
        row.addView(new View(act), new LinearLayout.LayoutParams(0, 1, 1f));
        TextView ok = mkSheetBtn(readOnly ? CommonLabels.close() : CommonLabels.done());
        ok.setTextColor(host.col(R.color.onAccent));
        ok.setBackgroundResource(R.drawable.btn_primary);
        ok.setPadding(host.dp(18), host.dp(6), host.dp(18), host.dp(6));
        ok.setOnClickListener(v -> {
            if (!readOnly) {
                target.setText(big.getText() == null ? "" : big.getText().toString());
                target.setSelection(target.getText().length());
            }
            fd.dismiss();
            if (onDone != null) onDone.run();
        });
        row.addView(ok);
        fr.addView(row);
    }

    private void applyPromptWindow(final Dialog fd) {
        if (fd.getWindow() != null) {
            fd.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT);
            fd.getWindow().setSoftInputMode(
                    android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
    }
    private void showToolPicker(final List<String> sel, final Runnable onDone) {
        showToolPicker(sel, true, onDone);
    }

    public void showToolPicker(final List<String> sel, final boolean forSubAgent,
                                final Runnable onDone) {
        SubAgentToolPickerView.show(this, sel, forSubAgent, onDone);
    }

    void showSubAgentLog(final String agentId, final SubAgentStore.Sub s) {
        new SubAgentLogSheet(act, logSheetHost).show(agentId, s);
    }

    private final SubAgentLogSheet.Host logSheetHost = new SubAgentLogSheet.Host() {
        @Override public int dp(int v) { return host.dp(v); }
        @Override public int col(int res) { return host.col(res); }
        @Override public void toast(String msg) { host.toast(msg); }
        @Override public void showStyledConfirm(String title, String message, String ok, boolean danger,
                                                Runnable onOk) {
            host.showStyledConfirm(title, message, ok, danger, onOk);
        }
        @Override public int dialogWidthPx(float ratio) { return host.dialogWidthPx(ratio); }
        @Override public String callerName(String id) { return host.callerName(id); }
        @Override public TextView makeSheetButton(String text) { return mkSheetBtn(text); }
        @Override public TextView makeLogLine(String label, String body) { return logLine(label, body); }
    };
}
