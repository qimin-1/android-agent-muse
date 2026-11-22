package com.linyuan.app.groupchat;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R.color;
import com.linyuan.app.R.drawable;
import com.linyuan.app.ai.AiClient;
import com.linyuan.app.ai.HttpErrorRules;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.ui.MarkdownRenderer;
import com.linyuan.app.ui.NestedLimitScrollView;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** 单条群消息气泡：头像/序号/时间、思考过程、工具调用、回复、引用定位、模型页脚。 */
final class GmMessageCard {

   interface Host {
      long viewRoomId();
      Set<Long> expandedMsgIds();
      Set<String> expandedSections();
      void jumpToMessageSeq(int seq);
      LinearLayout chatList();
      String pendingFailureRoleName(long roomId);
      String stripCooldownMarker(String reason);
      String fmtDuration(int seconds);
      void onRetryButtonClick(long roomId);
      AppDatabase.GmMessage findPendingVisionMessage(long roomId);
      void retryVisionForMessage(long roomId, long messageId);
      void showInquiryDraft(long inquiryId);
   }

   private final Host h;
   private final android.app.Activity activity;
   private final AppDatabase db;
   private final GmUiKit kit;

   private Button primaryButton(String t, int c) { return kit.primaryButton(t, c); }

   GmMessageCard(Host h, android.app.Activity activity, AppDatabase db, GmUiKit kit) {
      this.h = h;
      this.activity = activity;
      this.db = db;
      this.kit = kit;
   }

   private int dp(int v) { return kit.dp(v); }
   private int col(int res) { return kit.col(res); }
   private String hhmm(long ts) { return kit.hhmm(ts); }

   static int roleColor(String name) {
      int hash = (name == null ? 0 : name.hashCode());
      float hue = Math.floorMod(hash, 360);
      return android.graphics.Color.HSVToColor(new float[]{hue, 0.5f, 0.62f});
   }

   View buildMessageCard(AppDatabase.GmMessage m) {
      final boolean isUserMsg = "\u6211".equals(m.speaker);
      LinearLayout card = buildMessageCardShell(m, isUserMsg);
      MessageHead mh = buildMessageCardHead(m, isUserMsg, card);
      String raw = m.content == null ? "" : m.content;

      raw = AiClient.stripMarkersPublicKeepSections(raw);
      String toolLog = "";
      int toolsIdx = raw.indexOf("@@TOOLS:");
      if (toolsIdx >= 0) {
         toolLog = raw.substring(toolsIdx + "@@TOOLS:".length()).trim();
         raw = raw.substring(0, toolsIdx);
      }

      String thinking = "";
      int thinkIdx = raw.indexOf("@@THINKING:");
      if (thinkIdx >= 0) {
         thinking = raw.substring(thinkIdx + "@@THINKING:".length()).trim();
         raw = raw.substring(0, thinkIdx);
      }

      String speechText = raw.trim();
      List<LinearLayout> bodies = new ArrayList();
      addMessageSections(card, m, isUserMsg, thinking, toolLog, speechText, bodies);

      if (isUserMsg) {
         addInjectedBasicInfo(card, m, bodies);
      }

      addReferenceChips(card, m, speechText);

      wireMessageExpand(m, mh.head, mh.meta, bodies);

      addMessageFooter(card, m, isUserMsg, toolLog);
      return card;
   }

   private LinearLayout buildMessageCardShell(AppDatabase.GmMessage m, boolean isUserMsg) {
      LinearLayout card = new LinearLayout(this.activity);
      if (m.seq > 0) card.setTag("gmseq_" + m.seq);
      card.setOrientation(1);
      GradientDrawable bg = new GradientDrawable();
      if (isUserMsg) {
         bg.setColor(this.col(color.userBubble));
         bg.setCornerRadius((float)this.dp(14));
         bg.setStroke(this.dp(1), this.col(color.userBubble));
      } else {
         bg.setColor(this.col(color.surface));
         bg.setCornerRadius((float)this.dp(14));

         bg.setStroke(this.dp(m.memberId > 0L ? 2 : 1), m.memberId > 0L ? GmMessageCard.roleColor(m.speaker) : this.col(color.border));
      }
      card.setBackground(bg);
      card.setPadding(this.dp(12), this.dp(10), this.dp(12), this.dp(10));
      LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
      clp.setMargins(0, this.dp(5), 0, 0);
      card.setLayoutParams(clp);
      return card;
   }

