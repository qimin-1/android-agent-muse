package com.linyuan.app.ui;

import com.linyuan.app.R;
import com.linyuan.app.core.DestructiveConfirmText;
import com.linyuan.app.core.LoginMgmtText;
import com.linyuan.app.core.WebLinkText;
import com.linyuan.app.data.AppDatabase;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 「＋」面板第三页与登录账号管理（r638 从 MainActivity 外提）：
 * 网页标签列表、空态与页尾提示、长按改名/删除，以及「已记住的登录账号」对话框。
 *
 * <p>网页列表由助手增删后由外部调 {@link #renderPlusWebLinks()} 重画；登录行只有一行，
 * 存在与站点数都要跟着刷新（空列表也要刷，否则会留下一条没有文字的空白按钮）。
 */
public final class PlusWebLinksPage {

    public interface Host {
        Activity activity();

        AppDatabase db();

        int dp(int value);

        int col(int resId);

        void toast(String text);

        /** 关掉＋面板（点网页要跳内置浏览器）。 */
        void hidePlusPanel();

        /** 在内置浏览器里打开（跟助手 browser_open 同一条路）。 */
        void openWebLink(String url);

        Button ghostBtn(String text);

        Button primaryBtn(String text, int textColor);

        int dialogWidthPx(float fraction);

        void confirmDanger(String title, String message, Runnable onConfirm);
    }

    private final Host host;

    /** 「＋」弹窗第三页的宿主；助手加/删网页后要重画这一页。 */
    private LinearLayout plusWebLinksHost = null;

    /** ＋弹窗第三页底部那行「已记住的登录账号」（2026-10-18）。 */
    private TextView loginMgmtRow = null;

    public PlusWebLinksPage(Host host) {
        this.host = host;
    }

    public void bindWebLinksHost(LinearLayout hostRow) {
        plusWebLinksHost = hostRow;
        renderPlusWebLinks();
    }

    public void bindLoginRow(TextView row) {
        loginMgmtRow = row;
        refreshLoginMgmtRow();
    }

    /**
     * 画「我做的网页」那一页（2026-10-17 用户需求）。
     *
     * <p>布局：每行一个网页标签，点一下就在内置浏览器里打开；长按出「改名 / 删除」。
     * 空的时候给一行说明（告诉用户怎么加：把地址发给助手即可）——
     * 这不是"教程文字"，是空状态的唯一提示，没有它用户不知道该往哪加。
     */
    public void renderPlusWebLinks() {
        LinearLayout host = plusWebLinksHost;
        if (host == null) return;
        host.removeAllViews();

        java.util.List<AppDatabase.WebLink> list = new java.util.ArrayList<>();
        try {
            list = this.host.db().listWebLinks();
        } catch (Throwable ignored) { }

        if (list.isEmpty()) {
            addWebLinksEmptyHint(host);
            // 空列表也要刷新这一行，否则底部只剩一条没有文字的空白按钮（2026-10-20 修）。
            refreshLoginMgmtRow();
            return;
        }

        for (final AppDatabase.WebLink w : list) {
            host.addView(buildWebLinkRow(w));
        }

        refreshLoginMgmtRow();
        addWebLinksFooterHint(host);
    }

    /** 空状态那一行说明（唯一提示：教用户把地址发给助手）。 */
    private void addWebLinksEmptyHint(LinearLayout host) {
        TextView empty = new TextView(this.host.activity());
        empty.setText(WebLinkText.emptyHint());
        empty.setTextColor(this.host.col(R.color.muted));
        empty.setTextSize(11.5F);
        empty.setLineSpacing(this.host.dp(3), 1.0F);
        empty.setPadding(this.host.dp(10), this.host.dp(10), this.host.dp(10), this.host.dp(10));
        host.addView(empty);
    }

    /** 一行网页：🌐 标题、单行、尾巴省略；点击打开、长按改名/删除。 */
    private TextView buildWebLinkRow(final AppDatabase.WebLink w) {
        TextView row = new TextView(host.activity());
        row.setText(WebLinkText.row(w.title));
        row.setTextColor(host.col(R.color.text));
        row.setTextSize(12.5F);
        row.setSingleLine(true);
        row.setEllipsize(android.text.TextUtils.TruncateAt.END);
        row.setBackgroundResource(R.drawable.btn_secondary);
        row.setPadding(host.dp(12), host.dp(9), host.dp(12), host.dp(9));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, 0, 0, host.dp(6));
        row.setLayoutParams(rlp);
        row.setOnClickListener(v -> {
            host.hidePlusPanel();
            host.openWebLink(w.url);
        });
        row.setOnLongClickListener(v -> {
            showWebLinkActions(w);
            return true;
        });
        return row;
    }

    /** 页尾一句操作提示。 */
    private void addWebLinksFooterHint(LinearLayout host) {
        TextView hint = new TextView(this.host.activity());
        hint.setText(WebLinkText.footerHint());
        hint.setTextColor(this.host.col(R.color.faint));
        hint.setTextSize(10);
        hint.setGravity(android.view.Gravity.CENTER);
        hint.setPadding(0, this.host.dp(2), 0, this.host.dp(4));
        host.addView(hint);
    }

    /** 刷新那一行的文案：没存过就写"没有"，存过就把站点数写出来。 */
    public void refreshLoginMgmtRow() {
        TextView v = loginMgmtRow;
        if (v == null) return;
        int n = 0;
        try {
            n = host.db().listWebLogins().size();
        } catch (Throwable ignored) { }
        v.setText(LoginMgmtText.row(n));
    }

    /**
     * 已记住的登录账号：看得到站点、用户名和用过几次，可以逐个删。
     * 密码本身不显示、也不回填到任何输入框里 —— 只在打开对应网页时由预填条填进表单。
     */
    public void showSavedLoginsDialog() {
        SavedLoginsDialog.show(new SavedLoginsDialog.Host() {
            @Override public Activity activity() { return host.activity(); }

            @Override public java.util.List<AppDatabase.WebLogin> loadLogins() {
                try {
                    return host.db().listWebLogins();
                } catch (Throwable ignored) {
                    return new java.util.ArrayList<>();
                }
            }

            @Override public void deleteLogin(long id) {
                try {
                    host.db().deleteWebLogin(id);
                } catch (Throwable ignored) { }
            }

            @Override public void confirm(String t, String body, Runnable onDelete) {
                host.confirmDanger(t, body, onDelete);
            }

            @Override public void toast(String msg) { host.toast(msg); }

            @Override public void onListChanged() { refreshLoginMgmtRow(); }

            @Override public int dp(int value) { return host.dp(value); }

            @Override public int col(int colorRes) { return host.col(colorRes); }
        });
    }

    /** 长按网页标签：改名 / 删除。 */
    private void showWebLinkActions(final AppDatabase.WebLink w) {
        WebLinkDialogs.showActions(webLinkDialogHost(), w);
    }

    private WebLinkDialogs.Host webLinkDialogHost() {
        return new WebLinkDialogs.Host() {
            @Override public Activity activity() { return host.activity(); }

            @Override public int dp(int value) { return host.dp(value); }

            @Override public int col(int colorRes) { return host.col(colorRes); }

            @Override public int dialogWidthPx(float fraction) {
                return host.dialogWidthPx(fraction);
            }

            @Override public Button ghostBtn(String text) { return host.ghostBtn(text); }

            @Override public Button primaryBtn(String text, int textColor) {
                return host.primaryBtn(text, textColor);
            }

            @Override public void confirm(String title, String message, Runnable onConfirm) {
                host.confirmDanger(title, message, onConfirm);
            }

            @Override public void updateLink(long id, String title, String url) {
                try {
                    host.db().updateWebLink(id, title, url);
                } catch (Throwable ignored) { }
            }

            @Override public void deleteLink(long id) {
                try {
                    host.db().deleteWebLink(id);
                } catch (Throwable ignored) { }
            }

            @Override public void onLinksChanged() { renderPlusWebLinks(); }

            @Override public void toast(String msg) { host.toast(msg); }
        };
    }
}