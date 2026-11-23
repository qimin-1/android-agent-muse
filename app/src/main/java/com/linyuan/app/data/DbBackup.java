package com.linyuan.app.data;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.util.Base64;
import android.util.JsonReader;
import android.util.JsonToken;
import android.util.JsonWriter;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 整库备份/恢复：把若干张表导成 JSON，再按行插回去（已存在的 id 跳过）。
 * 备份是"统一所有数据"（用户 2026-10-13：备份/发微信按钮管全部，不只记忆库）。
 * 感知树（含归档）也在里面——档案本身就是数据，丢了不可逆。
 */
public final class DbBackup {

    private static final String[] TABLES = {"memories", "knowledge", "messages", "user_docs",
            "perception_nodes", "perception_archive", "diary", "web_links",
            "conversation_bindings", "dsh_tasks"};

    public interface Host {
        SQLiteDatabase writable();

        SQLiteDatabase readable();

        int dbVersion();

        List<AppDatabase.UserDoc> userDocs();

        String userDocContent(long id);

        boolean ftsReady();
    }

    private DbBackup() { }

    public static int[] export(Host host, OutputStream os) throws Exception {
        int[] counts = new int[TABLES.length];
        JsonWriter w = new JsonWriter(new OutputStreamWriter(os, "UTF-8"));
        try {
            SQLiteDatabase d = host.writable();
            d.beginTransactionNonExclusive();
            try {
                w.beginObject();
                w.name("app").value("linyuan");
                w.name("backup_version").value(1);
                w.name("exported_at").value(System.currentTimeMillis());
                w.name("db_version").value(host.dbVersion());
                w.name("tables").beginObject();
                for (int t = 0; t < TABLES.length; t++) {
                    if ("user_docs".equals(TABLES[t])) counts[t] = dumpUserDocs(host, w);
                    else counts[t] = dumpTable(d, w, TABLES[t]);
                }
                w.endObject();
                w.endObject();
                w.flush();
                d.setTransactionSuccessful();
            } finally {
                d.endTransaction();
            }
        } finally {
            try { w.close(); } catch (Exception ignored) {}
        }
        return counts;
    }

