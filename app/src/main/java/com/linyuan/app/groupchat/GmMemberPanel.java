package com.linyuan.app.groupchat;

import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import com.linyuan.app.R.color;
import com.linyuan.app.R.drawable;
import com.linyuan.app.ai.ReasoningNegotiator;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.AppDatabase;

import java.util.List;

/** 群成员页与角色编辑弹窗。 */
final class GmMemberPanel {

   interface Host {
      boolean inHub();
      void setPage(int page);
      long currentRoomId();
      FrameLayout renderTarget();
      void setHeaderButtons(boolean show);
      void stopUsageTicker();
      void saveRoomAsTemplate();
      void showRoleLibraryPicker();
      void showBatchPanel();
      List<AppDatabase.GmMember> orderMembersForRound(List<AppDatabase.GmMember> members);
      AppSettings settings();
      void pickProviderForRole(EditText baseEt, EditText keyEt, EditText modelEt);
      void pickModelForRole(AppDatabase.GmProvider p, EditText modelEt);
   }

   private final Host h;
   private final android.app.Activity activity;
   private final AppDatabase db;
   private final GmUiKit kit;

   GmMemberPanel(Host h, android.app.Activity activity, AppDatabase db, GmUiKit kit) {
      this.h = h;
      this.activity = activity;
      this.db = db;
      this.kit = kit;
   }

   private int dp(int v) { return kit.dp(v); }
   private int col(int res) { return kit.col(res); }
   private String fmtTokens(long n) { return GmText.fmtTokens(n); }
   private void showToast(String s) { kit.showToast(s); }
   private Button ghostButton(String t) { return kit.ghostButton(t); }
   private Button primaryButton(String t, int c) { return kit.primaryButton(t, c); }
   private EditText field(LinearLayout parent, String label, String value, String hint) {
      return kit.field(parent, label, value, hint);
   }
   private void attachPasswordToggleGM(EditText et) { kit.attachPasswordToggleGM(et); }
   private Dialog showDialogWide(View box) { return kit.showDialogWide(box); }
   private Dialog showDialog(View box) { return kit.showDialog(box); }
   private LinearLayout dialogBox(String t, String m) { return kit.dialogBox(t, m); }
   private void showStyledThinkPicker(View anchor, int current, java.util.function.IntConsumer onPick) {
      kit.showStyledThinkPicker(anchor, current, onPick);
   }

   void showMemberManager() {
      this.h.stopUsageTicker();
      if (this.h.currentRoomId() > 0L) {
         if (!this.h.inHub()) this.h.setPage(2);
         this.h.setHeaderButtons(false);
         this.h.renderTarget().removeAllViews();
         LinearLayout root = buildMemberRoot();
         addMemberTitleRow(root);
         addMemberBarRow(root);
         List<AppDatabase.GmMember> members = this.db.listGmMembers(this.h.currentRoomId());

         members = this.h.orderMembersForRound(members);
         LinearLayout list = buildMemberList(root);
         AppDatabase.GmRoom room = this.db.getGmRoom(this.h.currentRoomId());
         int ctxLimit = room == null ? 1000000 : room.contextLimit;

         java.util.HashMap<Long, Integer> ctxOf = this.db.mapGmMemberLastPromptTokens(this.h.currentRoomId());
         java.util.HashMap<Long, Long> ownTokOf = this.db.mapGmMemberOwnTokens(this.h.currentRoomId());

         for(AppDatabase.GmMember m : members) {
            addMemberCard(list, m, ctxLimit, ctxOf, ownTokOf);
         }

         addMemberEmptyState(list, members);

      }
   }

   private LinearLayout buildMemberRoot() {
         LinearLayout root = new LinearLayout(this.activity);
         root.setOrientation(1);
         this.h.renderTarget().addView(root, new FrameLayout.LayoutParams(-1, -1));
      return root;
   }

