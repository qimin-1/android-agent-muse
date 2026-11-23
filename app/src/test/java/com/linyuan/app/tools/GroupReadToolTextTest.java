package com.linyuan.app.tools;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r590：锁定读群聊工具的回执与注记。 */
public class GroupReadToolTextTest {

    @Test
    public void listAndRoomErrors() {
        assertEquals("用 read_group_chat 读取某个群的讨论内容（room 传名称或 room_id）。",
                GroupReadToolText.listNote());
        assertEquals("room 不能为空（先用 list_group_rooms 查看）", GroupReadToolText.roomRequired());
        assertEquals("没有找到群聊「产品」。可用：开发、运营",
                GroupReadToolText.roomMissing("产品", "开发、运营"));
    }

    @Test
    public void noteTexts() {
        assertEquals("这个群还没有角色发言。", GroupReadToolText.noRoleSpeech());
        assertEquals("没有包含「预算」的发言，可换关键词或去掉 query 读最近发言。",
                GroupReadToolText.noMatch("预算"));
        assertEquals("以上是发言正文（不含角色的思考与工具日志）。内容已进入你的上下文，后续追问可以直接引用。",
                GroupReadToolText.footerNote());
    }

    @Test
    public void labels() {
        assertEquals("（本轮不发言）", GroupReadToolText.silentMarker());
        assertEquals("成员", GroupReadToolText.memberLabel());
        assertEquals("群聊42", GroupReadToolText.roomFallback(42));
    }
}