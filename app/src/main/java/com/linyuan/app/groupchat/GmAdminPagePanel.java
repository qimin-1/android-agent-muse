package com.linyuan.app.groupchat;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.linyuan.app.R.color;
import com.linyuan.app.R.drawable;
import com.linyuan.app.ai.ReasoningNegotiator;
import com.linyuan.app.assistant.PersonaLibrary;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.ui.MarkdownRenderer;
import com.linyuan.app.ui.NestedLimitScrollView;

import java.util.ArrayList;
import java.util.List;

/** 群管理员对话页：待确认改动、消息流、输入行与自动跟随滚动。 */
final class GmAdminPagePanel {

   interface Host {
      long currentRoomId();
      int currentPage();
      void setPage(int page);
      FrameLayout renderTarget();
      void setHeaderButtons(boolean show);
      ScrollView liveAdminScroll();
      void setLiveAdminScroll(ScrollView sv);
      LinearLayout liveAdminContainer();
      void setLiveAdminContainer(LinearLayout box);
      LinearLayout liveAdminCard();
      long liveAdminRoomId();
      boolean adminReadingHistory();
      void setAdminReadingHistory(boolean value);
      boolean adminUserTouching();
      void setAdminUserTouching(boolean value);
      boolean takeAdminForceFollowOnce();
      boolean rebuildingAdminPage();
      void setRebuildingAdminPage(boolean value);
      java.util.concurrent.atomic.AtomicBoolean adminGeneratingStop();
      long adminGeneratingRoomId();
      String pendingAdminUserText();
      void bindDraft(EditText et, String key);
      void updateAdminReadingHistoryFlag();
      void confirmDanger(String title, String message, Runnable onConfirm);
      void showAdminModelPicker();
      void confirmApplyAllProposals(List<AppDatabase.GmAdminProposal> proposals);
      void refreshAdminButtonBadge();
      void refreshAdminCardBadges();
      void sendToAdmin(String text);
      LinearLayout addGmSection(LinearLayout parent, String title, String bodyText, int accentColor,
                                int bgColor, boolean startCollapsed, boolean mono, long msgId, String sectionTag);
      LinearLayout addToolSection(LinearLayout parent, String toolLog, long msgId);
      void showToast(String text);
      android.os.Handler ui();
      AppSettings settings();
      AppDatabase db();
      String readAssetPrompt(String fileName, String fallbackDesc);
      void postRenderChat();
   }

   private static final long SECTION_BASE = 1000000000L;

   private final Host h;
   private final android.app.Activity activity;
   private final AppDatabase db;
   private final GmUiKit kit;

   GmAdminPagePanel(Host h, android.app.Activity activity, AppDatabase db, GmUiKit kit) {
      this.h = h;
      this.activity = activity;
      this.db = db;
      this.kit = kit;
   }

   private int dp(int v) { return kit.dp(v); }
   private int col(int res) { return kit.col(res); }
   private Button ghostButton(String t) { return kit.ghostButton(t); }
   private Button primaryButton(String t, int c) { return kit.primaryButton(t, c); }
   private void showToast(String s) { kit.showToast(s); }

