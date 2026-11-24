package com.linyuan.app;

import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;


/** 助手面板的输入条与发送/＋ 圆钮（r627 从 AssistantPanel 外提）。 */
final class AsstInputBar {

    interface Host {
        MainActivity activity();

        boolean busy();

        void setInput(EditText input);

        void setSendBtn(Button send);

        void onSend();

        void stopGenerating();

        void togglePlusPanel();

        void hidePlusPanel();

        void updateSendBtnMode();
    }

    private final Host host;

    AsstInputBar(Host host) {
        this.host = host;
    }

    private MainActivity act() { return host.activity(); }

    /** 输入条（输入框 + 发送/＋ 圆钮）挂到 root 上，返回 inputBar 供「＋」面板定位。 */
    LinearLayout addTo(LinearLayout root) {
        LinearLayout inputBar = buildShell();
        EditText input = buildInput();
        host.setInput(input);
        inputBar.addView(input, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        wireInput(input);
        Button send = buildSendButton(input);
        host.setSendBtn(send);
        inputBar.addView(send, new LinearLayout.LayoutParams(act().dp(32), act().dp(32)));
        attach(root, inputBar);
        return inputBar;
    }

    private LinearLayout buildShell() {
        LinearLayout inputBar = new LinearLayout(act());
        inputBar.setOrientation(LinearLayout.HORIZONTAL);
        inputBar.setGravity(Gravity.CENTER_VERTICAL);
        inputBar.setBackgroundResource(R.drawable.input_bar_soft);
        inputBar.setClipToOutline(true);
        inputBar.setClipChildren(true);
        inputBar.setClipToPadding(true);
        // 高度与主对话输入条一致（用户 2026-10-15：「框不要那么大，缩小一些」）。
        // 主对话那边是 layout minHeight=46dp，这里原来是 58dp，视觉上明显更大。
        inputBar.setMinimumHeight(act().dp(46));
        inputBar.setPadding(act().dp(16), act().dp(5), act().dp(6), act().dp(5));
        return inputBar;
    }

    private EditText buildInput() {
        EditText input = new EditText(act());
        input.setHint(AssistantText.inputHint());
        input.setTextColor(act().col(R.color.text));
        input.setHintTextColor(act().col(R.color.muted));
        input.setTextSize(15);
        input.setBackgroundColor(0x00000000);
        input.setGravity(Gravity.CENTER_VERTICAL);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setImeOptions(EditorInfo.IME_ACTION_SEND);
        input.setMaxLines(6);
        input.setMinLines(1);
        input.setPadding(0, act().dp(6), 0, act().dp(6));
        input.setVerticalScrollBarEnabled(true);
        input.setOnEditorActionListener((v, actionId, ev) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND || actionId == EditorInfo.IME_ACTION_DONE) {
                host.onSend();
                return true;
            }
            return false;
        });
        return input;
    }

    private void wireInput(final EditText input) {
        input.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void afterTextChanged(android.text.Editable e) {
                host.updateSendBtnMode();
                if (!input.getText().toString().trim().isEmpty()) {
                    host.hidePlusPanel();
                }
            }
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
        });
        input.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) {
                host.hidePlusPanel();
            }
        });
    }

    private Button buildSendButton(final EditText input) {
        Button send = new Button(act());
        send.setText("");
        send.setTextColor(act().col(R.color.onAccent));
        send.setTextSize(14);
        send.setTypeface(null, Typeface.BOLD);
        send.setAllCaps(false);
        send.setBackgroundResource(R.drawable.ic_plus_ring);
        send.setMinWidth(0);
        send.setMinHeight(0);
        send.setPadding(0, 0, 0, 0);
        send.setOnClickListener(v -> {
            if (host.busy()) {
                host.stopGenerating();
            } else if (input.getText().toString().trim().isEmpty()) {
                host.togglePlusPanel();
            } else {
                host.onSend();
            }
        });
        return send;
    }

    private void attach(LinearLayout root, LinearLayout inputBar) {
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ilp.setMargins(0, act().dp(6), 0, act().dp(4));
        root.addView(inputBar, ilp);
    }

    void applyWindow(Dialog dlg) {
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            WindowManager.LayoutParams lp = dlg.getWindow().getAttributes();
            lp.width = act().dialogWidthPx(0.94F);
            lp.height = (int) (act().getResources().getDisplayMetrics().heightPixels * 0.88f);
            dlg.getWindow().setAttributes(lp);
        }
    }
}