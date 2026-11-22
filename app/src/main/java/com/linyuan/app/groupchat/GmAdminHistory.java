package com.linyuan.app.groupchat;

import com.linyuan.app.data.AppDatabase;

import java.util.ArrayList;
import java.util.List;

/** 管理员对话的历史装配：跳过空消息，并去掉与本轮输入重复的最后一条用户消息。纯函数。 */
final class GmAdminHistory {

   private GmAdminHistory() { }

   static List<AppDatabase.MessageItem> build(List<AppDatabase.GmAdminMessage> messages, String userText) {
      List<AppDatabase.MessageItem> history = new ArrayList<>();
      if (messages == null) return history;
      for (AppDatabase.GmAdminMessage am : messages) {
         if (am.content == null || am.content.trim().isEmpty()) continue;
         history.add(new AppDatabase.MessageItem(
                 0L, "user".equals(am.role) ? "user" : "ai", am.content, null, am.createdAt));
      }
      if (!history.isEmpty()) {
         AppDatabase.MessageItem last = history.get(history.size() - 1);
         if ("user".equals(last.role) && userText != null
                 && userText.equals(last.content == null ? "" : last.content.trim())) {
            history.remove(history.size() - 1);
         }
      }
      return history;
   }
}