   private MessageHead buildMessageCardHead(AppDatabase.GmMessage m, boolean isUserMsg, LinearLayout card) {
      LinearLayout head = new LinearLayout(this.activity);
      head.setOrientation(0);
      head.setGravity(16);
      head.setClickable(true);

      if (m.seq > 0) {
         TextView seqTag = new TextView(this.activity);
         seqTag.setText("#" + m.seq);
         seqTag.setTextColor(this.col(color.muted));
         seqTag.setTextSize(10.0F);
         seqTag.setTypeface((Typeface)null, 1);
         LinearLayout.LayoutParams seqLp = new LinearLayout.LayoutParams(-2, -2);
         seqLp.setMarginEnd(this.dp(6));
         head.addView(seqTag, seqLp);
      }
      TextView name = new TextView(this.activity);
      name.setText((m.avatar == null ? "\ud83e\udd16" : m.avatar) + " " + (m.speaker == null ? "成员" : m.speaker));
      name.setTextColor(isUserMsg ? this.col(color.userBubbleText) : this.col(color.text));
      name.setTextSize(13.0F);
      name.setTypeface((Typeface)null, 1);
      head.addView(name);

      if (m.isThought) {
         TextView tag = new TextView(this.activity);
         tag.setText("  \ud83d\udcad 思考");
         tag.setTextColor(this.col(color.muted));
         tag.setTextSize(11.0F);
         head.addView(tag);
      }

      head.addView(new View(this.activity), new LinearLayout.LayoutParams(0, 1, 1.0F));
      TextView meta = new TextView(this.activity);
      meta.setText(this.hhmm(m.createdAt) + (m.tokens > 0 ? " · " + m.tokens + " tok" : "") + "  ▾");
      meta.setTextColor(isUserMsg ? this.col(color.userBubbleText) : this.col(color.muted));
      meta.setTextSize(10.0F);
      meta.setTag("gmMeta_" + m.id);
      head.addView(meta);
      card.addView(head);
      return new MessageHead(head, meta);
   }

   private void addMessageSections(LinearLayout card, AppDatabase.GmMessage m, boolean isUserMsg, String thinking, String toolLog, String speechText, List<LinearLayout> bodies) {
      if (!thinking.isEmpty()) {
         bodies.add(this.addGmSection(card, "\ud83d\udcad 思考过程", thinking, this.col(color.accentBright), 254766054, true, false, m.id, "thought"));
      }

      if (!toolLog.isEmpty()) {

         bodies.add(this.addToolSection(card, toolLog, m.id));
      }

      LinearLayout replyBody = this.addGmSection(card, "\ud83d\udcac 回复", speechText.isEmpty() ? "（本轮没有发言）" : speechText, this.col(color.accent), isUserMsg ? this.col(color.surface) : 0, true, false, m.id, "reply");
      bodies.add(replyBody);
   }

   private void addInjectedBasicInfo(LinearLayout card, AppDatabase.GmMessage m, List<LinearLayout> bodies) {
         List<AppDatabase.GmBasicInfo> injectedList = null;
         try { injectedList = this.db.listInjectedBasicInfo(m.roomId); } catch (Exception ignored) { }
         if (injectedList != null && !injectedList.isEmpty()) {
            StringBuilder bi = new StringBuilder();
            for (AppDatabase.GmBasicInfo b : injectedList) {
               bi.append("· ").append(b.title == null ? "" : b.title.trim());
               String bc = b.content == null ? "" : b.content.trim();
               if (!bc.isEmpty()) bi.append("：").append(bc);
               bi.append("\n");
            }
            bi.append("\n（这些是本群管理员从「基础信息」库里挑出来注入的，"
                    + "已作为系统公告常驻在每位专家的上下文里，他们不会再为这些提问。）");

            LinearLayout biBody = this.addGmSection(card, "\ud83d\udccc 基础信息（"
                    + injectedList.size() + " 条）", bi.toString().trim(),
                    this.col(color.accent), this.col(color.surface), true, false, m.id, "basicinfo");
            bodies.add(biBody);
         }
   }

   private void addReferenceChips(LinearLayout card, AppDatabase.GmMessage m, String speechText) {
      java.util.regex.Matcher refM = java.util.regex.Pattern.compile("(?:\u56de\u770b|\u53c2\u89c1|\u8be6\u89c1|\u91cd\u70b9\u770b|\u52a1\u5fc5\u770b|\u5fc5\u770b|\u5efa\u8bae\u770b|\u53c2\u8003)\\s*#?(\\d{1,4})").matcher(speechText);
      final java.util.LinkedHashSet<Integer> refs = new java.util.LinkedHashSet<>();
      while (refM.find() && refs.size() < 4) {
         try {
            int n = Integer.parseInt(refM.group(1));
            if (n > 0 && n != m.seq) refs.add(n);
         } catch (Exception ignored) {}
      }
      if (!refs.isEmpty()) {

         LinearLayout refWrap = new LinearLayout(this.activity);
         refWrap.setOrientation(1);
         refWrap.setPadding(0, this.dp(6), 0, 0);
         int perRow = Math.max(2, (this.activity.getResources().getDisplayMetrics().widthPixels - this.dp(48)) / this.dp(96));
         LinearLayout refRow = null;
         int inRow = 0;
         for (final Integer rn : refs) {
            if (refRow == null || inRow >= perRow) {
               refRow = new LinearLayout(this.activity);
               refRow.setOrientation(0);
               LinearLayout.LayoutParams rrlp = new LinearLayout.LayoutParams(-1, -2);
               rrlp.setMargins(0, 0, 0, this.dp(6));
               refRow.setLayoutParams(rrlp);
               refWrap.addView(refRow);
               inRow = 0;
            }
            TextView chip = new TextView(this.activity);
            chip.setText("\ud83d\udd17 \u5b9a\u4f4d #" + rn);
            chip.setTextColor(this.col(color.accent));
            chip.setTextSize(11.0F);
            chip.setClickable(true);
            chip.setPadding(this.dp(8), this.dp(3), this.dp(8), this.dp(3));
            GradientDrawable cbg = new GradientDrawable();
            cbg.setColor(this.col(color.surfaceInput));
            cbg.setCornerRadius((float) this.dp(8));
            cbg.setStroke(this.dp(1), this.col(color.border));
            chip.setBackground(cbg);
            LinearLayout.LayoutParams chlp = new LinearLayout.LayoutParams(-2, -2);
            chlp.setMarginEnd(this.dp(6));
            chip.setOnClickListener((v) -> this.h.jumpToMessageSeq(rn));
            refRow.addView(chip, chlp);
            inRow++;
         }
         card.addView(refWrap);
      }
   }

