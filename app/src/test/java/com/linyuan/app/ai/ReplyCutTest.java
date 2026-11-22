package com.linyuan.app.ai;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ReplyCutTest {

    private static boolean cut(String content, boolean confirmed, boolean stopped,
                               String finishReason, boolean done, boolean sawFinish) {
        return ReplyCut.roundCut(content, confirmed, stopped, finishReason, done, sawFinish);
    }

    @Test public void emptyContentNeverCuts() {
        assertFalse(cut("", false, false, "", false, false));
        assertFalse(cut(null, false, false, "length", false, true));
    }

    @Test public void unfinishedSentenceCutsEvenWhenUpstreamSaysDone() {
        assertTrue(cut("我还是觉得这个方案", false, false, "stop", true, true));
        assertTrue(cut("内容写了一半", false, false, "", false, false));
    }

    @Test public void finishedSentenceDoesNotCut() {
        assertFalse(cut("这件事已经办完了。", false, false, "stop", true, true));
        assertFalse(cut("好的！", false, false, "", false, false));
        assertFalse(cut("就这样吧…", false, false, "stop", true, true));
    }

    @Test public void lengthFinishAlwaysCuts() {
        assertTrue(cut("句子已经完整了。", false, false, "length", true, true));
    }

    @Test public void stopFlagAndConfirmedCompletionSuppressCut() {
        assertFalse(cut("我还是觉得这个方案", false, true, "stop", false, false));
        assertFalse(cut("我还是觉得这个方案", true, false, "stop", false, false));
    }

    @Test public void silentCutOnlyWhenContentLooksUnfinished() {
        assertTrue(cut("写了一半", false, false, "", false, false));
        assertFalse(cut("写完了。", false, false, "", false, false));
    }
}
