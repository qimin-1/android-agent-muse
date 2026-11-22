package com.linyuan.app.core;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class VoiceprintGateTest {

    @Test public void belowThresholdIsRejected() {
        assertTrue(VoiceprintGate.rejects(0.59f, 0.6f));
    }

    @Test public void equalOrAbovePasses() {
        assertFalse(VoiceprintGate.rejects(0.6f, 0.6f));
        assertFalse(VoiceprintGate.rejects(0.9f, 0.6f));
    }

    @Test public void nanPassesLikeBefore() {
        assertFalse(VoiceprintGate.rejects(Float.NaN, 0.6f));
    }

    @Test public void rejectMessageShowsPercent() {
        assertEquals("声纹不匹配（46%），已忽略", VoiceprintGate.rejectMessage(0.456f));
        assertEquals("声纹不匹配（0%），已忽略", VoiceprintGate.rejectMessage(0f));
        assertEquals("声纹不匹配（100%），已忽略", VoiceprintGate.rejectMessage(1f));
    }
}
