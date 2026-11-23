package com.linyuan.app.data;

import android.content.ContentValues;
import android.database.Cursor;

import java.util.ArrayList;
import java.util.List;

import com.linyuan.app.ai.ReasoningNegotiator;

/** gm_members 的读写与用量统计。 */
final class GmMemberStore {

    private final AppDatabase db;

    GmMemberStore(AppDatabase db) {
        this.db = db;
    }

    int syncGmMembersToProvider(long roomId, String baseUrl, String apiKey, String model) {
        ContentValues v = new ContentValues();
        if (baseUrl != null) v.put("base_url", baseUrl);
        if (apiKey != null) v.put("api_key", apiKey);
        if (model != null && !model.trim().isEmpty()) v.put("model", model.trim());
        return db.getWritableDatabase().update("gm_members", v, "room_id=?", new String[]{String.valueOf(roomId)});
    }
    int syncAllGmMembersToProvider(String baseUrl, String apiKey) {
        ContentValues v = new ContentValues();
        if (baseUrl != null) v.put("base_url", baseUrl);
        if (apiKey != null) v.put("api_key", apiKey);
        return db.getWritableDatabase().update("gm_members", v, null, null);
    }
    int syncGmMembersByBaseUrl(String oldBaseUrl, String newBaseUrl, String newApiKey) {
        if (oldBaseUrl == null || oldBaseUrl.trim().isEmpty()) return 0;
        ContentValues v = new ContentValues();
        if (newBaseUrl != null) v.put("base_url", newBaseUrl);
        if (newApiKey != null) v.put("api_key", newApiKey);
        return db.getWritableDatabase().update("gm_members", v,
                "base_url=?", new String[]{oldBaseUrl.trim()});
    }
    int countGmMembersByBaseUrl(String baseUrl) {
        if (baseUrl == null || baseUrl.trim().isEmpty()) return 0;
        Cursor c = db.getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM gm_members WHERE base_url=?", new String[]{baseUrl.trim()});
        int n = c.moveToFirst() ? c.getInt(0) : 0;
        c.close();
        return n;
    }
    void setGmMemberActive(long memberId, boolean active) {
        ContentValues v = new ContentValues();
        v.put("active", active ? 1 : 0);

        v.put("manual_standby", active ? 0 : 1);
        db.getWritableDatabase().update("gm_members", v, "id=?", new String[]{String.valueOf(memberId)});
    }
    void setGmMemberActiveBySystem(long memberId, boolean active) {
        ContentValues v = new ContentValues();
        v.put("active", active ? 1 : 0);
        db.getWritableDatabase().update("gm_members", v, "id=?", new String[]{String.valueOf(memberId)});
    }
    void setAllGmMembersActive(long roomId, boolean active) {
        ContentValues v = new ContentValues();
        v.put("active", active ? 1 : 0);
        v.put("manual_standby", active ? 0 : 1);
        db.getWritableDatabase().update("gm_members", v, "room_id=?", new String[]{String.valueOf(roomId)});
    }
    long insertGmMember(long roomId, String name, String avatar, String roleDesc, String prompt,
                              String model, String baseUrl, String apiKey, boolean canSearch, int maxMsgs) {
        return insertGmMember(roomId, name, avatar, roleDesc, prompt, model, baseUrl, apiKey, canSearch, maxMsgs, false);
    }
    long insertGmMember(long roomId, String name, String avatar, String roleDesc, String prompt,
                              String model, String baseUrl, String apiKey, boolean canSearch, int maxMsgs,
                              boolean isDefault, int phase) {
        long id = insertGmMember(roomId, name, avatar, roleDesc, prompt, model, baseUrl, apiKey, canSearch, maxMsgs, isDefault);
        if (id > 0 && phase != 0) {
            ContentValues pv = new ContentValues();
            pv.put("phase", phase);
            db.getWritableDatabase().update("gm_members", pv, "id=?", new String[]{String.valueOf(id)});
        }
        return id;
    }
    long insertGmMember(long roomId, String name, String avatar, String roleDesc, String prompt,
                              String model, String baseUrl, String apiKey, boolean canSearch, int maxMsgs,
                              boolean isDefault) {
        ContentValues v = new ContentValues();
        v.put("room_id", roomId);
        v.put("name", name);
        v.put("avatar", avatar);
        v.put("role_desc", roleDesc);
        v.put("prompt", prompt);
        v.put("model", model);
        v.put("base_url", baseUrl);
        v.put("api_key", apiKey);
        v.put("can_search", canSearch ? 1 : 0);
        v.put("max_msgs", maxMsgs);
        v.put("used_msgs", 0);
        v.put("used_tokens", 0);
        v.put("last_spoke_at", 0);
        v.put("injected", 0);

        v.put("think_level", 2);

        v.put("is_default", isDefault ? 1 : 0);
        v.put("created_at", System.currentTimeMillis());
        return db.getWritableDatabase().insert("gm_members", null, v);
    }
    void updateGmMember(AppDatabase.GmMember m) {
        ContentValues v = new ContentValues();
        v.put("name", m.name);
        v.put("avatar", m.avatar);
        v.put("role_desc", m.roleDesc);
        v.put("prompt", m.prompt);
        v.put("model", m.model);
        v.put("base_url", m.baseUrl);
        v.put("api_key", m.apiKey);
        v.put("can_search", m.canSearch ? 1 : 0);
        v.put("max_msgs", m.maxMsgs);
        v.put("think_level", m.thinkLevel);
        v.put("phase", m.phase);
        v.put("sort_order", m.sortOrder);
        db.getWritableDatabase().update("gm_members", v, "id=?", new String[]{String.valueOf(m.id)});
    }
    void setAllGmMembersThinkLevel(long roomId, int thinkLevel) {
        ContentValues v = new ContentValues();
        v.put("think_level", ReasoningNegotiator.clampLevel(thinkLevel));
        db.getWritableDatabase().update("gm_members", v, "room_id=?", new String[]{String.valueOf(roomId)});
    }
    int enableSearchForAllMembers() {
        ContentValues v = new ContentValues();
        v.put("can_search", 1);
        return db.getWritableDatabase().update("gm_members", v, "COALESCE(can_search,0)=0", null);
    }
    void setAllGmMembersMaxMsgs(long roomId, int maxMsgs) {
        ContentValues v = new ContentValues();
        v.put("max_msgs", maxMsgs);
        db.getWritableDatabase().update("gm_members", v, "room_id=?", new String[]{String.valueOf(roomId)});
    }
    void markGmMemberInjected(long memberId) {
        ContentValues v = new ContentValues();
        v.put("injected", 1);
        db.getWritableDatabase().update("gm_members", v, "id=?", new String[]{String.valueOf(memberId)});
    }
    void addGmMemberUsage(long memberId, int msgs, long tokens) {
        db.getWritableDatabase().execSQL(
                "UPDATE gm_members SET used_msgs = used_msgs + ?, used_tokens = used_tokens + ?, last_spoke_at = ? WHERE id = ?",
                new Object[]{msgs, tokens, System.currentTimeMillis(), memberId});
    }
    void deleteGmMember(long memberId) {
        db.getWritableDatabase().delete("gm_members", "id=?", new String[]{String.valueOf(memberId)});
    }
    List<AppDatabase.GmMember> listGmMembers(long roomId) {
        List<AppDatabase.GmMember> out = new ArrayList<>();
        Cursor c = db.getReadableDatabase().query("gm_members", null, "room_id=?",
                new String[]{String.valueOf(roomId)}, null, null, "id ASC");
        while (c.moveToNext()) out.add(cursorToGmMember(c));
        c.close();
        return out;
    }
    AppDatabase.GmMember getGmMember(long memberId) {
        Cursor c = db.getReadableDatabase().query("gm_members", null, "id=?",
                new String[]{String.valueOf(memberId)}, null, null, null);
        AppDatabase.GmMember m = c.moveToFirst() ? cursorToGmMember(c) : null;
        c.close();
        return m;
    }
    AppDatabase.GmMember cursorToGmMember(Cursor c) {
        AppDatabase.GmMember m = new AppDatabase.GmMember();
        m.id = c.getLong(c.getColumnIndexOrThrow("id"));
        m.roomId = c.getLong(c.getColumnIndexOrThrow("room_id"));
        m.name = c.getString(c.getColumnIndexOrThrow("name"));
        m.avatar = c.getString(c.getColumnIndexOrThrow("avatar"));
        m.roleDesc = c.getString(c.getColumnIndexOrThrow("role_desc"));
        m.prompt = c.getString(c.getColumnIndexOrThrow("prompt"));
        m.model = c.getString(c.getColumnIndexOrThrow("model"));
        m.baseUrl = c.getString(c.getColumnIndexOrThrow("base_url"));
        m.apiKey = c.getString(c.getColumnIndexOrThrow("api_key"));
        m.canSearch = c.getInt(c.getColumnIndexOrThrow("can_search")) == 1;
        m.maxMsgs = c.getInt(c.getColumnIndexOrThrow("max_msgs"));
        m.usedMsgs = c.getInt(c.getColumnIndexOrThrow("used_msgs"));
        m.usedTokens = c.getLong(c.getColumnIndexOrThrow("used_tokens"));
        m.lastSpokeAt = c.getLong(c.getColumnIndexOrThrow("last_spoke_at"));
        m.injected = c.getInt(c.getColumnIndexOrThrow("injected")) == 1;
        int tlIdx = c.getColumnIndex("think_level");
        m.thinkLevel = tlIdx >= 0 ? c.getInt(tlIdx) : 2;
        int acIdx = c.getColumnIndex("active");
        m.active = acIdx < 0 || c.getInt(acIdx) == 1;
        int dfIdx = c.getColumnIndex("is_default");
        m.isDefault = dfIdx >= 0 && c.getInt(dfIdx) == 1;
        int phIdx = c.getColumnIndex("phase");
        m.phase = phIdx >= 0 ? c.getInt(phIdx) : 0;
        int soIdx = c.getColumnIndex("sort_order");
        m.sortOrder = soIdx >= 0 ? c.getInt(soIdx) : 0;
        int msIdx = c.getColumnIndex("manual_standby");
        m.manualStandby = msIdx >= 0 && c.getInt(msIdx) == 1;
        int crIdx = c.getColumnIndex("confirmed_round");
        m.confirmedRound = crIdx >= 0 ? c.getInt(crIdx) : 0;
        m.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
        return m;
    }
    void setGmMemberConfirmedRound(long memberId, int round) {
        try {
            ContentValues v = new ContentValues();
            v.put("confirmed_round", Math.max(0, round));
            db.getWritableDatabase().update("gm_members", v, "id=?", new String[]{String.valueOf(memberId)});
        } catch (Exception e) {
            android.util.Log.w("VC_GM", GmMemberStoreText.confirmRoundFailed(e.getMessage()));
        }
    }}
