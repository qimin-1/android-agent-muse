package com.linyuan.app.groupchat;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R.color;
import com.linyuan.app.ui.MarkdownRenderer;
import com.linyuan.app.ui.NestedLimitScrollView;

/** 群消息里可折叠的小节卡片：思考过程、工具调用与通用正文段。 */
final class GmMessageSections {

   private final GmMessageCard c;

   GmMessageSections(GmMessageCard c) {
      this.c = c;
   }

   LinearLayout addGmSection(LinearLayout parent, String title, String bodyText, int accentColor,
                             int bgColor, boolean startCollapsed, boolean mono) {
      return this.addGmSection(parent, title, bodyText, accentColor, bgColor, startCollapsed, mono, 0L, null);
   }

   LinearLayout addGmSection(LinearLayout parent, String title, String bodyText, int accentColor, int bgColor, boolean startCollapsed, boolean mono, long msgId, String sectionTag) {
      LinearLayout wrap = new LinearLayout(c.activity());
      wrap.setOrientation(LinearLayout.VERTICAL);
      LinearLayout box = buildSectionBox(bgColor);
      wrap.addView(box);
      GmSectionHead sh = buildSectionHead(box, title, accentColor);
      TextView body = new TextView(c.activity());

      buildSectionBody(body, bodyText, mono);
      NestedLimitScrollView sv = buildSectionScroll(box, body, mono);

      final String skey = (msgId > 0L && sectionTag != null) ? GroupChatRules.sectionKey(msgId, sectionTag) : null;
      wireSectionToggle(sh, sv, title, skey, startCollapsed);
      LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(-1, -2);
      wlp.setMargins(0, c.dp(6), 0, 0);
      parent.addView(wrap, wlp);
      return wrap;
   }

   /** 折叠小节的标题行句柄。 */
   private static final class GmSectionHead {
      final LinearLayout head;
      final TextView title;

      GmSectionHead(LinearLayout head, TextView title) {
         this.head = head;
         this.title = title;
      }
   }

   /** 小节卡片的底色容器。 */
   private LinearLayout buildSectionBox(int bgColor) {
      LinearLayout box = new LinearLayout(c.activity());
      box.setOrientation(LinearLayout.VERTICAL);
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(bgColor);
      bg.setCornerRadius((float) c.dp(10));
      box.setBackground(bg);
      box.setPadding(c.dp(10), c.dp(6), c.dp(10), c.dp(6));
      return box;
   }

   /** 小节标题行：色条 + 标题（默认收起箭头）。 */
   private GmSectionHead buildSectionHead(LinearLayout box, String title, int accentColor) {
      LinearLayout head = new LinearLayout(c.activity());
      head.setOrientation(LinearLayout.HORIZONTAL);
      head.setGravity(android.view.Gravity.CENTER_VERTICAL);
      View bar = new View(c.activity());
      bar.setBackgroundColor(accentColor);
      LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(c.dp(3), c.dp(14));
      barLp.setMarginEnd(c.dp(8));
      head.addView(bar, barLp);
      TextView titleView = new TextView(c.activity());
      titleView.setText(title + "  ▾");
      titleView.setTextColor(accentColor);
      titleView.setTextSize(12.0F);
      titleView.setTypeface(null, Typeface.BOLD);
      head.addView(titleView);
      box.addView(head);
      return new GmSectionHead(head, titleView);
   }

   /** 小节正文：Markdown 渲染 + 字号/行距/内边距。 */
   private void buildSectionBody(TextView body, String bodyText, boolean mono) {
      body.setText(MarkdownRenderer.render(bodyText, c.col(color.text2),
              c.col(color.muted), c.col(color.accent), mono));
      body.setTextColor(c.col(color.text2));
      body.setTextSize(mono ? 11.0F : 12.0F);
      body.setLineSpacing((float) c.dp(2), 1.15F);
      body.setPadding(c.dp(11), c.dp(6), 0, c.dp(2));
   }

   /** 小节正文的滚动容器：限高 + 高度变化时自动滚到底（用户正在触摸时不打扰）。 */
   private NestedLimitScrollView buildSectionScroll(LinearLayout box, TextView body, boolean mono) {
      NestedLimitScrollView sv = new NestedLimitScrollView(c.activity());
      sv.setMaxHeightPx(c.dp(mono ? 120 : 200));
      sv.addView(body, new FrameLayout.LayoutParams(-1, -2));
      body.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
         if (b - t != ob - ot) {
            sv.post(() -> {
               if (!sv.isUserTouching()) {
                  sv.fullScroll(130);
               }
            });
         }
      });
      box.addView(sv);
      return sv;
   }

   /** 展开/收起：箭头、可见性与记忆集合同步。 */
   private void wireSectionToggle(GmSectionHead sh, NestedLimitScrollView sv, String title, String skey,
                                  boolean startCollapsed) {
      boolean openNow = (skey != null && c.host().expandedSections().contains(skey)) ? true : !startCollapsed;
      final boolean[] open = new boolean[]{openNow};
      sv.setVisibility(open[0] ? View.VISIBLE : View.GONE);
      sh.title.setText(title + (open[0] ? "  ▴" : "  ▾"));
      sh.head.setOnClickListener((v) -> {
         open[0] = !open[0];
         sv.setVisibility(open[0] ? View.VISIBLE : View.GONE);
         sh.title.setText(title + (open[0] ? "  ▴" : "  ▾"));

         if (skey != null) {
            if (open[0]) {
               c.host().expandedSections().add(skey);
            } else {
               c.host().expandedSections().remove(skey);
            }
         }
      });
   }

   LinearLayout addToolSection(LinearLayout parent, String toolLog, long msgId) {
      return GmToolCardView.add(c, parent, toolLog, msgId);
   }
}