package com.linyuan.app.auto;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 自动回复提示词与工具描述的结构与边界（r524 收口）。 */
public class AutoReplyPromptsTest {

    @Test
    public void wakeupAndTimeCopyIsExact() {
        String w = AutoReplyPrompts.wakeupText();
        assertEquals(316, w.length());
        assertTrue(w.startsWith("(Triggered automatically by the system - not something the user said) A new 微信"));
        assertTrue(w.endsWith("When done, briefly state in one sentence what you did this time."));
        assertEquals("[Current time] See the time line at the very top. For late-night/early-morning"
                        + " messages, think about whether replying immediately is appropriate.\n",
                AutoReplyPrompts.currentTimeNote());
    }

    @Test
    public void promptBlocksKeepTheirShape() {
        String role = AutoReplyPrompts.roleBlock();
        assertEquals(427, role.length());
        assertTrue(role.startsWith("[Who you are right now] You are lin渊"));
        assertTrue(role.contains("\n[Your job]\n"));
        assertTrue(role.endsWith("send the replies that are warranted.\n\n"));

        String steps = AutoReplyPrompts.workStepsBlock();
        assertEquals(1288, steps.length());
        assertTrue(steps.startsWith("[How to work]\n"));
        assertTrue(steps.contains("5. Decide whether this message needs a reply:\n"));
        assertTrue(steps.endsWith("and finish.\n\n"));

        String typing = AutoReplyPrompts.typingGuideBlock();
        assertEquals(1211, typing.length());
        assertTrue(typing.startsWith("[How to type and send]\n"));
        assertTrue(typing.endsWith("does not mean it was sent.\n\n"));

        String frugal = AutoReplyPrompts.frugalityBlock();
        assertEquals(586, frugal.length());
        assertTrue(frugal.startsWith("[Be frugal (avoid spinning your wheels)]\n"));
        assertTrue(frugal.endsWith("far more useful than spinning on.\n\n"));

        String rules = AutoReplyPrompts.ironRulesBlock();
        assertEquals(1300, rules.length());
        assertTrue(rules.startsWith("[Iron rules]\n"));
        assertTrue(rules.contains("Never stop after a plan sentence like \"我打算…"));
        assertTrue(rules.endsWith("do not use English.\n\n"));
    }

    @Test
    public void storeHeadersAreExact() {
        assertEquals("[Long-term memory] (about the user: a, b)",
                AutoReplyPrompts.longTermTitle("a, b"));
        assertEquals("(Facts and conclusions you normally keep for the user. When replying you must"
                        + " draw on his speaking style, forms of address and relationships - e.g."
                        + " recognizing that a person is someone he often mentions tells you how to respond.)",
                AutoReplyPrompts.longTermHint());
        assertEquals("[Your own notes]", AutoReplyPrompts.selfTitle());
        assertEquals("(About yourself. Only you will read this.)", AutoReplyPrompts.selfHint());
        assertEquals("[Entity memory (people / places / projects you know)]\n",
                AutoReplyPrompts.entityTitle());
        assertEquals("[Knowledge base excerpts (background material; mostly irrelevant - consult only"
                        + " when clearly related)]\n",
                AutoReplyPrompts.knowledgeTitle());
    }

    @Test
    public void toolDescriptionsAreExact() {
        assertEquals("Open an app (by Chinese name or package name). To enter 微信 use open_app with app=微信.",
                AutoReplyPrompts.openAppDescription());
        assertEquals("App name in Chinese (e.g. 微信) or package name (com.tencent.mm)",
                AutoReplyPrompts.openAppParam());
        assertEquals("Whether to trigger send after typing. Fails in 微信 - tap the send button instead",
                AutoReplyPrompts.accessibilitySendParam());
        assertEquals("true = save into the system gallery (only when the user asks to keep it)."
                        + " During auto-reply, **never pass true**",
                AutoReplyPrompts.screenshotKeepParam());
        assertEquals("Search terms: person name / matter / keywords, e.g. \"小王 方案\"",
                AutoReplyPrompts.searchQueryParam());
        assertEquals("Number of entries to return, default 12", AutoReplyPrompts.searchLimitParam());

        String ax = AutoReplyPrompts.accessibilityDescription();
        assertEquals(812, ax.length());
        assertTrue(ax.startsWith("Operate any screen on the phone via accessibility:"));
        assertTrue(ax.endsWith("you must tap the on-screen send button yourself."));

        String shot = AutoReplyPrompts.screenshotDescription();
        assertEquals(348, shot.length());
        assertTrue(shot.endsWith("invisible to the user."));

        String sm = AutoReplyPrompts.searchMemoryDescription();
        assertEquals(478, sm.length());
        assertTrue(sm.endsWith("(with sources)."));
    }

    @Test
    public void searchNotesAreExact() {
        assertEquals("Both keyword and vector search were used.",
                AutoReplyPrompts.keywordAndVector());
        assertEquals("Vector search did not run this time (network or config issue); **keyword hits only** -"
                        + " if the person/thing you are looking for is not in the results, that does not mean"
                        + " it does not exist; it may be worded differently.",
                AutoReplyPrompts.noVectorThisTime());
        assertEquals("The user has turned off vector search; **keyword hits only**.",
                AutoReplyPrompts.vectorOff());
        assertEquals("No related memories found. X If nothing turns up, do not force an answer"
                        + " from thin air - just respond naturally as in an ordinary 微信 chat.",
                AutoReplyPrompts.noMemoryNote("X"));
        assertEquals("X These are only search results; not all of them are necessarily relevant -"
                        + " judge for yourself which ones apply.",
                AutoReplyPrompts.resultsNote("X"));
    }

    @Test
    public void screenFallbacksAreExact() {
        assertEquals("No element found containing \"群\" (微信 screens expose no nodes to"
                        + " accessibility; in that case use take_screenshot to get coordinates and tap)",
                AutoReplyPrompts.clickTextNotFound("群"));
        assertEquals("(No text can be read from this screen - 微信 blocks accessibility reading;"
                        + " use take_screenshot to see it instead)",
                AutoReplyPrompts.noScreenText());
    }
}