   private void wireMessageExpand(AppDatabase.GmMessage m, LinearLayout head, TextView meta, List<LinearLayout> bodies) {
      final long msgId = m.id;
      boolean expanded = this.h.expandedMsgIds().contains(msgId);
      if (expanded) {
         for(LinearLayout b : bodies) b.setVisibility(0);
         meta.setText(this.hhmm(m.createdAt) + (m.tokens > 0 ? " · " + m.tokens + " tok" : "") + "  ▴");
      }
      head.setOnClickListener((v) -> {
         boolean anyHidden = false;

         for(LinearLayout b : bodies) {
            if (b.getVisibility() != 0) {
               anyHidden = true;
               break;
            }
         }

         boolean show = anyHidden;

         for(LinearLayout b : bodies) {
            b.setVisibility(show ? 0 : 8);
         }

         if (show) {
            this.h.expandedMsgIds().add(msgId);
         } else {
            this.h.expandedMsgIds().remove(msgId);
         }

         String base = this.hhmm(m.createdAt) + (m.tokens > 0 ? " · " + m.tokens + " tok" : "");
         meta.setText(base + (show ? "  ▴" : "  ▾"));
      });
   }

   private void addMessageFooter(LinearLayout card, AppDatabase.GmMessage m, boolean isUserMsg, String toolLog) {
      if (m.memberId > 0L && !isUserMsg) {
         String modelName = resolveMessageModelName(m);

         boolean usedSearch = toolLog.contains("web_search");
         boolean usedFetch = toolLog.contains("fetch_url");
         boolean usedWeb = usedSearch || usedFetch;
         boolean usedTool = !toolLog.isEmpty();

         int searchCnt = AiClient.countToolCalls(toolLog, "web_search");
         int fetchCnt = AiClient.countToolCalls(toolLog, "fetch_url");

         LinearLayout footer = new LinearLayout(this.activity);
         footer.setOrientation(1);
         LinearLayout.LayoutParams ftLp = new LinearLayout.LayoutParams(-1, -2);
         ftLp.setMargins(0, this.dp(6), 0, 0);
         footer.setLayoutParams(ftLp);

         addMessageFooterTags(footer, m, toolLog, usedWeb, usedTool);

         addMessageFooterModelRow(footer, m, modelName);

         card.addView(footer, ftLp);
      }
   }

   private String resolveMessageModelName(AppDatabase.GmMessage m) {
         String modelName = null;
         try {
            AppDatabase.GmMember mem = this.db.getGmMember(m.memberId);
            if (mem == null || mem.model == null || mem.model.trim().isEmpty()) {
               for (AppDatabase.GmMember x : this.db.listGmMembers(this.h.viewRoomId())) {
                  if (x.name != null && x.name.equals(m.speaker)) { mem = x; break; }
               }
            }
            if (mem != null && mem.model != null && !mem.model.trim().isEmpty()) modelName = mem.model.trim();
         } catch (Exception ignored) { }
         if (modelName == null) modelName = "未知模型";
      return modelName;
   }

   private void addMessageFooterTags(LinearLayout footer, AppDatabase.GmMessage m, String toolLog, boolean usedWeb, boolean usedTool) {
         boolean hasTps = m.completionTokens > 0 && m.genMs > 0L;
         boolean showToolTag = usedTool && !usedWeb;
         if (usedWeb || hasTps || showToolTag) {
            LinearLayout rowA = new LinearLayout(this.activity);
            rowA.setOrientation(0);
            rowA.setGravity(16);
            if (usedWeb) addWebTag(rowA);
            if (hasTps) addTpsTag(rowA, m);
            rowA.addView(new View(this.activity), new LinearLayout.LayoutParams(0, 1, 1.0F));
            if (showToolTag) addToolTag(rowA);
            footer.addView(rowA, new LinearLayout.LayoutParams(-1, -2));
         }
   }

