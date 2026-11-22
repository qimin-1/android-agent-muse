package com.linyuan.app.groupchat;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import com.linyuan.app.R.color;
import com.linyuan.app.ai.AiClient;
import com.linyuan.app.data.AppDatabase;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 群聊「用量统计」页：按模型汇总、按角色明细、实时刷新。 */
final class GmUsagePanel {

   interface Host {
      boolean inHub();
      void setPage(int page);
      int page();
      long currentRoomId();
      long viewRoomId();
      FrameLayout renderTarget();
      void setHeaderButtons(boolean show);
      void setStopTicker(Runnable r);
   }

   private final Host host;
   private final Activity activity;
   private final AppDatabase db;
   private final GmUiKit kit;

   GmUsagePanel(Host host, Activity activity, AppDatabase db, GmUiKit kit) {
      this.host = host;
      this.activity = activity;
      this.db = db;
      this.kit = kit;
   }

   private int dp(int v) { return kit.dp(v); }
   private int col(int res) { return kit.col(res); }
   private String fmtTokens(long n) { return GmText.fmtTokens(n); }
   private Button ghostButton(String t) { return kit.ghostButton(t); }
   private void showToast(String s) { kit.showToast(s); }

   void showUsagePanel() {
      if (!this.host.inHub()) this.host.setPage(3);
      if (this.host.currentRoomId() <= 0L) return;
      AppDatabase.GmRoom room = this.db.getGmRoom(this.host.currentRoomId());
      if (room == null) return;

      this.host.setHeaderButtons(false);
      this.host.renderTarget().removeAllViews();
      LinearLayout root = new LinearLayout(this.activity);
      root.setOrientation(1);
      this.host.renderTarget().addView(root, new FrameLayout.LayoutParams(-1, -1));
      UsageBar ub = buildUsageBar(room);
      LinearLayout bar = ub.bar;
      Button refresh = ub.refresh;
      Switch liveSw = ub.liveSw;
      root.addView(bar);

      ScrollView sv = new ScrollView(this.activity);
      LinearLayout list = new LinearLayout(this.activity);
      list.setOrientation(1);
      list.setPadding(this.dp(14), 0, this.dp(14), this.dp(14));
      sv.addView(list);
      root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1.0F));

      final Runnable render = new Runnable() {
         @Override
         public void run() {
            if (GmUsagePanel.this.host.viewRoomId() != GmUsagePanel.this.host.currentRoomId()) return;
            renderUsagePanel(room, list);
         }
      };

      refresh.setOnClickListener((v) -> render.run());
      render.run();

      final Handler h = new Handler(Looper.getMainLooper());
      final Runnable[] tick = new Runnable[1];
      tick[0] = () -> {
         if (!liveSw.isChecked()) return;
         if (GmUsagePanel.this.host.page() != 3) return;
         render.run();
         h.postDelayed(tick[0], 3000L);
      };
      liveSw.setOnCheckedChangeListener((b, checked) -> {
         if (checked) {
            GmUsagePanel.this.showToast("实时跟随已开（每 3 秒刷新）");
            h.postDelayed(tick[0], 3000L);
         }
      });

      this.host.setStopTicker(() -> h.removeCallbacks(tick[0]));
   }

   private UsageBar buildUsageBar(AppDatabase.GmRoom room) {
      LinearLayout bar = new LinearLayout(this.activity);
      bar.setOrientation(0);
      bar.setGravity(16);
      bar.setPadding(this.dp(14), this.dp(10), this.dp(14), this.dp(4));
      TextView title = new TextView(this.activity);
      title.setText("\ud83d\udcca 用量统计 · " + (room.title == null ? "群聊" : room.title));
      title.setTextColor(this.col(color.text));
      title.setTextSize(15.0F);
      title.setTypeface((Typeface) null, 1);
      bar.addView(title, new LinearLayout.LayoutParams(0, -2, 1.0F));

      Button refresh = this.ghostButton("\ud83d\udd04 刷新");
      refresh.setTextColor(this.col(color.accent));
      refresh.setTextSize(12.0F);
      bar.addView(refresh);

      final Switch liveSw = new Switch(this.activity);
      liveSw.setText("实时");
      liveSw.setTextSize(12.0F);
      liveSw.setTextColor(this.col(color.text2));
      LinearLayout.LayoutParams lslp = new LinearLayout.LayoutParams(-2, -2);
      lslp.setMarginStart(this.dp(8));
      bar.addView(liveSw, lslp);
      return new UsageBar(bar, refresh, liveSw);
   }

   private void renderUsagePanel(AppDatabase.GmRoom room, LinearLayout list) {

      try { GmUsagePanel.this.db.reconcileGmMemberUsage(GmUsagePanel.this.host.currentRoomId()); }
      catch (Exception ignored) { }
      list.removeAllViews();
      List<AppDatabase.GmMember> members = GmUsagePanel.this.db.listGmMembers(GmUsagePanel.this.host.currentRoomId());
      if (members.isEmpty()) {
         TextView empty = new TextView(GmUsagePanel.this.activity);
         empty.setText("这个群还没有成员。");
         empty.setTextColor(GmUsagePanel.this.col(color.muted));
         empty.setTextSize(12.0F);
         list.addView(empty);
         return;
      }

      LinkedHashMap<String, long[]> byModel = new LinkedHashMap<>();
      long totalTokens = 0L;
      int totalMsgs = 0;
      for (AppDatabase.GmMember m : members) {

         if (m.usedMsgs <= 0 && m.usedTokens <= 0) continue;
         String mdl = (m.model == null || m.model.trim().isEmpty()) ? "(未设模型)" : m.model.trim();
         long[] agg = byModel.get(mdl);
         if (agg == null) { agg = new long[]{0L, 0L, 0L}; byModel.put(mdl, agg); }
         agg[0] += m.usedTokens;
         agg[1] += m.usedMsgs;
         agg[2] += 1;
         totalTokens += m.usedTokens;
         totalMsgs += m.usedMsgs;
      }

      addUsageSummary(list, byModel, totalTokens, totalMsgs);

      addUsageModelCards(list, byModel, totalTokens);

      addUsageRoleDetails(list, room, members);

      TextView foot = new TextView(GmUsagePanel.this.activity);

      foot.setVisibility(View.GONE);
      foot.setTextColor(GmUsagePanel.this.col(color.text2));
      foot.setTextSize(11.0F);
      foot.setPadding(0, GmUsagePanel.this.dp(14), 0, 0);
      list.addView(foot);
   }

   private void addUsageSummary(LinearLayout list, LinkedHashMap<String, long[]> byModel, long totalTokens, int totalMsgs) {
      LinearLayout sumCard = new LinearLayout(GmUsagePanel.this.activity);
      sumCard.setOrientation(1);
      GradientDrawable sbg = new GradientDrawable();
      sbg.setColor(0x1A2F6BE6);
      sbg.setCornerRadius((float) GmUsagePanel.this.dp(14));
      sbg.setStroke(GmUsagePanel.this.dp(1), GmUsagePanel.this.col(color.accent));
      sumCard.setBackground(sbg);
      sumCard.setPadding(GmUsagePanel.this.dp(14), GmUsagePanel.this.dp(12),
              GmUsagePanel.this.dp(14), GmUsagePanel.this.dp(12));
      TextView st = new TextView(GmUsagePanel.this.activity);
      st.setText("本群累计消耗 " + GmUsagePanel.this.fmtTokens(totalTokens)
              + " · 发言 " + totalMsgs + " 次 · 涉及 " + byModel.size() + " 个模型");
      st.setTextColor(GmUsagePanel.this.col(color.text));
      st.setTextSize(14.0F);
      st.setTypeface((Typeface) null, 1);
      sumCard.addView(st);

      try {
         long poolTok = GmUsagePanel.this.db.sumGmPublicTokens(GmUsagePanel.this.host.currentRoomId());
         TextView pool = new TextView(GmUsagePanel.this.activity);
         pool.setText("\ud83d\udcda 共享讨论 " + GmUsagePanel.this.fmtTokens(poolTok)
                 );
         pool.setTextColor(GmUsagePanel.this.col(color.text2));
         pool.setTextSize(11.5F);
         pool.setPadding(0, GmUsagePanel.this.dp(6), 0, 0);
         pool.setLineSpacing((float) GmUsagePanel.this.dp(2), 1.05F);
         sumCard.addView(pool);
      } catch (Exception ignored) { }
      TextView ctxHint = new TextView(GmUsagePanel.this.activity);

      ctxHint.setVisibility(View.GONE);
      ctxHint.setTextColor(GmUsagePanel.this.col(color.muted));
      ctxHint.setTextSize(11.0F);
      ctxHint.setPadding(0, GmUsagePanel.this.dp(4), 0, 0);
      sumCard.addView(ctxHint);
      LinearLayout.LayoutParams sclp = new LinearLayout.LayoutParams(-1, -2);
      sclp.setMargins(0, 0, 0, GmUsagePanel.this.dp(10));
      list.addView(sumCard, sclp);
   }

   private void addUsageModelCards(LinearLayout list, LinkedHashMap<String, long[]> byModel, long totalTokens) {
      List<Map.Entry<String, long[]>> sorted = new ArrayList<>(byModel.entrySet());
      Collections.sort(sorted, (a, b) -> Long.compare(b.getValue()[0], a.getValue()[0]));
      for (Map.Entry<String, long[]> e : sorted) {
         long[] v = e.getValue();
         LinearLayout card = new LinearLayout(GmUsagePanel.this.activity);
         card.setOrientation(1);
         GradientDrawable cbg = new GradientDrawable();
         cbg.setColor(GmUsagePanel.this.col(color.surface));
         cbg.setCornerRadius((float) GmUsagePanel.this.dp(12));
         cbg.setStroke(GmUsagePanel.this.dp(1), GmUsagePanel.this.col(color.border));
         card.setBackground(cbg);
         card.setPadding(GmUsagePanel.this.dp(12), GmUsagePanel.this.dp(10),
                 GmUsagePanel.this.dp(12), GmUsagePanel.this.dp(10));
         TextView mt = new TextView(GmUsagePanel.this.activity);
         mt.setText("\ud83e\udd16 " + e.getKey());
         mt.setTextColor(GmUsagePanel.this.col(color.text));
         mt.setTextSize(13.0F);
         mt.setTypeface((Typeface) null, 1);
         card.addView(mt);
         TextView ms = new TextView(GmUsagePanel.this.activity);
         ms.setText("消耗 " + GmUsagePanel.this.fmtTokens(v[0]) + "  ·  发言 " + v[1] + " 次  ·  "
                 + v[2] + " 个角色在用   ·  占本群 "
                 + (totalTokens > 0 ? (v[0] * 100 / totalTokens) : 0) + "%");
         ms.setTextColor(GmUsagePanel.this.col(color.text2));
         ms.setTextSize(11.5F);
         ms.setPadding(0, GmUsagePanel.this.dp(4), 0, 0);
         card.addView(ms);
         LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
         clp.setMargins(0, GmUsagePanel.this.dp(8), 0, 0);
         list.addView(card, clp);
      }
   }

   private void addUsageRoleDetails(LinearLayout list, AppDatabase.GmRoom room, List<AppDatabase.GmMember> members) {
      if (!members.isEmpty()) {

         final HashMap<Long, Long> toolTokOf =
                 GmUsagePanel.this.db.mapGmMemberToolTokens(GmUsagePanel.this.host.currentRoomId());

         final long sharedCtxTok =
                 GmUsagePanel.this.db.sumGmPublicTokens(GmUsagePanel.this.host.currentRoomId());
         final long ctxLimit = room.contextLimit <= 0 ? 1000000L : room.contextLimit;
         final LinearLayout roleBox = new LinearLayout(GmUsagePanel.this.activity);
         roleBox.setOrientation(1);
         roleBox.setVisibility(8);
         final TextView roleHead = new TextView(GmUsagePanel.this.activity);
         roleHead.setText("👥 各角色明细  ▾");
         roleHead.setTextColor(GmUsagePanel.this.col(color.accent));
         roleHead.setTextSize(12.0F);
         roleHead.setTypeface((Typeface) null, 1);
         roleHead.setPadding(0, GmUsagePanel.this.dp(14), 0, GmUsagePanel.this.dp(6));
         roleHead.setOnClickListener((vv) -> {
            boolean show = roleBox.getVisibility() != 0;
            if (show && roleBox.getChildCount() == 0) {
               List<AppDatabase.GmMember> ms = GmUsagePanel.this.db.listGmMembers(GmUsagePanel.this.host.currentRoomId());

               Collections.sort(ms, (a, b) -> Long.compare(b.usedTokens, a.usedTokens));
               fillUsageRoleCards(roleBox, ms, sharedCtxTok, ctxLimit, toolTokOf);
            }
            roleBox.setVisibility(show ? 0 : 8);
            roleHead.setText("👥 各角色明细  " + (show ? "▴" : "▾"));
         });
         list.addView(roleHead);
         list.addView(roleBox);
      }
   }

   private void fillUsageRoleCards(LinearLayout roleBox, List<AppDatabase.GmMember> ms, long sharedCtxTok, long ctxLimit, HashMap<Long, Long> toolTokOf) {
         for (AppDatabase.GmMember m : ms) {
         addUsageRoleCard(roleBox, m, sharedCtxTok, ctxLimit, toolTokOf);
         }
   }

   private void addUsageRoleCard(LinearLayout roleBox, AppDatabase.GmMember m, long sharedCtxTok, long ctxLimit, HashMap<Long, Long> toolTokOf) {
      LinearLayout rCard = buildRoleCard();
      String mdl = addRoleCardHead(rCard, m);
      RoleTokens tok = computeRoleTokens(m, sharedCtxTok, ctxLimit, toolTokOf);
      addRoleContextLine(rCard, tok, ctxLimit);
      addRoleSubLine(rCard, tok, sharedCtxTok);
      addRoleBar(rCard, tok);
      addRoleFoot(rCard, m, mdl);
            LinearLayout.LayoutParams rclp = new LinearLayout.LayoutParams(-1, -2);
            rclp.setMargins(0, 0, 0, GmUsagePanel.this.dp(8));
            roleBox.addView(rCard, rclp);
   }

   private LinearLayout buildRoleCard() {
            LinearLayout rCard = new LinearLayout(GmUsagePanel.this.activity);
            rCard.setOrientation(1);
            GradientDrawable rbg = new GradientDrawable();
            rbg.setColor(GmUsagePanel.this.col(color.surface));
            rbg.setCornerRadius((float) GmUsagePanel.this.dp(12));
            rbg.setStroke(GmUsagePanel.this.dp(1), GmUsagePanel.this.col(color.border));
            rCard.setBackground(rbg);
            rCard.setPadding(GmUsagePanel.this.dp(12), GmUsagePanel.this.dp(10),
                    GmUsagePanel.this.dp(12), GmUsagePanel.this.dp(10));
      return rCard;
   }

   private String addRoleCardHead(LinearLayout rCard, AppDatabase.GmMember m) {
            String mdl = (m.model == null || m.model.trim().isEmpty()) ? "(未设)" : m.model.trim();
            TextView rn = new TextView(GmUsagePanel.this.activity);
            rn.setText((m.avatar == null ? "" : m.avatar) + " " + m.name + (m.active ? "" : "（待命）"));
            rn.setTextColor(GmUsagePanel.this.col(color.text));
            rn.setTextSize(13.5F);
            rn.setTypeface((Typeface) null, 1);
            rCard.addView(rn);
      return mdl;
   }

   private RoleTokens computeRoleTokens(AppDatabase.GmMember m, long sharedCtxTok, long ctxLimit, HashMap<Long, Long> toolTokOf) {
      long personaTok = AiClient.estimateTokensText(m.prompt);
      long toolTok = toolTokOf.get(m.id) == null ? 0L : toolTokOf.get(m.id);
      long memTok = 0L;
      boolean memDrop = false;
      try {
         AppDatabase.GmAgentMemory mm = GmUsagePanel.this.db.getGmAgentMemory(
                 GmUsagePanel.this.host.currentRoomId(), m.id);
         if (mm != null) {
            memTok = AiClient.estimateTokensText(mm.content);
            memDrop = mm.dropRaw;
         }
      } catch (Exception ignored) { }
      long ownTok = personaTok + toolTok + memTok;
      long realtime = sharedCtxTok + ownTok;
      int pct = (int) Math.min(100L, realtime * 100L / Math.max(1L, ctxLimit));
      return new RoleTokens(personaTok, toolTok, memTok, memDrop, ownTok, realtime, pct);
   }

   private void addRoleContextLine(LinearLayout rCard, RoleTokens tok, long ctxLimit) {
      long realtime = tok.realtime;
      int pct = tok.pct;
      TextView rctx = new TextView(GmUsagePanel.this.activity);
      int cCtx = pct >= 80 ? 0xFFD32F2F : (pct >= 50 ? 0xFFE07B00 : GmUsagePanel.this.col(color.accent));
      rctx.setText("\ud83d\udcca 实时上下文占用 " + GmUsagePanel.this.fmtTokens(realtime)
              + "　/　上限 " + GmUsagePanel.this.fmtTokens(ctxLimit)
              + "（" + pct + "%）");
      rctx.setTextColor(cCtx);
      rctx.setTextSize(13.5F);
      rctx.setTypeface((Typeface) null, 1);
      rctx.setPadding(0, GmUsagePanel.this.dp(6), 0, 0);
      rCard.addView(rctx);
   }

   private void addRoleSubLine(LinearLayout rCard, RoleTokens tok, long sharedCtxTok) {
      long ownTok = tok.ownTok;
      long personaTok = tok.personaTok;
      long toolTok = tok.toolTok;
      long memTok = tok.memTok;
      boolean memDrop = tok.memDrop;
      TextView rsub = new TextView(GmUsagePanel.this.activity);

      StringBuilder rsubSb = new StringBuilder();
      rsubSb.append("　├ 共享讨论 ").append(GmUsagePanel.this.fmtTokens(sharedCtxTok))
            .append("（各角色相同）\n")
            .append("　└ 它自己 ").append(GmUsagePanel.this.fmtTokens(ownTok))
            .append("（基础提示词 ").append(GmUsagePanel.this.fmtTokens(personaTok))
            .append(" + 资料 ").append(GmUsagePanel.this.fmtTokens(toolTok + memTok))
            .append("，其中原文 ").append(GmUsagePanel.this.fmtTokens(toolTok))
            .append(" + 结论 ").append(GmUsagePanel.this.fmtTokens(memTok))
            .append("；资料额度共 ").append(AiClient.TOOLS_DETAIL_TOKEN_CAP / 10000)
            .append(" 万）");
      if (memDrop) {

         rsubSb.append("\n　　（该角色已把原始资料压成结论，原文不再注入）");
      }
      rsub.setText(rsubSb.toString());
      rsub.setTextColor(GmUsagePanel.this.col(color.text2));
      rsub.setTextSize(11.5F);
      rsub.setPadding(0, GmUsagePanel.this.dp(3), 0, 0);
      rsub.setLineSpacing((float) GmUsagePanel.this.dp(2), 1.05F);
      rCard.addView(rsub);
   }

   private void addRoleBar(LinearLayout rCard, RoleTokens tok) {
      int pct = tok.pct;
            ProgressBar pb = new ProgressBar(
                    GmUsagePanel.this.activity, null, android.R.attr.progressBarStyleHorizontal);
            pb.setMax(100);
            pb.setProgress(pct);
            LinearLayout.LayoutParams pblp = new LinearLayout.LayoutParams(-1, GmUsagePanel.this.dp(6));
            pblp.setMargins(0, GmUsagePanel.this.dp(6), 0, 0);
            rCard.addView(pb, pblp);
   }

   private void addRoleFoot(LinearLayout rCard, AppDatabase.GmMember m, String mdl) {
            LinearLayout row1 = GmUsagePanel.this.statRow(
                    "token 消耗用量", GmUsagePanel.this.fmtTokens(m.usedTokens),
                    "（累计 · 发言 " + m.usedMsgs + " 次）");
            rCard.addView(row1);

            TextView rmdl = new TextView(GmUsagePanel.this.activity);
            rmdl.setText("\ud83e\udd16 " + mdl);
            rmdl.setTextColor(GmUsagePanel.this.col(color.text2));
            rmdl.setTextSize(11.5F);
            rmdl.setPadding(0, GmUsagePanel.this.dp(6), 0, 0);
            rCard.addView(rmdl);
   }

   private static final class RoleTokens {
      final long personaTok;
      final long toolTok;
      final long memTok;
      final boolean memDrop;
      final long ownTok;
      final long realtime;
      final int pct;

      RoleTokens(long personaTok, long toolTok, long memTok, boolean memDrop, long ownTok, long realtime, int pct) {
         this.personaTok = personaTok;
         this.toolTok = toolTok;
         this.memTok = memTok;
         this.memDrop = memDrop;
         this.ownTok = ownTok;
         this.realtime = realtime;
         this.pct = pct;
      }
   }


   private static final class UsageBar {
      final LinearLayout bar;
      final Button refresh;
      final Switch liveSw;

      UsageBar(LinearLayout bar, Button refresh, Switch liveSw) {
         this.bar = bar;
         this.refresh = refresh;
         this.liveSw = liveSw;
      }
   }

   private LinearLayout statRow(String label, String value, String note) {
      LinearLayout row = new LinearLayout(this.activity);
      row.setOrientation(0);
      row.setGravity(16);
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(this.col(color.surfaceInput));
      bg.setCornerRadius((float) this.dp(8));
      bg.setStroke(this.dp(1), this.col(color.border));
      row.setBackground(bg);
      row.setPadding(this.dp(10), this.dp(7), this.dp(10), this.dp(7));

      TextView lb = new TextView(this.activity);
      lb.setText(label);

      lb.setTextColor(this.col(color.text));
      lb.setTextSize(12.0F);
      row.addView(lb);

      if (value != null && !value.isEmpty()) {
         TextView vl = new TextView(this.activity);
         vl.setText(value);
         vl.setTextColor(this.col(color.accent));
         vl.setTextSize(13.5F);
         vl.setTypeface((Typeface) null, 1);
         LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(-2, -2);
         vlp.setMarginStart(this.dp(8));
         row.addView(vl, vlp);
      }

      if (note != null && !note.isEmpty()) {
         TextView nt = new TextView(this.activity);
         nt.setText(note);
         nt.setTextColor(this.col(color.text2));
         nt.setTextSize(11.0F);
         LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-2, -2);
         nlp.setMarginStart(this.dp(6));
         row.addView(nt, nlp);
      }

      LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
      rlp.setMargins(0, this.dp(6), 0, 0);
      row.setLayoutParams(rlp);
      return row;
   }
}
