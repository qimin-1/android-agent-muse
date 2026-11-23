package com.linyuan.app.groupchat;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.ai.AiClient;

/**
 * 群聊「管理员思考中」的实时卡片：第 349 轮从 GroupChatManager 原样搬出的建卡、增量与工具着色。
 *
 * <p>负责：管理员回合开始时搭出「标题 / 💭 思考 / 🔧 工具 / 正文」四段卡、按房间号挡掉别的房间的
 * 增量、工具行剥前缀与降级高亮；卡片的容器与滚动条仍由管理器持有，滚动跟随也留在管理器。
 */
final class GmLiveAdminCard {

   interface Host {
      Activity activity();
      int dp(int value);
      int col(int colorRes);
      TextView sectionTag(String text, int color);
      View wrapScroll(View body, int maxHeightDp);
      LinearLayout container();
   }

   private final Host host;

   private LinearLayout card;
   private TextView thinkTag;
   private TextView toolTag;
   private View thinkWrap;
   private View toolWrap;
   private TextView thinkBody;
   private TextView toolBody;
   private final StringBuilder toolBuf = new StringBuilder();
   private TextView contentBody;
   private long roomId;

   GmLiveAdminCard(Host host) {
      this.host = host;
   }

   LinearLayout card() {
      return card;
   }

   long roomId() {
      return roomId;
   }

   /** @return true = 卡片已挂进容器，调用方可以继续贴底。 */
   boolean begin(long roomId) {
      detach();
      this.roomId = roomId;
      LinearLayout container = host.container();
      if (container == null) return false;
      LinearLayout next = build();
      this.card = next;
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
      lp.setMargins(0, host.dp(6), host.dp(30), 0);
      container.addView(next, lp);
      return true;
   }

   /** 只摘卡，不清思考/工具正文（下一次 begin 会重建并覆盖）。 */
   void detach() {
      if (this.card != null) {
         ViewGroup parent = this.card.getParent() instanceof ViewGroup
                 ? (ViewGroup) this.card.getParent() : null;
         if (parent != null) parent.removeView(this.card);
         this.card = null;
      }
   }

   void clear() {
      detach();
      this.thinkBody = null;
      this.toolBody = null;
      this.thinkTag = null;
      this.toolTag = null;
      this.thinkWrap = null;
      this.toolWrap = null;
      this.toolBuf.setLength(0);
      this.contentBody = null;
   }

   /** @return true = 这段增量属于当前房间且已写入卡片。 */
   boolean appendText(long roomId, String delta, boolean isThink) {
      if (delta == null || delta.isEmpty() || roomId != this.roomId) return false;
      if (this.card == null) return false;
      if (isThink) {
         this.thinkTag.setVisibility(0);
         this.thinkWrap.setVisibility(0);
         this.thinkBody.append(delta);
      } else {
         this.contentBody.append(delta);
      }
      return true;
   }

   /** @return true = 这行工具日志属于当前房间且已重绘。 */
   boolean appendTool(long roomId, String line) {
      if (line == null || line.isEmpty() || roomId != this.roomId) return false;
      if (this.toolBody == null) return false;
      if (this.toolBuf.length() > 0) this.toolBuf.append("\n");
      this.toolBuf.append(line);
      renderTool();
      return true;
   }

