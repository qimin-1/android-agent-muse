package com.linyuan.app.groupchat;

import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R.color;
import com.linyuan.app.R.drawable;
import com.linyuan.app.ai.AiClient;
import com.linyuan.app.ai.ReasoningNegotiator;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.AppDatabase;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;

/** 导出流水线：选模型 → 确认参数 → 后台提炼 → 落库与存盘；也负责「全部对话原文」导出。 */
final class GmExportFlow {

   interface Host {
      android.app.Activity activity();
      android.os.Handler ui();
      AppDatabase db();
      AppSettings settings();
      long currentRoomId();
      ExecutorService executor();
      void bgExecute(Runnable task);
      void beginBgWork(String who);
      void endBgWork(String who);
      void postRenderChat();
      void showToast(String text);
      void showActionSheet(String title, String[] opts, java.util.function.IntConsumer onPick);
      void showStyledListPicker(View anchor, String title, String[] items, String[] subs,
                                int currentIndex, java.util.function.IntConsumer onPick);
      File saveTextToDownloads(String fileName, String content);
      void showPlanReadyDialog(long docId);
      void refineLiveReset();
      void refineLiveAppend(String text);
      void setRefineRoomId(long roomId);
      AtomicBoolean exportCancel();
      boolean exportRunning();
      void setExportRunning(boolean running);
      long exportLiveRoomId();
      void setExportLiveRoomId(long roomId);
      int exportThinkLevel();
      void setExportThinkLevel(int level);
      Button ghostButton(String text);
      Button primaryButton(String text, int color);
      Dialog showDialog(View box);
   }

   private final Host h;
   private final android.app.Activity activity;
   private final GmUiKit kit;

   GmExportFlow(Host h, android.app.Activity activity, GmUiKit kit) {
      this.h = h;
      this.activity = activity;
      this.kit = kit;
   }

   private int dp(int v) { return kit.dp(v); }
   private int col(int res) { return kit.col(res); }
   private Button ghostButton(String t) { return kit.ghostButton(t); }
   private Button primaryButton(String t, int c) { return kit.primaryButton(t, c); }
   private Dialog showDialog(View box) { return kit.showDialog(box); }

