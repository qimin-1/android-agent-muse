package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

/**
 * 锁住 GmAdminPagePanel 的「加成员提案」落地逻辑（第 171 轮把 applyAddMemberProposal 里的
 * 判重 / 提示词回落 / 服务商取凭据 / 落库 / 思考档 / 排序号搬成 6 个私有方法）。
 *
 * <p>这条链路只在管理员点「✔ 允许」加角色时才跑：判重漏了会重复加人、提示词回落漏了会把
 * 空提示词写进库、排序号算错会顶掉别人的位置。这里钉的是**主方法只做选路、六个 helper 的
 * 声明与调用次数、每段关键落点、返回值语义，以及 3 空格缩进**。
 */
public class GmAdminPagePanelAddMemberProposalStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GmAdminPagePanel.java";
    private static final String SIG =
            "   private String applyAddMemberProposal(AppDatabase.GmAdminProposal p) throws Exception {";

    private static final String[] HELPER_SIGS = {
        "   private int addProposalMember(AppDatabase.GmAdminProposal p, org.json.JSONObject o,",
        "   private java.util.Set<String> collectExistingMemberNames(long roomId) {",
        "   private String resolveProposalPrompt(String nm, String desc, String prompt) {",
        "   private ProposalCreds resolveProposalProviderCreds(org.json.JSONObject o) {",
        "   private void applyMemberThinkLevel(long id, int thinkLv) {",
        "   private void applyMemberSortOrder(long roomId, long id) {",
    };

    private static final String[] HELPER_NAMES = {
        "addProposalMember", "collectExistingMemberNames", "resolveProposalPrompt",
        "resolveProposalProviderCreds", "applyMemberThinkLevel", "applyMemberSortOrder",
    };

    private static final String[] ALLOWED = {
        "org.json.JSONArray arr = new org.json.JSONArray(p.payload == null ? \"[]\" : p.payload);",
        "if (arr.length() == 0) return GmAdminPageText.emptyProposal();",
        "java.util.Set<String> existingNames = this.collectExistingMemberNames(p.roomId);",
        "int skippedDup = 0;",
        "int addedCount = 0;",
        "for (int ai = 0; ai < arr.length(); ai++) {",
        "org.json.JSONObject o = arr.optJSONObject(ai);",
        "if (o == null) continue;",
        "int added = this.addProposalMember(p, o, existingNames);",
        "if (added == 1) ++skippedDup;",
        "else if (added == 2) ++addedCount;",
        "}",
        "if (addedCount == 0) {",
        "return skippedDup > 0",
        "? GmAdminPageText.allDuplicates(skippedDup)",
        ": GmAdminPageText.noAddableMembers();",
        "this.h.postRenderChat();",
        "return null;",
        "}",
    };

    private static final String[][] REQUIRED = {
        {
            "String nm = o.optString(\"name\", \"\").trim();",
            "String desc = o.optString(\"roleDesc\", \"\");",
            "String prompt = o.optString(\"prompt\", \"\");",
            "if (nm.isEmpty()) return 0;",
            "if (existingNames.contains(nm)) return 1;",
            "existingNames.add(nm);",
            "prompt = this.resolveProposalPrompt(nm, desc, prompt);",
            "String avatar = o.optString(\"avatar\", \"\").trim();",
            "if (avatar.isEmpty()) avatar =",
            "int thinkLv = o.has(\"thinkLevel\") ? o.optInt(\"thinkLevel\", 2) : 2;",
            "thinkLv = ReasoningNegotiator.clampLevel(thinkLv);",
            "boolean canSearch = o.has(\"canSearch\") ? o.optBoolean(\"canSearch\", true) : true;",
            "String model = o.optString(\"model\", \"\").trim();",
            "ProposalCreds creds = this.resolveProposalProviderCreds(o);",
            "String baseUrl = creds.baseUrl;",
            "String apiKey = creds.apiKey;",
            "if (model.isEmpty()) model = this.h.settings().chatModel;",
            "if (baseUrl.isEmpty()) baseUrl = this.h.settings().chatBaseUrl;",
            "if (apiKey.isEmpty()) apiKey = this.h.settings().chatApiKey;",
            "long id = this.h.db().insertGmMember(p.roomId, nm, avatar, desc, prompt,",
            "model, baseUrl, apiKey, canSearch, 0, false, 0);",
            "if (id <= 0) return 0;",
            "this.h.db().setGmMemberActiveBySystem(id, !isCelebrityRole(nm));",
            "this.applyMemberThinkLevel(id, thinkLv);",
            "this.applyMemberSortOrder(p.roomId, id);",
            "return 2;",
        },
        {
            "java.util.Set<String> existingNames = new java.util.HashSet<>();",
            "for (AppDatabase.GmMember em : this.h.db().listGmMembers(roomId)) {",
            "if (em.name != null) existingNames.add(em.name);",
            "return existingNames;",
        },
        {
            "if (prompt != null && prompt.startsWith(\"@@ASSET:\")) {",
            "String file = prompt.substring(\"@@ASSET:\".length()).trim();",
            "prompt = this.h.readAssetPrompt(file, desc);",
            "if (prompt == null || prompt.trim().isEmpty()) {",
            "prompt = desc == null ? \"\" : desc.trim();",
            "android.util.Log.w(\"VC_GM\",",
            "return prompt;",
        },
        {
            "String baseUrl = o.optString(\"baseUrl\", \"\").trim();",
            "String apiKey = o.optString(\"apiKey\", \"\").trim();",
            "String providerName = o.optString(\"provider\", \"\").trim();",
            "if (!providerName.isEmpty()) {",
            "for (AppDatabase.GmProvider gp : this.h.db().listGmProviders()) {",
            "if (gp != null && providerName.equals(gp.name)) {",
            "baseUrl = gp.baseUrl == null ? \"\" : gp.baseUrl;",
            "apiKey = gp.apiKey == null ? \"\" : gp.apiKey;",
            "break;",
            "return new ProposalCreds(baseUrl, apiKey);",
        },
        {
            "if (thinkLv != 2) {",
            "AppDatabase.GmMember tmp = this.h.db().getGmMember(id);",
            "if (tmp != null) { tmp.thinkLevel = thinkLv; this.h.db().updateGmMember(tmp); }",
        },
        {
            "int max = 0;",
            "for (AppDatabase.GmMember m : this.h.db().listGmMembers(roomId)) max = Math.max(max, m.sortOrder);",
            "AppDatabase.GmMember nm2 = this.h.db().getGmMember(id);",
            "if (nm2 != null) { nm2.sortOrder = max + 1; this.h.db().updateGmMember(nm2); }",
        },
    };

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) return cache = readLines(f);
            File f2 = new File(dir, "app/" + REL);
            if (f2.isFile()) return cache = readLines(f2);
            dir = dir.getParentFile();
        }
        fail("GmAdminPagePanel.java not found from " + new File("").getAbsolutePath());
        return new ArrayList<String>();
    }

    private static List<String> readLines(File f) {
        try {
            String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            List<String> out = new ArrayList<String>();
            for (String line : text.split("\n", -1)) {
                out.add(line.endsWith("\r") ? line.substring(0, line.length() - 1) : line);
            }
            return out;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static List<String> bodyOf(List<String> lines, String sig) {
        int decl = indexOfSignature(lines, sig);
        assertTrue("method not found: " + sig.trim(), decl >= 0);
        int open = decl;
        while (!lines.get(open).trim().endsWith("{")) open++;
        int depth = 0;
        for (int j = open; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return lines.subList(open + 1, j);
        }
        throw new AssertionError("unterminated method: " + sig.trim());
    }

    private static int indexOfSignature(List<String> lines, String sig) {
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).equals(sig)) return i;
            if (sig.endsWith(",") && lines.get(i).startsWith(sig)
                    && lines.get(i).trim().endsWith(",")) {
                return i;
            }
        }
        return -1;
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    private static int indexOfFrom(List<String> lines, String needle, int from) {
        for (int i = from; i < lines.size(); i++) {
            if (lines.get(i).contains(needle)) return i;
        }
        return -1;
    }

    private static int countCalls(List<String> lines, String needle) {
        int n = 0;
        for (String l : lines) {
            if (l.contains(needle) && !l.trim().startsWith("private ")) n++;
        }
        return n;
    }

    @Test
    public void applyAddMemberProposalOnlyRoutes() {
        List<String> b = bodyOf(sourceLines(), SIG);
        assertTrue("applyAddMemberProposal must stay small (was 78 lines): " + b.size(), b.size() <= 24);
        List<String> st = new ArrayList<String>();
        for (String l : b) if (!l.trim().isEmpty()) st.add(l.trim());
        List<String> allowed = Arrays.asList(ALLOWED);
        for (String s : st) {
            assertTrue("unexpected statement in applyAddMemberProposal: " + s, allowed.contains(s));
        }
        // 19 = 检查器里的 20 条去掉方法末尾那个收尾的 }（Java 这边 bodyOf 不含收尾行）
        assertEquals("applyAddMemberProposal statement count changed", 19, st.size());
    }

    @Test
    public void mainKeepsProposalOrder() {
        List<String> b = bodyOf(sourceLines(), SIG);
        String[] order = {
            "org.json.JSONArray arr = new org.json.JSONArray(",
            "if (arr.length() == 0) return",
            "java.util.Set<String> existingNames = this.collectExistingMemberNames(p.roomId);",
            "int skippedDup = 0;",
            "int addedCount = 0;",
            "for (int ai = 0; ai < arr.length(); ai++) {",
            "org.json.JSONObject o = arr.optJSONObject(ai);",
            "if (o == null) continue;",
            "int added = this.addProposalMember(p, o, existingNames);",
            "if (added == 1) ++skippedDup;",
            "else if (added == 2) ++addedCount;",
            "if (addedCount == 0) {",
            "this.h.postRenderChat();",
            "return null;",
        };
        int from = 0;
        for (String needle : order) {
            int at = indexOfFrom(b, needle, from);
            assertTrue("statement missing or out of order: " + needle, at >= 0);
            from = at + 1;
        }
    }

    @Test
    public void everyHelperIsDeclaredOnceWithOneCall() {
        List<String> lines = sourceLines();
        for (String name : HELPER_NAMES) {
            int decl = 0;
            for (String l : lines) {
                if (l.trim().startsWith("private ") && l.contains(" " + name + "(")) decl++;
            }
            assertEquals("declaration count for " + name, 1, decl);
            assertEquals("call count for " + name, 1, countCalls(lines, name + "("));
        }
    }

    @Test
    public void helpersAreDeclaredInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = lines.indexOf(SIG);
        assertTrue("applyAddMemberProposal not found", prev >= 0);
        for (String sig : HELPER_SIGS) {
            int at = indexOfSignature(lines, sig);
            assertTrue("helper not found after applyAddMemberProposal: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void eachHelperKeepsItsOriginalStatements() {
        List<String> lines = sourceLines();
        for (int i = 0; i < HELPER_SIGS.length; i++) {
            List<String> helper = bodyOf(lines, HELPER_SIGS[i]);
            int from = 0;
            for (String needle : REQUIRED[i]) {
                int at = indexOfFrom(helper, needle, from);
                assertTrue(HELPER_SIGS[i].trim() + " lost or reordered: " + needle, at >= 0);
                from = at + 1;
            }
        }
    }

    private static final int[] COUNTS = {26, 5, 9, 13, 4, 4};

    @Test
    public void helpersKeepTheirStatementCount() {
        List<String> lines = sourceLines();
        for (int i = 0; i < HELPER_SIGS.length; i++) {
            List<String> helper = bodyOf(lines, HELPER_SIGS[i]);
            int n = 0;
            for (String l : helper) if (!l.trim().isEmpty()) n++;
            assertEquals("statement count for " + HELPER_NAMES[i], COUNTS[i], n);
        }
    }

    @Test
    public void memberStatusCodesMeanSkipDuplicateAndAdded() {
        List<String> b = bodyOf(sourceLines(), HELPER_SIGS[0]);
        int empty = indexOfFrom(b, "if (nm.isEmpty()) return 0;", 0);
        int dup = indexOfFrom(b, "if (existingNames.contains(nm)) return 1;", 0);
        int insertFailed = indexOfFrom(b, "if (id <= 0) return 0;", 0);
        int added = indexOfFrom(b, "return 2;", 0);
        assertTrue("空名先判", empty >= 0);
        assertTrue("再判重名", dup > empty);
        assertTrue("落库失败也算没加上", insertFailed > dup);
        assertTrue("全部走完才算加上了", added > insertFailed);
    }

    @Test
    public void countersFollowStatusCodes() {
        List<String> b = bodyOf(sourceLines(), SIG);
        int call = indexOfFrom(b, "int added = this.addProposalMember(p, o, existingNames);", 0);
        int dup = indexOfFrom(b, "if (added == 1) ++skippedDup;", 0);
        int ok = indexOfFrom(b, "else if (added == 2) ++addedCount;", 0);
        assertTrue("先拿到状态码", call >= 0);
        assertTrue("1 = 重名跳过", dup > call);
        assertTrue("2 = 已添加", ok > dup);
    }

    @Test
    public void providerCredsPreferProposalProvider() {
        List<String> b = bodyOf(sourceLines(), HELPER_SIGS[3]);
        int baseUrl = indexOfFrom(b, "String baseUrl = o.optString(\"baseUrl\", \"\").trim();", 0);
        int apiKey = indexOfFrom(b, "String apiKey = o.optString(\"apiKey\", \"\").trim();", 0);
        int provider = indexOfFrom(b, "String providerName = o.optString(\"provider\", \"\").trim();", 0);
        int useProvider = indexOfFrom(b, "if (!providerName.isEmpty()) {", 0);
        int override = indexOfFrom(b, "baseUrl = gp.baseUrl == null ? \"\" : gp.baseUrl;", 0);
        int ret = indexOfFrom(b, "return new ProposalCreds(baseUrl, apiKey);", 0);
        assertTrue("先读提案自带的地址和密钥", baseUrl >= 0 && apiKey > baseUrl);
        assertTrue("再读服务商名", provider > apiKey);
        assertTrue("有服务商名才覆盖", useProvider > provider);
        assertTrue("覆盖的是地址与密钥", override > useProvider);
        assertTrue("最后打包返回", ret > override);
    }

    @Test
    public void promptFallsBackToRoleDesc() {
        List<String> b = bodyOf(sourceLines(), HELPER_SIGS[2]);
        int asset = indexOfFrom(b, "if (prompt != null && prompt.startsWith(\"@@ASSET:\")) {", 0);
        int read = indexOfFrom(b, "prompt = this.h.readAssetPrompt(file, desc);", 0);
        int empty = indexOfFrom(b, "if (prompt == null || prompt.trim().isEmpty()) {", 0);
        int fallback = indexOfFrom(b, "prompt = desc == null ? \"\" : desc.trim();", 0);
        int log = indexOfFrom(b, "android.util.Log.w(\"VC_GM\",", 0);
        assertTrue("先试 assets 角色卡", asset >= 0 && read > asset);
        assertTrue("还是空才回落", empty > read);
        assertTrue("回落到身份描述", fallback > empty);
        assertTrue("回落要留日志", log > fallback);
    }

    @Test
    public void holderCarriesTwoCredentials() {
        List<String> lines = sourceLines();
        int at = indexOfSignature(lines, "   private static final class ProposalCreds {");
        assertTrue("ProposalCreds holder missing", at >= 0);
        List<String> block = lines.subList(at, Math.min(at + 9, lines.size()));
        String joined = String.join("\n", block);
        assertTrue("holder 要有 baseUrl", joined.contains("final String baseUrl;"));
        assertTrue("holder 要有 apiKey", joined.contains("final String apiKey;"));
        assertTrue("构造要接住 baseUrl", joined.contains("this.baseUrl = baseUrl;"));
        assertTrue("构造要接住 apiKey", joined.contains("this.apiKey = apiKey;"));
    }

    @Test
    public void noBareBlockScope() {
        for (String l : bodyOf(sourceLines(), SIG)) {
            assertTrue("bare block scope is back: " + l, !l.trim().equals("{"));
        }
    }

    @Test
    public void methodBodiesSitAtTheirBraceDepth() {
        List<String> lines = sourceLines();
        List<String> names = new ArrayList<String>();
        names.add("applyAddMemberProposal");
        names.addAll(Arrays.asList(HELPER_NAMES));
        for (String name : names) {
            List<Integer> bad = indentOffenders(lines, name);
            assertTrue(name + " has lines not at their brace depth: " + bad, bad.isEmpty());
        }
    }

    private static List<Integer> indentOffenders(List<String> lines, String name) {
        int decl = -1;
        for (int i = 0; i < lines.size(); i++) {
            String t = lines.get(i).trim();
            if ((t.startsWith("private ") || t.startsWith("public ")) && t.contains(" " + name + "(")) {
                decl = i;
            }
        }
        assertTrue("method not found: " + name, decl >= 0);
        int open = decl;
        while (!lines.get(open).trim().endsWith("{")) open++;
        int depth = 0;
        String prev = "";
        List<Integer> bad = new ArrayList<Integer>();
        for (int i = open + 1; i < lines.size(); i++) {
            String l = lines.get(i);
            String t = l.trim();
            int ind = 0;
            while (ind < l.length() && l.charAt(ind) == ' ') ind++;
            if (t.isEmpty()) continue;
            if (t.startsWith("//") || t.startsWith("/*") || t.startsWith("*")) {
                depth += count(l, '{') - count(l, '}');
                continue;
            }
            boolean close = t.startsWith("}");
            if (close) depth--;
            if (depth < 0) {
                if (ind != 3) bad.add(i + 1);
                return bad;
            }
            if (close || (!t.startsWith("//") && !isContinuation(prev, t))) {
                if (ind != 6 + 3 * depth) bad.add(i + 1);
            }
            if (close) depth++;
            depth += count(l, '{') - count(l, '}');
            prev = t;
        }
        return bad;
    }

    private static boolean isContinuation(String prev, String cur) {
        if (prev.endsWith("+") || prev.endsWith("?") || prev.endsWith(":")
                || prev.endsWith("&&") || prev.endsWith("||") || prev.endsWith("|")
                || prev.endsWith(",") || prev.endsWith("=") || prev.endsWith("(")) {
            return true;
        }
        return cur.startsWith("+") || cur.startsWith("?") || cur.startsWith(":")
                || cur.startsWith("&&") || cur.startsWith("||") || cur.startsWith("|")
                || cur.startsWith(".");
    }
}