   /** 管理员实时卡骨架：标题行、思考区、工具区、正文区；三个折叠区先藏起来等增量。 */
   private LinearLayout build() {
      LinearLayout card = new LinearLayout(host.activity());
      card.setOrientation(1);
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(host.col(R.color.surface));
      bg.setCornerRadius((float) host.dp(12));
      bg.setStroke(host.dp(1), host.col(R.color.border));
      card.setBackground(bg);
      card.setPadding(host.dp(12), host.dp(9), host.dp(12), host.dp(9));

      TextView who = new TextView(host.activity());
      who.setText(GmLiveMemberCardText.adminThinking());
      who.setTextColor(host.col(R.color.accent));
      who.setTextSize(11.0F);
      who.setTypeface((Typeface) null, 1);
      card.addView(who);

      this.thinkTag = host.sectionTag(GmLiveMemberCardText.thoughtTag(), host.col(R.color.accentBright));
      this.thinkTag.setVisibility(8);
      card.addView(this.thinkTag);
      this.thinkBody = new TextView(host.activity());
      this.thinkBody.setTextColor(host.col(R.color.muted));
      this.thinkBody.setTextSize(10.0F);
      this.thinkBody.setLineSpacing((float) host.dp(2), 1.0F);
      this.thinkWrap = host.wrapScroll(this.thinkBody, 200);
      this.thinkWrap.setVisibility(8);
      card.addView(this.thinkWrap);

      this.toolTag = host.sectionTag(GmLiveMemberCardText.toolTag(), host.col(R.color.searchAccent));
      this.toolTag.setVisibility(8);
      card.addView(this.toolTag);
      TextView nextTool = new TextView(host.activity());
      nextTool.setTextColor(host.col(R.color.searchAccent));
      nextTool.setTextSize(10.0F);
      nextTool.setLineSpacing((float) host.dp(2), 1.15F);
      this.toolBody = nextTool;
      this.toolWrap = host.wrapScroll(nextTool, 120);
      this.toolWrap.setVisibility(8);
      card.addView(this.toolWrap);
      this.toolBuf.setLength(0);

      this.contentBody = new TextView(host.activity());
      this.contentBody.setTextColor(host.col(R.color.text));
      this.contentBody.setTextSize(13.0F);
      this.contentBody.setLineSpacing((float) host.dp(3), 1.0F);
      LinearLayout.LayoutParams cblp = new LinearLayout.LayoutParams(-1, -2);
      cblp.setMargins(0, host.dp(6), 0, 0);
      card.addView(this.contentBody, cblp);
      return card;
   }

   private void renderTool() {
      if (this.toolBody == null || this.toolTag == null) return;
      String tool = this.toolBuf.toString();
      boolean has = !tool.trim().isEmpty();
      this.toolTag.setVisibility(has ? 0 : 8);
      if (this.toolWrap != null) this.toolWrap.setVisibility(has ? 0 : 8);
      if (!has) {
         this.toolBody.setText("");
         return;
      }
      StringBuilder sb = new StringBuilder();
      int[] starts = new int[64];
      boolean[] isFb = new boolean[64];
      int n = 0;
      int fb = 0;
      for (String ln : tool.split("\n")) {
         if (ln.trim().isEmpty()) continue;
         String show = ln.replaceFirst("^\\[FB\\]\\s*", "").replaceFirst("^\\[TQ\\]\\s*", "")
                 .replaceFirst("^\\[API\\]\\s*", "");
         boolean isFallback = AiClient.isFallbackLine(ln);
         if (isFallback) { show = GmLiveMemberCardText.degradedPrefix() + show; ++fb; }
         if (sb.length() > 0) sb.append("\n");
         if (n < starts.length) { starts[n] = sb.length(); isFb[n] = isFallback; ++n; }
         sb.append(show);
      }

      this.toolTag.setText(GmLiveMemberCardText.toolTag()
              + (fb > 0 ? GmLiveMemberCardText.fallbackCount(fb, n) : ""));
      this.toolTag.setTextColor(host.col(fb > 0 ? R.color.accentBright : R.color.searchAccent));
      String full = sb.toString();
      SpannableString sp = new SpannableString(full);
      for (int i = 0; i < n; ++i) {
         int s = starts[i];
         int e = (i + 1 < n) ? starts[i + 1] - 1 : full.length();
         if (e > s && isFb[i]) {
            sp.setSpan(new ForegroundColorSpan(host.col(R.color.accentBright)),
                    s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
         }
      }
      this.toolBody.setText(sp);
   }
}