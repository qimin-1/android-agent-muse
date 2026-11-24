package com.linyuan.app;

import android.app.Activity;
import android.content.Context;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.ui.AsstPlusSheet;

/**
 * 助手输入框右侧「＋」加号面板（L-010 从 AssistantPanel 外提）。
 *
 * <p>面板自己持有视图与两个刷新回调；数据与导航仍由 {@link Host} 回接面板。
 * 打开/收起的手势、旋转与淡入参数与原实现一致。
 */
final class AsstPlusPane {

    interface Host {
        Activity activity();

        int dp(int value);

        int col(int colorRes);

        TextView sheetBtn(String text);

        void pickAttachment(int kind);

        void showHistory();

        void showUsage();

        void showAsstHub();

        void buildAgentGrid(LinearLayout grid, Runnable refresh);

        boolean busy();

        void newConversation();

        int conversationCount();

        void applyToolIterations(int value);

        void toast(String text);

        View inputView();

        Button sendBtn();
    }

    private final Host host;

    private View panel;
    private Runnable refreshConv;
    private Runnable refreshModel;

    AsstPlusPane(Host host) {
        this.host = host;
    }

    void build(LinearLayout root, View inputBar) {
        panel = AsstPlusSheet.build(sheetHost(), root, inputBar);
    }

    boolean visible() {
        return panel != null && panel.getVisibility() == View.VISIBLE;
    }

    void toggle() {
        if (panel == null) return;
        if (panel.getVisibility() == View.VISIBLE) {
            hide();
            return;
        }
        if (refreshConv != null) refreshConv.run();
        if (refreshModel != null) refreshModel.run();
        try {
            InputMethodManager imm =
                    (InputMethodManager) host.activity().getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(host.inputView().getWindowToken(), 0);
        } catch (Throwable ignored) { }
        panel.setVisibility(View.VISIBLE);
        panel.setAlpha(0f);
        panel.setTranslationY(host.dp(24));
        panel.animate().alpha(1f).translationY(0f).setDuration(180).start();
        if (host.sendBtn() != null) host.sendBtn().animate().rotation(45f).setDuration(200).start();
    }

    void runRefreshModel() {
        if (refreshModel != null) refreshModel.run();
    }

    void hide() {
        if (panel != null) panel.setVisibility(View.GONE);
        if (host.sendBtn() != null && host.sendBtn().getRotation() != 0f) {
            host.sendBtn().animate().rotation(0f).setDuration(200).start();
        }
    }

    private AsstPlusSheet.Host sheetHost() {
        return new AsstPlusSheet.Host() {
            @Override public Activity activity() { return host.activity(); }
            @Override public int dp(int value) { return host.dp(value); }
            @Override public int col(int colorRes) { return host.col(colorRes); }
            @Override public TextView sheetBtn(String text) { return host.sheetBtn(text); }
            @Override public void hidePlusPanel() { hide(); }
            @Override public void pickAttachment(int kind) { host.pickAttachment(kind); }
            @Override public void showHistory() { host.showHistory(); }
            @Override public void showUsage() { host.showUsage(); }
            @Override public void showAsstHub() { host.showAsstHub(); }
            @Override public void buildAgentGrid(LinearLayout grid, Runnable refresh) {
                host.buildAgentGrid(grid, refresh);
            }
            @Override public boolean busy() { return host.busy(); }
            @Override public void newAssistantConversation() { host.newConversation(); }
            @Override public int assistantConversationCount() { return host.conversationCount(); }
            @Override public void setRefreshConversation(Runnable refresh) { refreshConv = refresh; }
            @Override public void setRefreshModel(Runnable refresh) { refreshModel = refresh; }
            @Override public void applyToolIterations(int value) { host.applyToolIterations(value); }
            @Override public void toast(String text) { host.toast(text); }
        };
    }
}