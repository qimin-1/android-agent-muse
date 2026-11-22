package com.linyuan.app.ai;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

/** 锁住群聊管理员工具清单的名字、顺序与关键 schema：拆分 build() 时行为必须完全一致。 */
public class AdminToolCatalogTest {

    private static final String EXPECTED =
            "list_experts,read_discussion,read_plans,read_usage,read_feedback,propose_order,"
                    + "propose_member_config,read_role_library,propose_add_member,propose_remove_member,"
                    + "read_questions,read_expert_detail,read_anomalies,retry_failed_role,request_reenroll,"
                    + "web_search,fetch_url,read_basic_info,apply_basic_info,read_progress,"
                    + "search_user_archive,fetch_user_archive";

    private static List<String> names(JSONArray tools) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < tools.length(); i++) {
            JSONObject fn = tools.optJSONObject(i) == null
                    ? null : tools.optJSONObject(i).optJSONObject("function");
            out.add(fn == null ? "" : fn.optString("name"));
        }
        return out;
    }

    private static JSONObject fn(JSONArray tools, String name) {
        for (int i = 0; i < tools.length(); i++) {
            JSONObject o = tools.optJSONObject(i);
            JSONObject f = o == null ? null : o.optJSONObject("function");
            if (f != null && name.equals(f.optString("name"))) return f;
        }
        return null;
    }

    @Test
    public void toolNamesAndOrderAreStable() {
        JSONArray tools = AdminToolCatalog.build();
        assertEquals(EXPECTED, String.join(",", names(tools)));
    }

    @Test
    public void everyToolHasFunctionSchema() {
        JSONArray tools = AdminToolCatalog.build();
        for (int i = 0; i < tools.length(); i++) {
            JSONObject t = tools.optJSONObject(i);
            assertEquals("function", t.optString("type"));
            JSONObject f = t.optJSONObject("function");
            assertNotNull(f);
            assertNotNull(f.optJSONObject("parameters"));
            assertEquals("object", f.optJSONObject("parameters").optString("type"));
        }
    }

    @Test
    public void requiredFieldsAndSpotSchemasAreStable() throws Exception {
        JSONArray tools = AdminToolCatalog.build();

        assertEquals("order", fn(tools, "propose_order")
                .getJSONObject("parameters").getJSONArray("required").optString(0));
        assertEquals("changes", fn(tools, "propose_member_config")
                .getJSONObject("parameters").getJSONArray("required").optString(0));
        assertEquals("names", fn(tools, "request_reenroll")
                .getJSONObject("parameters").getJSONArray("required").optString(0));
        assertEquals("ids", fn(tools, "apply_basic_info")
                .getJSONObject("parameters").getJSONArray("required").optString(0));

        JSONObject limit = fn(tools, "read_anomalies")
                .getJSONObject("parameters").getJSONObject("properties").optJSONObject("limit");
        assertNotNull(limit);
        assertEquals("integer", limit.optString("type"));

        JSONObject seq = fn(tools, "read_discussion")
                .getJSONObject("parameters").getJSONObject("properties").optJSONObject("seq");
        assertNotNull(seq);
        assertEquals("integer", seq.optString("type"));
    }
}
