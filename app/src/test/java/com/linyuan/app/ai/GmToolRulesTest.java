package com.linyuan.app.ai;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class GmToolRulesTest {

    @Test
    public void errorResultCountsAsFailureForOrdinaryTools() {
        assertTrue(GmToolRules.countsAsToolFailure("fetch_url",
                "{\"success\":false,\"error\":\"超时\"}"));
        assertTrue(GmToolRules.countsAsToolFailure("web_search", "{\"error\":\"已取消\"}"));
    }

    @Test
    public void successResultNeverCountsAsFailure() {
        assertFalse(GmToolRules.countsAsToolFailure("fetch_url",
                "{\"success\":true,\"message\":\"ok\"}"));
        assertFalse(GmToolRules.countsAsToolFailure("fetch_url", null));
    }

    @Test
    public void exemptToolsNeverCountAsFailure() {
        for (String name : new String[]{"ask_user", "report_to_user", "read_questions",
                "search_user_archive", "fetch_user_archive", "remember_research",
                "search_material_pool", "fetch_material_pool",
                "confirm_convergence", "pass_round"}) {
            assertFalse(name, GmToolRules.countsAsToolFailure(name, "{\"error\":\"x\"}"));
        }
    }

    @Test
    public void feedbackCategoryMapsKnownWords() {
        assertEquals("bug", GmToolRules.feedbackCategory("BUG"));
        assertEquals("bug", GmToolRules.feedbackCategory("这是个故障"));
        assertEquals("tool", GmToolRules.feedbackCategory("missing tool"));
        assertEquals("tool", GmToolRules.feedbackCategory("想要一个功能"));
        assertEquals("suggestion", GmToolRules.feedbackCategory("suggestion"));
        assertEquals("suggestion", GmToolRules.feedbackCategory("改进想法"));
        assertEquals("order", GmToolRules.feedbackCategory("order"));
        assertEquals("order", GmToolRules.feedbackCategory("发言顺序不合适"));
    }

    @Test
    public void feedbackCategoryDefaultsToIssue() {
        assertEquals("issue", GmToolRules.feedbackCategory(null));
        assertEquals("issue", GmToolRules.feedbackCategory("   "));
        assertEquals("issue", GmToolRules.feedbackCategory("something else"));
    }

    @Test
    public void bugWinsOverOtherKeywords() {
        assertEquals("bug", GmToolRules.feedbackCategory("tool bug"));
    }
}
