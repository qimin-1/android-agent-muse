package com.linyuan.app.tools;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class IntentToolHandlerTest {

    @Test
    public void onlyIntentToolsAreHandled() {
        assertTrue(IntentToolHandler.handles("open_maps_app"));
        assertTrue(IntentToolHandler.handles("send_sms"));
        assertFalse(IntentToolHandler.handles("make_call"));
        assertFalse(IntentToolHandler.handles(""));
    }

    @Test
    public void coordinatesGoStraightIntoGeoUri() throws Exception {
        assertEquals("geo:31.23,121.47?q=31.23,121.47&mode=d",
                IntentToolHandler.mapUri("31.23,121.47", "drive"));
        assertEquals("geo:31.23,121.47?q=31.23,121.47&mode=w",
                IntentToolHandler.mapUri(" 31.23 , 121.47 ", "walk"));
    }

    @Test
    public void placeNamesAreUrlEncoded() throws Exception {
        String uri = IntentToolHandler.mapUri("上海 外滩", "transit");
        assertTrue(uri.startsWith("geo:0,0?q="));
        assertTrue(uri.endsWith("&mode=r"));
        assertFalse(uri.contains(" "));
        assertTrue(uri.contains("%E4%B8%8A%E6%B5%B7"));
    }

    @Test
    public void phoneNumberDetection() {
        assertTrue(IntentToolHandler.looksLikePhoneNumber("13800138000"));
        assertTrue(IntentToolHandler.looksLikePhoneNumber("+86 138-0013-8000"));
        assertTrue(IntentToolHandler.looksLikePhoneNumber("*123#"));
        assertFalse(IntentToolHandler.looksLikePhoneNumber("妈妈"));
        assertFalse(IntentToolHandler.looksLikePhoneNumber(""));
        assertFalse(IntentToolHandler.looksLikePhoneNumber(null));
    }
}
