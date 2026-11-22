package com.linyuan.app.groupchat;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.AppDatabase;

/**
 * 管理员那一套的运行参数：第 327 轮从 GroupChatManager 原样搬出的五个方法。
 *
 * <p>四件事：按房间的 GmAdminConfig 覆盖全局模型/Key/地址（并同步 chatBaseUrl/chatModel，否则 AiClient 会
 * 一直用默认服务商）；工具轮数跟全局同一个值（缺省 500）；上下文上限固定；发言限制带六项夹取（防止配置
 * 被改成 0 或天文数字把讨论拖死）。
 *
 * <p>设置从 host 实时读（设置页改了立刻生效），配置行从 db 读；读配置失败按默认值继续，不抛。
 */
final class GmAdminConfigResolver {

   private final GroupChatManager host;
   private final AppDatabase db;

   GmAdminConfigResolver(GroupChatManager host, AppDatabase db) {
      this.host = host;
      this.db = db;
   }

   private static final int ADMIN_MAX_OUTPUT_FIXED = 110000;

   AppSettings adminSettings(long roomId) {
      AppDatabase.GmAdminConfig cfg = this.db.getGmAdminConfig(roomId);
      AppSettings st = new AppSettings();
      st.baseUrl = this.host.settings.baseUrl;
      st.apiKey = this.host.settings.apiKey;
      st.model = this.host.settings.model;

      st.temperature = "1.0";

      st.maxTokens = String.valueOf(ADMIN_MAX_OUTPUT_FIXED);
      st.enableThinking = true;
      st.webSearchEnabled = this.host.settings.webSearchEnabled;
      if (cfg.baseUrl != null && !cfg.baseUrl.isEmpty()) st.baseUrl = cfg.baseUrl;
      if (cfg.apiKey != null && !cfg.apiKey.isEmpty()) st.apiKey = cfg.apiKey;
      if (cfg.model != null && !cfg.model.isEmpty()) st.model = cfg.model;
      // AiClient 取的是 chatBaseUrl/chatModel（非空优先），不跟着写就会一直用默认服务商
      st.chatBaseUrl = st.baseUrl;
      st.chatApiKey = st.apiKey;
      st.chatModel = st.model;

      st.thinkLevel = cfg.thinkLevel;
      if (cfg.thinkLevel < 0 && this.host.settings.thinkLevel >= 0) st.thinkLevel = this.host.settings.thinkLevel;
      return st;
   }

   int adminIters(AppSettings st) {
      if (st != null && st.maxToolIterations > 0) return st.maxToolIterations;
      return this.host.settings != null && this.host.settings.maxToolIterations > 0
              ? this.host.settings.maxToolIterations : 500;
   }

   int adminContextLimit(long roomId) {
      return GroupChatManager.ADMIN_CONTEXT_FIXED;
   }

   AiClient.SpeakLimits speakLimitsFor(long roomId) {
      AiClient.SpeakLimits lim = AiClient.SpeakLimits.defaults();
      try {
         AppDatabase.GmAdminConfig cfg = this.db.getGmAdminConfig(roomId);
         if (cfg != null) {
            lim.repeatMinChars = cfg.repeatMinChars;
            lim.repeatLen = cfg.repeatLen;
            lim.repeatWindow = cfg.repeatWindow;
            lim.repeatMax = cfg.repeatMax;
            lim.toolMaxIter = cfg.toolMaxIter;
            lim.repeatRetry = cfg.repeatRetry;
         }
      } catch (Exception ignored) { }

      lim.repeatMinChars = Math.max(500, Math.min(200000, lim.repeatMinChars));
      lim.repeatLen = Math.max(100, Math.min(20000, lim.repeatLen));
      lim.repeatWindow = Math.max(lim.repeatLen * 3, Math.min(200000, lim.repeatWindow));
      lim.repeatMax = Math.max(2, Math.min(100, lim.repeatMax));
      lim.toolMaxIter = Math.max(1, Math.min(100, lim.toolMaxIter));
      lim.repeatRetry = Math.max(0, Math.min(10, lim.repeatRetry));
      return lim;
   }
}
