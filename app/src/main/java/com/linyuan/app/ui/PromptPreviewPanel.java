package com.linyuan.app.ui;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.core.CommonLabels;

/** 「最终发给 AI 的提示词」预览弹窗：只负责展示和复制，取数/拼装由宿主完成。 */
public final class PromptPreviewPanel {

    public interface Host {
        Context context();

        /** 设置页当前输入框里的提示词（可能为空）。 */
        String currentPrompt();

        /** 最近一条用户消息，用来试跑知识库检索；没有就返回空串。 */
        String lastUserMessage();

        /**
         * 在 previewNoSideEffects 模式下拼装一次提示词。
         * keywordOnlyOut[0] 告诉调用方知识库这次是否只走了关键词检索。
         */
        String buildPreview(String query, String override, boolean[] keywordOnlyOut);

        int estimateTokens(String text);

        void runBg(Runnable r);

        void runUi(Runnable r);

        void toast(String msg);

        int color(int resId);

        int dp(int value);
    }

    private PromptPreviewPanel() { }

    public static void show(final Host host) {
        final Context ctx = host.context();
        final String cur = host.currentPrompt();
        final String lastUser = host.lastUserMessage();

        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(host.color(R.color.bg));
        root.setPadding(host.dp(16), host.dp(16), host.dp(16), host.dp(16));

        addHeader(root, host);
        root.addView(buildNoteView(ctx, host, lastUser));

        final TextView body = buildBodyView(ctx, host);
        addBodyScroll(root, host, body);
        body.setText("（正在生成预览…）");

        final String[] built = new String[]{""};
        Button[] buttons = addButtonRow(root, host, built);

        final android.app.Dialog dialog = new android.app.Dialog(ctx, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dialog.setContentView(root);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        }
        buttons[1].setOnClickListener(v -> dialog.dismiss());
        dialog.show();

        loadPreview(host, cur, lastUser, body, built);
    }

    private static void addHeader(LinearLayout root, Host host) {
        Context ctx = host.context();
        LinearLayout head = new LinearLayout(ctx);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(ctx);
        title.setText("最终发给 AI 的提示词");
        title.setTextColor(host.color(R.color.text));
        title.setTextSize(17);
        title.setTypeface(null, Typeface.BOLD);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(head);
    }

    private static TextView buildNoteView(Context ctx, Host host, String lastUser) {
        StringBuilder note = new StringBuilder();
        note.append("下面是这条 system 消息的完整内容（AI 每次回复都会收到它）。\n");
        note.append("· 精确：时间 / 语言要求 / 你的提示词 / 长期记忆（13 个维度）/ 工具规则\n");
        note.append("· 近似：知识库检索结果取决于你当时问的那句，这里用最近一条消息试检索");
        if (lastUser.isEmpty()) note.append("（还没有历史消息，所以看不到）");
        note.append("\n");
        note.append("· 本页只是预览，不影响任何已保存的数据");

        TextView hint = new TextView(ctx);
        hint.setText(note.toString());
        hint.setTextColor(host.color(R.color.muted));
        hint.setTextSize(12);
        hint.setLineSpacing(host.dp(2), 1f);
        hint.setPadding(0, host.dp(6), 0, host.dp(10));
        return hint;
    }

    private static TextView buildBodyView(Context ctx, Host host) {
        final TextView body = new TextView(ctx);
        body.setTextColor(host.color(R.color.text));
        body.setTextSize(12);
        body.setTypeface(Typeface.MONOSPACE);
        body.setTextIsSelectable(true);
        body.setLineSpacing(host.dp(2), 1f);
        body.setBackgroundResource(R.drawable.bg_edit);
        body.setPadding(host.dp(12), host.dp(12), host.dp(12), host.dp(12));
        return body;
    }

    private static void addBodyScroll(LinearLayout root, Host host, TextView body) {
        Context ctx = host.context();
        ScrollView sv = new ScrollView(ctx);
        sv.setBackgroundResource(R.drawable.bg_edit);
        sv.setPadding(0, 0, 0, 0);
        sv.addView(body, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams svLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        svLp.setMargins(0, 0, 0, host.dp(12));
        root.addView(sv, svLp);
    }

    /** 加「复制全文 / 关闭」一行，返回 {复制, 关闭}；关闭按钮由调用方接到弹窗上。 */
    private static Button[] addButtonRow(LinearLayout root, Host host, String[] built) {
        Context ctx = host.context();
        LinearLayout btnRow = new LinearLayout(ctx);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.END);

        Button copyBtn = new Button(ctx);
        copyBtn.setText("复制全文");
        copyBtn.setTextColor(host.color(R.color.text));
        copyBtn.setTextSize(14);
        copyBtn.setAllCaps(false);
        copyBtn.setBackgroundResource(R.drawable.btn_secondary);
        copyBtn.setMinHeight(0);
        copyBtn.setMinimumHeight(0);
        copyBtn.setPadding(host.dp(20), host.dp(12), host.dp(20), host.dp(12));
        btnRow.addView(copyBtn);

        Button closeBtn = new Button(ctx);
        closeBtn.setText(CommonLabels.close());
        closeBtn.setTextColor(host.color(R.color.onAccent));
        closeBtn.setTextSize(14);
        closeBtn.setTypeface(null, Typeface.BOLD);
        closeBtn.setAllCaps(false);
        closeBtn.setBackgroundResource(R.drawable.btn_primary);
        closeBtn.setMinHeight(0);
        closeBtn.setMinimumHeight(0);
        closeBtn.setPadding(host.dp(26), host.dp(12), host.dp(26), host.dp(12));
        LinearLayout.LayoutParams closeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        closeLp.setMarginStart(host.dp(10));
        btnRow.addView(closeBtn, closeLp);
        root.addView(btnRow);

        copyBtn.setOnClickListener(v -> {
            if (built[0].isEmpty()) { host.toast("还在生成，稍等一下"); return; }
            ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("system prompt", built[0]));
                host.toast("已复制（" + built[0].length() + " 字）");
            }
        });
        return new Button[]{copyBtn, closeBtn};
    }

    /** 后台拼一次提示词，带「共 N 字 / 约 N token」页脚写回正文。 */
    private static void loadPreview(final Host host, final String cur, final String lastUser,
                                    final TextView body, final String[] built) {
        final String queryForPreview = lastUser;
        host.runBg(() -> {
            final boolean[] keywordOnly = new boolean[1];
            String text = host.buildPreview(queryForPreview, cur.isEmpty() ? null : cur, keywordOnly);
            final String out = text;
            final boolean kw = keywordOnly[0];
            final int chars = out.length();
            final int approxTokens = host.estimateTokens(out);
            final String shown = out
                    + "\n\n————————————\n"
                    + "（共 " + chars + " 字，约 " + approxTokens + " token"
                    + (kw ? "；知识库这一项本次只做了关键词检索（预览不发网络请求）" : "")
                    + "。以上为纯文本预览。）";
            built[0] = out;
            host.runUi(() -> body.setText(shown));
        });
    }
}
