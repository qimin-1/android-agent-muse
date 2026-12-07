package com.linyuan.app.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;

import com.linyuan.app.AssistantPanel;
import com.linyuan.app.data.SubAgentStore;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * V3-077：子智能体工具/提示词装配的纯行为测试。
 *
 * <p>SubAgentCatalog 此前 0 行执行。这里不连网、不建库：工具数组由 Proxy 提供，
 * 断言 call_subagent / manage_subagent 的 JSON 结构、主对话专属工具被排除、
 * 提示词空态/有工人两分支，以及面板勾选工具只保留目录内已知项。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SubAgentCatalogRobolectricTest {

    private Activity activity;

    @Before
    public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.getSharedPreferences(AssistantPanel.PREFS, Context.MODE_PRIVATE)
                .edit().clear().commit();
    }

    @After
    public void tearDown() {
        activity.getSharedPreferences(AssistantPanel.PREFS, Context.MODE_PRIVATE)
                .edit().clear().commit();
    }

    @Test
    public void buildToolSkipsUnusableWorkersAndListsNames() throws Exception {
        SubAgentStore.Sub researcher = worker("研究员", "查最新资料");
        SubAgentStore.Sub broken = worker("坏工人", "缺模型");
        broken.model = "";
        SubAgentStore.Sub fixed = worker("内置工人", "");
        fixed.fixed = true;

        JSONArray arr = SubAgentCatalog.buildTool(Arrays.asList(researcher, broken, null, fixed));
        assertEquals(1, arr.length());
        JSONObject fn = arr.getJSONObject(0).getJSONObject("function");
        assertEquals("call_subagent", fn.getString("name"));

        JSONObject params = fn.getJSONObject("parameters");
        JSONArray required = params.getJSONArray("required");
        assertEquals(2, required.length());
        assertEquals("agent", required.getString(0));
        assertEquals("task", required.getString(1));

        JSONObject agent = params.getJSONObject("properties").getJSONObject("agent");
        assertEquals(2, agent.getJSONArray("enum").length());
        assertTrue(agent.getString("description").contains("研究员"));
        assertTrue(agent.getString("description").contains("查最新资料"));
        assertTrue(params.getJSONObject("properties").getJSONObject("delay_minutes")
                .getString("description").contains("1440"));
    }

    @Test
    public void buildToolReturnsEmptyWhenNoWorkerIsUsable() {
        SubAgentStore.Sub broken = worker("坏工人", "缺模型");
        broken.baseUrl = "";
        assertEquals(0, SubAgentCatalog.buildTool(Collections.singletonList(broken)).length());
        assertEquals(0, SubAgentCatalog.buildTool(null).length());
    }

    @Test
    public void buildToolsFiltersMainChatOnlyAndUnknownTools() throws Exception {
        SubAgentHost host = hostWithTools("web_search", "create_task", "fetch_url", "browser_open");
        JSONArray tools = SubAgentCatalog.buildTools(host,
                Arrays.asList("web_search", "create_task", "fetch_url", "missing_tool"));

        assertEquals(2, tools.length());
        assertEquals("web_search", nameOf(tools.getJSONObject(0)));
        assertEquals("fetch_url", nameOf(tools.getJSONObject(1)));

        assertEquals(0, SubAgentCatalog.buildTools(host, null).length());
        assertEquals(0, SubAgentCatalog.buildTools(host, Collections.<String>emptyList()).length());
    }

    @Test
    public void buildManageToolExposesActionsAndGrantableTools() throws Exception {
        JSONArray arr = SubAgentCatalog.buildManageTool(
                Arrays.asList("web_search", "fetch_url"), Collections.singletonList("P（m1、m2）"));
        assertEquals(1, arr.length());
        JSONObject fn = arr.getJSONObject(0).getJSONObject("function");
        assertEquals("manage_subagent", fn.getString("name"));
        JSONObject props = fn.getJSONObject("parameters").getJSONObject("properties");
        JSONArray actions = props.getJSONObject("action").getJSONArray("enum");
        assertEquals(5, actions.length());
        assertEquals("create", actions.getString(0));
        assertEquals("stop", actions.getString(4));
        assertTrue(props.getJSONObject("tools").getString("description").contains("web_search、fetch_url"));
        assertTrue(props.getJSONObject("provider").getString("description").contains("P（m1、m2）"));
        assertTrue(fn.getString("description").contains("action=jobs"));
    }

    @Test
    public void promptBlockHasEmptyAndWorkerBranches() {
        String empty = SubAgentCatalog.promptBlock(null, null, null);
        assertTrue(empty.contains("You currently have no workers."));
        assertTrue(empty.contains("manage_subagent"));

        SubAgentStore.Sub researcher = worker("研究员", "查最新资料");
        SubAgentStore.Sub broken = worker("坏工人", "缺模型");
        broken.model = "";
        String filled = SubAgentCatalog.promptBlock(Arrays.asList(researcher, broken),
                Arrays.asList("web_search", "fetch_url"), Collections.singletonList("P（m1、m2）"));
        assertTrue(filled.contains("· 研究员 (查最新资料)"));
        assertFalse(filled.contains("坏工人"));
        assertTrue(filled.contains("Tools you can grant right now: web_search、fetch_url."));
        assertTrue(filled.contains("These providers are reserved for you: P（m1、m2）."));
    }

    @Test
    public void grantedToolsKeepOnlyCatalogEntriesAndJoinTextIsStable() {
        activity.getSharedPreferences(AssistantPanel.PREFS, Context.MODE_PRIVATE)
                .edit().putString("mainTools", " web_search , fetch_url, bogus, create_task ,, ")
                .commit();
        List<String> granted = SubAgentCatalog.grantedToolsFromPrefs(activity);
        assertEquals(Arrays.asList("web_search", "fetch_url", "create_task"), granted);

        assertEquals("", SubAgentCatalog.joinText(null));
        assertEquals("", SubAgentCatalog.joinText(Collections.<String>emptyList()));
        assertEquals("甲、乙", SubAgentCatalog.joinText(Arrays.asList("甲", "乙")));
    }

    private static SubAgentStore.Sub worker(String name, String purpose) {
        SubAgentStore.Sub s = new SubAgentStore.Sub();
        s.id = "id-" + name;
        s.name = name;
        s.purpose = purpose;
        s.model = "worker-model";
        s.baseUrl = "https://worker.example/v1";
        s.apiKey = "test-" + "worker" + "-value";
        return s;
    }

    private static String nameOf(JSONObject tool) throws Exception {
        return tool.getJSONObject("function").getString("name");
    }

    /** 只实现 buildTools 会用到的方法；其余调用返回 null。 */
    private SubAgentHost hostWithTools(String... names) throws Exception {
        final JSONArray tools = new JSONArray();
        for (String n : names) {
            JSONObject fn = new JSONObject();
            fn.put("name", n);
            JSONObject tool = new JSONObject();
            tool.put("type", "function");
            tool.put("function", fn);
            tools.put(tool);
        }
        return (SubAgentHost) Proxy.newProxyInstance(
                SubAgentHost.class.getClassLoader(),
                new Class<?>[]{SubAgentHost.class},
                (proxy, method, args) -> {
                    if ("buildAssistantTools".equals(method.getName())) return tools;
                    if ("context".equals(method.getName())) return activity;
                    return null;
                });
    }
}