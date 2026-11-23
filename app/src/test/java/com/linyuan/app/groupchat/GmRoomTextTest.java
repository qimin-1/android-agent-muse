package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 建群工厂的房间标题、群规提示词与回执文案的精确值（r514 收口）。 */
public class GmRoomTextTest {

    @Test
    public void devTitlesAndFailureCopyIsExact() {
        assertEquals("个人小项目", GmRoomText.titleSolo());
        assertEquals("开发全流程", GmRoomText.titleDev());
        assertEquals("创建失败，请重试", GmRoomText.createFailed());
    }

    @Test
    public void devPromptKeepsBothDisciplines() {
        String solo = GmRoomText.devRoomPrompt(true);
        String full = GmRoomText.devRoomPrompt(false);
        assertTrue(solo.startsWith("【本群目的】用户是**一个人（或带一个 AI 助手）做东西**"));
        assertTrue(solo.contains("【本群纪律（与「开发全流程」不同，请严格遵守）】"));
        assertTrue(solo.contains("1. **默认假定没有团队、没有预算、没有运维、用户很少**"));
        assertTrue(solo.contains("**反对过度设计**"));
        assertTrue(solo.contains("**成本是硬约束**"));
        assertTrue(solo.endsWith("风险按高/中/低排序。"));
        assertTrue(full.startsWith("【本群目的】用户说出想做什么软件/系统/小程序"));
        assertTrue(full.contains("【讨论纪律】"));
        assertTrue(full.contains("5. 涉及外部事实（平台规则、资质要求、价格、技术版本）一律**联网核实**"));
        assertTrue(full.endsWith("验收标准。"));
        assertFalse("solo and full disciplines must stay distinct", solo.equals(full));
        assertFalse(solo.contains("【讨论纪律】"));
    }

    @Test
    public void devRoomCreatedIsExact() {
        assertEquals("已创建「开发全流程」：前期 8 位参与讨论，4 位配在中期/收尾阶段（当前待命，需要时你在成员里打开）",
                GmRoomText.devRoomCreated("开发全流程", 8, 4));
    }

    @Test
    public void platformCopyIsExact() {
        assertEquals("手机App小程序", GmRoomText.titleMobile());
        assertEquals("电脑服务器端", GmRoomText.titlePc());
        String mobile = GmRoomText.platformPrompt(true);
        String pc = GmRoomText.platformPrompt(false);
        assertTrue(mobile.startsWith("【本群目的】用户要做**手机 App 或微信小程序**"));
        assertTrue(mobile.contains("1. 一切围绕手机端"));
        assertTrue(mobile.endsWith("风险分级。"));
        assertTrue(pc.startsWith("【本群目的】用户要做**电脑软件 / 后端系统 / 服务器端**"));
        assertTrue(pc.contains("3. 后端与数据是重点"));
        assertTrue(pc.endsWith("验收标准。"));
        assertEquals("已创建「手机App小程序」：5 位角色全部参与讨论（谁发言由各角色自己判断）",
                GmRoomText.platformCreated("手机App小程序", 5));
    }

    @Test
    public void personalCopyIsExact() {
        assertEquals("个人自用", GmRoomText.titlePersonal());
        assertEquals("已创建「个人自用」，但有 2 位角色在库里没找到（可能已改名）",
                GmRoomText.personalMissing("个人自用", 2));
        assertEquals("已创建「个人自用」：6 位角色全部参与讨论，发言间隔 30~60 秒",
                GmRoomText.personalCreated("个人自用", 6));
    }

    @Test
    public void templateCopyIsExact() {
        assertEquals("已按「产品评审」模板创建，含 9 位角色（前期 4 位参与讨论，其余配在中期/收尾阶段、当前待命）",
                GmRoomText.templateCreated("产品评审", 9, 4));
        assertEquals("已按模板「产品评审」创建，含 3 个角色",
                GmRoomText.customTemplateCreated("产品评审", 3));
        assertEquals("创建失败：boom", GmRoomText.customFailed("boom"));
    }

    @Test
    public void logCopyIsExact() {
        assertEquals("角色档案为空: r01", GmRoomText.devRoleLog("r01"));
        assertEquals("蒸馏档案为空，退回身份定位: 鲁迅", GmRoomText.personaLog("鲁迅"));
    }
}