   void showAdminPage() {
      try { PhoneAwareness.noteInAppStep(this.activity, GmAdminPageText.pageStep()); } catch (Throwable ignored) { }
      final long roomId = this.h.currentRoomId();
      if (roomId <= 0L) return;

      ScrollView oldScroll = this.h.liveAdminScroll();
      final boolean isRebuild = (this.h.currentPage() == 7 && oldScroll != null);

      this.h.setPage(7);
      AppDatabase.GmRoom room = this.db.getGmRoom(roomId);
      AdminScrollState st = captureAdminScrollState(oldScroll, isRebuild);

      final boolean forceFollow = resolveAdminForceFollow(isRebuild);
      final boolean keepFollowing = resolveAdminKeepFollowing(forceFollow, st.wasNearBottom);

      this.h.setRebuildingAdminPage(true);
      this.h.setHeaderButtons(false);
      LinearLayout root = buildAdminPageRoot();

      addAdminPageBar(root, roomId, room);
      addAdminPendingBox(root, roomId);

      AdminChatArea chat = buildAdminChatArea(root);
      ScrollView sv = chat.sv;
      LinearLayout list = chat.list;
      this.h.setLiveAdminContainer(list);
      this.h.setLiveAdminScroll(sv);

      wireAdminChatScroll(sv);

      addAdminChatContent(list, roomId);

      final EditText et = buildInputRow(root, roomId);

      applyAdminChatScrollPosition(sv, keepFollowing, st.prevScrollY);

      this.h.ui().post(() -> this.h.setRebuildingAdminPage(false));

      this.db.markGmAdminMessagesRead(roomId);
      this.h.refreshAdminButtonBadge();
      this.h.refreshAdminCardBadges();
   }

   private static final class AdminScrollState {
      final boolean wasNearBottom;
      final int prevScrollY;
      AdminScrollState(boolean wasNearBottom, int prevScrollY) {
         this.wasNearBottom = wasNearBottom;
         this.prevScrollY = prevScrollY;
      }
   }

   private static final class AdminChatArea {
      final ScrollView sv;
      final LinearLayout list;
      AdminChatArea(ScrollView sv, LinearLayout list) {
         this.sv = sv;
         this.list = list;
      }
   }

   private AdminScrollState captureAdminScrollState(ScrollView oldScroll, boolean isRebuild) {
      boolean wasNearBottom = true;
      int prevScrollY = 0;
      if (isRebuild) {
         try {
            if (oldScroll != null) {
               prevScrollY = oldScroll.getScrollY();
               View oldChild = oldScroll.getChildAt(0);
               if (oldChild != null) {
                  wasNearBottom = oldChild.getHeight()
                          - (prevScrollY + oldScroll.getHeight()) < this.dp(160);
               }
            }
         } catch (Exception ignored) { }
      } else {
         this.h.setAdminReadingHistory(false);
         this.h.setAdminUserTouching(false);
      }
      return new AdminScrollState(wasNearBottom, prevScrollY);
   }

   private boolean resolveAdminForceFollow(boolean isRebuild) {
      final boolean forceFollow = !isRebuild || this.h.takeAdminForceFollowOnce();
      return forceFollow;
   }

   private boolean resolveAdminKeepFollowing(boolean forceFollow, boolean wasNearBottom) {
      final boolean keepFollowing = forceFollow
              || (wasNearBottom && !this.h.adminReadingHistory() && !this.h.adminUserTouching());
      return keepFollowing;
   }

   private LinearLayout buildAdminPageRoot() {
      FrameLayout renderTarget = this.h.renderTarget();
      renderTarget.removeAllViews();
      LinearLayout root = new LinearLayout(this.activity);
      root.setOrientation(1);
      renderTarget.addView(root, new FrameLayout.LayoutParams(-1, -1));
      return root;
   }