   private void addMemberTitleRow(LinearLayout root) {
         LinearLayout titleRow = new LinearLayout(this.activity);
         titleRow.setOrientation(0);
         titleRow.setGravity(16);
         LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(-1, -2);
         trLp.setMargins(0, 0, 0, this.dp(8));
         titleRow.setLayoutParams(trLp);
         TextView mTitle = new TextView(this.activity);
         mTitle.setText("\ud83d\udc65 群成员");
         mTitle.setTextColor(this.col(color.text));
         mTitle.setTextSize(16.0F);
         mTitle.setTypeface((Typeface)null, 1);
         titleRow.addView(mTitle, new LinearLayout.LayoutParams(0, -2, 1.0F));
         Button saveTpl = this.primaryButton("\ud83d\udcbe 存为模板", this.col(color.onAccent));
         saveTpl.setOnClickListener((v) -> this.h.saveRoomAsTemplate());
         titleRow.addView(saveTpl);
         root.addView(titleRow);
   }

   private void addMemberBarRow(LinearLayout root) {
         LinearLayout barRow = new LinearLayout(this.activity);
         barRow.setOrientation(0);
         barRow.setGravity(16);
         Button lib = this.primaryButton("添加角色", this.col(color.onAccent));
         lib.setOnClickListener((v) -> this.h.showRoleLibraryPicker());
         barRow.addView(lib, new LinearLayout.LayoutParams(0, -2, 1.0F));
         Button batch = this.ghostButton("批量勾选");
         batch.setTextColor(this.col(color.accent));
         LinearLayout.LayoutParams blp2 = new LinearLayout.LayoutParams(0, -2, 1.0F);
         blp2.setMarginStart(this.dp(8));
         batch.setOnClickListener((v) -> this.h.showBatchPanel());
         barRow.addView(batch, blp2);
         Button add = this.ghostButton("自定义");
         LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(0, -2, 1.0F);
         alp.setMarginStart(this.dp(8));
         add.setOnClickListener((v) -> this.showMemberEditor((AppDatabase.GmMember)null));
         barRow.addView(add, alp);
         root.addView(barRow);
   }

