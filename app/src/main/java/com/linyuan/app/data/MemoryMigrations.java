package com.linyuan.app.data;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.linyuan.app.perception.MemoryDim;

import java.util.ArrayList;
import java.util.List;

/** 记忆维度的历史数据迁移（V3-017 从 MemoryStore 外提，SQL 与判据逐字不变）。 */
final class MemoryMigrations {

    private MemoryMigrations() { }

    /** 用户维度旧分类 → 长期记忆池（store='memory' + 归一化分类）。 */
    static int migrateUserDimToLongTerm(AppDatabase db) {
        SQLiteDatabase d = db.getWritableDatabase();
        int moved = 0;
        d.beginTransaction();
        try {
            Cursor c = d.rawQuery(
                    "SELECT id, COALESCE(category,'') FROM memories "
                            + "WHERE COALESCE(store,'memory')='user' OR (COALESCE(store,'memory')='memory' "
                            + "AND COALESCE(category,'') IN ('画像','工作','经验'))", null);
            List<long[]> ids = new ArrayList<>();
            List<String> cats = new ArrayList<>();
            while (c.moveToNext()) {
                ids.add(new long[]{c.getLong(0)});
                cats.add(c.getString(1));
            }
            c.close();
            for (int i = 0; i < ids.size(); i++) {
                ContentValues v = new ContentValues();
                v.put("store", "memory");
                v.put("category", MemoryDim.normalizeUser(cats.get(i)));
                d.update("memories", v, "id=?", new String[]{String.valueOf(ids.get(i)[0])});
                moved++;
            }
            d.setTransactionSuccessful();
        } finally {
            d.endTransaction();
        }
        return moved;
    }

    /** 旧「自述」分类 → 「身份」。 */
    static int migrateSelfDim(AppDatabase db) {
        SQLiteDatabase d = db.getWritableDatabase();
        int moved = 0;
        d.beginTransaction();
        try {
            Cursor c = d.rawQuery(
                    "SELECT id FROM memories WHERE COALESCE(category,'')='自述'", null);
            List<Long> ids = new ArrayList<>();
            while (c.moveToNext()) {
                ids.add(c.getLong(0));
            }
            c.close();
            for (Long id : ids) {
                ContentValues v = new ContentValues();
                v.put("category", "身份");
                d.update("memories", v, "id=?", new String[]{String.valueOf(id)});
                moved++;
            }
            d.setTransactionSuccessful();
        } finally {
            d.endTransaction();
        }
        return moved;
    }

    /**
     * 把**错落进用户记忆的自述条目**归位到 store='self'。
     *
     * <p>成因：MemoryConsolidator 落库时漏传模型的 store 判定，4 参 insertMemory 走
     * autoStoreFor() 兜底恒定返回 "memory"，于是"关于你自己"的内容全进了用户记忆池，
     * 提示词里那块"你自己的笔记"永远是空的（2026-10-13 修复代码，这里补历史数据）。
     *
     * <p>判据只认**无歧义**的自述维度名：成长/关系/世界观/好奇/创意/价值/情感/预测/存在。
     * 这 9 个在用户侧不可达 —— normalizeUser() 会把它们全部映射成"笔记"，不可能被写成 category；
     * "身份"两边同名（既可能是用户身份也可能是它自己的身份），无法判断，**不动**。
     * 只动 store='memory' 的行，asst:* 与 user 一概不碰。
     */
    static int migrateMisstoredSelfMemories(AppDatabase db) {
        int moved = 0;
        SQLiteDatabase d = db.getWritableDatabase();
        String[] selfOnly = {"成长", "关系", "世界观", "好奇", "创意", "价值", "情感", "预测", "存在"};
        StringBuilder ph = new StringBuilder();
        for (String s : selfOnly) {
            if (ph.length() > 0) {
                ph.append(',');
            }
            ph.append('?');
        }
        d.beginTransaction();
        try {
            List<Long> ids = new ArrayList<>();
            Cursor c = d.rawQuery(
                    "SELECT id FROM memories WHERE COALESCE(store,'memory')='memory'"
                            + " AND COALESCE(category,'') IN (" + ph + ")", selfOnly);
            while (c.moveToNext()) {
                ids.add(c.getLong(0));
            }
            c.close();
            for (Long id : ids) {
                ContentValues v = new ContentValues();
                v.put("store", "self");
                d.update("memories", v, "id=?", new String[]{String.valueOf(id)});
                moved++;
            }
            d.setTransactionSuccessful();
        } finally {
            d.endTransaction();
        }
        return moved;
    }
}