   /** 联网查证标签（橙底）。 */
   private void addWebTag(LinearLayout rowA) {
      TextView webTag = new TextView(this.activity);
      webTag.setText("\ud83c\udf10 联网查证");
      webTag.setTextColor(this.col(color.searchAccent));
      webTag.setTextSize(10.0F);
      webTag.setTypeface((Typeface)null, 1);
      GradientDrawable wbg = new GradientDrawable();
      wbg.setColor(0x18E8791A);
      wbg.setCornerRadius((float)this.dp(6));
      webTag.setBackground(wbg);
      webTag.setPadding(this.dp(6), this.dp(2), this.dp(6), this.dp(2));
      rowA.addView(webTag);
   }

   /** tok/s 标签（surfaceInput 底 + border 描边）。 */
   private void addTpsTag(LinearLayout rowA, AppDatabase.GmMessage m) {
      double secs = m.genMs / 1000.0;
      int tps = (m.completionTokens > 0 && secs > 0.05)
              ? (int) Math.round(m.completionTokens / secs) : 0;
      if (tps > 0) {
         TextView tp = new TextView(this.activity);
         tp.setText("\u26a1 " + tps + " tok/s");
         tp.setTextColor(this.col(color.muted));
         tp.setTextSize(10.0F);
         tp.setPadding(this.dp(6), this.dp(2), this.dp(6), this.dp(2));
         GradientDrawable tpb = new GradientDrawable();
         tpb.setColor(this.col(color.surfaceInput));
         tpb.setCornerRadius((float)this.dp(6));
         tpb.setStroke(this.dp(1), this.col(color.border));
         tp.setBackground(tpb);
         LinearLayout.LayoutParams tlp2 = new LinearLayout.LayoutParams(-2, -2);
         tlp2.setMarginStart(this.dp(5));
         rowA.addView(tp, tlp2);
      }
   }

   /** 调用工具标签（橙底）。 */
   private void addToolTag(LinearLayout rowA) {
      TextView toolTag = new TextView(this.activity);
      toolTag.setText("\ud83d\udd27 调用工具");
      toolTag.setTextColor(this.col(color.searchAccent));
      toolTag.setTextSize(10.0F);
      toolTag.setTypeface((Typeface)null, 1);
      GradientDrawable ttbg = new GradientDrawable();
      ttbg.setColor(0x18E8791A);
      ttbg.setCornerRadius((float)this.dp(6));
      toolTag.setBackground(ttbg);
      toolTag.setPadding(this.dp(6), this.dp(2), this.dp(6), this.dp(2));
      rowA.addView(toolTag);
   }

   private void addMessageFooterModelRow(LinearLayout footer, AppDatabase.GmMessage m, String modelName) {
         LinearLayout rowB = new LinearLayout(this.activity);
         rowB.setOrientation(0);
         rowB.setGravity(8388613);

         if (m.isThought) {
            LinearLayout rowSilent = new LinearLayout(this.activity);
            rowSilent.setOrientation(0);
            rowSilent.setGravity(8388611);
            TextView silentTag = new TextView(this.activity);
            silentTag.setText("（未发言）");
            silentTag.setTextColor(this.col(color.muted));
            silentTag.setTextSize(10.0F);
            GradientDrawable stbg = new GradientDrawable();
            stbg.setColor(this.col(color.surfaceInput));
            stbg.setCornerRadius((float)this.dp(6));
            stbg.setStroke(this.dp(1), this.col(color.border));
            silentTag.setBackground(stbg);
            silentTag.setPadding(this.dp(6), this.dp(2), this.dp(6), this.dp(2));
            rowSilent.addView(silentTag);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
            slp.setMargins(0, this.dp(4), 0, 0);

            slp.setMarginStart(this.dp(5));
            footer.addView(rowSilent, slp);
         }
         TextView modelChip = new TextView(this.activity);
         modelChip.setText(modelName);
         modelChip.setTextColor(this.col(color.muted));
         modelChip.setTextSize(10.0F);
         modelChip.setBackgroundResource(drawable.btn_ghost);
         modelChip.setPadding(this.dp(10), this.dp(4), this.dp(10), this.dp(4));
         rowB.addView(modelChip);
         LinearLayout.LayoutParams rbLp = new LinearLayout.LayoutParams(-1, -2);
         rbLp.setMargins(0, this.dp(4), 0, 0);
         footer.addView(rowB, rbLp);
   }

   private static final class MessageHead {
      final LinearLayout head;
      final TextView meta;

      MessageHead(LinearLayout head, TextView meta) {
         this.head = head;
         this.meta = meta;
      }
   }

   LinearLayout addGmSection(LinearLayout parent, String title, String bodyText, int accentColor, int bgColor, boolean startCollapsed, boolean mono) {
      return this.addGmSection(parent, title, bodyText, accentColor, bgColor, startCollapsed, mono, 0L, null);
   }

