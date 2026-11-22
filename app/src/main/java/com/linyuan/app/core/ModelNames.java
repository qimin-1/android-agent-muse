package com.linyuan.app.core;

/** 模型名的短显示（档位卡等窄位置回显用）。 */
public final class ModelNames {

   private ModelNames() { }

   /** 去掉 "vendor/" 前缀、小写、超长截断。 */
   public static String shortName(String m) {
      if (m == null) return "";
      String s = m.trim();
      int i = s.lastIndexOf('/');
      if (i >= 0 && i < s.length() - 1) s = s.substring(i + 1);
      s = s.toLowerCase(java.util.Locale.ROOT);
      return s.length() > 18 ? s.substring(0, 18) + "…" : s;
   }
}
