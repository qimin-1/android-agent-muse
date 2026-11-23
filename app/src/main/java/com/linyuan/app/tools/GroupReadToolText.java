package com.linyuan.app.tools;

/**
 * 读群聊工具的回执（r590 收口）：列群说明、room 参数错误、找不到群、
 * 三种 note 结尾、成员兜底名与「不发言」标记。
 */
public final class GroupReadToolText {

    private GroupReadToolText() {
    }

    public static String listNote() {
        return "用 read_group_chat 读取某个群的讨论内容（room 传名称或 room_id）。";
    }

    public static String roomRequired() {
        return "room 不能为空（先用 list_group_rooms 查看）";
    }

    public static String roomMissing(String room, String names) {
        return "没有找到群聊「" + room + "」。可用：" + names;
    }

    public static String silentMarker() {
        return "（本轮不发言）";
    }

    public static String memberLabel() {
        return "成员";
    }

    public static String noRoleSpeech() {
        return "这个群还没有角色发言。";
    }

    public static String noMatch(String query) {
        return "没有包含「" + query + "」的发言，可换关键词或去掉 query 读最近发言。";
    }

    public static String footerNote() {
        return "以上是发言正文（不含角色的思考与工具日志）。内容已进入你的上下文，后续追问可以直接引用。";
    }

    public static String roomFallback(long id) {
        return "群聊" + id;
    }
}