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
 * 群聊「成员正在发言」的实时卡片：第 348 轮从 GroupChatManager 原样搬出的建卡与重绘。
 *
 * <p>负责：首次出现时搭出「头像+名字 / 💭 思考 / 🔧 工具 / 💬 回复」四段卡片、按缓冲区合并
 * 思考与正文、工具行的降级计数与逐行着色、切人/清轮时移除卡片。缓冲区本身仍在管理器里，
 * 这里只接收已经取好的三段文本。
 */
final class GmLiveMemberCard {

   interface Host {
      Activity activity();
      int dp(int value);
      int col(int colorRes);
      TextView sectionTag(String text, int color);
      View wrapScroll(View body, int maxHeightDp);
      ViewGroup chatList();
   }

   private final Host host;

   private LinearLayout card;
   private TextView thought;
   private TextView thoughtTag;
   private View thoughtWrapper;
   private TextView tool;
   private TextView toolTag;
   private View toolWrapper;
   private TextView speech;
   private TextView speechTag;
   private View speechWrapper;
   private String name;

   GmLiveMemberCard(Host host) {
      this.host = host;
   }

   String name() {
      return name;
   }

   /** @return true = 这次真的重建了卡片（调用方需要立刻按缓冲区重绘一次）。 */
   boolean ensure(String name, String avatar) {
      if (this.card != null && name != null && name.equals(this.name)) return false;
      {
         ViewGroup list = host.chatList();
         if (list == null) return false;
         this.card = new LinearLayout(host.activity());
         this.card.setOrientation(1);
         GradientDrawable bg = new GradientDrawable();
         bg.setColor(host.col(R.color.surface));
         bg.setCornerRadius((float) host.dp(14));
         bg.setStroke(host.dp(1), host.col(R.color.accent));
         this.card.setBackground(bg);
         this.card.setPadding(host.dp(12), host.dp(10), host.dp(12), host.dp(10));
         LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
         lp.setMargins(0, host.dp(5), 0, 0);
         this.card.setLayoutParams(lp);
         TextView head = new TextView(host.activity());
         head.setText((avatar == null ? "\ud83e\udd16" : avatar) + " " + name + GmLiveMemberCardText.typingSuffix());
         head.setTextColor(host.col(R.color.accent));
         head.setTextSize(13.0F);
         head.setTypeface((Typeface) null, 1);
         this.card.addView(head);
         this.thoughtTag = host.sectionTag(GmLiveMemberCardText.thoughtTag(), host.col(R.color.accentBright));
         this.card.addView(this.thoughtTag);
         this.thought = new TextView(host.activity());
         this.thought.setTextColor(host.col(R.color.muted));
         this.thought.setTextSize(11.0F);
         this.thoughtWrapper = host.wrapScroll(this.thought, 110);
         this.thoughtWrapper.setVisibility(8);
         this.card.addView(this.thoughtWrapper);
         this.toolTag = host.sectionTag(GmLiveMemberCardText.toolTag(), host.col(R.color.searchAccent));
         this.card.addView(this.toolTag);
         this.tool = new TextView(host.activity());
         this.tool.setTextColor(host.col(R.color.searchAccent));
         this.tool.setTextSize(11.0F);
         this.toolWrapper = host.wrapScroll(this.tool, 120);
         this.toolWrapper.setVisibility(8);
         this.card.addView(this.toolWrapper);
         this.speechTag = host.sectionTag(GmLiveMemberCardText.replyTag(), host.col(R.color.accent));
         this.card.addView(this.speechTag);
         this.speech = new TextView(host.activity());
         this.speech.setTextColor(host.col(R.color.text));
         this.speech.setTextSize(14.0F);
         this.speechWrapper = host.wrapScroll(this.speech, 200);
         this.speechWrapper.setVisibility(8);
         this.card.addView(this.speechWrapper);
         list.addView(this.card);
         this.name = name;
         return true;
      }
   }

