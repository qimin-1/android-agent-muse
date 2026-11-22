package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Behavior tests for the TextToSpeech speaking-rate rule. */
public class TtsRateTest {

    @Test
    public void normalRateIsKept() {
        assertEquals(1.5f, TtsRate.of("1.5"), 0.0001f);
    }

    @Test
    public void lowRateIsClampedToMinimum() {
        assertEquals(0.5f, TtsRate.of("0.1"), 0.0001f);
        assertEquals(0.5f, TtsRate.of("0.5"), 0.0001f);
    }

    @Test
    public void highRateIsClampedToMaximum() {
        assertEquals(2.0f, TtsRate.of("5"), 0.0001f);
        assertEquals(2.0f, TtsRate.of("2.0"), 0.0001f);
    }

    @Test
    public void unparsableInputFallsBack() {
        assertEquals(1.0f, TtsRate.of("abc"), 0.0001f);
        assertEquals(1.0f, TtsRate.of(null), 0.0001f);
        assertEquals(1.0f, TtsRate.of(""), 0.0001f);
        assertEquals(1.0f, TtsRate.of("   "), 0.0001f);
    }

    @Test
    public void surroundingWhitespaceIsAccepted() {
        assertEquals(1.25f, TtsRate.of(" 1.25 "), 0.0001f);
    }

    @Test
    public void infinitiesAreClamped() {
        assertEquals(2.0f, TtsRate.of("Infinity"), 0.0001f);
        assertEquals(0.5f, TtsRate.of("-Infinity"), 0.0001f);
    }

    @Test
    public void nanStillFlowsThroughLikeTheOldCode() {
        assertTrue(Float.isNaN(TtsRate.of("NaN")));
    }

    @Test
    public void exponentNotationIsParsed() {
        assertEquals(1.0f, TtsRate.of("1e0"), 0.0001f);
    }
}