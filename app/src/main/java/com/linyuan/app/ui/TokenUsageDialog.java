package com.linyuan.app.ui;

import android.app.Activity;
import android.app.Dialog;
import android.widget.LinearLayout;

import com.linyuan.app.core.StyledDialog;
import com.linyuan.app.core.TokenUsagePlan;
import com.linyuan.app.core.TokenUsageProbe;

/**
 * 上下文用量弹窗（原 MainActivity.showTokenUsageDialog 的内容）。
 *
 * <p>先出卡片再填数（用户 2026-10-16）：实测要读提示词/工具/历史，不能让用户对着空窗口等。
 * 不走 StyledDialog.card()：那张卡是硬编码白底、不跟随主题，而本面板要跟随主题（用户 2026-10-15 定）。
 */
public final class TokenUsageDialog {

   private TokenUsageDialog() { }

   public interface Host extends TokenUsageProbe.Source {
      Activity activity();
      boolean darkTheme();
      long conversationId();
      int selfStoreBudgetTokens();
      int contextLimit();
      int reportedTokens();
      void background(Runnable task);
      void ui(Runnable task);
      boolean alive();
   }

   public static void show(Host h) {
      final Activity act = h.activity();
      final LinearLayout holder = new LinearLayout(act);
      holder.setOrientation(LinearLayout.VERTICAL);
      TokenUsagePanel.Data loading = new TokenUsagePanel.Data();
      loading.loading = true;
      holder.addView(TokenUsagePanel.build(act, loading, 0, h.darkTheme()));
      // 高度用 showFixedHeight（0.78 屏高）——用户已验收的尺寸，别改小。
      final Dialog dlg = StyledDialog.showFixedHeight(act, holder, 0.92f, 0.78f);
      dlg.setCanceledOnTouchOutside(true);

      final long probeStart = android.os.SystemClock.uptimeMillis();
      h.background(() -> {
         final TokenUsageProbe.Result probe;
         try {
            probe = TokenUsageProbe.measure(h, h.conversationId(), h.selfStoreBudgetTokens());
         } catch (Exception e) {
            return;
         }
         final TokenUsagePlan.Input in = new TokenUsagePlan.Input();
         in.sysTokens = probe.sysTokens;
         in.awarenessTokens = probe.awarenessTokens;
         in.toolsTokens = probe.toolsTokens;
         in.historyTokens = probe.historyTokens;
         in.userTokens = probe.userTokens;
         in.longTermBlock = probe.longTermBlock;
         in.selfBlock = probe.selfBlock;
         in.contextLimit = h.contextLimit();
         in.keywordOnlyKnowledge = probe.keywordOnlyKnowledge;
         final TokenUsagePlan.Result plan = TokenUsagePlan.build(in);
         final int reported = h.reportedTokens();
         android.util.Log.i("VC_USAGE", com.linyuan.app.core.TokenUsagePlanText.measuredDuration(
                 android.os.SystemClock.uptimeMillis() - probeStart));
         h.ui(() -> {
            if (!h.alive()) return;
            TokenUsagePanel.Data d = new TokenUsagePanel.Data();
            d.total = plan.total;
            d.limit = plan.limit;
            d.remaining = plan.remaining;
            d.reported = reported;
            // 分段条/图例只放主项；明细行按"谁占得多"排序后带子项
            for (TokenUsagePlan.Row row : plan.stack) {
               d.stack.add(new TokenUsagePanel.Item(row.name, row.tokens, row.role, row.sub));
            }
            for (TokenUsagePlan.Row row : plan.rows) {
               d.rows.add(new TokenUsagePanel.Item(row.name, row.tokens, row.role, row.sub, row.note));
            }
            holder.removeAllViews();
            // maxHeightPx=0：面板撑满对话框的固定高度（内容放得下就整屏显示）
            holder.addView(TokenUsagePanel.build(act, d, 0, h.darkTheme()));
         });
      });
   }
}