   /** 把缓冲区的思考/工具/正文三段刷到卡片上（缓冲区由管理器持有）。 */
   void render(String think, String tool, String all) {
      if (this.card == null) return;
      if (!all.isEmpty()) {
         int spIdx = findLineStartMarker(all, "发言：");
         if (spIdx < 0) spIdx = findLineStartMarker(all, "发言:");
         String contentThink;
         String speechText;
         if (spIdx >= 0) {
            contentThink = all.substring(0, spIdx);
            speechText = all.substring(spIdx + 3);
         } else {
            contentThink = all;
            speechText = "";
         }
         contentThink = contentThink.replaceFirst("^\\s*思考\\s*[:：]", "");

         String mergedThink = think.isEmpty() ? contentThink
                 : (contentThink.isEmpty() ? think : think + contentThink);
         setSection(this.thoughtTag, this.thoughtWrapper, this.thought, mergedThink);
         setSection(this.speechTag, this.speechWrapper, this.speech, speechText);
      } else {
         setSection(this.thoughtTag, this.thoughtWrapper, this.thought, think);
      }
      setToolSection(tool);
   }

   void detach() {
      this.card = null;
      this.thought = null;
      this.tool = null;
      this.speech = null;
      this.thoughtTag = this.toolTag = this.speechTag = null;
      this.thoughtWrapper = this.toolWrapper = this.speechWrapper = null;
      this.name = null;
   }

   void detachFromParent() {
      if (this.card != null && this.card.getParent() != null) {
         ((ViewGroup) this.card.getParent()).removeView(this.card);
      }
   }

   private void setSection(TextView tag, View wrapper, TextView body, String text) {
      if (body == null) return;
      boolean has = text != null && !text.trim().isEmpty();
      if (tag != null) tag.setVisibility(has ? 0 : 8);
      if (wrapper != null) wrapper.setVisibility(has ? 0 : 8);

      String next = text == null ? "" : text;
      Object prev = body.getTag();
      if (prev instanceof CharSequence && prev.toString().equals(next)) return;
      body.setTag(next);
      body.setText(next);
   }

   private void setToolSection(String tool) {
      TextView body = this.tool;
      if (body == null) return;
      boolean has = tool != null && !tool.trim().isEmpty();
      if (this.toolTag != null) {
         if (has) {
            int fb = 0, total = 0;
            for (String ln : tool.split("\n")) {
               if (ln.trim().isEmpty()) continue;
               ++total;
               if (AiClient.isFallbackLine(ln)) ++fb;
            }
            this.toolTag.setText(GmLiveMemberCardText.toolTag()
                    + (fb > 0 ? GmLiveMemberCardText.fallbackCount(fb, total) : "")
                    + (this.toolWrapper != null && this.toolWrapper.getVisibility() == 0 ? "  ▴" : "  ▾"));
            this.toolTag.setTextColor(host.col(fb > 0 ? R.color.accentBright : R.color.searchAccent));
         }
         this.toolTag.setVisibility(has ? 0 : 8);
      }
      if (this.toolWrapper != null) {
         this.toolWrapper.setVisibility(has ? 0 : 8);
      }
      if (!has) {
         body.setText("");
         return;
      }

      StringBuilder sb = new StringBuilder();
      int[] starts = new int[64];
      boolean[] isFb = new boolean[64];
      int n = 0;
      for (String ln : tool.split("\n")) {
         if (ln.trim().isEmpty()) continue;
         String show = ln.replaceFirst("^\\[FB\\]\\s*", "").replaceFirst("^\\[TQ\\]\\s*", "")
                 .replaceFirst("^\\[API\\]\\s*", "");
         boolean fb = AiClient.isFallbackLine(ln);
         if (fb) show = GmLiveMemberCardText.degradedPrefix() + show;
         if (sb.length() > 0) sb.append("\n");
         if (n < starts.length) { starts[n] = sb.length(); isFb[n] = fb; ++n; }
         sb.append(show);
      }
      SpannableString sp = new SpannableString(sb.toString());
      String full = sb.toString();
      for (int i = 0; i < n; ++i) {
         int s = starts[i];
         int e = (i + 1 < n) ? starts[i + 1] - 1 : full.length();
         if (e > s && isFb[i]) {
            sp.setSpan(new ForegroundColorSpan(host.col(R.color.accentBright)),
                    s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
         }
      }
      body.setText(sp);
   }

   private int findLineStartMarker(String text, String marker) {
      if (text == null || marker == null || marker.isEmpty()) return -1;
      int from = 0;
      while (true) {
         int i = text.indexOf(marker, from);
         if (i < 0) return -1;

         int j = i - 1;
         boolean onlyBlankBefore = true;
         while (j >= 0 && text.charAt(j) != '\n') {
            if (!Character.isWhitespace(text.charAt(j))) { onlyBlankBefore = false; break; }
            j--;
         }
         if (onlyBlankBefore) return i;
         from = i + marker.length();
      }
   }
}