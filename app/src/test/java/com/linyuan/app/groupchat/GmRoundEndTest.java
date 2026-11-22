package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 每轮结束判定：整轮跳过、全员确认、默认同意、全员沉默、继续。 */
public class GmRoundEndTest {

    @Test
    public void resumeOnlySkipNeedsNoSpeechSomeSkipAndNoQuestion() {
        assertTrue(GmRoundEnd.onlyResumeSkipped(false, 3, false));
        assertFalse(GmRoundEnd.onlyResumeSkipped(true, 3, false));
        assertFalse(GmRoundEnd.onlyResumeSkipped(false, 0, false));
        assertFalse(GmRoundEnd.onlyResumeSkipped(false, 3, true));
    }

    @Test
    public void everyoneConfirmedEndsDiscussion() {
        Convergence c = new Convergence();
        c.active = 3;
        c.confirmed = 3;
        assertEquals(GmRoundEnd.Kind.DONE, GmRoundEnd.decide(c, true, 0));
        assertEquals(GmRoundEnd.Kind.DONE, GmRoundEnd.decide(c, false, 0));
    }

    @Test
    public void ninetyPercentAndTwoSilentRoundsDefaultsToAgreement() {
        Convergence c = new Convergence();
        c.active = 10;
        c.confirmed = 9;
        c.notConfirmed.add("甲");
        c.notConfirmedButSilent2 = 1;
        assertEquals(GmRoundEnd.Kind.DONE_BY_DEFAULT, GmRoundEnd.decide(c, true, 0));
    }

    @Test
    public void majorityButNotDefaultKeepsGoing() {
        Convergence c = new Convergence();
        c.active = 10;
        c.confirmed = 9;
        c.notConfirmed.add("甲");
        c.notConfirmedButSilent2 = 0;
        assertEquals(GmRoundEnd.Kind.CONTINUE, GmRoundEnd.decide(c, true, 0));
    }

    @Test
    public void twoSilentRoundsEndWithAllSilent() {
        Convergence c = new Convergence();
        c.active = 2;
        c.confirmed = 0;
        c.notConfirmed.add("甲");
        c.notConfirmed.add("乙");
        assertEquals(GmRoundEnd.Kind.ALL_SILENT, GmRoundEnd.decide(c, false, 2));
        assertEquals(GmRoundEnd.Kind.CONTINUE, GmRoundEnd.decide(c, false, 1));
    }

    @Test
    public void speakingKeepsDiscussionGoingEvenWithOneSilentRound() {
        Convergence c = new Convergence();
        c.active = 2;
        c.confirmed = 0;
        c.notConfirmed.add("甲");
        c.notConfirmed.add("乙");
        assertEquals(GmRoundEnd.Kind.CONTINUE, GmRoundEnd.decide(c, true, 0));
    }

    @Test
    public void storedContentMarksSilentRoundAndAppendsMarkers() {
        assertEquals("（本轮不发言）", GmText.storedContent("", null, null, false));
        assertEquals("正文", GmText.storedContent("  正文  ", "", "", false));
        assertEquals("正文\n@@THINKING:想法", GmText.storedContent("正文", "想法", null, false));
        assertEquals("正文\n@@TOOLS:工具", GmText.storedContent("正文", null, "工具", false));
        assertEquals("正文\n@@CONFIRM:1", GmText.storedContent("正文", null, null, true));
        assertEquals("正文\n@@THINKING:想\n@@TOOLS:工\n@@CONFIRM:1",
                GmText.storedContent("正文", "想", "工", true));
    }
}