   LinearLayout addGmSection(LinearLayout parent, String title, String bodyText, int accentColor, int bgColor, boolean startCollapsed, boolean mono, long msgId, String sectionTag) {
      LinearLayout wrap = new LinearLayout(this.activity);
      wrap.setOrientation(1);
      LinearLayout box = buildSectionBox(bgColor);
      wrap.addView(box);
      GmSectionHead sh = buildSectionHead(box, title, accentColor);
      TextView body = new TextView(this.activity);

      buildSectionBody(body, bodyText, mono);
      NestedLimitScrollView sv = buildSectionScroll(box, body, mono);

      final String skey = (msgId > 0L && sectionTag != null) ? GroupChatRules.sectionKey(msgId, sectionTag) : null;
      wireSectionToggle(sh, sv, title, skey, startCollapsed);
      LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(-1, -2);
      wlp.setMargins(0, this.dp(6), 0, 0);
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
      LinearLayout box = new LinearLayout(this.activity);
      box.setOrientation(1);
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(bgColor);
      bg.setCornerRadius((float)this.dp(10));
      box.setBackground(bg);
      box.setPadding(this.dp(10), this.dp(6), this.dp(10), this.dp(6));
      return box;
   }

   /** 小节标题行：色条 + 标题（默认收起箭头）。 */
   private GmSectionHead buildSectionHead(LinearLayout box, String title, int accentColor) {
      LinearLayout head = new LinearLayout(this.activity);
      head.setOrientation(0);
      head.setGravity(16);
      View bar = new View(this.activity);
      bar.setBackgroundColor(accentColor);
      LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(this.dp(3), this.dp(14));
      barLp.setMarginEnd(this.dp(8));
      head.addView(bar, barLp);
      TextView titleView = new TextView(this.activity);
      titleView.setText(title + "  ▾");
      titleView.setTextColor(accentColor);
      titleView.setTextSize(12.0F);
      titleView.setTypeface((Typeface)null, 1);
      head.addView(titleView);
      box.addView(head);
      return new GmSectionHead(head, titleView);
   }

   /** 小节正文：Markdown 渲染 + 字号/行距/内边距。 */
   private void buildSectionBody(TextView body, String bodyText, boolean mono) {
      body.setText(MarkdownRenderer.render(bodyText, this.col(color.text2),
              this.col(color.muted), this.col(color.accent), mono));
      body.setTextColor(this.col(color.text2));
      body.setTextSize(mono ? 11.0F : 12.0F);
      body.setLineSpacing((float)this.dp(2), 1.15F);
      body.setPadding(this.dp(11), this.dp(6), 0, this.dp(2));
   }

   /** 小节正文的滚动容器：限高 + 高度变化时自动滚到底（用户正在触摸时不打扰）。 */
   private NestedLimitScrollView buildSectionScroll(LinearLayout box, TextView body, boolean mono) {
      NestedLimitScrollView sv = new NestedLimitScrollView(this.activity);
      sv.setMaxHeightPx(this.dp(mono ? 120 : 200));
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
      boolean openNow = (skey != null && this.h.expandedSections().contains(skey)) ? true : !startCollapsed;
      final boolean[] open = new boolean[]{openNow};
      sv.setVisibility(open[0] ? 0 : 8);
      sh.title.setText(title + (open[0] ? "  ▴" : "  ▾"));
      sh.head.setOnClickListener((v) -> {
         open[0] = !open[0];
         sv.setVisibility(open[0] ? 0 : 8);
         sh.title.setText(title + (open[0] ? "  ▴" : "  ▾"));

         if (skey != null) {
            if (open[0]) this.h.expandedSections().add(skey);
            else this.h.expandedSections().remove(skey);
         }
      });
   }

   LinearLayout addToolSection(LinearLayout parent, String toolLog, long msgId) {
      ToolTitle t = buildToolTitle(toolLog);
      final String toolTitle = t.text;
      int fallbackCount = t.fallbackCount;
      ToolCard card = buildToolCard(toolTitle, fallbackCount);
      LinearLayout wrap = card.wrap;
      LinearLayout box = card.box;
      LinearLayout lines = buildToolLines(toolLog);
      NestedLimitScrollView sv = new NestedLimitScrollView(this.activity);
      sv.setMaxHeightPx(this.dp(120));
      sv.addView(lines, new FrameLayout.LayoutParams(-1, -2));
      box.addView(sv);

      final String skey = msgId > 0L ? GroupChatRules.sectionKey(msgId, "tool") : null;
      wireToolToggle(card, sv, toolTitle, skey);

      LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(-1, -2);
      wlp.setMargins(0, this.dp(6), 0, 0);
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

      StringBuilder titleSb = new StringBuilder("\ud83d\udd27 工具调用");
      if (searchCount > 0) titleSb.append(" · \ud83d\udd0d 搜索 ").append(searchCount).append(" 次");
      if (fetchCount > 0) titleSb.append(" · \ud83d\udcc4 抓取 ").append(fetchCount).append(" 次");
      if (fallbackCount > 0) titleSb.append("（").append(fallbackCount).append("/").append(totalCount).append(" 条降级）");
      final String toolTitle = titleSb.toString();
      return new ToolTitle(toolTitle, fallbackCount);
   }