   void saveExportToDownloads(final String fileBase, final String content, final String what) {
      final long roomId = this.h.currentRoomId();
      this.h.showToast(GmExportText.generating(what));
      this.h.bgExecute(() -> {
         String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.CHINA).format(new Date());
         String safe = (fileBase == null ? GmExportText.exportFallback() : fileBase).replaceAll("[\\\\/:*?\"<>|]", "_");
         String fileName = safe + "_" + stamp + ".txt";
         final File out = this.h.saveTextToDownloads(fileName, content == null ? "" : content);
         this.h.ui().post(() -> {
            if (this.activity.isFinishing() || this.activity.isDestroyed()) return;
            if (out == null) {
               this.h.showToast(GmExportText.saveFailed());
            } else {
               this.h.showToast(GmExportText.savedTo(fileName, content.length()));

               if (this.h.currentRoomId() == roomId) this.h.postRenderChat();
            }
         });
      });
   }

   long estimateExportTokens() {
      try {
         long total = 0L;
         for (AppDatabase.GmMessage m : this.h.db().listGmMessages(this.h.currentRoomId(), 1000000)) {
            if ("system".equals(m.kind)) continue;

            String c = AiClient.stripMarkersPublic(m.content).trim();
            if (c.isEmpty()) continue;
            total += AiClient.estimateTokensText(c) + 8L;
         }
         return total;
      } catch (Exception e) {
         return 0L;
      }
   }

   void pickModelThenExport(Long reExportOf) {
      if (this.h.currentRoomId() > 0L) {
         List<AppDatabase.GmProvider> providers = this.h.db().listGmProviders();
         if (providers.isEmpty()) {

            String gKey = this.h.settings().chatApiKey == null ? "" : this.h.settings().chatApiKey.trim();
            if (gKey.isEmpty()) gKey = this.apiKeyFallbackFor(this.h.settings().chatBaseUrl);
            if (gKey.isEmpty()) {
               this.h.showToast(GmExportText.noApiKey());
               return;
            }
            this.confirmExport(reExportOf, this.h.settings().chatBaseUrl, gKey, this.isBlankSafe(this.h.settings().chatModel) ? GmExportText.defaultModel() : this.h.settings().chatModel);
         } else {
            List<String[]> items = new ArrayList();

            for(AppDatabase.GmProvider p : providers) {

               String provKey = p.apiKey == null ? "" : p.apiKey.trim();
               if (provKey.isEmpty()) {
                  provKey = this.apiKeyFallbackFor(p.baseUrl);
               }
               for(String m : p.modelList()) {
                  if (m != null && !m.trim().isEmpty()) {
                     items.add(new String[]{p.name + " / " + m, p.baseUrl, provKey, m});
                  }
               }
            }

            if (items.isEmpty()) {
               this.h.showToast(GmExportText.noModelsInProviders());
            } else {
               String[] names = new String[items.size()];
               String[] subs = new String[items.size()];

               for(int i = 0; i < items.size(); ++i) {
                  names[i] = GmExportText.modelOptionName(((String[])items.get(i))[0]);
                  subs[i] = GmExportText.modelOptionSub();
               }

               this.h.showStyledListPicker((View)null, GmExportText.pickerTitle(), names, subs, -1, (which) -> {
                  String[] it = (String[])items.get(which);

                  if (it[2] == null || it[2].trim().isEmpty()) {
                     this.h.showToast(GmExportText.providerKeyMissing());
                     return;
                  }
                  this.confirmExport(reExportOf, it[1], it[2], it[3]);
               });
            }
         }
      }
   }

   String apiKeyFallbackFor(String baseUrl) {
      String want = baseUrl == null ? "" : baseUrl.trim();
      if (want.isEmpty()) return "";
      while (want.endsWith("/")) want = want.substring(0, want.length() - 1);
      try {
         for (AppDatabase.GmMember m : this.h.db().listGmMembers(this.h.currentRoomId())) {
            String b = m.baseUrl == null ? "" : m.baseUrl.trim();
            while (b.endsWith("/")) b = b.substring(0, b.length() - 1);
            if (!b.equals(want)) continue;
            String k = m.apiKey == null ? "" : m.apiKey.trim();
            if (!k.isEmpty()) return k;
         }
      } catch (Exception ignored) { }
      String gb = this.h.settings().chatBaseUrl == null ? "" : this.h.settings().chatBaseUrl.trim();
      while (gb.endsWith("/")) gb = gb.substring(0, gb.length() - 1);
      if (gb.equals(want)) {
         String gk = this.h.settings().chatApiKey == null ? "" : this.h.settings().chatApiKey.trim();
         if (!gk.isEmpty()) return gk;
      }
      return "";
   }

   boolean isBlankSafe(String s) {
      return s == null || s.trim().isEmpty();
   }

   void confirmExport(Long reExportOf, String baseUrl, String apiKey, String model) {
      boolean[] var10000 = new boolean[]{false};
      LinearLayout box = buildExportConfirmBox(reExportOf, model);
      CheckBox keepRawCb = addKeepRawCheckBox(box);
      final int[] thinkSel = new int[]{this.h.exportThinkLevel()};
      addThinkLevelRow(box, thinkSel);
      ExportButtons btns = addExportConfirmButtons(box);
      Dialog dlg = this.showDialog(box);
      wireExportConfirm(dlg, btns, keepRawCb, reExportOf, baseUrl, apiKey, model);
   }

   private LinearLayout buildExportConfirmBox(Long reExportOf, String model) {
      LinearLayout box = new LinearLayout(this.activity);
      box.setOrientation(1);
      GradientDrawable bg = new GradientDrawable();
      bg.setColor(this.col(color.surface));
      bg.setCornerRadius((float)this.dp(20));
      bg.setStroke(this.dp(1), this.col(color.border));
      box.setBackground(bg);
      box.setPadding(this.dp(18), this.dp(18), this.dp(18), this.dp(14));
      TextView h = new TextView(this.activity);
      h.setText(GmExportText.dialogTitle(reExportOf != null));
      h.setTextColor(this.col(color.text));
      h.setTextSize(16.0F);
      h.setTypeface((Typeface)null, 1);
      box.addView(h);
      TextView tip = new TextView(this.activity);

      long approxTok = this.estimateExportTokens();
      String sizeWarn = "";
      if (approxTok > 200000) {
         sizeWarn = GmExportText.sizeWarn(approxTok / 10000);
      }

      String replaceWarn = reExportOf == null ? "" : GmExportText.replaceWarn();
      tip.setText(GmExportText.tip(model, replaceWarn, sizeWarn));
      tip.setTextColor(this.col(color.muted));
      tip.setTextSize(12.0F);
      tip.setLineSpacing((float)this.dp(3), 1.0F);
      tip.setPadding(0, this.dp(8), 0, 0);
      box.addView(tip);
      return box;
   }

   private CheckBox addKeepRawCheckBox(LinearLayout box) {
      CheckBox keepRawCb = new CheckBox(this.activity);
      keepRawCb.setText(GmExportText.keepRawLabel());
      keepRawCb.setTextColor(this.col(color.text));
      keepRawCb.setTextSize(12.0F);
      keepRawCb.setChecked(false);
      LinearLayout.LayoutParams cblp = new LinearLayout.LayoutParams(-1, -2);
      cblp.setMargins(0, this.dp(10), 0, 0);
      box.addView(keepRawCb, cblp);
      return keepRawCb;
   }

   private void addThinkLevelRow(LinearLayout box, int[] thinkSel) {
      TextView thinkLbl = new TextView(this.activity);
      thinkLbl.setText(GmExportText.thinkLabel());
      thinkLbl.setTextColor(this.col(color.muted));
      thinkLbl.setTextSize(11.0F);
      LinearLayout.LayoutParams tllp = new LinearLayout.LayoutParams(-1, -2);
      tllp.setMargins(0, this.dp(12), 0, 0);
      box.addView(thinkLbl, tllp);
      LinearLayout thinkRow = new LinearLayout(this.activity);
      thinkRow.setOrientation(0);
      LinearLayout.LayoutParams trlp = new LinearLayout.LayoutParams(-1, -2);
      trlp.setMargins(0, this.dp(4), 0, 0);
      thinkRow.setLayoutParams(trlp);

      final Button[] thinkBtns = new Button[ReasoningNegotiator.LEVEL_COUNT];
      for (int ti = 0; ti < thinkBtns.length; ti++) {
         final int idx = ti;
         Button b = this.ghostButton(ReasoningNegotiator.levelName(ti));
         thinkBtns[ti] = b;
         LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, this.dp(40), 1.0F);
         if (ti > 0) blp.setMarginStart(this.dp(4));
         b.setOnClickListener((v) -> {
            thinkSel[0] = idx;
            this.h.setExportThinkLevel(idx);
            for (int k = 0; k < thinkBtns.length; k++) {
               thinkBtns[k].setBackgroundResource(k == idx ? drawable.btn_primary : drawable.btn_ghost);
               thinkBtns[k].setTextColor(k == idx ? this.col(color.onAccent) : this.col(color.text));
            }
         });
         thinkRow.addView(b, blp);
      }
      thinkBtns[thinkSel[0]].setBackgroundResource(drawable.btn_primary);
      thinkBtns[thinkSel[0]].setTextColor(this.col(color.onAccent));
      box.addView(thinkRow);
   }

   private ExportButtons addExportConfirmButtons(LinearLayout box) {
      LinearLayout row = new LinearLayout(this.activity);
      row.setGravity(8388613);
      LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
      rlp.setMargins(0, this.dp(14), 0, 0);
      row.setLayoutParams(rlp);
      Button cancel = this.ghostButton(GmShellText.cancelLabel());
      Button ok = this.primaryButton(GmExportText.startButton(), this.col(color.onAccent));
      row.addView(cancel);
      LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(-2, -2);
      olp.setMarginStart(this.dp(8));
      row.addView(ok, olp);
      box.addView(row);
      return new ExportButtons(cancel, ok);
   }

   private void wireExportConfirm(Dialog dlg, ExportButtons btns, CheckBox keepRawCb, Long reExportOf,
                                   String baseUrl, String apiKey, String model) {
      Button cancel = btns.cancel;
      Button ok = btns.ok;
      cancel.setOnClickListener((v) -> dlg.dismiss());
      ok.setOnClickListener((v) -> {
         boolean keep = keepRawCb.isChecked();
         dlg.dismiss();
         this.runExport(reExportOf, baseUrl, apiKey, model, keep);
      });
   }

   private static final class ExportButtons {
      final Button cancel;
      final Button ok;

      ExportButtons(Button cancel, Button ok) {
         this.cancel = cancel;
         this.ok = ok;
      }
   }

   void runExport(Long reExportOf, String baseUrl, String apiKey, String model, boolean keepRawInDoc) {
      AppDatabase.GmRoom room = this.h.db().getGmRoom(this.h.currentRoomId());
      if (room != null) {

         List<AppDatabase.GmMessage> msgs = this.h.db().listGmMessages(this.h.currentRoomId(), 1000000);
         if (msgs.isEmpty()) {
            this.h.showToast(GmExportText.noDiscussion());
         } else if (this.h.exportRunning()) {

            this.showExportBusyToast();
         } else {
            long roomId = this.h.currentRoomId();
            String roomTitle = room.title == null ? GmExportText.roomFallback() : room.title;
            this.beginExportRun(roomId, model);

            this.h.postRenderChat();
            this.h.bgExecute(() -> this.exportInBackground(reExportOf, baseUrl, apiKey, model, keepRawInDoc, roomId, roomTitle, msgs));
         }
      }
   }

   private void showExportBusyToast() {
      AppDatabase.GmRoom busy = this.h.db().getGmRoom(this.h.exportLiveRoomId());
      this.h.showToast(GmExportText.busyMessage(busy == null ? null : busy.title));
   }

   private void beginExportRun(long roomId, String model) {
      this.h.showToast(GmExportText.running(model));
      this.h.db().setGmRoomExportState(roomId, "running", model);
      this.h.refineLiveReset();
      this.h.setRefineRoomId(roomId);
      this.h.exportCancel().set(false);
      this.h.setExportRunning(true);
      this.h.setExportLiveRoomId(roomId);
   }

   private void exportInBackground(Long reExportOf, String baseUrl, String apiKey, String model,
                                   boolean keepRawInDoc, long roomId, String roomTitle,
                                   List<AppDatabase.GmMessage> msgs) {
      this.h.beginBgWork("export");
      try {
         this.runExportInBackground(reExportOf, baseUrl, apiKey, model, keepRawInDoc, roomId, roomTitle, msgs);
      } catch (Exception e) {
         if (this.h.exportCancel().get()) { this.h.db().setGmRoomExportState(roomId, "idle", null); this.h.postRenderChat(); return; }
         String err = e.getMessage();
         this.h.db().setGmRoomExportState(roomId, "failed", err);
         this.h.ui().post(() -> { this.h.showToast(GmExportText.exportFailed(err)); this.h.postRenderChat(); });
      } finally {
         this.h.setExportRunning(false);
         this.h.setExportLiveRoomId(0L);
         this.h.endBgWork("discuss");
      }
   }

   private void runExportInBackground(Long reExportOf, String baseUrl, String apiKey, String model,
                                      boolean keepRawInDoc, long roomId, String roomTitle,
                                      List<AppDatabase.GmMessage> msgs) {
      String docRoleSpeech = this.findDocRoleSpeech(msgs);
      String discussion = this.buildDiscussionLog(msgs);

      String plan;
      try {
         plan = AiClient.buildImplementationDoc(model, baseUrl, apiKey, roomTitle, docRoleSpeech, discussion, this.h.exportCancel(), this.h.exportThinkLevel(), this.buildExportStreamListener());
      } catch (Exception e) {
         if (this.h.exportCancel().get()) { this.h.db().setGmRoomExportState(roomId, "idle", null); this.h.postRenderChat(); return; }
         Log.w("VC_EXPORT", GmExportText.refineLog(e.getMessage()));
         String err = e.getMessage();
         this.h.db().setGmRoomExportState(roomId, "failed", err);
         this.h.ui().post(() -> { this.h.showToast(GmExportText.refineFailed(err)); this.h.postRenderChat(); });
         return;
      }

      if (this.h.exportCancel().get()) {
         this.h.db().setGmRoomExportState(roomId, "idle", null);
         this.h.postRenderChat();
         return;
      }

      this.saveExportResult(reExportOf, model, keepRawInDoc, roomId, roomTitle, plan, discussion);
   }

   private String findDocRoleSpeech(List<AppDatabase.GmMessage> msgs) {
      String docRoleSpeech = "";

      for(int i = msgs.size() - 1; i >= 0; --i) {
         AppDatabase.GmMessage m = (AppDatabase.GmMessage)msgs.get(i);
         if (m.speaker != null && m.speaker.contains(GmExportText.docRoleName()) && m.content != null && m.content.length() > 200) {

            docRoleSpeech = AiClient.stripMarkersPublic(m.content);
            break;
         }
      }
      return docRoleSpeech;
   }

   private String buildDiscussionLog(List<AppDatabase.GmMessage> msgs) {
      StringBuilder log = new StringBuilder();

      for(AppDatabase.GmMessage m : msgs) {
         if (!"system".equals(m.kind)) {

            String body = AiClient.stripMarkersPublic(m.content).trim();
            if (body.isEmpty()) continue;
            log.append("[").append(m.speaker == null ? GmExportText.memberFallback() : m.speaker).append("] ")
                    .append(body).append("\n\n");
         }
      }
      return log.toString();
   }

   private AiClient.StreamListener buildExportStreamListener() {
      return new AiClient.StreamListener() {
         public void onReasoningDelta(String delta) {
            GmExportFlow.this.h.refineLiveAppend("💭 " + delta);
         }
         public void onContentDelta(String delta) {
            GmExportFlow.this.h.refineLiveAppend(delta);
         }
         public void onToolStart(String name, String argSummary) {
            GmExportFlow.this.h.refineLiveAppend(GmExportText.toolCall(name));
         }
         public void onToolEnd(String name, String resultSummary) {
            GmExportFlow.this.h.refineLiveAppend(GmExportText.toolReturn(name));
         }
      };
   }

   private void saveExportResult(Long reExportOf, String model, boolean keepRawInDoc, long roomId,
                                 String roomTitle, String plan, String discussion) {
      String title = GmExportText.planTitle(roomTitle);

      String body0 = keepRawInDoc ? plan.trim()
              + "\n\n---\n\n## Appendix: Full Discussion Transcript\n\n" + discussion : plan.trim();
      String full = body0;
      if (reExportOf != null) {
         this.h.db().deleteGmDoc(reExportOf);
      }

      long docId = this.h.db().insertGmDoc(roomId, title, full, model);
      this.h.db().setGmRoomExportState(roomId, "done", model);

      String outName = roomTitle.replaceAll("[\\\\/:*?\"<>|]", "_") + GmExportText.planFileSuffix()
              + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.CHINA).format(new Date()) + ".txt";
      final File savedFile = this.h.saveTextToDownloads(outName, full);
      final String savedName = savedFile == null ? null : outName;
      this.h.ui().post(() -> {
         this.h.db().insertGmMessage(roomId, 0L, GmShellText.systemRole(), "\ud83d\udcc4",
                 GmExportText.docCreated(model, full.length(), savedName),
                 false, "system", 0);
         this.h.postRenderChat();
         this.h.showPlanReadyDialog(docId);
      });
   }

   void exportFullTranscript() {
      long roomId = this.h.currentRoomId();
      if (roomId <= 0L) return;
      String doc = this.buildFullTranscript(roomId);
      if (doc.isEmpty()) { this.h.showToast(GmExportText.noTranscript()); return; }
      AppDatabase.GmRoom room = this.h.db().getGmRoom(roomId);
      String base = (room == null || room.title == null ? GmExportText.roomFallback() : room.title);
      String title = GmExportText.transcriptTitle(base);
      long docId = this.h.db().insertGmDoc(roomId, title, doc, GmExportText.transcriptModel());

      this.saveExportToDownloads(GmExportText.transcriptFileBase(base), doc, GmExportText.transcriptFileName());
      this.h.postRenderChat();
   }

   String buildFullTranscript(long roomId) {
      AppDatabase.GmRoom room = this.h.db().getGmRoom(roomId);
      String roomTitle = room == null || room.title == null ? GmExportText.roomFallback() : room.title;
      List<AppDatabase.GmMessage> msgs = this.h.db().listGmMessages(roomId, 100000);
      StringBuilder sb = new StringBuilder(GmExportText.transcriptHeader(roomTitle));
      SimpleDateFormat fmt = new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA);
      int n = 0;
      for (AppDatabase.GmMessage m : msgs) {
         String body = AiClient.stripMarkersPublic(m.content).trim();
         if (body.isEmpty()) continue;
         String who = m.speaker == null ? GmExportText.memberFallback() : m.speaker;
         sb.append(GmExportText.transcriptLine(m.seq, who, fmt.format(new Date(m.createdAt))));
         sb.append(body).append("\n\n---\n\n");
         n++;
      }
      return n == 0 ? "" : sb.toString();
   }

   void startExportFlow(Long reExportOf) {
      long roomId = this.h.currentRoomId();
      if (roomId <= 0L) return;

      String[] opts = GmExportText.options();
      this.h.showActionSheet(GmExportText.actionTitle(), opts, (w) -> {
         if (w == 0) this.pickModelThenExport(reExportOf);
         else this.exportFullTranscript();
      });
   }
}
