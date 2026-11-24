package com.linyuan.app.ai;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * 锁住「群聊成员本轮要发的工具清单」。
 *
 * 期望值是在搬移之前（AiClient 内部那份实现）算出来的 SHA-256 快照，
 * 搬到 SpeakToolCatalog 之后必须逐字节一致——纯搬移，行为不许变。
 */
public class SpeakToolCatalogTest {

    private static final String SPEAK_NONE =
            "4f53cda18c2baa0c0354bb5f9a3ecbe5ed12ab4d8e11ba873c2f11161202b945";
    private static final String SPEAK_ASK =
            "3a92fa7aa91dbaed0a7ec8b5de3b58ad4498219cad3774ed78067953baa41402";
    private static final String SPEAK_WEB =
            "1ef1a8ce1cade3a7a9d156471b895012df50afc072b701754b64ec551e053b47";
    private static final String SPEAK_PULL =
            "c55a406af29d7f76af3aa0e28969c213980a30c586f36aff8a8f2f402145b782";
    private static final String SPEAK_ALL =
            "ab19a9780e2da0ca6c481053c652ad0ab3a4ef8028c4e84d6557b4d9d743d928";
    private static final String SPEAK_ALL_EMPTY_ROSTER =
            "3d7b1cde7a1cf9e106d68dab7680906c1f02c36cee37d36f1bc262e663306f66";
    private static final String WEB_TOOLS =
            "1ef1a8ce1cade3a7a9d156471b895012df50afc072b701754b64ec551e053b47";
    private static final String SUA =
            "68b20131a1f8a73a343d3362a3fde7eab0b501d892b3e9cdf92222889e9ccb96";
    private static final String FUA =
            "1dd8684d072d4ce5a1cf1b81ceb37f617b195ff70db78b3e7fa3c98038cd1b62";

    private static final String ASK_NAMES =
            "ask_user,report_to_user,read_questions,search_user_archive,fetch_user_archive,"
                    + "remember_research,search_material_pool,fetch_material_pool,"
                    + "confirm_convergence,pass_round";
    private static final String ALL_NAMES =
            ASK_NAMES + ",web_search,fetch_url,pull_expert";

    private static String sha(String s) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] d = md.digest(s.getBytes(StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        for (byte b : d) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    private static List<String> names(JSONArray arr) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            JSONObject f = o == null ? null : o.optJSONObject("function");
            out.add(f == null ? "" : f.optString("name"));
        }
        return out;
    }

    private static JSONArray build(boolean ask, boolean web, boolean pull, String roster)
            throws Exception {
        return SpeakToolCatalog.buildSpeakTools(ask, web, pull, roster);
    }

    @Test
    public void snapshotMatchesPreMoveBehaviour() throws Exception {
        assertEquals(SPEAK_NONE, sha(build(false, false, false, null).toString()));
        assertEquals(SPEAK_ASK, sha(build(true, false, false, null).toString()));
        assertEquals(SPEAK_WEB, sha(build(false, true, false, null).toString()));
        assertEquals(SPEAK_PULL, sha(build(false, false, true, "Alice\nBob").toString()));
        assertEquals(SPEAK_ALL, sha(build(true, true, true, "Alice\nBob").toString()));
        assertEquals(SPEAK_ALL_EMPTY_ROSTER, sha(build(true, true, true, "").toString()));
        assertEquals(WEB_TOOLS, sha(SpeakToolCatalog.buildWebTools().toString()));
        assertEquals(SUA, sha(String.valueOf(SpeakToolCatalog.buildSearchUserArchiveTool())));
        assertEquals(FUA, sha(String.valueOf(SpeakToolCatalog.buildFetchUserArchiveTool())));
    }

    @Test
    public void toolNamesAndOrderAreStable() throws Exception {
        assertEquals("", String.join(",", names(build(false, false, false, null))));
        assertEquals(ASK_NAMES, String.join(",", names(build(true, false, false, null))));
        assertEquals("web_search,fetch_url", String.join(",", names(build(false, true, false, null))));
        assertEquals("pull_expert", String.join(",", names(build(false, false, true, "Alice\nBob"))));
        assertEquals(ALL_NAMES, String.join(",", names(build(true, true, true, "Alice\nBob"))));
    }

    @Test
    public void everyToolHasFunctionSchema() throws Exception {
        JSONArray tools = build(true, true, true, "Alice\nBob");
        assertEquals(13, tools.length());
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
    public void pullExpertToolCarriesRoster() throws Exception {
        JSONArray tools = build(false, false, true, "Alice\nBob");
        JSONObject fn = tools.optJSONObject(0).optJSONObject("function");
        assertEquals("pull_expert", fn.optString("name"));
        assertTrue(fn.optString("description").endsWith("Alice\nBob"));
    }

    /** r632 起工具清单由 GmSpeakSupport 薄委托，两边必须给出同一份清单。 */
    @Test
    public void speakToolsBuilderMatchesCatalog() throws Exception {
        Method m = GmSpeakSupport.class.getDeclaredMethod("buildSpeakTools",
                boolean.class, boolean.class, boolean.class, String.class);
        m.setAccessible(true);
        for (boolean[] flags : new boolean[][]{{false, false, false}, {true, false, false},
                {false, true, false}, {true, true, true}}) {
            JSONArray viaSupport = (JSONArray) m.invoke(null, flags[0], flags[1], flags[2], "Alice\nBob");
            JSONArray viaCatalog = build(flags[0], flags[1], flags[2], "Alice\nBob");
            assertEquals(viaCatalog.toString(), viaSupport.toString());
        }
    }
}
