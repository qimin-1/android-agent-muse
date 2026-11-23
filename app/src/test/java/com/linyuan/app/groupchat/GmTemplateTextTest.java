package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r570：锁定群聊模板弹窗的标题、两套角色摘要、自定义区与删除确认。 */
public class GmTemplateTextTest {

    @Test
    public void chrome() {
        assertEquals("群聊模板", GmTemplateText.title());
        assertEquals("选一个场景，自动建群并配好对应角色（模板角色默认全部参与讨论，可再调整）",
                GmTemplateText.subtitle());
    }

    @Test
    public void tokenRoles() {
        assertEquals("👥 4 位（前期 2 / 中期 1 / 收尾 1）：产品 · 开发 · 测试 · 运营",
                GmTemplateText.tokenRoles(4, 2, 1, 1, "产品 · 开发 · 测试 · 运营"));
    }

    @Test
    public void devRolesFlatAndStaged() {
        assertEquals("👥 6 位全部参与讨论：A · B · C",
                GmTemplateText.devRolesFlat(6, "A · B · C"));
        assertEquals("👥 6 位（全程 2 / 中期 3 / 收尾 1 分阶段进场）：A · B · C",
                GmTemplateText.devRolesStaged(6, 2, 3, 1, "A · B · C"));
    }

    @Test
    public void customSection() {
        assertEquals("── 我自己保存的模板 ──", GmTemplateText.customHeader());
        assertEquals("👥 3 个角色 · 我自己保存的模板（点卡片建群）",
                GmTemplateText.customSubtitle(3));
    }

    @Test
    public void deleteFlow() {
        assertEquals("🗑 删除", GmTemplateText.deleteButton());
        assertEquals("删除模板", GmTemplateText.deleteTitle());
        assertEquals("确定删除自定义模板「早报组」吗？", GmTemplateText.deleteBody("早报组"));
        assertEquals("已删除模板「早报组」", GmTemplateText.deletedToast("早报组"));
    }
}