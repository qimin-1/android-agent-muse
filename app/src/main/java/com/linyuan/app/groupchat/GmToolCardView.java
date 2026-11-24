package com.linyuan.app.groupchat;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R.color;
import com.linyuan.app.ai.AiClient;
import com.linyuan.app.ui.NestedLimitScrollView;

/**
 * 群消息里的「工具调用」折叠卡（L-010 从 GmMessageCard 外提）。
 *
 * <p>标题里的搜索/抓取/回退计数来自 {@link AiClient}；展开状态仍记在面板宿主里。
 */
final class GmToolCardView {

   private final GmMessageCard c;

   private GmToolCardView(GmMessageCard c) {
      this.c = c;
   }

   static LinearLayout add(GmMessageCard c, LinearLayout parent, String toolLog, long msgId) {
      return new GmToolCardView(c).build(parent, toolLog, msgId);
   }

   LinearLayout build(LinearLayout parent, String toolLog, long msgId) {
      ToolTitle t = buildToolTitle(toolLog);
      final String toolTitle = t.text;
      int fallbackCount = t.fallbackCount;
      ToolCard card = buildToolCard(toolTitle, fallbackCount);
      LinearLayout wrap = card.wrap;
      LinearLayout box = card.box;
      LinearLayout lines = buildToolLines(toolLog);
      NestedLimitScrollView sv = new NestedLimitScrollView(c.activity());
      sv.setMaxHeightPx(c.dp(120));
      sv.addView(lines, new FrameLayout.LayoutParams(-1, -2));
      box.addView(sv);

      final String skey = msgId > 0L ? GroupChatRules.sectionKey(msgId, "tool") : null;
      wireToolToggle(card, sv, toolTitle, skey);

      LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(-1, -2);
      wlp.setMargins(0, c.dp(6), 0, 0);
      parent.addView(wrap, wlp);
      return wrap;
   }

   ToolTitle buildToolTitle(String toolLog) {
      int fallbackCount = 0;
      int totalCount = 0;
      for (String ln : toolLog.split("\n")) {
         if (ln.trim().isEmpty()) continue;
         ++totalCount;
         if (AiClient.isFallbackLine(ln)) ++fallbackCount;
      }

      int searchCount = AiClient.countToolCalls(toolLog, "web_search");
      int fetchCount = AiClient.countToolCalls(toolLog, "fetch_url");

      StringBuilder titleSb = new StringBuilder(GmMessageText.toolTitleBase());
      if (searchCount > 0) titleSb.append(GmMessageText.searchPart(searchCount));
      if (fetchCount > 0) titleSb.append(GmMessageText.fetchPart(fetchCount));
      if (fallbackCount > 0) titleSb.append(GmMessageText.fallbackPart(fallbackCount, totalCount));
      final String toolTitle = titleSb.toString();
      return new ToolTitle(toolTitle, fallbackCount);
   }

   ToolCard buildToolCard(String toolTitle, int fallbackCount) {
      LinearLayout wrap = new LinearLayout(c.activity());
      wrap.setOrientation(1);
      LinearLayout box = new LinearLayout(c.activity());
      box.setOrientation(1);
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(350779674);
      bg.setCornerRadius((float) c.dp(10));
      box.setBackground(bg);
      box.setPadding(c.dp(10), c.dp(6), c.dp(10), c.dp(6));
      wrap.addView(box);

      LinearLayout head = new LinearLayout(c.activity());
      head.setOrientation(0);
      head.setGravity(16);
      View bar = new View(c.activity());

      bar.setBackgroundColor(c.col(fallbackCount > 0 ? color.accentBright : color.searchAccent));
      LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(c.dp(3), c.dp(14));
      barLp.setMarginEnd(c.dp(8));
      head.addView(bar, barLp);
      TextView titleView = new TextView(c.activity());
      titleView.setText(toolTitle + "  ▾");
      titleView.setTextColor(c.col(fallbackCount > 0 ? color.accentBright : color.searchAccent));
      titleView.setTextSize(12.0F);
      titleView.setTypeface((Typeface) null, 1);
      head.addView(titleView);
      box.addView(head);
      return new ToolCard(wrap, box, head, titleView);
   }

   LinearLayout buildToolLines(String toolLog) {
      LinearLayout lines = new LinearLayout(c.activity());
      lines.setOrientation(1);
      lines.setPadding(c.dp(11), c.dp(6), 0, c.dp(2));
      for (String ln : toolLog.split("\n")) {
         if (ln.trim().isEmpty()) continue;
         boolean isFallback = AiClient.isFallbackLine(ln);
         TextView tv = new TextView(c.activity());

         String show = ln.replaceFirst("^\\[FB\\]\\s*", "").replaceFirst("^\\[TQ\\]\\s*", "")
                 .replaceFirst("^\\[API\\]\\s*", "");
         if (isFallback) show = GmMessageText.fallbackPrefix() + show;
         tv.setText(show);
         tv.setTextColor(c.col(isFallback ? color.accentBright : color.text2));
         tv.setTextSize(11.0F);
         tv.setLineSpacing((float) c.dp(2), 1.15F);
         tv.setPadding(0, c.dp(2), 0, c.dp(2));
         lines.addView(tv);
      }
      return lines;
   }

   void wireToolToggle(ToolCard card, NestedLimitScrollView sv, String toolTitle, String skey) {
      LinearLayout head = card.head;
      TextView titleView = card.titleView;
      boolean openNow = skey != null && c.host().expandedSections().contains(skey);
      final boolean[] open = new boolean[]{openNow};
      sv.setVisibility(open[0] ? 0 : 8);
      titleView.setText(toolTitle + (open[0] ? "  ▴" : "  ▾"));
      head.setOnClickListener((v) -> {
         open[0] = !open[0];
         sv.setVisibility(open[0] ? 0 : 8);
         titleView.setText(toolTitle + (open[0] ? "  ▴" : "  ▾"));
         if (skey != null) {
            if (open[0]) c.host().expandedSections().add(skey);
            else c.host().expandedSections().remove(skey);
         }
      });
   }

   private static final class ToolTitle {
      final String text;
      final int fallbackCount;

      ToolTitle(String text, int fallbackCount) {
         this.text = text;
         this.fallbackCount = fallbackCount;
      }
   }

   private static final class ToolCard {
      final LinearLayout wrap;
      final LinearLayout box;
      final LinearLayout head;
      final TextView titleView;

      ToolCard(LinearLayout wrap, LinearLayout box, LinearLayout head, TextView titleView) {
         this.wrap = wrap;
         this.box = box;
         this.head = head;
         this.titleView = titleView;
      }
   }
}