   ToolCard buildToolCard(String toolTitle, int fallbackCount) {
      LinearLayout wrap = new LinearLayout(this.activity);
      wrap.setOrientation(1);
      LinearLayout box = new LinearLayout(this.activity);
      box.setOrientation(1);
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(350779674);
      bg.setCornerRadius((float) this.dp(10));
      box.setBackground(bg);
      box.setPadding(this.dp(10), this.dp(6), this.dp(10), this.dp(6));
      wrap.addView(box);

      LinearLayout head = new LinearLayout(this.activity);
      head.setOrientation(0);
      head.setGravity(16);
      View bar = new View(this.activity);

      bar.setBackgroundColor(this.col(fallbackCount > 0 ? color.accentBright : color.searchAccent));
      LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(this.dp(3), this.dp(14));
      barLp.setMarginEnd(this.dp(8));
      head.addView(bar, barLp);
      TextView titleView = new TextView(this.activity);
      titleView.setText(toolTitle + "  ▾");
      titleView.setTextColor(this.col(fallbackCount > 0 ? color.accentBright : color.searchAccent));
      titleView.setTextSize(12.0F);
      titleView.setTypeface((Typeface) null, 1);
      head.addView(titleView);
      box.addView(head);
      return new ToolCard(wrap, box, head, titleView);
   }

   LinearLayout buildToolLines(String toolLog) {
      LinearLayout lines = new LinearLayout(this.activity);
      lines.setOrientation(1);
      lines.setPadding(this.dp(11), this.dp(6), 0, this.dp(2));
      for (String ln : toolLog.split("\n")) {
         if (ln.trim().isEmpty()) continue;
         boolean isFallback = AiClient.isFallbackLine(ln);
         TextView tv = new TextView(this.activity);

         String show = ln.replaceFirst("^\\[FB\\]\\s*", "").replaceFirst("^\\[TQ\\]\\s*", "")
                 .replaceFirst("^\\[API\\]\\s*", "");
         if (isFallback) show = "⚠ 降级 · " + show;
         tv.setText(show);
         tv.setTextColor(this.col(isFallback ? color.accentBright : color.text2));
         tv.setTextSize(11.0F);
         tv.setLineSpacing((float) this.dp(2), 1.15F);
         tv.setPadding(0, this.dp(2), 0, this.dp(2));
         lines.addView(tv);
      }
      return lines;
   }

