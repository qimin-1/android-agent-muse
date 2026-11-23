package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r553：锁定建群入口、存为模板与复制群聊的逐字文案。 */
public class GmRoomCreateTextTest {

    @Test
    public void newRoomEntry() {
        assertEquals("群聊名称，如：AI 创业讨论组", GmRoomCreateText.nameHint());
        assertEquals("新建空白群聊", GmRoomCreateText.newRoomTitle());
        assertEquals("创建", GmRoomCreateText.createButton());
        assertEquals("群聊", GmRoomCreateText.defaultRoomName());
        assertEquals("创建失败，请重试", GmRoomCreateText.createFailed());
        assertEquals("已创建空白群聊，勾选要加入的角色（也可直接关掉，稍后在成员页再加）",
                GmRoomCreateText.createdToast());
    }

    @Test
    public void templateEntryGuards() {
        assertEquals("先进入一个群聊，再存为模板", GmRoomCreateText.needRoomFirst());
        assertEquals("这个群还没有角色，先添加角色再存", GmRoomCreateText.noMembersToSave());
        assertEquals("我的模板", GmRoomCreateText.defaultTemplateName());
    }

    @Test
    public void templateSave() {
        assertEquals("💾 存为自定义模板", GmRoomCreateText.templateTitle());
        assertEquals("🧩 含当前 3 位角色", GmRoomCreateText.templateMemberChip(3));
        assertEquals("保存模板", GmRoomCreateText.saveTemplateButton());
        assertEquals("已存为模板「团队」，去「群聊模板」里能看到", GmRoomCreateText.templateSaved("团队"));
        assertEquals("保存失败，请重试", GmRoomCreateText.saveFailed());
        assertEquals("保存失败：磁盘已满", GmRoomCreateText.saveFailedDetail("磁盘已满"));
    }

    @Test
    public void duplicateDialog() {
        assertEquals("产品组-副本", GmRoomCreateText.copyName("产品组"));
        assertEquals("复制群聊", GmRoomCreateText.duplicateTitle());
        assertEquals("新群聊名称", GmRoomCreateText.duplicateNameLabel());
        assertEquals("复制", GmRoomCreateText.duplicateButton());
        assertEquals("复制失败", GmRoomCreateText.duplicateFailed());
        assertEquals("已复制群聊「产品组-副本」（含 4 个角色，无聊天记录）",
                GmRoomCreateText.duplicatedToast("产品组-副本", 4));
    }

    @Test
    public void duplicateTipCoversBothSides() {
        String tip = GmRoomCreateText.duplicateTip();
        assertTrue(tip.startsWith("会复制：全部角色"));
        assertTrue(tip.contains("房间设置"));
        assertTrue(tip.contains("\n不会复制：聊天记录"));
        assertTrue(tip.contains("角色用量清零"));
    }
}