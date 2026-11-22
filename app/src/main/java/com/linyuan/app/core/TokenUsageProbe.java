package com.linyuan.app.core;

import com.linyuan.app.data.AppDatabase;

import java.util.List;

/**
 * 上下文用量实测：找出最近一条用户消息，再按「真正会发出去的东西」逐项取 token 数。
 *
 * <p>各项彼此独立：某一项取数失败只把那一项记 0，其余照常，整块不会因此空掉。
 * 取数期间由调用方通过 {@link Source#beginPreview()} / {@link Source#endPreview()}
 * 关掉检索与台账副作用 —— 这里只负责顺序与兜底。
 */
public final class TokenUsageProbe {

   private TokenUsageProbe() { }

   public interface Source {
      List<AppDatabase.MessageItem> messages(long convId);
      void beginPreview();
      void endPreview();
      int awarenessTokens();
      int systemPromptTokens(String lastUserText);
      boolean keywordOnlyKnowledge();
      int longTermBlockTokens();
      int selfBlockTokens(int selfBudgetTokens);
      int toolDefinitionTokens();
      int historyTokens(long lastUserId);
      int userMessageTokens(String lastUserText);
   }

   public static final class Result {
      public String lastUserText = "";
      public long lastUserId = 0L;
      public int sysTokens;
      public int awarenessTokens;
      public int toolsTokens;
      public int historyTokens;
      public int userTokens;
      public int longTermBlock;
      public int selfBlock;
      public boolean keywordOnlyKnowledge;
   }

   public static Result measure(Source src, long convId, int selfBudgetTokens) {
      Result r = new Result();
      List<AppDatabase.MessageItem> all = src.messages(convId);
      for (int i = all.size() - 1; i >= 0; i--) {
         if ("user".equals(all.get(i).role)) {
            r.lastUserText = all.get(i).content;
            r.lastUserId = all.get(i).id;
            break;
         }
      }
      if (r.lastUserText == null) r.lastUserText = "";

      src.beginPreview();
      try {
         try { r.awarenessTokens = src.awarenessTokens(); } catch (Throwable ignored) { }
         r.sysTokens = src.systemPromptTokens(r.lastUserText);
         r.keywordOnlyKnowledge = src.keywordOnlyKnowledge();
         try { r.longTermBlock = src.longTermBlockTokens(); } catch (Exception ignored) { }
         try { r.selfBlock = src.selfBlockTokens(selfBudgetTokens); } catch (Exception ignored) { }
         try { r.toolsTokens = src.toolDefinitionTokens(); } catch (Exception ignored) { }
         try { r.historyTokens = src.historyTokens(r.lastUserId); } catch (Exception ignored) { }
         r.userTokens = src.userMessageTokens(r.lastUserText);
      } finally {
         src.endPreview();
      }
      return r;
   }
}