   private void addAdminPageBar(LinearLayout root, long roomId, AppDatabase.GmRoom room) {
      LinearLayout bar = new LinearLayout(this.activity);
      bar.setOrientation(0);
      bar.setGravity(16);
      bar.setPadding(this.dp(14), this.dp(10), this.dp(14), this.dp(4));
      TextView title = new TextView(this.activity);
      title.setText(GmAdminPageText.pageTitle(room == null ? null : room.title));
      title.setTextColor(this.col(color.text));
      title.setTextSize(15.0F);
      title.setTypeface((Typeface) null, 1);
      bar.addView(title, new LinearLayout.LayoutParams(0, -2, 1.0F));
      Button clear = this.ghostButton(GmAdminPageText.clearButton());
      clear.setTextSize(11.0F);
      clear.setOnClickListener((v) -> this.h.confirmDanger(GmAdminPageText.clearConfirmTitle(),
              GmAdminPageText.clearConfirmBody(), () -> {
                 this.db.clearGmAdminMessages(roomId);
                 this.showAdminPage();
              }));
      bar.addView(clear);
      Button cfg = this.ghostButton(GmAdminPageText.settingsButton());
      cfg.setTextSize(11.0F);
      LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-2, -2);
      clp.setMarginStart(this.dp(6));
      cfg.setOnClickListener((v) -> this.h.showAdminModelPicker());
      bar.addView(cfg, clp);
      root.addView(bar);
   }

   private void addAdminPendingBox(LinearLayout root, long roomId) {
      List<AppDatabase.GmAdminProposal> pend = this.db.listPendingGmAdminProposals(roomId);
      if (!pend.isEmpty()) {
         root.addView(buildPendingBox(pend, roomId));
      }
   }

   private AdminChatArea buildAdminChatArea(LinearLayout root) {
      ScrollView sv = new ScrollView(this.activity);
      LinearLayout list = new LinearLayout(this.activity);
      list.setOrientation(1);
      list.setPadding(this.dp(14), this.dp(6), this.dp(14), this.dp(10));
      sv.addView(list);
      root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1.0F));
      return new AdminChatArea(sv, list);
   }

   private void wireAdminChatScroll(ScrollView sv) {
      sv.setOnTouchListener((v, ev) -> {
         int act = ev.getActionMasked();
         if (act == 0) {
            this.h.setAdminUserTouching(true);
            this.h.updateAdminReadingHistoryFlag();
         } else if (act == 1 || act == 3) {
            this.h.setAdminUserTouching(false);
            this.h.updateAdminReadingHistoryFlag();
         }
         return false;
      });

      sv.setOnScrollChangeListener((v, sx, sy, osx, osy) -> {
         if (!this.h.adminUserTouching()) this.h.updateAdminReadingHistoryFlag();
      });
   }

   private void addAdminChatContent(LinearLayout list, long roomId) {
      addMessages(list, roomId);
      addPendingUserBubble(list);
      addLiveCard(list, roomId);
   }

   private void applyAdminChatScrollPosition(ScrollView sv, boolean keepFollowing, int prevScrollY) {
      if (keepFollowing) {
         this.h.ui().postDelayed(() -> {
            if (this.h.adminUserTouching() || this.h.adminReadingHistory()) return;
            try { sv.fullScroll(View.FOCUS_DOWN); } catch (Exception ignored) { }
         }, 80);
      } else {
         final int restoreTo = prevScrollY;
         sv.post(() -> {
            if (sv == this.h.liveAdminScroll()) sv.scrollTo(0, restoreTo);
         });
      }
   }

      private boolean isCelebrityRole(String nm) {
      if (nm == null) return false;
      for (String[] p : PersonaLibrary.CELEBRITY_PERSONAS) {
         if (p != null && p.length >= 1 && nm.equals(p[0])) return true;
      }
      return false;
   }

   String applyAdminProposal(AppDatabase.GmAdminProposal p) {
      try {
         if ("add_member".equals(p.kind)) {
            return applyAddMemberProposal(p);
         }
         if ("remove_member".equals(p.kind)) {
            return applyRemoveMemberProposal(p);
         }
         if ("order".equals(p.kind)) {
            return applyOrderProposal(p);
         } else {
            return applyUpdateProposal(p);
         }
      } catch (Exception e) {
         return e.getMessage();
      }
   }

   private String applyAddMemberProposal(AppDatabase.GmAdminProposal p) throws Exception {
      org.json.JSONArray arr = new org.json.JSONArray(p.payload == null ? "[]" : p.payload);
      if (arr.length() == 0) return GmAdminPageText.emptyProposal();
      java.util.Set<String> existingNames = this.collectExistingMemberNames(p.roomId);
      int skippedDup = 0;
      int addedCount = 0;
      for (int ai = 0; ai < arr.length(); ai++) {
         org.json.JSONObject o = arr.optJSONObject(ai);
         if (o == null) continue;
         int added = this.addProposalMember(p, o, existingNames);
         if (added == 1) ++skippedDup;
         else if (added == 2) ++addedCount;
      }
      if (addedCount == 0) {
         return skippedDup > 0
                 ? GmAdminPageText.allDuplicates(skippedDup)
                 : GmAdminPageText.noAddableMembers();
      }
      this.h.postRenderChat();
      return null;
   }

   /** 提案里的一个人：0 = 空名/无效跳过，1 = 重名跳过，2 = 已添加。 */
   private int addProposalMember(AppDatabase.GmAdminProposal p, org.json.JSONObject o,
           java.util.Set<String> existingNames) {
      String nm = o.optString("name", "").trim();
      String desc = o.optString("roleDesc", "");
      String prompt = o.optString("prompt", "");
      if (nm.isEmpty()) return 0;
      if (existingNames.contains(nm)) return 1;
      existingNames.add(nm);
      prompt = this.resolveProposalPrompt(nm, desc, prompt);

      String avatar = o.optString("avatar", "").trim();
      if (avatar.isEmpty()) avatar = "\ud83e\udd16";
      int thinkLv = o.has("thinkLevel") ? o.optInt("thinkLevel", 2) : 2;
      thinkLv = ReasoningNegotiator.clampLevel(thinkLv);
      boolean canSearch = o.has("canSearch") ? o.optBoolean("canSearch", true) : true;
      String model = o.optString("model", "").trim();
      ProposalCreds creds = this.resolveProposalProviderCreds(o);
      String baseUrl = creds.baseUrl;
      String apiKey = creds.apiKey;
      if (model.isEmpty()) model = this.h.settings().chatModel;
      if (baseUrl.isEmpty()) baseUrl = this.h.settings().chatBaseUrl;
      if (apiKey.isEmpty()) apiKey = this.h.settings().chatApiKey;
      long id = this.h.db().insertGmMember(p.roomId, nm, avatar, desc, prompt,
                 model, baseUrl, apiKey, canSearch, 0, false, 0);
      if (id <= 0) return 0;

      this.h.db().setGmMemberActiveBySystem(id, !isCelebrityRole(nm));

      this.applyMemberThinkLevel(id, thinkLv);
      this.applyMemberSortOrder(p.roomId, id);
      return 2;
   }

   /** 群里已有的成员名，用来判重。 */
   private java.util.Set<String> collectExistingMemberNames(long roomId) {
      java.util.Set<String> existingNames = new java.util.HashSet<>();
      for (AppDatabase.GmMember em : this.h.db().listGmMembers(roomId)) {
         if (em.name != null) existingNames.add(em.name);
      }
      return existingNames;
   }

   /** 提示词：先读 assets 里的角色卡，读不到就回落到身份描述。 */
   private String resolveProposalPrompt(String nm, String desc, String prompt) {
      if (prompt != null && prompt.startsWith("@@ASSET:")) {
         String file = prompt.substring("@@ASSET:".length()).trim();
         prompt = this.h.readAssetPrompt(file, desc);
      }

      if (prompt == null || prompt.trim().isEmpty()) {
         prompt = desc == null ? "" : desc.trim();
         android.util.Log.w("VC_GM", GmAdminPageText.promptFallbackLog(nm));
      }
      return prompt;
   }

   /** 提案里带了服务商名，就用那个服务商里的地址和密钥。 */
   private ProposalCreds resolveProposalProviderCreds(org.json.JSONObject o) {
      String baseUrl = o.optString("baseUrl", "").trim();
      String apiKey = o.optString("apiKey", "").trim();

      String providerName = o.optString("provider", "").trim();
      if (!providerName.isEmpty()) {
         for (AppDatabase.GmProvider gp : this.h.db().listGmProviders()) {
            if (gp != null && providerName.equals(gp.name)) {
               baseUrl = gp.baseUrl == null ? "" : gp.baseUrl;
               apiKey = gp.apiKey == null ? "" : gp.apiKey;
               break;
            }
         }
      }
      return new ProposalCreds(baseUrl, apiKey);
   }

   /** 思考档位不是默认 2 时，才单独回写一次。 */
   private void applyMemberThinkLevel(long id, int thinkLv) {
      if (thinkLv != 2) {
         AppDatabase.GmMember tmp = this.h.db().getGmMember(id);
         if (tmp != null) { tmp.thinkLevel = thinkLv; this.h.db().updateGmMember(tmp); }
      }
   }

   /** 新成员排到当前最大 sortOrder 之后。 */
   private void applyMemberSortOrder(long roomId, long id) {
      int max = 0;
      for (AppDatabase.GmMember m : this.h.db().listGmMembers(roomId)) max = Math.max(max, m.sortOrder);
      AppDatabase.GmMember nm2 = this.h.db().getGmMember(id);
      if (nm2 != null) { nm2.sortOrder = max + 1; this.h.db().updateGmMember(nm2); }
   }

   private static final class ProposalCreds {
      final String baseUrl;
      final String apiKey;
      ProposalCreds(String baseUrl, String apiKey) {
         this.baseUrl = baseUrl;
         this.apiKey = apiKey;
      }
   }
   private String applyRemoveMemberProposal(AppDatabase.GmAdminProposal p) throws Exception {

      org.json.JSONArray arr = new org.json.JSONArray(p.payload == null ? "[]" : p.payload);
      int delCount = 0;
      for (int i = 0; i < arr.length(); i++) {
         org.json.JSONObject o = arr.optJSONObject(i);
         long mid = o == null ? 0L : o.optLong("memberId", 0L);
         if (mid <= 0L) continue;
         AppDatabase.GmMember m = this.h.db().getGmMember(mid);
         if (m == null || m.isDefault) continue;
         this.h.db().deleteGmMember(mid);
         ++delCount;
      }
      if (delCount == 0) return GmAdminPageText.noRemovableMembers();

      this.h.postRenderChat();
      return null;
   }
   private String applyOrderProposal(AppDatabase.GmAdminProposal p) throws Exception {
      org.json.JSONArray arr = new org.json.JSONArray(p.payload == null ? "[]" : p.payload);
      List<AppDatabase.GmMember> members = this.h.db().listGmMembers(p.roomId);
      List<Long> ordered = new ArrayList<>();
      for (int i = 0; i < arr.length(); i++) {
         String name = arr.getString(i);
         for (AppDatabase.GmMember m : members) {
            if (m.name != null && m.name.equals(name)) { ordered.add(m.id); break; }
         }
      }
      if (ordered.isEmpty()) return GmAdminPageText.noMatchingExperts();
      this.h.db().setGmMemberSortOrder(p.roomId, ordered);

      this.h.postRenderChat();
      return null;
   }
   private String applyUpdateProposal(AppDatabase.GmAdminProposal p) throws Exception {
      org.json.JSONArray arr = new org.json.JSONArray(p.payload == null ? "[]" : p.payload);
      int applied = 0;
      for (int i = 0; i < arr.length(); i++) {
         org.json.JSONObject o = arr.getJSONObject(i);
         long mid = o.optLong("memberId", 0L);
         String field = o.optString("field", "");
         String value = o.optString("value", "");
         if (mid <= 0L || field.isEmpty()) continue;
         AppDatabase.GmMember m = this.h.db().getGmMember(mid);
         if (m == null) continue;
         switch (field) {
            case "model":
               m.model = value;
               this.h.db().updateGmMember(m);
               applied++;
               break;
            case "think":
               try { m.thinkLevel = ReasoningNegotiator.clampLevel(Integer.parseInt(value.trim())); }
               catch (Exception ignored) { continue; }
               this.h.db().updateGmMember(m);
               applied++;
               break;
            case "active":
               boolean act = "1".equals(value.trim());

               this.h.db().setGmMemberActiveBySystem(mid, act);
               applied++;
               break;
            case "provider":

               String[] parts = value.split("\\|");
               if (parts.length >= 2) {
                  m.baseUrl = parts[0].trim();
                  m.apiKey = parts[1].trim();
                  if (parts.length >= 3 && !parts[2].trim().isEmpty()) m.model = parts[2].trim();
                  this.h.db().updateGmMember(m);
                  applied++;
               }
               break;
            default:
               break;
         }
      }
      if (applied == 0) return GmAdminPageText.noApplicableChanges();

      this.h.postRenderChat();
      return null;
   }

   private LinearLayout buildPendingBox(List<AppDatabase.GmAdminProposal> pend, final long roomId) {
      java.util.Collections.sort(pend, (a, b) -> {
         int pa = GroupChatRules.kindPriority(a.kind), pb = GroupChatRules.kindPriority(b.kind);
         if (pa != pb) return pa - pb;
         return Long.compare(a.id, b.id);
      });
      PendingShell shell = buildPendingShell(pend);
      LinearLayout pendBox = shell.box;
      NestedLimitScrollView pendScroll = shell.scroll;
      LinearLayout pendList = shell.list;
      int seq = 0;
      for (AppDatabase.GmAdminProposal p : pend) {
         ++seq;
         TextView pd = new TextView(this.activity);
         pd.setText(GmAdminPageText.pendingEntry(seq, GroupChatRules.kindNameOf(p.kind), p.summary, GmText.describeProposal(p)));
         pd.setTextColor(this.col(color.text2));
         pd.setTextSize(11.0F);
         pd.setLineSpacing((float) this.dp(2), 1.0F);
         pd.setPadding(0, this.dp(8), 0, 0);
         pendList.addView(pd);
         LinearLayout prow = buildProposalActions(p);
         pendList.addView(prow);
      }
      LinearLayout.LayoutParams pslp = new LinearLayout.LayoutParams(-1, -2);
      pslp.setMargins(0, this.dp(2), 0, 0);
      pendBox.addView(pendScroll, pslp);
      LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, -2);
      plp.setMargins(this.dp(14), this.dp(4), this.dp(14), this.dp(6));
      pendBox.setLayoutParams(plp);
      return pendBox;
   }

   private PendingShell buildPendingShell(List<AppDatabase.GmAdminProposal> pend) {
      LinearLayout pendBox = new LinearLayout(this.activity);
      pendBox.setOrientation(1);
      GradientDrawable pbg = new GradientDrawable();
      pbg.setColor(0x1AC93B3B);
      pbg.setCornerRadius((float) this.dp(14));
      pbg.setStroke(this.dp(1), this.col(color.danger));
      pendBox.setBackground(pbg);
      pendBox.setPadding(this.dp(14), this.dp(10), this.dp(14), this.dp(10));

      NestedLimitScrollView pendScroll = new NestedLimitScrollView(this.activity);
      pendScroll.setMaxHeightPx((int) ((float) this.activity.getResources()
              .getDisplayMetrics().heightPixels * 0.42F));
      TextView pt = new TextView(this.activity);
      pt.setText(GmAdminPageText.pendingBanner(pend.size()));
      pt.setTextColor(this.col(color.danger));
      pt.setTextSize(13.0F);
      pt.setTypeface((Typeface) null, 1);
      pt.setLineSpacing((float) this.dp(3), 1.0F);
      pendBox.addView(pt);

      if (pend.size() > 1) {
         Button all = this.primaryButton(GmAdminPageText.applyAllButton(pend.size()),
                 this.col(color.onAccent));
         all.setTextSize(12.0F);
         LinearLayout.LayoutParams allp = new LinearLayout.LayoutParams(-1, -2);
         allp.setMargins(0, this.dp(8), 0, 0);
         all.setOnClickListener((v) -> this.h.confirmApplyAllProposals(pend));
         pendBox.addView(all, allp);
      }

      LinearLayout pendList = new LinearLayout(this.activity);
      pendList.setOrientation(1);
      pendScroll.addView(pendList, new LinearLayout.LayoutParams(-1, -2));
      return new PendingShell(pendBox, pendScroll, pendList);
   }

   private LinearLayout buildProposalActions(AppDatabase.GmAdminProposal p) {
         LinearLayout prow = new LinearLayout(this.activity);
         prow.setGravity(8388613);
         LinearLayout.LayoutParams prlp = new LinearLayout.LayoutParams(-1, -2);
         prlp.setMargins(0, this.dp(6), 0, 0);
         prow.setLayoutParams(prlp);
         Button reject = this.ghostButton(GmAdminPageText.rejectButton());
         reject.setTextColor(this.col(color.muted));
         reject.setOnClickListener((v) -> {
            this.db.setGmAdminProposalStatus(p.id, "rejected");
            this.showAdminPage();
            this.h.refreshAdminButtonBadge();
         });
         prow.addView(reject, new LinearLayout.LayoutParams(this.dp(70), this.dp(32)));
         Button allow = this.primaryButton(GmAdminPageText.allowButton(), this.col(color.onAccent));
         LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(this.dp(80), this.dp(32));
         alp.setMarginStart(this.dp(8));
         allow.setOnClickListener((v) -> {
            String err = this.applyAdminProposal(p);
            if (err == null) {
               this.db.setGmAdminProposalStatus(p.id, "applied");
               this.showToast(GmAdminPageText.appliedToast());
            } else {
               this.showToast(GmAdminPageText.applyFailedToast(err));
            }
            this.showAdminPage();
            this.h.refreshAdminButtonBadge();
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


   private void addMessages(LinearLayout list, long roomId) {
      List<AppDatabase.GmAdminMessage> msgs = this.db.listGmAdminMessages(roomId, 100);

      boolean trulyEmpty = msgs.isEmpty()
              && (this.h.pendingAdminUserText() == null || this.h.pendingAdminUserText().trim().isEmpty())
              && this.h.liveAdminCard() == null;
      if (trulyEmpty) {
         TextView empty = new TextView(this.activity);
         empty.setText(GmAdminPageText.emptyChat());
         empty.setTextColor(this.col(color.muted));
         empty.setTextSize(12.0F);
         empty.setLineSpacing((float) this.dp(3), 1.0F);
         list.addView(empty);
      }
      for (AppDatabase.GmAdminMessage m : msgs) {
         boolean isUser = "user".equals(m.role);

         LinearLayout wrap = new LinearLayout(this.activity);
         wrap.setOrientation(1);
         wrap.setGravity(isUser ? 8388613 : 8388611);

         if (!isUser && m.reasoning != null && !m.reasoning.trim().isEmpty()) {
            this.h.addGmSection(list, GmMessageText.thoughtSection(), m.reasoning.trim(),
                    this.col(color.accentBright), 254766054, true, false,
                    SECTION_BASE + m.id, "thought");
         }
         if (!isUser && m.toolLog != null && !m.toolLog.trim().isEmpty()) {
            this.h.addToolSection(list, m.toolLog.trim(), SECTION_BASE + m.id);
         }

         boolean hasContent = m.content != null && !m.content.trim().isEmpty();
         if (hasContent) {
            TextView bubble = new TextView(this.activity);
            bubble.setText(MarkdownRenderer.render(m.content, this.col(isUser ? color.onAccent : color.text),
                    this.col(isUser ? color.onAccent : color.muted),
                    this.col(isUser ? color.onAccent : color.accent), false));
            bubble.setTextColor(this.col(isUser ? color.onAccent : color.text));
            bubble.setTextSize(13.0F);
            bubble.setLineSpacing((float) this.dp(3), 1.0F);
            bubble.setTextIsSelectable(true);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(this.col(isUser ? color.accent : color.surface));
            bg.setCornerRadius((float) this.dp(12));
            bubble.setBackground(bg);
            bubble.setPadding(this.dp(12), this.dp(9), this.dp(12), this.dp(9));
            LinearLayout.LayoutParams blp2 = new LinearLayout.LayoutParams(-2, -2);
            blp2.setMargins(isUser ? this.dp(40) : 0, this.dp(5), isUser ? 0 : this.dp(40), 0);
            bubble.setLayoutParams(blp2);
            wrap.addView(bubble);
         }
         list.addView(wrap);
      }
   }

   private void addPendingUserBubble(LinearLayout list) {
      String pending = this.h.pendingAdminUserText();
      if (pending == null || pending.trim().isEmpty()) return;
      LinearLayout pwrap = new LinearLayout(this.activity);
      pwrap.setOrientation(1);
      pwrap.setGravity(8388613);
      TextView pb = new TextView(this.activity);
      pb.setText(pending);
      pb.setTextColor(this.col(color.onAccent));
      pb.setTextSize(13.0F);
      pb.setLineSpacing((float) this.dp(3), 1.0F);
      GradientDrawable pbg2 = new GradientDrawable();
      pbg2.setColor(this.col(color.accent));
      pbg2.setCornerRadius((float) this.dp(12));
      pb.setBackground(pbg2);
      pb.setPadding(this.dp(12), this.dp(9), this.dp(12), this.dp(9));
      LinearLayout.LayoutParams pblp = new LinearLayout.LayoutParams(-2, -2);
      pblp.setMargins(this.dp(40), this.dp(5), 0, 0);
      pb.setLayoutParams(pblp);
      pwrap.addView(pb);
      list.addView(pwrap);
   }

   private void addLiveCard(LinearLayout list, long roomId) {
      LinearLayout card = this.h.liveAdminCard();
      if (card == null || this.h.liveAdminRoomId() != roomId) return;
      android.view.ViewParent oldParent = card.getParent();
      if (oldParent instanceof android.view.ViewGroup) {
         ((android.view.ViewGroup) oldParent).removeView(card);
      }
      LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(-1, -2);
      llp.setMargins(0, this.dp(6), this.dp(30), 0);
      list.addView(card, llp);
   }

   private EditText buildInputRow(LinearLayout root, final long roomId) {
      LinearLayout inputRow = new LinearLayout(this.activity);
      inputRow.setOrientation(0);
      inputRow.setGravity(16);
      inputRow.setPadding(this.dp(14), this.dp(6), this.dp(14), this.dp(12));
      final EditText et = new EditText(this.activity);
      et.setHint(GmAdminPageText.inputHint());

      this.h.bindDraft(et, "admin_" + roomId);
      et.setTextColor(this.col(color.text));
      et.setHintTextColor(this.col(color.muted));
      et.setTextSize(13.0F);
      et.setBackgroundResource(drawable.bg_edit);
      et.setPadding(this.dp(12), this.dp(9), this.dp(12), this.dp(9));
      et.setMaxLines(4);
      inputRow.addView(et, new LinearLayout.LayoutParams(0, -2, 1.0F));
      final Button send = this.primaryButton(GmAdminPageText.sendButton(), this.col(color.onAccent));
      LinearLayout.LayoutParams slp3 = new LinearLayout.LayoutParams(-2, -2);
      slp3.setMarginStart(this.dp(8));
      inputRow.addView(send, slp3);
      root.addView(inputRow);

      if (isAdminBusy(roomId)) {
         send.setText("\u23f8");
         send.setContentDescription(GmAdminPageText.pauseDescription());
      }
      send.setOnClickListener((v) -> {
         if (isAdminBusy(roomId)) {
            this.h.adminGeneratingStop().set(true);
            this.showToast(GmAdminPageText.pausedToast());
            send.setText(GmAdminPageText.pausingLabel());
            return;
         }
         String text = et.getText() == null ? "" : et.getText().toString().trim();
         if (text.isEmpty()) return;
         et.setText("");
         this.h.sendToAdmin(text);
      });
      return et;
   }

   private boolean isAdminBusy(long roomId) {
      java.util.concurrent.atomic.AtomicBoolean stop = this.h.adminGeneratingStop();
      return this.h.adminGeneratingRoomId() == roomId && stop != null && !stop.get();
   }
}