   private LinearLayout buildMemberList(LinearLayout root) {
         ScrollView sv = new ScrollView(this.activity);
         LinearLayout list = new LinearLayout(this.activity);
         list.setOrientation(1);
         sv.addView(list);
         LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, 0, 1.0F);
         slp.setMargins(0, this.dp(8), 0, 0);
         root.addView(sv, slp);
      return list;
   }

   private void addMemberCard(LinearLayout list, AppDatabase.GmMember m, int ctxLimit,
                             java.util.HashMap<Long, Integer> ctxOf,
                             java.util.HashMap<Long, Long> ownTokOf) {
      LinearLayout card = buildMemberCardShell();
      addMemberName(card, m);
      addMemberMeta(card, m);
      addMemberUsage(card, m, ctxLimit, ctxOf, ownTokOf);
      addMemberActions(card, m);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
            clp.setMargins(0, this.dp(8), 0, 0);
            list.addView(card, clp);
   }

   private LinearLayout buildMemberCardShell() {
            LinearLayout card = new LinearLayout(this.activity);
            card.setOrientation(1);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(this.col(color.surface));
            bg.setCornerRadius((float)this.dp(14));
            bg.setStroke(this.dp(1), this.col(color.border));
            card.setBackground(bg);
            card.setPadding(this.dp(14), this.dp(12), this.dp(14), this.dp(12));
      return card;
   }

   private void addMemberName(LinearLayout card, AppDatabase.GmMember m) {
            TextView n = new TextView(this.activity);
            n.setText((m.avatar == null ? "\ud83e\udd16" : m.avatar) + " " + m.name);
            n.setTextColor(this.col(color.text));
            n.setTextSize(15.0F);
            n.setTypeface((Typeface)null, 1);
            card.addView(n);
   }

   private void addMemberMeta(LinearLayout card, AppDatabase.GmMember m) {
            TextView d = new TextView(this.activity);
            String phTag = m.phase == 1 ? " · \ud83d\udccc中期进场" : (m.phase == 2 ? " · \ud83d\udccc收尾进场" : "");

            String[] tnShow = new String[]{"思考关", "思考轻度", "思考中", "思考高", "思考极高", "思考Ultra"};
            d.setText((m.roleDesc == null ? "" : m.roleDesc) + phTag + "\n模型：" + (m.model == null ? "-" : m.model)
                    + (m.canSearch ? " · \ud83d\udd0d可联网" : "")
                    + " · \ud83e\udde0" + tnShow[ReasoningNegotiator.clampLevel(m.thinkLevel)]);
            d.setTextColor(this.col(color.muted));
            d.setTextSize(11.0F);
            d.setLineSpacing((float)this.dp(2), 1.0F);
            d.setPadding(0, this.dp(4), 0, 0);
            card.addView(d);
   }

   private void addMemberUsage(LinearLayout card, AppDatabase.GmMember m, int ctxLimit,
                               java.util.HashMap<Long, Integer> ctxOf,
                               java.util.HashMap<Long, Long> ownTokOf) {
            int spokenCnt = this.db.countGmMemberSpeeches(this.h.currentRoomId(), m.id);
            String quota = m.maxMsgs > 0
                    ? spokenCnt + "/" + m.maxMsgs + " 条（正式发言；共激活 " + m.usedMsgs + " 次）"
                    : spokenCnt + " 条（不限；共激活 " + m.usedMsgs + " 次）";

            long ownTok = ownTokOf.getOrDefault(m.id, 0L);

            Integer ctxNow = ctxOf.get(m.id);
            TextView u = new TextView(this.activity);
            if (ctxNow != null && ctxNow > 0) {
               u.setText("\ud83d\udcca 已发言 " + quota + " · 本人累计 " + this.fmtTokens(ownTok) + " tok\n"
                       + "\ud83e\udde0 上次读入上下文 " + this.fmtTokens(ctxNow) + " / " + this.fmtTokens(ctxLimit) + " tok"
                       + "（剩余 " + this.fmtTokens(Math.max(0L, (long) ctxLimit - (long) ctxNow)) + "）");
            } else {

               u.setText("\ud83d\udcca 已发言 " + quota + " · 本人累计 " + this.fmtTokens(ownTok) + " tok\n"
                       + "\ud83e\udde0 本轮尚未调用（还没有读到任何上下文）");
            }
            u.setTextColor(this.col(color.muted));
            u.setTextSize(11.0F);
            u.setLineSpacing((float)this.dp(2), 1.0F);
            u.setPadding(0, this.dp(6), 0, 0);
            card.addView(u);
   }

   private void addMemberActions(LinearLayout card, AppDatabase.GmMember m) {
      LinearLayout row = buildMemberActionRow();
      addActiveToggle(row, m);
      addThinkButton(row, m);
      addMemberTailActions(row, m);
      addEditButton(row, m);
      card.addView(row);
   }

   private LinearLayout buildMemberActionRow() {
      LinearLayout row = new LinearLayout(this.activity);
      row.setGravity(8388613);
      LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
      rlp.setMargins(0, this.dp(10), 0, 0);
      row.setLayoutParams(rlp);
      return row;
   }

   private void addActiveToggle(LinearLayout row, AppDatabase.GmMember m) {
      boolean[] isActive = new boolean[]{m.active};
      Button toggle = this.ghostButton(isActive[0] ? "暂停讨论" : "参与讨论");

      final Runnable[] paintToggle = new Runnable[1];
      paintToggle[0] = () -> {
         if (isActive[0]) {
            toggle.setBackgroundResource(drawable.btn_primary);
            toggle.setTextColor(this.col(color.onAccent));
         } else {
            toggle.setBackgroundResource(drawable.btn_ghost);
            toggle.setTextColor(this.col(color.muted));
         }
      };
      paintToggle[0].run();
      toggle.setOnClickListener((v) -> {
         isActive[0] = !isActive[0];
         this.db.setGmMemberActive(m.id, isActive[0]);
         m.active = isActive[0];
         toggle.setText(isActive[0] ? "暂停讨论" : "参与讨论");
         paintToggle[0].run();
      });
      row.addView(toggle);
   }

   private void addThinkButton(LinearLayout row, AppDatabase.GmMember m) {
      Button thinkBtn = this.ghostButton("\ud83e\udde0 " + ReasoningNegotiator.levelName(m.thinkLevel));
      thinkBtn.setTextColor(this.col(color.accent));
      thinkBtn.setOnClickListener((v) -> {
         this.showStyledThinkPicker(thinkBtn, m.thinkLevel, (chosen) -> {
            m.thinkLevel = chosen;
            this.db.updateGmMember(m);
            thinkBtn.setText("\ud83e\udde0 " + ReasoningNegotiator.levelName(chosen));
         });
      });
      LinearLayout.LayoutParams tklp = new LinearLayout.LayoutParams(-2, -2);
      tklp.setMarginStart(this.dp(8));
      row.addView(thinkBtn, tklp);
   }

   private void addMemberTailActions(LinearLayout row, AppDatabase.GmMember m) {
      if (m.isDefault) {
         TextView builtin = new TextView(this.activity);
         builtin.setText("内置");
         builtin.setTextColor(this.col(color.muted));
         builtin.setTextSize(11.0F);
         builtin.setPadding(this.dp(10), this.dp(6), this.dp(6), this.dp(6));
         row.addView(builtin);
      } else {
         Button del = this.ghostButton(GmShellText.deleteLabel());
         del.setTextColor(this.col(color.danger));
         del.setOnClickListener((v) -> this.confirmDeleteMember(m));
         row.addView(del);
      }
   }

   private void addEditButton(LinearLayout row, AppDatabase.GmMember m) {
      Button edit = this.primaryButton(GmShellText.editLabel(), this.col(color.onAccent));
      LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(-2, -2);
      elp.setMarginStart(this.dp(8));
      edit.setOnClickListener((v) -> this.showMemberEditor(m));
      row.addView(edit, elp);
   }

   private void addMemberEmptyState(LinearLayout list, List<AppDatabase.GmMember> members) {
         if (members.isEmpty()) {
            TextView empty = new TextView(this.activity);
            empty.setText("还没有成员。");
            empty.setTextColor(this.col(color.muted));
            empty.setTextSize(13.0F);
            list.addView(empty);
         }
   }

   void showMemberEditor(AppDatabase.GmMember existing) {
      boolean isNew = existing == null;
      MemberEditorShell shell = buildMemberEditorShell(isNew);
      LinearLayout box = shell.box;
      MemberEditorFields f = addMemberEditorFields(shell.form, existing, isNew);
      Button[] btns = buildMemberEditorFooter(box, shell.sv);
      Dialog dlg = this.showDialogWide(box);
      wireMemberEditor(dlg, btns[0], btns[1], f, existing, isNew);
      dlg.show();
   }

   private static final class MemberEditorShell {
      final LinearLayout box;
      final ScrollView sv;
      final LinearLayout form;
      MemberEditorShell(LinearLayout box, ScrollView sv, LinearLayout form) {
         this.box = box;
         this.sv = sv;
         this.form = form;
      }
   }

   private static final class MemberEditorFields {
      final EditText nameEt;
      final EditText avatarEt;
      final EditText descEt;
      final EditText promptEt;
      final EditText baseEt;
      final EditText keyEt;
      final EditText modelEt;
      final EditText quotaEt;
      final Switch searchSw;
      final int[] thinkLevel;
      MemberEditorFields(EditText nameEt, EditText avatarEt, EditText descEt, EditText promptEt,
                         EditText baseEt, EditText keyEt, EditText modelEt, EditText quotaEt,
                         Switch searchSw, int[] thinkLevel) {
         this.nameEt = nameEt;
         this.avatarEt = avatarEt;
         this.descEt = descEt;
         this.promptEt = promptEt;
         this.baseEt = baseEt;
         this.keyEt = keyEt;
         this.modelEt = modelEt;
         this.quotaEt = quotaEt;
         this.searchSw = searchSw;
         this.thinkLevel = thinkLevel;
      }
   }

   private MemberEditorShell buildMemberEditorShell(boolean isNew) {
      LinearLayout box = new LinearLayout(this.activity);
      box.setOrientation(1);
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(this.col(color.surface));
      bg.setCornerRadius((float)this.dp(20));
      bg.setStroke(this.dp(1), this.col(color.border));
      box.setBackground(bg);
      box.setPadding(this.dp(18), this.dp(18), this.dp(18), this.dp(14));
      TextView h = new TextView(this.activity);
      h.setText(isNew ? "添加角色" : "编辑角色");
      h.setTextColor(this.col(color.text));
      h.setTextSize(16.0F);
      h.setTypeface((Typeface)null, 1);
      box.addView(h);
      ScrollView sv = new ScrollView(this.activity);
      LinearLayout form = new LinearLayout(this.activity);
      form.setOrientation(1);
      sv.addView(form);
      return new MemberEditorShell(box, sv, form);
   }

   private MemberEditorFields addMemberEditorFields(LinearLayout form, AppDatabase.GmMember existing,
                                                    boolean isNew) {
      EditText nameEt = this.field(form, "角色名", isNew ? "" : existing.name, "如：资料员、战略专家");
      EditText avatarEt = this.field(form, "头像 emoji", isNew ? "\ud83e\udd16" : existing.avatar, "如：\ud83d\udd0d \ud83e\udde0 \ud83d\udd34 ✍️");
      EditText descEt = this.field(form, "身份定位", isNew ? "" : existing.roleDesc, "一句话说明这个角色负责什么");
      EditText promptEt = this.field(form, "角色提示词", isNew ? "" : existing.prompt, "详细说明它的思考方式和发言风格");
      EditText baseEt = this.field(form, "请求地址（点下面「切换服务商」自动填）", isNew ? this.h.settings().chatBaseUrl : existing.baseUrl, "OpenAI 兼容地址");
      EditText keyEt = this.field(form, "API Key（点下面「切换服务商」自动填）", isNew ? this.h.settings().chatApiKey : existing.apiKey, "留空用默认");

      this.attachPasswordToggleGM(keyEt);
      EditText modelEt = this.field(form, "模型（可点下拉选择）", isNew ? this.h.settings().chatModel : existing.model, "如 deepseek-v4-flash-0731");
      EditText quotaEt = this.field(form, "发言上限（条，按正式发言计；沉默轮不吃配额）", isNew ? "0" : String.valueOf(existing.maxMsgs), "0 = 不限");
      addMemberPickRow(form, baseEt, keyEt, modelEt);
      int[] thinkLevel = addMemberThinkRow(form, existing, isNew);
      Switch searchSw = addMemberSearchSwitch(form, existing, isNew);
      return new MemberEditorFields(nameEt, avatarEt, descEt, promptEt, baseEt, keyEt, modelEt, quotaEt,
                                     searchSw, thinkLevel);
   }

   private void addMemberPickRow(LinearLayout form, EditText baseEt, EditText keyEt, EditText modelEt) {
      LinearLayout pickRow = new LinearLayout(this.activity);
      pickRow.setOrientation(0);
      pickRow.setGravity(16);
      LinearLayout.LayoutParams prlp = new LinearLayout.LayoutParams(-1, -2);
      prlp.setMargins(0, this.dp(12), 0, 0);
      pickRow.setLayoutParams(prlp);
      Button provDrop = this.primaryButton("\ud83c\udfe2 切换服务商  ▾", this.col(color.onAccent));
      provDrop.setBackgroundResource(drawable.btn_secondary);
      provDrop.setTextColor(this.col(color.accent));
      provDrop.setOnClickListener((v) -> this.h.pickProviderForRole(baseEt, keyEt, modelEt));
      pickRow.addView(provDrop, new LinearLayout.LayoutParams(0, -2, 1.0F));
      Button modelDrop = this.primaryButton("\ud83e\udd16 选择模型  ▾", this.col(color.onAccent));
      modelDrop.setBackgroundResource(drawable.btn_secondary);
      modelDrop.setTextColor(this.col(color.accent));
      LinearLayout.LayoutParams mdlp = new LinearLayout.LayoutParams(0, -2, 1.0F);
      mdlp.setMarginStart(this.dp(8));
      modelDrop.setOnClickListener((v) -> {
         String cur = baseEt.getText().toString().trim();
         AppDatabase.GmProvider matched = null;

         for(AppDatabase.GmProvider gp : this.db.listGmProviders()) {
            if (gp.baseUrl != null && gp.baseUrl.trim().equals(cur)) {
               matched = gp;
               break;
            }
         }

         if (matched == null) {
            List<AppDatabase.GmProvider> all = this.db.listGmProviders();
            if (all.isEmpty()) {
               this.showToast("还没有服务商，先去「\ud83c\udfe2 服务商」添加");
               return;
            }

            matched = (AppDatabase.GmProvider)all.get(0);
            baseEt.setText(matched.baseUrl);
            keyEt.setText(matched.apiKey == null ? "" : matched.apiKey);
         }

         this.h.pickModelForRole(matched, modelEt);
      });
      pickRow.addView(modelDrop, mdlp);
      form.addView(pickRow);
   }

   private int[] addMemberThinkRow(LinearLayout form, AppDatabase.GmMember existing, boolean isNew) {
      int[] thinkLevel = new int[]{isNew ? ReasoningNegotiator.LEVEL_LOW : existing.thinkLevel};
      TextView thinkBtn = new TextView(this.activity);
      Runnable updateThinkLabel = () -> {
         String[] names = ReasoningNegotiator.levelNames();
         thinkBtn.setText("\ud83e\udde0 思考档位：" + names[ReasoningNegotiator.clampLevel(thinkLevel[0])] + "  ▾");
      };
      updateThinkLabel.run();
      thinkBtn.setTextColor(this.col(color.text));
      thinkBtn.setTextSize(13.0F);
      thinkBtn.setBackgroundResource(drawable.bg_edit);
      thinkBtn.setPadding(this.dp(12), this.dp(12), this.dp(12), this.dp(12));
      LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
      tlp.setMargins(0, this.dp(12), 0, 0);
      thinkBtn.setOnClickListener((v) -> this.showStyledThinkPicker(thinkBtn, thinkLevel[0], (chosen) -> {
            thinkLevel[0] = chosen;
            updateThinkLabel.run();
         }));
      form.addView(thinkBtn, tlp);
      return thinkLevel;
   }

   private Switch addMemberSearchSwitch(LinearLayout form, AppDatabase.GmMember existing, boolean isNew) {
      Switch searchSw = new Switch(this.activity);
      searchSw.setText("允许联网搜索");
      searchSw.setTextColor(this.col(color.text));
      searchSw.setTextSize(13.0F);
      searchSw.setChecked(!isNew && existing.canSearch);
      LinearLayout.LayoutParams swlp = new LinearLayout.LayoutParams(-1, -2);
      swlp.setMargins(0, this.dp(10), 0, 0);
      form.addView(searchSw, swlp);
      return searchSw;
   }

   private Button[] buildMemberEditorFooter(LinearLayout box, ScrollView sv) {
      LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, 0, 1.0F);
      box.addView(sv, slp);
      LinearLayout row = new LinearLayout(this.activity);
      row.setGravity(8388613);
      LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
      rlp.setMargins(0, this.dp(14), 0, 0);
      row.setLayoutParams(rlp);
      Button cancel = this.ghostButton(GmShellText.cancelLabel());
      row.addView(cancel);
      Button ok = this.primaryButton(GmShellText.saveLabel(), this.col(color.onAccent));
      LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(-2, -2);
      olp.setMarginStart(this.dp(8));
      row.addView(ok, olp);
      box.addView(row);
      return new Button[]{cancel, ok};
   }

   private void wireMemberEditor(Dialog dlg, Button cancel, Button ok, MemberEditorFields f,
                                 AppDatabase.GmMember existing, boolean isNew) {
      cancel.setOnClickListener((v) -> dlg.dismiss());
      wireMemberEditorSave(dlg, ok, f, existing, isNew);
   }

   private void wireMemberEditorSave(Dialog dlg, Button ok, MemberEditorFields f,
                                     AppDatabase.GmMember existing, boolean isNew) {
      final EditText nameEt = f.nameEt;
      final EditText avatarEt = f.avatarEt;
      final EditText descEt = f.descEt;
      final EditText promptEt = f.promptEt;
      final EditText baseEt = f.baseEt;
      final EditText keyEt = f.keyEt;
      final EditText modelEt = f.modelEt;
      final EditText quotaEt = f.quotaEt;
      final Switch searchSw = f.searchSw;
      final int[] thinkLevel = f.thinkLevel;
      ok.setOnClickListener((v) -> {
         String nm = nameEt.getText().toString().trim();
         if (nm.isEmpty()) {
            this.showToast("请填角色名");
         } else {
            int quota;
            try {
               quota = Integer.parseInt(quotaEt.getText().toString().trim());
            } catch (Exception var20) {
               quota = 0;
            }

            if (isNew) {
               long newId = this.db.insertGmMember(this.h.currentRoomId(), nm, avatarEt.getText().toString().trim(), descEt.getText().toString().trim(), promptEt.getText().toString().trim(), modelEt.getText().toString().trim(), baseEt.getText().toString().trim(), keyEt.getText().toString().trim(), searchSw.isChecked(), quota);
               AppDatabase.GmMember created = this.db.getGmMember(newId);
               if (created != null && thinkLevel[0] != 1) {
                  created.thinkLevel = thinkLevel[0];
                  this.db.updateGmMember(created);
               }

            } else {
               existing.name = nm;
               existing.avatar = avatarEt.getText().toString().trim();
               existing.roleDesc = descEt.getText().toString().trim();
               existing.prompt = promptEt.getText().toString().trim();
               existing.model = modelEt.getText().toString().trim();
               existing.baseUrl = baseEt.getText().toString().trim();
               existing.apiKey = keyEt.getText().toString().trim();
               existing.canSearch = searchSw.isChecked();
               existing.maxMsgs = quota;
               existing.thinkLevel = thinkLevel[0];

               this.db.updateGmMember(existing);
            }

            dlg.dismiss();
            this.showMemberManager();
         }
      });
   }

   private void confirmDeleteMember(AppDatabase.GmMember m) {
      LinearLayout box = this.dialogBox("删除角色", "将删除「" + (m.name == null ? "该角色" : m.name) + "」。\n\n它的历史发言会保留在群聊记录里，但之后不再参与讨论。");
      LinearLayout row = new LinearLayout(this.activity);
      row.setGravity(8388613);
      LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
      rlp.setMargins(0, this.dp(16), 0, 0);
      row.setLayoutParams(rlp);
      Button cancel = this.ghostButton(GmShellText.cancelLabel());
      Button ok = this.primaryButton(GmShellText.deleteLabel(), this.col(color.danger));
      ok.setBackgroundResource(drawable.btn_danger);
      row.addView(cancel);
      LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(-2, -2);
      olp.setMarginStart(this.dp(8));
      row.addView(ok, olp);
      box.addView(row);
      Dialog dlg = this.showDialog(box);
      cancel.setOnClickListener((v) -> dlg.dismiss());
      ok.setOnClickListener((v) -> {
         this.db.deleteGmMember(m.id);
         dlg.dismiss();
         this.showMemberManager();
      });
   }
}
