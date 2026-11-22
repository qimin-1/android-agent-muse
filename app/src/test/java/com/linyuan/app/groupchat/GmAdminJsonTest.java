package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;

/** 管理员基础信息 JSON 片段的行为测试。 */
public class GmAdminJsonTest {

    @Test
    public void basicInfoKeepsFieldOrderAndTypes() {
        assertEquals("{\"id\":7,\"title\":\"服务器\",\"content\":\"192.0.2.10\","
                        + "\"category\":\"事实\",\"already_injected\":true}",
                GmAdminJson.basicInfo(7, "服务器", "192.0.2.10", "事实", true));
    }

    @Test
    public void basicInfoNullsBecomeEmptyStrings() {
        assertEquals("{\"id\":1,\"title\":\"\",\"content\":\"\",\"category\":\"\","
                        + "\"already_injected\":false}",
                GmAdminJson.basicInfo(1, null, null, null, false));
    }

    @Test
    public void basicInfoEscapesQuotesAndNewlines() throws Exception {
        String raw = "a\"b\nc\\d";
        JSONObject o = new JSONObject(GmAdminJson.basicInfo(2, raw, "", "", false));
        assertEquals(raw, o.getString("title"));
    }

    @Test
    public void demandKeepsFieldOrderAndTypes() {
        assertEquals("{\"demand_id\":42,\"demand\":\"建站\",\"pairs\":3,\"answered\":1}",
                GmAdminJson.demand(42, "建站", 3, 1));
    }

    @Test
    public void demandNullTitleFallsBackToTheId() {
        assertEquals("{\"demand_id\":42,\"demand\":\"需求#42\",\"pairs\":0,\"answered\":0}",
                GmAdminJson.demand(42, null, 0, 0));
    }

    @Test
    public void demandEscapesTheTitle() throws Exception {
        JSONObject o = new JSONObject(GmAdminJson.demand(5, "a\"b", 1, 0));
        assertEquals("a\"b", o.getString("demand"));
    }

    @Test
    public void hintFieldIsAValidJsonMember() throws Exception {
        String field = GmAdminJson.hintField();
        assertTrue(field.startsWith("\"hint\":"));
        JSONObject o = new JSONObject("{" + field + "}");
        String hint = o.getString("hint");
        assertTrue(hint.contains("basic_info = 用户的基础事实"));
        assertTrue(hint.contains("user_archive_demands"));
        assertTrue(hint.contains("\n"));
        assertTrue(hint.contains("⚠️ 不要把所有需求都抓一遍"));
    }

    @Test
    public void hintConstantKeepsTheApplyInstruction() {
        assertTrue(GmAdminJson.HINT.contains("apply_basic_info 传 ids 注入"));
        assertTrue(GmAdminJson.HINT.contains("fetch_user_archive 传 demand_id"));
    }

    @Test
    public void missingIdsErrorIsValidJsonWithExample() throws Exception {
        JSONObject o = new JSONObject(GmAdminJson.missingIdsError());
        assertEquals(false, o.getBoolean("success"));
        String err = o.getString("error");
        assertTrue(err.contains("缺少 ids 参数"));
        assertTrue(err.contains("ids=\"3,7\""));
        assertTrue(err.contains("ids=\"\""));
    }

    @Test
    public void applyBasicInfoErrorKeepsMessage() throws Exception {
        JSONObject o = new JSONObject(GmAdminJson.applyBasicInfoError("boom"));
        assertEquals(false, o.getBoolean("success"));
        assertEquals("注入基础信息时出错：boom", o.getString("error"));
        assertEquals("注入基础信息时出错：null",
                new JSONObject(GmAdminJson.applyBasicInfoError(null)).getString("error"));
    }

    @Test
    public void appliedMessageAppendsNextRoundHint() {
        assertEquals("已注入 2 条 下一轮起，所有角色都会在上下文顶部看到这些事实，"
                        + "不会再为它们提问。你应该给用户写一条说明：你选了哪几条、为什么。",
                GmAdminJson.appliedMessage("已注入 2 条"));
    }
}