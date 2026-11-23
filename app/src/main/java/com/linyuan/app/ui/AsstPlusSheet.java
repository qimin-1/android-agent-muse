package com.linyuan.app.ui;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.assistant.SubAgentRunner;
import com.linyuan.app.core.CommonLabels;

/** 助手输入框上方那个「+」弹出的三页面板：附件/对话/主助手、智能体网格、工具轮数。 */
public final class AsstPlusSheet {

    public interface Host {
        Activity activity();
        int dp(int value);
        int col(int colorRes);

        TextView sheetBtn(String text);

        void hidePlusPanel();
        void pickAttachment(int kind);
        void showHistory();
        void showUsage();
        void showAsstHub();
        void buildAgentGrid(LinearLayout grid, Runnable refresh);

        boolean busy();
        void newAssistantConversation();
        int assistantConversationCount();
        void setRefreshConversation(Runnable refresh);
        void setRefreshModel(Runnable refresh);

        void applyToolIterations(int value);
        void toast(String text);
    }

    /** 建出面板并插到输入框下面一行，返回面板本身供调用方保存。 */
    public static View build(Host host, LinearLayout root, final View inputBar) {
        final Activity act = host.activity();
        final SwipePages pages = new SwipePages(act);
        pages.addView(buildTalkPage(host, act), new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        pages.addView(buildAgentPage(host, act), new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        pages.addView(buildMorePage(host, act), new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final TextView pageMark = new TextView(act);
        pageMark.setTextColor(host.col(R.color.faint));
        pageMark.setTextSize(10);
        pageMark.setGravity(Gravity.CENTER);
        pages.setOnPageChanged(() -> pageMark.setText(
                (pages.currentPage() + 1) + " / " + pages.pageCount()));
        pageMark.setText("1 / " + pages.pageCount());

        LinearLayout panel = new LinearLayout(act);
        panel.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable pbg = new GradientDrawable();
        pbg.setColor(host.col(R.color.surface));
        pbg.setCornerRadius(host.dp(16));
        pbg.setStroke(host.dp(1), host.col(R.color.border));
        panel.setBackground(pbg);
        panel.setPadding(host.dp(8), host.dp(6), host.dp(8), host.dp(2));
        panel.addView(pages);
        LinearLayout.LayoutParams markLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        markLp.setMargins(0, host.dp(2), 0, 0);
        panel.addView(pageMark, markLp);
        panel.setVisibility(View.GONE);

        LinearLayout.LayoutParams wrap = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wrap.setMargins(0, 0, 0, host.dp(2));
        root.addView(panel, root.indexOfChild(inputBar) + 1, wrap);
        return panel;
    }

    private static LinearLayout buildTalkPage(Host host, Activity act) {
        final LinearLayout pageTalk = new LinearLayout(act);
        pageTalk.setOrientation(LinearLayout.VERTICAL);
        // ---- 第一页 ----
        LinearLayout attachRow = buildAttachRow(host, act);
        pageTalk.addView(attachRow);

        LinearLayout.LayoutParams convLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        convLp.setMargins(0, host.dp(6), 0, 0);
        LinearLayout convRow = buildConvRow(host, act);
        pageTalk.addView(convRow, convLp);

        LinearLayout.LayoutParams toolLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        toolLp.setMargins(0, host.dp(6), 0, 0);
        LinearLayout toolRow = buildToolRow(host, act);
        pageTalk.addView(toolRow, toolLp);
        return pageTalk;
    }

    private static LinearLayout buildAttachRow(Host host, Activity act) {
        LinearLayout attachRow = new LinearLayout(act);
        attachRow.setOrientation(LinearLayout.HORIZONTAL);
        attachRow.addView(plusCard(host, "📷", PlusSheetText.photo(), v -> {
            host.hidePlusPanel();
            host.pickAttachment(0);
        }), plusCardLp(host, 0));
        attachRow.addView(plusCard(host, "🖼", PlusSheetText.album(), v -> {
            host.hidePlusPanel();
            host.pickAttachment(1);
        }), plusCardLp(host, host.dp(6)));
        attachRow.addView(plusCard(host, "📄", PlusSheetText.file(), v -> {
            host.hidePlusPanel();
            host.pickAttachment(2);
        }), plusCardLp(host, host.dp(6)));
        return attachRow;
    }

    private static LinearLayout buildConvRow(Host host, Activity act) {
        LinearLayout convRow = new LinearLayout(act);
        convRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView newConv = host.sheetBtn(PlusSheetText.newConversationIcon());
        newConv.setOnClickListener(v -> {
            if (host.busy()) { host.toast(PlusSheetText.busyHint()); return; }
            host.newAssistantConversation();
            host.hidePlusPanel();
        });
        final TextView histConv = host.sheetBtn(PlusSheetText.historyIcon());
        histConv.setOnClickListener(v -> {
            host.hidePlusPanel();
            host.showHistory();
        });
        host.setRefreshConversation(() -> histConv.setText(
                PlusSheetText.historyWithCount(Math.max(1, host.assistantConversationCount()))));
        histConv.setText(PlusSheetText.historyWithCount(Math.max(1, host.assistantConversationCount())));
        newConv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams half2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        half2.setMarginStart(host.dp(6));
        histConv.setLayoutParams(half2);
        convRow.addView(newConv);
        convRow.addView(histConv);
        return convRow;
    }

    private static LinearLayout buildToolRow(Host host, Activity act) {
        LinearLayout toolRow = new LinearLayout(act);
        toolRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView usageBtn = host.sheetBtn(PlusSheetText.usageIcon());
        usageBtn.setOnClickListener(v -> {
            host.hidePlusPanel();
            host.showUsage();
        });
        // 第一页这个位置 = 「主助手」（用户 2026-10-20 定）：服务商/模型、助手的工具授权
        // 都收进它的弹窗；按钮本身不再回显模型名（模型在输入框上方那张档位卡上看得到）。
        final TextView asstBtn = host.sheetBtn(PlusSheetText.asstHub());
        asstBtn.setSingleLine(true);
        host.setRefreshModel(() -> { });  // 保留这个钩子（别处还在调），按钮不再显示模型名
        asstBtn.setTextColor(host.col(R.color.text));
        asstBtn.setBackgroundResource(R.drawable.bg_edit);
        asstBtn.setOnClickListener(v -> host.showAsstHub());
        usageBtn.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        mlp.setMarginStart(host.dp(6));
        toolRow.addView(usageBtn);
        toolRow.addView(asstBtn, mlp);
        return toolRow;
    }

    private static LinearLayout buildAgentPage(Host host, Activity act) {
        final LinearLayout pageAgent = new LinearLayout(act);
        pageAgent.setOrientation(LinearLayout.VERTICAL);
        // ---- 第二页：智能体 / 角色提示词等（原「设置」弹窗内容）----
        final LinearLayout grid = new LinearLayout(act);
        grid.setOrientation(LinearLayout.VERTICAL);
        pageAgent.addView(grid, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        final Runnable[] refreshAgent = new Runnable[1];
        refreshAgent[0] = () -> host.buildAgentGrid(grid, refreshAgent[0]);
        refreshAgent[0].run();
        return pageAgent;
    }

    private static LinearLayout buildMorePage(Host host, Activity act) {
        final LinearLayout pageMore = new LinearLayout(act);
        pageMore.setOrientation(LinearLayout.VERTICAL);
        // ---- 第三页：工具轮数 ----
        // 感知树 2026-10-20 挪到第二页（原来「主助手」卡的位置），这一页只剩工具轮数。
        final LinearLayout iterRow = buildToolIterRow(host, act);
        LinearLayout.LayoutParams iterLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        iterLp.setMargins(0, host.dp(6), 0, 0);
        pageMore.addView(iterRow, iterLp);
        return pageMore;
    }

    /** 「工具轮数」一行：标签 + 72dp 数字框 + 保存键（保存时夹到 1..9999，非法提示「填个数字」）。 */
    private static LinearLayout buildToolIterRow(Host host, Activity act) {
        final LinearLayout iterRow = new LinearLayout(act);
        iterRow.setOrientation(LinearLayout.HORIZONTAL);
        iterRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView iterLabel = new TextView(act);
        iterLabel.setText(PlusSheetText.toolIterLabel());
        iterLabel.setTextColor(host.col(R.color.muted));
        iterLabel.setTextSize(12.0F);
        iterRow.addView(iterLabel);

        final EditText iterEdit = new EditText(act);
        iterEdit.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        iterEdit.setTextSize(12.5F);
        iterEdit.setSingleLine(true);
        iterEdit.setGravity(Gravity.CENTER);
        iterEdit.setBackgroundResource(R.drawable.bg_edit);
        iterEdit.setTextColor(host.col(R.color.text));      // 之前没设、跟着主题默认走成白色看不清
        iterEdit.setHintTextColor(host.col(R.color.faint));
        iterEdit.setPadding(host.dp(4), host.dp(4), host.dp(4), host.dp(4));
        iterEdit.setText(String.valueOf(SubAgentRunner.maxIters(act)));
        // 四位数的框，给个够用的固定宽度就行（用户 2026-10-17：「不要搞这么大的输入框」）
        LinearLayout.LayoutParams ielp = new LinearLayout.LayoutParams(host.dp(72),
                ViewGroup.LayoutParams.WRAP_CONTENT);
        ielp.setMarginStart(host.dp(8));
        iterRow.addView(iterEdit, ielp);

        TextView iterSave = host.sheetBtn(CommonLabels.save());
        iterSave.setTextColor(host.col(R.color.accent));
        iterSave.setBackgroundResource(R.drawable.btn_ghost);
        LinearLayout.LayoutParams islp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        islp.setMarginStart(host.dp(6));
        iterSave.setOnClickListener(v -> {
            int val;
            try {
                val = Integer.parseInt(iterEdit.getText().toString().trim());
            } catch (Exception e) {
                host.toast(PlusSheetText.numberRequired());
                return;
            }
            if (val < 1) val = 1;
            if (val > 9999) val = 9999;
            host.applyToolIterations(val);
            iterEdit.setText(String.valueOf(val));
            host.toast(PlusSheetText.toolIterSaved(val));
        });
        iterRow.addView(iterSave, islp);
        View iterSpacer = new View(act);
        iterRow.addView(iterSpacer, new LinearLayout.LayoutParams(0, 1, 1f));
        return iterRow;
    }

    private static View plusCard(Host host, String icon, String label, View.OnClickListener listener) {
        Activity act = host.activity();
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        GradientDrawable cb = new GradientDrawable();
        cb.setColor(host.col(R.color.bg));
        cb.setCornerRadius(host.dp(12));
        cb.setStroke(host.dp(1), host.col(R.color.border));
        box.setBackground(cb);
        box.setPadding(0, host.dp(7), 0, host.dp(7));
        TextView ic = new TextView(act);
        ic.setText(icon);
        ic.setTextSize(17);
        ic.setGravity(Gravity.CENTER);
        TextView lb = new TextView(act);
        lb.setText(label);
        lb.setTextSize(10);
        lb.setTextColor(host.col(R.color.muted));
        lb.setGravity(Gravity.CENTER);
        box.addView(ic);
        box.addView(lb);
        box.setOnClickListener(listener);
        return box;
    }

    private static LinearLayout.LayoutParams plusCardLp(Host host, int startMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (startMargin > 0) lp.setMarginStart(startMargin);
        return lp;
    }
}


