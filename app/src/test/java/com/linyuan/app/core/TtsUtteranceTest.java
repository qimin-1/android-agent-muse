package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Behavior tests for TextToSpeech utterance id interpretation. */
public class TtsUtteranceTest {

    @Test
    public void nullAndForeignIdsAreNeitherSaveNorReplay() {
        assertFalse(TtsUtterance.isSave(null));
        assertFalse(TtsUtterance.isReplay(null));
        assertFalse(TtsUtterance.isSave(""));
        assertFalse(TtsUtterance.isSave("save"));
        assertFalse(TtsUtterance.isSave("Save_1"));
        assertFalse(TtsUtterance.isReplay("replay"));
        assertFalse(TtsUtterance.isReplay("Replay_1"));
    }

    @Test
    public void saveIdYieldsItsMessageId() {
        assertTrue(TtsUtterance.isSave("save_42"));
        assertEquals(42L, TtsUtterance.messageId("save_42"));
        assertEquals(0L, TtsUtterance.messageId("save_0"));
    }

    @Test
    public void replayIdHasNoSavedMessageId() {
        assertTrue(TtsUtterance.isReplay("replay_42"));
        assertEquals(-1L, TtsUtterance.messageId("replay_42"));
    }

    @Test
    public void nonNumericAndEmptySuffixesFallBack() {
        assertEquals(-1L, TtsUtterance.messageId("save_abc"));
        assertEquals(-1L, TtsUtterance.messageId("save_"));
        assertEquals(-1L, TtsUtterance.messageId("save_12x"));
        assertEquals(-1L, TtsUtterance.messageId("save_ 1"));
    }

    @Test
    public void overflowFallsBackButLongMaxStillParses() {
        assertEquals(-1L, TtsUtterance.messageId("save_99999999999999999999"));
        assertEquals(Long.MAX_VALUE, TtsUtterance.messageId("save_" + Long.MAX_VALUE));
    }

    @Test
    public void negativeSuffixIsParsedLikeTheOldHelper() {
        assertEquals(-3L, TtsUtterance.messageId("save_-3"));
    }

    @Test
    public void plainIdsAndNullHaveNoMessageId() {
        assertEquals(-1L, TtsUtterance.messageId(null));
        assertEquals(-1L, TtsUtterance.messageId("answer finished"));
    }
}