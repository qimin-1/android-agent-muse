package com.linyuan.app.groupchat;

import com.linyuan.app.data.AppDatabase;

/** 服务商 baseUrl → 显示名；查不到或空地址就回显地址（空地址显示 "-"）。 */
final class GmProviderNames {

   private GmProviderNames() { }

   static String of(AppDatabase db, String baseUrl) {
      if (baseUrl == null || baseUrl.isEmpty()) return "-";
      try {
         for (AppDatabase.GmProvider p : db.listGmProviders()) {
            if (baseUrl.equals(p.baseUrl)) return p.name;
         }
      } catch (Exception ignored) { }
      return baseUrl;
   }
}
