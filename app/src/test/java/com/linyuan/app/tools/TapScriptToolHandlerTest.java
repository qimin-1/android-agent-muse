package com.linyuan.app.tools;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class TapScriptToolHandlerTest {

    @Test
    public void dataActionsAreHandledHere() {
        assertTrue(TapScriptToolHandler.handles("describe"));
        assertTrue(TapScriptToolHandler.handles("record_tap"));
        assertTrue(TapScriptToolHandler.handles("list"));
        assertTrue(TapScriptToolHandler.handles("run"));
        assertTrue(TapScriptToolHandler.handles("delete"));
    }

    @Test
    public void recordingStaysInTheUiLayer() {
        assertFalse(TapScriptToolHandler.handles("start_recording"));
        assertFalse(TapScriptToolHandler.handles("stop_recording"));
        assertFalse(TapScriptToolHandler.handles(""));
    }
}
