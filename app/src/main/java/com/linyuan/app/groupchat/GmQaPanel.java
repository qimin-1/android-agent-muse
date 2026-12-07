package com.linyuan.app.groupchat;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.linyuan.app.R.color;
import com.linyuan.app.R.drawable;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.ui.MaxHeightScrollView;

import java.util.List;

/** 基础信息弹窗；问答档案与跨群引用分别由 GmQaArchivePanel / GmCitationPanel 负责。 */
final class GmQaPanel {

   interface Host {
      void setCurrentPage(int page);
      int currentPage();
      void showRoomList();
   }

   private final Host h;
   private final Activity activity;
   private final AppDatabase db;
   private final GmUiKit kit;
   private final GmQaArchivePanel archive;
   private final GmCitationPanel citation;

   GmQaPanel(Host h, Activity activity, AppDatabase db, GmUiKit kit) {
      this.h = h;
      this.activity = activity;
      this.db = db;
      this.kit = kit;
      this.archive = new GmQaArchivePanel(activity, db, kit);
      this.citation = new GmCitationPanel(h, activity, db, kit);
   }

   private int dp(int v) { return kit.dp(v); }
   private int col(int res) { return kit.col(res); }
   private void showToast(String s) { kit.showToast(s); }
   private Button ghostButton(String t) { return kit.ghostButton(t); }
   private void confirmDanger(String title, String msg, Runnable ok) { kit.confirmDanger(title, msg, ok); }
   private boolean isBlankSafe(String s) { return s == null || s.trim().isEmpty(); }

   void showBasicInfoManager() {
      final Dialog dlg = new Dialog(this.activity);
      LinearLayout box = buildBasicInfoManagerBox();
      addBasicInfoManagerHead(box);
      addBasicInfoManagerSub(box);
      LinearLayout list = buildBasicInfoManagerList(box);
      final Runnable[] rebuild = new Runnable[1];
      rebuild[0] = () -> {
         list.removeAllViews();
         List<AppDatabase.GmBasicInfo> all = this.db.listGmBasicInfo();
         if (all.isEmpty()) {
            addBasicInfoEmptyState(list);
         }
         for (AppDatabase.GmBasicInfo b : all) {
            list.addView(this.buildBasicInfoCard(b, dlg, rebuild[0]));
         }
      };
      rebuild[0].run();
      addBasicInfoManagerButtons(box, dlg, rebuild);
      dlg.setContentView(box);
      applyBasicInfoManagerWindow(dlg);
      dlg.show();
   }

