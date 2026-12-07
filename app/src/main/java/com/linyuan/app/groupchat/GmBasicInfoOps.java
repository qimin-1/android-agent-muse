package com.linyuan.app.groupchat;

import com.linyuan.app.data.AppDatabase;

import org.json.JSONObject;

import java.util.List;
import java.util.Set;

/**
 * 基础信息公告的读与写（V3-032 从 GroupChatManager 外提）。
 *
 * <p>管理员的两个工具动作：`read_basic_info` 输出基础信息清单 + 其它需求房摘要 + 使用提示；
 * `apply_basic_info` 按 id 设置本群注入集合、落一条系统消息并回执。搬出时逐语句保留，
 * 管理器只留一行委托。
 */
final class GmBasicInfoOps {

    private GmBasicInfoOps() { }

    /** 读取：清单（带「已注入」标记）+ 其它需求房摘要 + 提示字段。 */
    static String read(AppDatabase db, long roomId) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\"basic_info\":[");
        try {
            List<AppDatabase.GmBasicInfo> all = db.listGmBasicInfo();
            Set<Long> injected = db.getInjectedBasicInfoIds(roomId);
            for (int i = 0; i < all.size(); i++) {
                AppDatabase.GmBasicInfo b = all.get(i);
                if (i > 0) {
                    sb.append(",");
                }
                sb.append(GmAdminJson.basicInfo(b.id, b.title, b.content, b.category,
                        injected.contains(b.id)));
            }
        } catch (Exception e) {
            android.util.Log.w("VC_GM", GmRunLog.adminReadBasicInfoFailed(e.getMessage()));
        }
        sb.append("],\"user_archive_demands\":[");
        try {
            List<AppDatabase.GmQaRoomBrief> briefs = db.searchGmQaRooms("", 100);
            boolean first = true;
            for (AppDatabase.GmQaRoomBrief b : briefs) {
                if (b.roomId == roomId) {
                    continue;
                }
                if (!first) {
                    sb.append(",");
                }
                first = false;
                sb.append(GmAdminJson.demand(b.roomId, b.roomTitle, b.pairCount, b.answeredCount));
            }
        } catch (Exception e) {
            android.util.Log.w("VC_GM", GmRunLog.adminReadArchiveFailed(e.getMessage()));
        }
        sb.append("],");
        sb.append(GmAdminJson.hintField());
        sb.append("}");
        return sb.toString();
    }

    /** 写入：设置注入集合、落系统消息（含增删统计与未命中提示）、回执 JSON。 */
    static String apply(GroupChatManager m, long roomId, JSONObject args) {
        try {
            if (args == null || !args.has("ids")) {
                return GmAdminJson.missingIdsError();
            }
            String idsStr = args.optString("ids", "").trim();
            Set<Long> want = com.linyuan.app.core.IdSetText.parse(idsStr);
            Set<Long> before = m.db.getInjectedBasicInfoIds(roomId);
            m.db.setInjectedBasicInfoIds(roomId, want);

            StringBuilder names = new StringBuilder();
            int matched = collectNames(m.db, want, names);
            int added = 0;
            int removed = 0;
            for (Long id : want) {
                if (!before.contains(id)) {
                    ++added;
                }
            }
            for (Long id : before) {
                if (!want.contains(id)) {
                    ++removed;
                }
            }

            String note = GmAdminNotices.basicInfoNote(want.size(), matched,
                    String.valueOf(names), added, removed);
            m.db.insertGmMessage(roomId, 0L, GmShellText.systemRole(), GmIcons.pin(), note,
                    false, "system", 0);
            m.ui.post(m::renderChat);
            return new JSONObject()
                    .put("success", true)
                    .put("injected_count", matched)
                    .put("message", GmAdminJson.appliedMessage(note))
                    .toString();
        } catch (Exception e) {
            return GmAdminJson.applyBasicInfoError(e.getMessage());
        }
    }

    private static int collectNames(AppDatabase db, Set<Long> want, StringBuilder names) {
        int matched = 0;
        try {
            for (AppDatabase.GmBasicInfo b : db.listGmBasicInfo()) {
                if (!want.contains(b.id)) {
                    continue;
                }
                ++matched;
                if (names.length() > 0) {
                    names.append(GmIcons.separator());
                }
                names.append(b.title == null ? "" : b.title.trim());
            }
        } catch (Exception ignored) { }
        return matched;
    }
}