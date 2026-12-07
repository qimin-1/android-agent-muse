package com.linyuan.app.groupchat;

import android.app.Activity;
import android.graphics.Typeface;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R.color;
import com.linyuan.app.R.drawable;

/** 房间页底部输入栏：容器、输入框、展开监听与草稿/发送接线。 */
final class GmRoomInputBar {

   private final GmRoomPagePanel.Host h;
   private final Activity activity;
   private final GmUiKit kit;

   GmRoomInputBar(GmRoomPagePanel.Host h, Activity activity, GmUiKit kit) {
      this.h = h;
      this.activity = activity;
      this.kit = kit;
   }

   private int dp(int v) { return kit.dp(v); }
   private int col(int res) { return kit.col(res); }

   LinearLayout buildInputWrap() {
      LinearLayout inputWrap = new LinearLayout(this.activity);
      inputWrap.setOrientation(LinearLayout.VERTICAL);
      inputWrap.setBaselineAligned(false);

      FrameLayout.LayoutParams wlp = new FrameLayout.LayoutParams(-1, -2);
      wlp.gravity = android.view.Gravity.BOTTOM;
      wlp.setMargins(0, 0, 0, this.dp(6));
      inputWrap.setLayoutParams(wlp);
      return inputWrap;
   }

   EditText buildRoomInput() {
      EditText input = new EditText(this.activity);
      input.setHint(GmRoomPagePanelText.inputHint());
      input.setBackgroundColor(0);
      input.setTextColor(this.col(color.text));
      input.setHintTextColor(this.col(color.muted));
      input.setTextSize(14.0F);
      input.setMaxLines(5);
      input.setMinLines(1);
      input.setGravity(8388659);
      input.setInputType(131073);

      input.setPadding(this.dp(4), this.dp(6), this.dp(4), this.dp(6));
      input.setVerticalScrollBarEnabled(true);
      input.setScrollBarStyle(View.SCROLLBARS_INSIDE_OVERLAY);
      input.setOverScrollMode(1);
      return input;
   }

   Button buildRoomInputRow(LinearLayout inputWrap, EditText input) {
      LinearLayout inputRow = new LinearLayout(this.activity);
      inputRow.setOrientation(LinearLayout.HORIZONTAL);

      inputRow.setGravity(16);
      inputRow.setBaselineAligned(false);

      inputRow.setBackgroundResource(drawable.input_bar);

      inputRow.setClipToOutline(true);
      inputRow.setPadding(this.dp(10), this.dp(4), this.dp(4), this.dp(4));
      inputRow.addView(input, new LinearLayout.LayoutParams(0, -2, 1.0F));
      Button send = new Button(this.activity);
      send.setText("↑");
      send.setTextColor(this.col(color.onAccent));
      send.setTextSize(17.0F);
      send.setTypeface(null, Typeface.BOLD);
      send.setBackgroundResource(drawable.fab_accent);
      send.setMinWidth(0);
      send.setMinimumWidth(0);
      send.setMinHeight(0);
      send.setMinimumHeight(0);
      send.setPadding(0, 0, 0, 0);
      LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(this.dp(36), this.dp(36));
      slp.setMarginStart(this.dp(6));

      inputRow.addView(send, slp);
      inputWrap.addView(inputRow, new LinearLayout.LayoutParams(-1, -2));
      return send;
   }

   void addInputWatcher(EditText input, TextView expandBtn) {
      input.addTextChangedListener(new android.text.TextWatcher() {
         public void afterTextChanged(android.text.Editable e) {
            input.post(() -> {
               boolean over = input.getLineCount() > input.getMaxLines();
               expandBtn.setVisibility(over ? View.VISIBLE : View.GONE);
            });
         }

         public void beforeTextChanged(CharSequence s, int a, int b, int c) {
         }

         public void onTextChanged(CharSequence s, int a, int b, int c) {
         }
      });
   }

   void wireRoomDraftAndSend(EditText input, Button send, long roomId) {
      final String draftKey = "room_" + roomId;
      this.h.bindDraft(input, draftKey);
      send.setOnClickListener((v) -> {
         String t = input.getText().toString().trim();
         if (!t.isEmpty()) {
            if (this.h.onUserSays(t)) {
               input.setText("");
               this.h.saveDraft(draftKey, "");
            }
         }
      });
   }
}