   private LinearLayout buildBasicInfoManagerBox() {
      LinearLayout box = new LinearLayout(this.activity);
      box.setOrientation(1);
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(this.col(color.surface));
      bg.setCornerRadius((float) this.dp(20));
      bg.setStroke(this.dp(1), this.col(color.border));
      box.setBackground(bg);
      box.setPadding(this.dp(18), this.dp(16), this.dp(18), this.dp(14));
      return box;
   }
   private void addBasicInfoManagerHead(LinearLayout box) {
      LinearLayout head = new LinearLayout(this.activity);
      head.setOrientation(0);
      head.setGravity(16);
      TextView h = new TextView(this.activity);
      h.setText(GmQaText.title());
      h.setTextColor(this.col(color.text));
      h.setTextSize(16.0F);
      h.setTypeface((Typeface) null, 1);
      head.addView(h, new LinearLayout.LayoutParams(0, -2, 1.0F));
      box.addView(head);
   }
   private void addBasicInfoManagerSub(LinearLayout box) {
      TextView sub = new TextView(this.activity);
      sub.setVisibility(android.view.View.GONE);
      sub.setTextColor(this.col(color.muted));
      sub.setTextSize(11.5F);
      sub.setLineSpacing((float) this.dp(3), 1.0F);
      LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
      slp.setMargins(0, this.dp(6), 0, 0);
      box.addView(sub, slp);
   }
   private LinearLayout buildBasicInfoManagerList(LinearLayout box) {
      ScrollView sv = new ScrollView(this.activity);
      LinearLayout list = new LinearLayout(this.activity);
      list.setOrientation(1);
      sv.addView(list);
      LinearLayout.LayoutParams svlp = new LinearLayout.LayoutParams(-1, 0, 1.0F);
      svlp.setMargins(0, this.dp(12), 0, 0);
      box.addView(sv, svlp);
      return list;
   }
   private void addBasicInfoEmptyState(LinearLayout list) {
      TextView empty = new TextView(this.activity);
      empty.setText(GmQaText.emptyBasic());
      empty.setTextColor(this.col(color.muted));
      empty.setTextSize(12.5F);
      empty.setLineSpacing((float) this.dp(4), 1.0F);
      empty.setPadding(this.dp(2), this.dp(10), this.dp(2), this.dp(10));
      list.addView(empty);
   }
   private void addBasicInfoManagerButtons(LinearLayout box, Dialog dlg, Runnable[] rebuild) {
      LinearLayout btnRow = new LinearLayout(this.activity);
      btnRow.setOrientation(0);
      int infoCount = 0;
      try { infoCount = this.db.countGmQaArchive(); } catch (Exception ignored) { }
      Button add = this.rowActionButton(GmQaText.addButton(), true, (v) -> this.showBasicInfoEditor(null, rebuild[0]));
      Button qa = this.rowActionButton(GmQaText.qaButton(infoCount), false,
              (v) -> this.showQaArchiveDialog());
      Button close = this.rowActionButton(GmShellText.closeLabel(), false, (v) -> dlg.dismiss());
      btnRow.addView(add, new LinearLayout.LayoutParams(0, -2, 1.0F));
      LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(0, -2, 1.0F);
      qlp.setMarginStart(this.dp(8));
      btnRow.addView(qa, qlp);
      LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, -2, 1.0F);
      clp.setMarginStart(this.dp(8));
      btnRow.addView(close, clp);
      LinearLayout.LayoutParams brlp = new LinearLayout.LayoutParams(-1, -2);
      brlp.setMargins(0, this.dp(12), 0, 0);
      box.addView(btnRow, brlp);
   }
   private void applyBasicInfoManagerWindow(Dialog dlg) {
      if (dlg.getWindow() != null) {
         dlg.getWindow().setBackgroundDrawable(new ColorDrawable(0));
         WindowManager.LayoutParams lp = dlg.getWindow().getAttributes();
         lp.width = (int) ((float) this.activity.getResources().getDisplayMetrics().widthPixels * 0.9F);
         lp.height = (int) ((float) this.activity.getResources().getDisplayMetrics().heightPixels * 0.78F);
         dlg.getWindow().setAttributes(lp);
      }
   }

   private Button rowActionButton(String text, boolean primary, View.OnClickListener onClick) {
      Button b = new Button(this.activity);
      b.setText(text);
      b.setTextColor(this.col(primary ? color.onAccent : color.accent));
      b.setTextSize(13.0F);
      b.setAllCaps(false);
      b.setBackgroundResource(primary ? drawable.btn_primary : drawable.btn_secondary);
      b.setMinHeight(0);
      b.setMinimumHeight(0);
      b.setMinWidth(0);
      b.setMinimumWidth(0);
      b.setPadding(this.dp(8), this.dp(8), this.dp(8), this.dp(8));
      b.setSingleLine(true);
      b.setEllipsize(android.text.TextUtils.TruncateAt.END);
      if (onClick != null) b.setOnClickListener(onClick);
      return b;
   }

   private View buildBasicInfoCard(AppDatabase.GmBasicInfo b, Dialog parent, Runnable onChanged) {
      LinearLayout card = new LinearLayout(this.activity);
      card.setOrientation(1);
      GradientDrawable cbg = new GradientDrawable();
      cbg.setColor(this.col(color.surfaceInput));
      cbg.setCornerRadius((float) this.dp(12));
      cbg.setStroke(this.dp(1), this.col(color.border));
      card.setBackground(cbg);
      card.setPadding(this.dp(13), this.dp(11), this.dp(13), this.dp(11));
      LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
      clp.setMargins(0, 0, 0, this.dp(9));
      card.setLayoutParams(clp);

      String content = b.content == null ? "" : b.content.trim();
      if (content.isEmpty()) content = b.title == null ? "" : b.title.trim();
      TextView body = new TextView(this.activity);
      body.setText(content);
      body.setTextColor(this.col(color.text));
      body.setTextSize(13.0F);
      body.setLineSpacing((float) this.dp(3), 1.0F);
      card.addView(body);

      LinearLayout footRow = new LinearLayout(this.activity);
      footRow.setOrientation(0);
      footRow.setGravity(16);
      TextView del = new TextView(this.activity);
      del.setText(GmShellText.deleteLabel());
      del.setTextColor(this.col(color.danger));
      del.setTextSize(11.5F);
      del.setPadding(this.dp(8), this.dp(2), this.dp(2), this.dp(2));

      del.setOnClickListener((v) -> {

         String pv = b.content == null ? "" : b.content.trim().replace("\n", " ");
         if (this.isBlankSafe(pv)) pv = b.title == null ? "" : b.title.trim();
         if (pv.length() > 80) pv = pv.substring(0, 80) + GmQaText.ellipsis();
         this.confirmDanger(GmQaText.deleteBasicTitle(),
                 GmQaText.deleteBasicMessage(pv),
                 () -> {
                    this.db.deleteGmBasicInfo(b.id);
                    if (onChanged != null) onChanged.run();
                 });
      });
      footRow.addView(new android.view.View(this.activity), new LinearLayout.LayoutParams(0, -2, 1.0F));
      footRow.addView(del);
      LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(-1, -2);
      flp.setMargins(0, this.dp(8), 0, 0);
      card.addView(footRow, flp);

      card.setOnClickListener((v) -> this.showBasicInfoEditor(b, onChanged));
      return card;
   }

   private void showBasicInfoEditor(AppDatabase.GmBasicInfo editing, Runnable onSaved) {
      final Dialog dlg = new Dialog(this.activity);
      dlg.setContentView(this.buildBasicInfoBox(dlg, editing, onSaved));
      this.sizeBasicInfoDialog(dlg);
      dlg.show();
   }

   /** 弹窗主体：底板 + 标题 + 多行输入 + 保存/取消。 */
   private LinearLayout buildBasicInfoBox(final Dialog dlg, AppDatabase.GmBasicInfo editing, Runnable onSaved) {
      LinearLayout box = new LinearLayout(this.activity);
      box.setOrientation(1);
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(this.col(color.surface));
      bg.setCornerRadius((float) this.dp(20));
      bg.setStroke(this.dp(1), this.col(color.border));
      box.setBackground(bg);
      box.setPadding(this.dp(18), this.dp(16), this.dp(18), this.dp(14));

      box.addView(this.buildBasicInfoHeader(editing));

      final EditText eBody = this.buildBasicInfoInput(editing);
      MaxHeightScrollView bodyWrap = new MaxHeightScrollView(this.activity);
      bodyWrap.setMaxHeightPx((int) ((float) this.activity.getResources()
              .getDisplayMetrics().heightPixels * 0.55F));
      bodyWrap.addView(eBody, new android.widget.FrameLayout.LayoutParams(-1, -2));
      LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(-1, -2);
      elp.setMargins(0, this.dp(10), 0, 0);
      box.addView(bodyWrap, elp);

      LinearLayout btnRow = new LinearLayout(this.activity);
      btnRow.setOrientation(0);
      Button save = this.rowActionButton(editing == null ? GmShellText.saveLabel() : GmQaText.saveEdits(), true, null);
      save.setOnClickListener((v) -> this.saveBasicInfo(dlg, eBody, editing, onSaved));
      Button cancel = this.rowActionButton(GmShellText.cancelLabel(), false, (v) -> dlg.dismiss());
      btnRow.addView(save, new LinearLayout.LayoutParams(0, -2, 1.0F));
      LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, -2, 1.0F);
      clp.setMarginStart(this.dp(8));
      btnRow.addView(cancel, clp);
      LinearLayout.LayoutParams brlp = new LinearLayout.LayoutParams(-1, -2);
      brlp.setMargins(0, this.dp(14), 0, 0);
      box.addView(btnRow, brlp);
      return box;
   }

   /** 标题行：按「添加 / 编辑」切换文案。 */
   private TextView buildBasicInfoHeader(AppDatabase.GmBasicInfo editing) {
      TextView h = new TextView(this.activity);
      h.setText(GmQaText.editorTitle(editing == null));
      h.setTextColor(this.col(color.text));
      h.setTextSize(16.0F);
      h.setTypeface((Typeface) null, 1);
      return h;
   }

   /** 多行输入框：回填旧内容、样式、6 行起步。 */
   private EditText buildBasicInfoInput(AppDatabase.GmBasicInfo editing) {
      final EditText eBody = new EditText(this.activity);
      String init = editing == null ? "" : (editing.content == null ? "" : editing.content);
      eBody.setText(init);
      eBody.setHint(GmQaText.inputHint());
      eBody.setBackgroundResource(drawable.bg_edit);
      eBody.setPadding(this.dp(12), this.dp(12), this.dp(12), this.dp(12));
      eBody.setTextColor(this.col(color.text));
      eBody.setHintTextColor(this.col(color.muted));
      eBody.setTextSize(13.0F);
      eBody.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
      eBody.setMinLines(6);
      eBody.setVerticalScrollBarEnabled(false);
      eBody.setInputType(android.text.InputType.TYPE_CLASS_TEXT
              | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
      return eBody;
   }

   /** 保存：空正文拦住；标题取前 24 字；新加或更新后关窗并回调。 */
   private void saveBasicInfo(Dialog dlg, EditText eBody, AppDatabase.GmBasicInfo editing, Runnable onSaved) {
      String bo = eBody.getText().toString().trim();
      if (bo.isEmpty()) {
         this.showToast(GmQaText.needContent());
         return;
      }

      String ti = bo.length() > 24 ? bo.substring(0, 24) + GmQaText.ellipsis() : bo;
      if (editing == null) {
         this.db.insertGmBasicInfo(ti, bo, "");
      } else {
         this.db.updateGmBasicInfo(editing.id, ti, bo, "");
      }
      dlg.dismiss();
      this.showToast(editing == null ? GmQaText.added() : GmQaText.saved());
      if (onSaved != null) onSaved.run();
   }

   /** 窗口尺寸：去底色、宽 90%、高度随内容。 */
   private void sizeBasicInfoDialog(Dialog dlg) {
      if (dlg.getWindow() != null) {
         dlg.getWindow().setBackgroundDrawable(new ColorDrawable(0));
         WindowManager.LayoutParams lp = dlg.getWindow().getAttributes();
         lp.width = (int) ((float) this.activity.getResources().getDisplayMetrics().widthPixels * 0.9F);
         lp.height = -2;
         dlg.getWindow().setAttributes(lp);
      }
   }

   void showQaArchiveDialog() {
      archive.showQaArchiveDialog();
   }

   void showCitationsDialog(long roomId) {
      citation.showCitationsDialog(roomId);
   }
}