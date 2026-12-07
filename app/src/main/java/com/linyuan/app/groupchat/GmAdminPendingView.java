package com.linyuan.app.groupchat;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R.color;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.ui.NestedLimitScrollView;

import java.util.List;

/** 管理页顶部的待批提案区：排序、滚动容器与逐条批准/驳回。 */
final class GmAdminPendingView {

   private final GmAdminPagePanel p;

   GmAdminPendingView(GmAdminPagePanel p) {
      this.p = p;
   }

   LinearLayout build(List<AppDatabase.GmAdminProposal> pend, long roomId) {
      java.util.Collections.sort(pend, (a, b) -> {
         int pa = GroupChatRules.kindPriority(a.kind);
         int pb = GroupChatRules.kindPriority(b.kind);
         if (pa != pb) {
            return pa - pb;
         }
         return Long.compare(a.id, b.id);
      });
      PendingShell shell = buildPendingShell(pend);
      LinearLayout pendBox = shell.box;
      NestedLimitScrollView pendScroll = shell.scroll;
      LinearLayout pendList = shell.list;
      int seq = 0;
      for (AppDatabase.GmAdminProposal proposal : pend) {
         ++seq;
         TextView pd = new TextView(p.activity());
         pd.setText(GmAdminPageText.pendingEntry(seq, GroupChatRules.kindNameOf(proposal.kind), proposal.summary,
                 GmText.describeProposal(proposal)));
         pd.setTextColor(p.col(color.text2));
         pd.setTextSize(11.0F);
         pd.setLineSpacing((float) p.dp(2), 1.0F);
         pd.setPadding(0, p.dp(8), 0, 0);
         pendList.addView(pd);
         LinearLayout prow = buildProposalActions(proposal);
         pendList.addView(prow);
      }
      LinearLayout.LayoutParams pslp = new LinearLayout.LayoutParams(-1, -2);
      pslp.setMargins(0, p.dp(2), 0, 0);
      pendBox.addView(pendScroll, pslp);
      LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, -2);
      plp.setMargins(p.dp(14), p.dp(4), p.dp(14), p.dp(6));
      pendBox.setLayoutParams(plp);
      return pendBox;
   }

   private PendingShell buildPendingShell(List<AppDatabase.GmAdminProposal> pend) {
      LinearLayout pendBox = new LinearLayout(p.activity());
      pendBox.setOrientation(LinearLayout.VERTICAL);
      GradientDrawable pbg = new GradientDrawable();
      pbg.setColor(0x1AC93B3B);
      pbg.setCornerRadius((float) p.dp(14));
      pbg.setStroke(p.dp(1), p.col(color.danger));
      pendBox.setBackground(pbg);
      pendBox.setPadding(p.dp(14), p.dp(10), p.dp(14), p.dp(10));

      NestedLimitScrollView pendScroll = new NestedLimitScrollView(p.activity());
      pendScroll.setMaxHeightPx((int) ((float) p.activity().getResources()
              .getDisplayMetrics().heightPixels * 0.42F));
      TextView pt = new TextView(p.activity());
      pt.setText(GmAdminPageText.pendingBanner(pend.size()));
      pt.setTextColor(p.col(color.danger));
      pt.setTextSize(13.0F);
      pt.setTypeface(null, Typeface.BOLD);
      pt.setLineSpacing((float) p.dp(3), 1.0F);
      pendBox.addView(pt);

      if (pend.size() > 1) {
         Button all = p.primaryButton(GmAdminPageText.applyAllButton(pend.size()), p.col(color.onAccent));
         all.setTextSize(12.0F);
         LinearLayout.LayoutParams allp = new LinearLayout.LayoutParams(-1, -2);
         allp.setMargins(0, p.dp(8), 0, 0);
         all.setOnClickListener((v) -> p.host().confirmApplyAllProposals(pend));
         pendBox.addView(all, allp);
      }

      LinearLayout pendList = new LinearLayout(p.activity());
      pendList.setOrientation(LinearLayout.VERTICAL);
      pendScroll.addView(pendList, new LinearLayout.LayoutParams(-1, -2));
      return new PendingShell(pendBox, pendScroll, pendList);
   }

   private LinearLayout buildProposalActions(AppDatabase.GmAdminProposal proposal) {
      LinearLayout prow = new LinearLayout(p.activity());
      prow.setGravity(android.view.Gravity.END);
      LinearLayout.LayoutParams prlp = new LinearLayout.LayoutParams(-1, -2);
      prlp.setMargins(0, p.dp(6), 0, 0);
      prow.setLayoutParams(prlp);
      Button reject = p.ghostButton(GmAdminPageText.rejectButton());
      reject.setTextColor(p.col(color.muted));
      reject.setOnClickListener((v) -> {
         p.db().setGmAdminProposalStatus(proposal.id, "rejected");
         p.showAdminPage();
         p.host().refreshAdminButtonBadge();
      });
      prow.addView(reject, new LinearLayout.LayoutParams(p.dp(70), p.dp(32)));
      Button allow = p.primaryButton(GmAdminPageText.allowButton(), p.col(color.onAccent));
      LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(p.dp(80), p.dp(32));
      alp.setMarginStart(p.dp(8));
      allow.setOnClickListener((v) -> {
         String err = p.applyAdminProposal(proposal);
         if (err == null) {
            p.db().setGmAdminProposalStatus(proposal.id, "applied");
            p.showToast(GmAdminPageText.appliedToast());
         } else {
            p.showToast(GmAdminPageText.applyFailedToast(err));
         }
         p.showAdminPage();
         p.host().refreshAdminButtonBadge();
      });
      prow.addView(allow, alp);
      return prow;
   }

   private static final class PendingShell {
      final LinearLayout box;
      final NestedLimitScrollView scroll;
      final LinearLayout list;

      PendingShell(LinearLayout box, NestedLimitScrollView scroll, LinearLayout list) {
         this.box = box;
         this.scroll = scroll;
         this.list = list;
      }
   }
}