package com.linyuan.app.tools;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PhoneQueryToolHandlerTest {

    @Test
    public void phoneQueriesAreHandledHere() {
        assertTrue(PhoneQueryToolHandler.handles("phone_status"));
        assertTrue(PhoneQueryToolHandler.handles("media_control"));
        assertTrue(PhoneQueryToolHandler.handles("contacts"));
    }

    @Test
    public void otherToolsAreLeftToTheDispatcher() {
        assertFalse(PhoneQueryToolHandler.handles("read_phone_history"));
        assertFalse(PhoneQueryToolHandler.handles("search_sessions"));
        assertFalse(PhoneQueryToolHandler.handles(""));
    }
}
