package com.linyuan.app.ai;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 「只说不做」三类纠正的判定与文案；三者的前置条件历史上并不相同。 */
public class ReplyNudgeTest {

    private static final String FABRICATED =
            "已经帮你打开了浏览器。\n🔧 browser_open(https://example.com)";

    private static final String ANNOUNCE = "我先帮你把这条消息存一下";

    private static final String CLAIMED_SEND = "已经发送给张三了，他看到会回你。";

    @Test public void noContentMeansNoNudge() {
        assertEquals(ReplyNudge.Kind.NONE,
                ReplyNudge.decide("", null, true, true, false, 0));
        assertEquals(ReplyNudge.Kind.NONE,
                ReplyNudge.decide(null, null, true, true, false, 0));
    }

    @Test public void withoutToolsOrHandlerNoNudge() {
        assertEquals(ReplyNudge.Kind.NONE,
                ReplyNudge.decide(FABRICATED, null, false, true, false, 0));
        assertEquals(ReplyNudge.Kind.NONE,
                ReplyNudge.decide(FABRICATED, null, true, false, false, 0));
    }

    @Test public void capAtTwoNudges() {
        assertEquals(ReplyNudge.Kind.NONE,
                ReplyNudge.decide(FABRICATED, null, true, true, false, ReplyNudge.MAX_NUDGES));
    }

    @Test public void toolCallsThisRoundSuppressEverything() {
        assertEquals(ReplyNudge.Kind.NONE,
                ReplyNudge.decide(FABRICATED, null, true, true, true, 0));
        assertEquals(ReplyNudge.Kind.NONE,
                ReplyNudge.decide(ANNOUNCE, null, true, true, true, 0));
    }

    @Test public void fabricatedLineWinsWhenNoToolLog() {
        assertEquals(ReplyNudge.Kind.FABRICATED,
                ReplyNudge.decide(FABRICATED, "", true, true, false, 0));
        assertEquals(ReplyNudge.Kind.FABRICATED,
                ReplyNudge.decide(FABRICATED, null, true, true, false, 0));
    }

    @Test public void fabricatedLineWithToolLogIsNotFabricated() {
        // 历史行为：只要本轮有工具日志，就不再判「谎报完成」。
        assertEquals(ReplyNudge.Kind.NONE,
                ReplyNudge.decide(FABRICATED, "🔧 browser_open", true, true, false, 0));
    }

    @Test public void announcementFiresEvenWithToolLog() {
        // 历史行为：这条不看日志是否为空。
        assertEquals(ReplyNudge.Kind.ANNOUNCEMENT,
                ReplyNudge.decide(ANNOUNCE, "🔧 search(x)", true, true, false, 0));
        assertEquals(ReplyNudge.Kind.ANNOUNCEMENT,
                ReplyNudge.decide(ANNOUNCE, "", true, true, false, 0));
    }

    @Test public void claimedSendFiresWhenNoTypingTool() {
        assertEquals(ReplyNudge.Kind.CLAIMED_SEND,
                ReplyNudge.decide(CLAIMED_SEND, "🔧 search(x)", true, true, false, 0));
    }

    @Test public void claimedSendSuppressedWhenTypingToolRan() {
        assertEquals(ReplyNudge.Kind.NONE,
                ReplyNudge.decide(CLAIMED_SEND, "🔧 type(hello, send=true)", true, true, false, 0));
    }

    @Test public void cleanReplyNeedsNoNudge() {
        assertEquals(ReplyNudge.Kind.NONE,
                ReplyNudge.decide("今天天气不错，适合出门走走。", "", true, true, false, 0));
    }

    @Test public void fabricatedLabelIsToolNameOrFallback() {
        assertEquals("browser_open", ReplyNudge.label(ReplyNudge.Kind.FABRICATED, FABRICATED));
        assertEquals("（只写了结论，没调工具）",
                ReplyNudge.label(ReplyNudge.Kind.FABRICATED, "我已经帮你打开了浏览器，你可以直接看了。"));
    }

    @Test public void assistantContentStripsFabricatedLines() {
        String kept = ReplyNudge.assistantContent(ReplyNudge.Kind.FABRICATED, FABRICATED);
        assertFalse(kept.contains("browser_open"));
        assertTrue(kept.contains("浏览器"));

        assertEquals(ANNOUNCE, ReplyNudge.assistantContent(ReplyNudge.Kind.ANNOUNCEMENT, ANNOUNCE));
    }

    @Test public void onlyAnnouncementCountsTowardAnswer() {
        assertTrue(ReplyNudge.countsTowardAnswer(ReplyNudge.Kind.ANNOUNCEMENT));
        assertFalse(ReplyNudge.countsTowardAnswer(ReplyNudge.Kind.FABRICATED));
        assertFalse(ReplyNudge.countsTowardAnswer(ReplyNudge.Kind.CLAIMED_SEND));
    }

    @Test public void onlyFabricatedShowsDiscardNote() {
        assertNotNull(ReplyNudge.discardNote(ReplyNudge.Kind.FABRICATED));
        assertNull(ReplyNudge.discardNote(ReplyNudge.Kind.ANNOUNCEMENT));
        assertNull(ReplyNudge.discardNote(ReplyNudge.Kind.CLAIMED_SEND));
        assertNull(ReplyNudge.discardNote(ReplyNudge.Kind.NONE));
    }

    @Test public void promptsDifferPerKind() {
        String fab = ReplyNudge.followUpPrompt(ReplyNudge.Kind.FABRICATED, FABRICATED);
        String ann = ReplyNudge.followUpPrompt(ReplyNudge.Kind.ANNOUNCEMENT, ANNOUNCE);
        String sent = ReplyNudge.followUpPrompt(ReplyNudge.Kind.CLAIMED_SEND, CLAIMED_SEND);
        assertTrue(fab.contains("never actually happened"));
        assertTrue(ann.contains("has not actually been performed"));
        assertTrue(sent.contains("never called the typing tool"));
        assertEquals("", ReplyNudge.followUpPrompt(ReplyNudge.Kind.NONE, ""));
    }

    @Test public void logLevelsMatchHistory() {
        assertTrue(ReplyNudge.logsAsWarning(ReplyNudge.Kind.FABRICATED));
        assertFalse("『只说不做』历史上是 info", ReplyNudge.logsAsWarning(ReplyNudge.Kind.ANNOUNCEMENT));
        assertTrue(ReplyNudge.logsAsWarning(ReplyNudge.Kind.CLAIMED_SEND));
    }

    @Test public void logMessageTruncatesPerKind() {
        String longText = new StringBuilder().append("我先帮你").append(new String(new char[120]).replace('\0', '啊')).toString();
        String ann = ReplyNudge.logMessage(ReplyNudge.Kind.ANNOUNCEMENT, longText, 1);
        assertTrue(ann.contains("(第 1 次)"));
        assertTrue("只截前 40 字", ann.length() < longText.length());

        String sent = ReplyNudge.logMessage(ReplyNudge.Kind.CLAIMED_SEND, longText, 2);
        assertTrue(sent.contains("谎报已发送"));
    }
}