    private static int dumpTable(SQLiteDatabase d, JsonWriter w, String table) throws Exception {
        int count = 0;
        Cursor c = null;
        try {
            c = d.rawQuery("SELECT * FROM " + table, null);
            String[] names = c.getColumnNames();
            w.name(table).beginArray();
            while (c.moveToNext()) {
                w.beginObject();
                for (int i = 0; i < names.length; i++) {
                    w.name(names[i]);
                    switch (c.getType(i)) {
                        case Cursor.FIELD_TYPE_NULL:
                            w.nullValue();
                            break;
                        case Cursor.FIELD_TYPE_BLOB:
                            byte[] b = c.getBlob(i);
                            w.value(b == null ? null
                                    : Base64.encodeToString(b, Base64.NO_WRAP));
                            break;
                        case Cursor.FIELD_TYPE_INTEGER:
                            w.value(c.getLong(i));
                            break;
                        case Cursor.FIELD_TYPE_FLOAT:
                            w.value(c.getDouble(i));
                            break;
                        default:
                            w.value(c.getString(i));
                    }
                }
                w.endObject();
                count++;
            }
            w.endArray();
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) {}
        }
        return count;
    }

    private static int dumpUserDocs(Host host, JsonWriter w) throws Exception {
        int count = 0;
        List<AppDatabase.UserDoc> list = host.userDocs();
        w.name("user_docs").beginArray();
        for (AppDatabase.UserDoc d : list) {
            w.beginObject();
            w.name("id").value(d.id);
            w.name("title").value(d.title);
            w.name("content").value(host.userDocContent(d.id));
            w.name("source").value(d.source);
            w.name("created_at").value(d.createdAt);
            w.endObject();
            count++;
        }
        w.endArray();
        return count;
    }

    public static int[] restore(Host host, InputStream is) throws Exception {
        // out[0..N-1] = 每张表的恢复条数；out[N] = 跳过（已存在）；out[N+1] = 失败。
        final int N = TABLES.length;
        int[] out = new int[N + 2];
        JsonReader r = new JsonReader(new InputStreamReader(is, "UTF-8"));
        SQLiteDatabase d = host.writable();
        d.beginTransactionNonExclusive();
        try {
            r.beginObject();
            while (r.hasNext()) {
                String top = r.nextName();
                if ("tables".equals(top)) {
                    r.beginObject();
                    while (r.hasNext()) {
                        String name = r.nextName();
                        int idx = -1;
                        for (int t = 0; t < TABLES.length; t++) {
                            if (TABLES[t].equals(name)) idx = t;
                        }

                        String table = idx >= 0 ? TABLES[idx] : null;
                        Map<String, String> colTypes = table == null ? null : tableColumnTypes(host, table);
                        r.beginArray();
                        while (r.hasNext()) {
                            Map<String, Object> row = readRow(r);
                            if (table == null || colTypes.isEmpty()) continue;
                            int res = insertRow(d, table, colTypes, row);
                            if (res == 1) out[idx]++;
                            else if (res == 0) out[N]++;
                            else out[N + 1]++;
                        }
                        r.endArray();
                    }
                    r.endObject();
                } else {
                    r.skipValue();
                }
            }
            r.endObject();
            rebuildFts(host);
            d.setTransactionSuccessful();
        } finally {
            d.endTransaction();
            try { r.close(); } catch (Exception ignored) {}
        }
        return out;
    }

    private static int insertRow(SQLiteDatabase d, String table, Map<String, String> colTypes,
                                 Map<String, Object> row) {
        try {
            Object idv = row.get("id");
            if (idv != null) {
                Cursor c = null;
                try {
                    c = d.rawQuery("SELECT 1 FROM " + table + " WHERE id=?",
                            new String[]{String.valueOf(idv)});
                    if (c.moveToFirst()) return 0;
                } finally {
                    if (c != null) try { c.close(); } catch (Exception ignored) {}
                }
            }
            android.content.ContentValues cv = new android.content.ContentValues();
            for (Map.Entry<String, Object> e : row.entrySet()) {
                String col = e.getKey();
                if (!colTypes.containsKey(col)) continue;
                Object v = e.getValue();
                if (v == null) { cv.putNull(col); continue; }
                String type = colTypes.get(col);
                if (type != null && type.toUpperCase(Locale.US).contains("BLOB") && v instanceof String) {
                    try {
                        cv.put(col, Base64.decode((String) v, Base64.NO_WRAP));
                        continue;
                    } catch (Exception ignored) {  }
                }
                cv.put(col, String.valueOf(v));
            }
            if (cv.size() == 0) return -1;
            long rid = d.insertWithOnConflict(table, null, cv, SQLiteDatabase.CONFLICT_IGNORE);
            return rid > 0 ? 1 : -1;
        } catch (Exception e) {
            android.util.Log.w("VC_DB", DbBackupText.restoreRowFailed(table, e.getMessage()));
            return -1;
        }
    }

    private static Map<String, String> tableColumnTypes(Host host, String table) {
        Map<String, String> m = new LinkedHashMap<>();
        Cursor c = null;
        try {
            c = host.readable().rawQuery("PRAGMA table_info(" + table + ")", null);
            while (c.moveToNext()) m.put(c.getString(1), c.getString(2) == null ? "" : c.getString(2));
        } catch (Exception ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) {}
        }
        return m;
    }

    private static Map<String, Object> readRow(JsonReader r) throws Exception {
        Map<String, Object> m = new LinkedHashMap<>();
        r.beginObject();
        while (r.hasNext()) {
            String k = r.nextName();
            JsonToken t = r.peek();
            if (t == JsonToken.NULL) { r.nextNull(); m.put(k, null); }
            else if (t == JsonToken.BOOLEAN) m.put(k, r.nextBoolean() ? "1" : "0");
            else m.put(k, r.nextString());
        }
        r.endObject();
        return m;
    }

    private static void rebuildFts(Host host) {
        if (!host.ftsReady()) return;
        try {
            host.writable().execSQL("DELETE FROM memories_fts");
            host.writable().execSQL(
                    "INSERT INTO memories_fts(rowid, content, category) SELECT id, content, category FROM memories");
        } catch (Exception ignored) {}
        try {
            host.writable().execSQL("DELETE FROM messages_fts");
            host.writable().execSQL(
                    "INSERT INTO messages_fts(rowid, content) SELECT id, content FROM messages");
        } catch (Exception ignored) {}
        try {
            host.writable().execSQL("DELETE FROM knowledge_fts");
            host.writable().execSQL(
                    "INSERT INTO knowledge_fts(rowid, chunk) SELECT id, chunk FROM knowledge");
        } catch (Exception ignored) {}
    }
}
