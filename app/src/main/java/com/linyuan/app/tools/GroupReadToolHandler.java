package com.linyuan.app.tools;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.data.AppDatabase;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 只读查看群聊：列出有哪些群、按名称/id 读发言正文。 */
public final class GroupReadToolHandler {

    public interface Host {
        AppDatabase db();
    }

    private GroupReadToolHandler() { }

    public static boolean handles(String name) {
        return "list_group_rooms".equals(name) || "read_group_chat".equals(name);
    }

    public static String handle(Host host, String name, JSONObject args) throws Exception {
        if ("list_group_rooms".equals(name)) return listRooms(host);
        return readChat(host, args);
    }

    private static String listRooms(Host host) throws Exception {
        AppDatabase db = host.db();
        JSONArray arr = new JSONArray();
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA);
        for (AppDatabase.GmRoom r : db.listGmRooms()) {
            int total = db.countGmMessages(r.id);
            if (total <= 0) continue;
            int members = db.listGmMembers(r.id).size();
            arr.put(new JSONObject()
                    .put("room_id", r.id)
                    .put("name", roomName(r))
                    .put("messages", total)
                    .put("members", members)
                    .put("created_at", fmt.format(new Date(r.createdAt))));
        }
        return new JSONObject().put("rooms", arr)
                .put("note", GroupReadToolText.listNote())
                .toString();
    }

    private static String readChat(Host host, JSONObject args) throws Exception {
        AppDatabase db = host.db();
        String roomArg = args.optString("room", "").trim();
        if (roomArg.isEmpty()) return err(GroupReadToolText.roomRequired());
        String query = args.optString("query", "").trim();
        int limit = args.optInt("limit", 40);
        limit = Math.max(1, Math.min(200, limit));

        List<AppDatabase.GmRoom> rooms = db.listGmRooms();
        AppDatabase.GmRoom target = resolveRoom(rooms, roomArg);
        if (target == null) {
            StringBuilder names = new StringBuilder();
            for (AppDatabase.GmRoom r : rooms) {
                if (names.length() > 0) names.append("、");
                names.append(roomName(r));
            }
            return err(GroupReadToolText.roomMissing(roomArg, names.toString()));
        }

        List<AppDatabase.GmMessage> msgs = db.listGmMessages(target.id,
                query.isEmpty() ? limit : Math.min(2000, limit * 20));
        JSONArray arr = new JSONArray();
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA);
        for (AppDatabase.GmMessage m : msgs) {
            if ("system".equals(m.kind)) continue;
            if (m.isThought) continue;
            String txt = AiClient.stripMarkersPublic(m.content).trim();
            if (txt.isEmpty() || GroupReadToolText.silentMarker().equals(txt)) continue;
            if (!query.isEmpty() && !txt.contains(query)) continue;
            arr.put(new JSONObject()
                    .put("seq", m.seq)
                    .put("speaker", m.speaker == null ? GroupReadToolText.memberLabel() : m.speaker)
                    .put("time", fmt.format(new Date(m.createdAt)))
                    .put("text", txt));
            if (arr.length() >= limit) break;
        }
        return new JSONObject()
                .put("room", roomName(target))
                .put("total_messages", db.countGmMessages(target.id))
                .put("returned", arr.length())
                .put("query", query)
                .put("messages", arr)
                .put("note", arr.length() == 0
                        ? (query.isEmpty() ? GroupReadToolText.noRoleSpeech()
                                : GroupReadToolText.noMatch(query))
                        : GroupReadToolText.footerNote())
                .toString();
    }

    /** 精确名 → 包含匹配 → 数字 id。找不到返回 null。 */
    static AppDatabase.GmRoom resolveRoom(List<AppDatabase.GmRoom> rooms, String roomArg) {
        if (rooms == null || roomArg == null) return null;
        for (AppDatabase.GmRoom r : rooms) {
            if (r.title != null && r.title.equals(roomArg)) return r;
        }
        for (AppDatabase.GmRoom r : rooms) {
            if (r.title != null && r.title.contains(roomArg)) return r;
        }
        try {
            long rid = Long.parseLong(roomArg);
            for (AppDatabase.GmRoom r : rooms) {
                if (r.id == rid) return r;
            }
        } catch (Exception ignored) { }
        return null;
    }

    static String roomName(AppDatabase.GmRoom r) {
        return r.title == null ? GroupReadToolText.roomFallback(r.id) : r.title;
    }

    private static String err(String msg) { return ToolJson.err(msg); }
}