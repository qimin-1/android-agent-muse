package com.linyuan.app.ui;

import android.app.Activity;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import com.linyuan.app.R;

/** 助手面板与子智能体面板共用的表单控件工厂。 */
public final class AsstFormKit {

    private AsstFormKit() { }

    public static TextView sheetButton(Activity act, UiHost host, String text) {
        TextView b = new TextView(act);
        b.setText(text);
        b.setTextColor(host.col(R.color.text));
        b.setTextSize(12);
        b.setBackgroundResource(R.drawable.btn_secondary);
        b.setGravity(Gravity.CENTER);
        b.setSingleLine(true);
        b.setEllipsize(TextUtils.TruncateAt.END);
        b.setPadding(host.dp(10), host.dp(6), host.dp(10), host.dp(6));
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        return b;
    }

    public static Button rowButton(Activity act, UiHost host, String text, int color) {
        Button b = new Button(act);
        b.setText(text);
        b.setTextColor(color);
        b.setTextSize(12);
        b.setAllCaps(false);
        b.setBackgroundResource(R.drawable.btn_ghost);
        b.setMinWidth(0);
        b.setMinHeight(0);
        b.setMinimumWidth(0);
        b.setMinimumHeight(0);
        b.setPadding(host.dp(10), host.dp(6), host.dp(10), host.dp(6));
        return b;
    }

    public static TextView fieldLabel(Activity act, UiHost host, String text) {
        TextView v = new TextView(act);
        v.setText(text);
        v.setTextColor(host.col(R.color.muted));
        v.setTextSize(11);
        v.setPadding(0, host.dp(9), 0, host.dp(2));
        return v;
    }

    public static EditText editor(Activity act, UiHost host, String value, String hint,
                                  int minLines, boolean wrap) {
        EditText e = new EditText(act);
        e.setText(value == null ? "" : value);
        e.setSelection(e.getText().length());
        e.setHint(hint);
        e.setHintTextColor(host.col(R.color.muted));
        e.setTextColor(host.col(R.color.text));
        e.setTextSize(13);
        e.setBackgroundResource(R.drawable.bg_edit);
        e.setPadding(host.dp(10), host.dp(7), host.dp(10), host.dp(7));
        e.setMinLines(minLines);
        if (wrap) {
            e.setGravity(Gravity.TOP | Gravity.START);
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                    | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            e.setMaxLines(6);
        } else {
            e.setSingleLine(true);
            e.setInputType(InputType.TYPE_CLASS_TEXT);
        }
        return e;
    }
}
