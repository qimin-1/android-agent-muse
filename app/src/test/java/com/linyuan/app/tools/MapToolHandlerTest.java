package com.linyuan.app.tools;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class MapToolHandlerTest {

    @Test
    public void parsesPlainPair() {
        assertArrayEquals(new double[]{31.23, 121.47}, MapToolHandler.parseLatLon("31.23,121.47"), 1e-9);
    }

    @Test
    public void parsesChineseCommaAndSpace() {
        assertArrayEquals(new double[]{31.23, 121.47}, MapToolHandler.parseLatLon("31.23，121.47"), 1e-9);
        assertArrayEquals(new double[]{31.23, 121.47}, MapToolHandler.parseLatLon("31.23 121.47"), 1e-9);
    }

    @Test
    public void parsesExtraParts() {
        assertArrayEquals(new double[]{31, 121}, MapToolHandler.parseLatLon("31,121,0"), 1e-9);
    }

    @Test
    public void rejectsOutOfRange() {
        assertNull(MapToolHandler.parseLatLon("91,0"));
        assertNull(MapToolHandler.parseLatLon("0,181"));
    }

    @Test
    public void rejectsNonNumeric() {
        assertNull(MapToolHandler.parseLatLon(null));
        assertNull(MapToolHandler.parseLatLon("上海"));
        assertNull(MapToolHandler.parseLatLon("31.23"));
    }

    @Test
    public void handlesOnlyMapPrefix() {
        assertTrue(MapToolHandler.handles("map_open"));
        assertTrue(MapToolHandler.handles("map_close"));
        assertFalse(MapToolHandler.handles("browser_open"));
        assertFalse(MapToolHandler.handles(null));
    }
}