   void wireToolToggle(ToolCard card, NestedLimitScrollView sv, String toolTitle, String skey) {
      LinearLayout head = card.head;
      TextView titleView = card.titleView;
      boolean openNow = skey != null && this.h.expandedSections().contains(skey);
      final boolean[] open = new boolean[]{openNow};
      sv.setVisibility(open[0] ? 0 : 8);
      titleView.setText(toolTitle + (open[0] ? "  ▴" : "  ▾"));
      head.setOnClickListener((v) -> {
         open[0] = !open[0];
         sv.setVisibility(open[0] ? 0 : 8);
         titleView.setText(toolTitle + (open[0] ? "  ▴" : "  ▾"));
         if (skey != null) {
            if (open[0]) this.h.expandedSections().add(skey);
            else this.h.expandedSections().remove(skey);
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

      void appendInquiryCard(long roomId) {
      try {
         final AppDatabase.GmInquiry q = this.db.latestGmInquiry(roomId);
         if (q == null || !"pending".equals(q.status)) return;

         int[] progress = inquiryProgress(q);
         LinearLayout card = buildInquiryCard(q, progress[0], progress[1], inquiryAskers(q));
         this.h.chatList().addView(card);
      } catch (Exception e) {
         android.util.Log.w("VC_GM", "问答卡片渲染失败: " + e.getMessage());
      }
   }

      /** 问题总数与已填数。 */
      private int[] inquiryProgress(AppDatabase.GmInquiry q) {
         int total = 0, filled = 0;
         if (q.items != null) {
            for (AppDatabase.GmInquiryItem it : q.items) {
               ++total;
               if (it.answer != null && !it.answer.trim().isEmpty()) ++filled;
            }
         }
         return new int[]{total, filled};
      }

      /** 提问者去重（中文顿号连接）。 */
      private String inquiryAskers(AppDatabase.GmInquiry q) {
         String who = "";
         if (q.items != null && !q.items.isEmpty() && q.items.get(0).asker != null) {
            java.util.LinkedHashSet<String> askers = new java.util.LinkedHashSet<>();
            for (AppDatabase.GmInquiryItem it : q.items) {
               if (it.asker != null && !it.asker.trim().isEmpty()) askers.add(it.asker.trim());
            }
            who = String.join("、", askers);
         }
         return who;
      }

      /** 待回复卡片：标题 + 统计正文 + 「问答」按钮行。 */
      private LinearLayout buildInquiryCard(AppDatabase.GmInquiry q, int total, int filled, String who) {
         LinearLayout card = new LinearLayout(this.activity);
         card.setOrientation(1);
         GradientDrawable bg = new GradientDrawable();
         bg.setColor(0x1A2F6BE6);
         bg.setCornerRadius((float) this.dp(14));
         bg.setStroke(this.dp(1), this.col(color.accent));
         card.setBackground(bg);
         card.setPadding(this.dp(14), this.dp(12), this.dp(14), this.dp(8));

         TextView title = new TextView(this.activity);
         title.setText("\ud83d\udcdd 等你回复 · " + (q.title == null ? GmDiscussionText.inquiryFallbackTitle() : q.title));
         title.setTextColor(this.col(color.accent));
         title.setTextSize(13.0F);
         title.setTypeface((Typeface) null, 1);
         card.addView(title);

         TextView body = new TextView(this.activity);
         body.setText("共 " + total + " 个问题"
                     + (filled > 0 ? "（已填 " + filled + " 个）" : "")
                     + (who.isEmpty() ? "" : "\n提问者：" + who));
         body.setTextColor(this.col(color.text2));
         body.setTextSize(11.5F);
         body.setLineSpacing((float) this.dp(2), 1.0F);
         body.setPadding(0, this.dp(6), 0, 0);
         card.addView(body);
         card.addView(buildInquiryButtonRow(q));
         LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
         clp.setMargins(0, this.dp(10), 0, 0);
         card.setLayoutParams(clp);
         return card;
      }

      /** 「问答」按钮行：点开草稿窗。 */
      private LinearLayout buildInquiryButtonRow(AppDatabase.GmInquiry q) {
         Button ask = this.primaryButton("\ud83d\udcdd 问答", this.col(color.onAccent));
         ask.setTextSize(12.0F);
         ask.setPadding(this.dp(14), 0, this.dp(14), 0);
         ask.setMinWidth(0);
         ask.setMinimumWidth(0);
         ask.setMinHeight(0);
         ask.setMinimumHeight(0);
         LinearLayout row = new LinearLayout(this.activity);
         row.setOrientation(0);
         row.setGravity(8388613);
         LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-2, this.dp(32));
         rlp.setMargins(0, this.dp(10), 0, 0);
         row.addView(ask, rlp);
         ask.setOnClickListener((v) -> this.h.showInquiryDraft(q.id));
         return row;
      }

      void appendVisionRetryCard(long roomId) {
      try {
         final AppDatabase.GmMessage target = this.h.findPendingVisionMessage(roomId);
         if (target == null) return;

         int imgCount = 0;
         for (String line : (target.content == null ? "" : target.content).split("\n")) {
            if (line.trim().startsWith("@@IMG:")) ++imgCount;
         }
         if (imgCount == 0) return;

         LinearLayout card = new LinearLayout(this.activity);
         card.setOrientation(1);
         GradientDrawable bg = new GradientDrawable();
         bg.setColor(0x14FF9800);
         bg.setCornerRadius((float) this.dp(14));
         bg.setStroke(this.dp(1), 0xFFFF9800);
         card.setBackground(bg);
         card.setPadding(this.dp(14), this.dp(12), this.dp(14), this.dp(8));

         TextView title = new TextView(this.activity);
         title.setText("\ud83d\udcf7 有 " + imgCount + " 张图片没识别成功");
         title.setTextColor(0xFFFF9800);
         title.setTextSize(13.0F);
         title.setTypeface((Typeface) null, 1);
         card.addView(title);

         TextView body = new TextView(this.activity);
          body.setText("图片内容还没能交给群里的专家（识别模型这次请求失败了）。");
         body.setTextColor(this.col(color.text2));
         body.setTextSize(11.5F);
         body.setLineSpacing((float) this.dp(2), 1.0F);
         body.setPadding(0, this.dp(6), 0, 0);
         card.addView(body);

         Button retry = this.primaryButton("\ud83d\udd04 重新识别", this.col(color.onAccent));
         retry.setTextSize(12.0F);
         retry.setPadding(this.dp(14), 0, this.dp(14), 0);
         retry.setMinWidth(0);
         retry.setMinimumWidth(0);
         retry.setMinHeight(0);
         retry.setMinimumHeight(0);
         LinearLayout row = new LinearLayout(this.activity);
         row.setOrientation(0);
         row.setGravity(8388613);
         LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-2, this.dp(32));
         rlp.setMargins(0, this.dp(10), 0, 0);
         row.addView(retry, rlp);
         card.addView(row);

         retry.setOnClickListener((v) -> this.h.retryVisionForMessage(roomId, target.id));
         this.h.chatList().addView(card);
      } catch (Exception ignored) { }
   }

      void appendFailureCard(long roomId) {
      try {
         final String failedName = this.h.pendingFailureRoleName(roomId);
         if (failedName == null) return;

         String rawReason = this.scanFailureReason(roomId);

         int cdSec = HttpErrorRules.parseCooldownSeconds(rawReason);

         String reason = this.cleanFailureReason(rawReason, failedName);

         LinearLayout card = this.buildFailureCard(roomId, failedName, reason, cdSec);

         LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
         clp.setMargins(0, this.dp(10), 0, this.dp(6));
         card.setLayoutParams(clp);
         this.h.chatList().addView(card);
      } catch (Exception e) {
         android.util.Log.w("VC_GM", "失败卡片渲染失败: " + e.getMessage());
      }
   }

      private String scanFailureReason(long roomId) {
         String reason = "";
         try {
            List<AppDatabase.GmMessage> msgs = this.db.listGmMessages(roomId, 200);
            for (int i = msgs.size() - 1; i >= 0; --i) {
               AppDatabase.GmMessage m = msgs.get(i);
               if (!"system".equals(m.kind == null ? "" : m.kind)) break;
               String c = m.content == null ? "" : m.content;
               if (c.contains("请求失败")) { reason = c; break; }
            }
         } catch (Exception ignored) { }
         return reason;
   }

      private String cleanFailureReason(String reason, String failedName) {
         reason = this.h.stripCooldownMarker(reason);
         reason = reason.replaceFirst("^\\s*(?:\u26a0\ufe0f|\u26a0|\\s)+", "").trim();
         String prefix = failedName + " 请求失败：";
         if (reason.startsWith(prefix)) reason = reason.substring(prefix.length()).trim();
         String prefix2 = failedName + " 请求失败:";
         if (reason.startsWith(prefix2)) reason = reason.substring(prefix2.length()).trim();
         if (reason.length() > 300) reason = reason.substring(0, 300) + "…";
         return reason;
   }

      private LinearLayout buildFailureCard(long roomId, String failedName, String reason, int cdSec) {
         LinearLayout card = new LinearLayout(this.activity);
         card.setOrientation(1);
         GradientDrawable bg = new GradientDrawable();
         bg.setColor(0x14FF5252);
         bg.setCornerRadius((float) this.dp(14));
         bg.setStroke(this.dp(1), this.col(color.danger));
         card.setBackground(bg);
         card.setPadding(this.dp(14), this.dp(12), this.dp(14), this.dp(8));

         this.addFailureTitle(card, failedName);
         this.addFailureBody(card, reason);
         this.addFailureHint(card, failedName, cdSec);
         this.addFailureRetry(card, roomId);
         return card;
   }

      private void addFailureTitle(LinearLayout card, String failedName) {
         TextView title = new TextView(this.activity);
         title.setText("\u26a0\ufe0f " + failedName + " 请求失败");
         title.setTextColor(this.col(color.danger));
         title.setTextSize(13.0F);
         title.setTypeface((Typeface) null, 1);
         card.addView(title);
   }

      private void addFailureBody(LinearLayout card, String reason) {
         TextView body = new TextView(this.activity);
         body.setText(reason.isEmpty() ? "模型请求没有成功，讨论停在这里。" : reason);
         body.setTextColor(this.col(color.text2));
         body.setTextSize(11.5F);
         body.setLineSpacing((float) this.dp(2), 1.0F);
         body.setPadding(0, this.dp(6), 0, 0);
         card.addView(body);
   }

      private void addFailureHint(LinearLayout card, String failedName, int cdSec) {
         TextView hint = new TextView(this.activity);

         String hintText = "点右下角「重试」从 " + failedName + " 接着继续；成功前这张卡片会一直留着。";
         if (cdSec > 0) {
            hintText = "上游限流，约 " + this.h.fmtDuration(cdSec)
                    + " 后可再试。点右下角「重试」从 " + failedName + " 接着继续；成功前这张卡片会一直留着。";
         }
         hint.setText(hintText);
         hint.setTextColor(this.col(color.muted));
         hint.setTextSize(10.5F);
         hint.setPadding(0, this.dp(6), 0, 0);
         card.addView(hint);
   }

      private void addFailureRetry(LinearLayout card, long roomId) {
         Button retry = this.primaryButton("\ud83d\udd04 重试", this.col(color.onAccent));
         retry.setTextSize(12.0F);
         retry.setPadding(this.dp(14), 0, this.dp(14), 0);
         retry.setMinWidth(0);
         retry.setMinimumWidth(0);
         retry.setMinHeight(0);
         retry.setMinimumHeight(0);
         LinearLayout row = new LinearLayout(this.activity);
         row.setOrientation(0);
         row.setGravity(8388613);
         LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-2, this.dp(32));
         rlp.setMargins(0, this.dp(10), 0, 0);
         row.addView(retry, rlp);
         card.addView(row);

         retry.setOnClickListener((v) -> this.h.onRetryButtonClick(roomId));
   }
}
