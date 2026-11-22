package com.linyuan.app.data;

import android.database.Cursor;

/** COUNT(*) 查询的公共收尾：取第一行第一列，出错一律回 0。 */
final class DbCount {

   private DbCount() { }

   static int query(AppDatabase db, String sql, String[] args) {
      Cursor c = null;
      try {
         c = db.getReadableDatabase().rawQuery(sql, args);
         if (c.moveToFirst()) return c.getInt(0);
      } catch (Exception ignored) {
      } finally {
         if (c != null) try { c.close(); } catch (Exception ignored) { }
      }
      return 0;
   }
}
