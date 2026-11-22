package com.linyuan.app.core;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class SettingsValuesTest {

    @Test
    public void parseAttemptsPreserveNullOnBadInput() {
        assertNull(SettingsValues.tryParseInt(null));
        assertNull(SettingsValues.tryParseInt("  "));
        assertNull(SettingsValues.tryParseInt("12x"));
        assertNull(SettingsValues.tryParseDouble("abc"));
        assertNull(SettingsValues.tryParseDouble(""));
    }

    @Test
    public void parseAttemptsTrimSurroundingSpaces() {
        assertEquals(Integer.valueOf(42), SettingsValues.tryParseInt(" 42 "));
        assertEquals(Double.valueOf(0.5), SettingsValues.tryParseDouble(" 0.5 "));
    }

    @Test
    public void parseIntOrFallsBackOnlyOnError() {
        assertEquals(20, SettingsValues.parseIntOr("abc", 20));
        assertEquals(20, SettingsValues.parseIntOr(null, 20));
        assertEquals(-3, SettingsValues.parseIntOr("-3", 20));
        assertEquals(7, SettingsValues.parseIntOr("7", 20));
    }

    @Test
    public void positiveOrFallsBackOnZeroAndNegative() {
        assertEquals(20, SettingsValues.parsePositiveOr("0", 20));
        assertEquals(20, SettingsValues.parsePositiveOr("-1", 20));
        assertEquals(20, SettingsValues.parsePositiveOr("x", 20));
        assertEquals(5, SettingsValues.parsePositiveOr("5", 20));
    }

    @Test
    public void positiveOrCapClampsOnlyAboveCap() {
        assertEquals(350000, SettingsValues.parsePositiveOrCap("0", 350000, 1000000));
        assertEquals(350000, SettingsValues.parsePositiveOrCap("bad", 350000, 1000000));
        assertEquals(350000, SettingsValues.parsePositiveOrCap("-9", 350000, 1000000));
        assertEquals(400000, SettingsValues.parsePositiveOrCap("400000", 350000, 1000000));
        assertEquals(1000000, SettingsValues.parsePositiveOrCap("9999999", 350000, 1000000));
    }

    @Test
    public void doubleOrFallsBackOnError() {
        assertEquals(0.9, SettingsValues.parseDoubleOr("", 0.9), 0.0);
        assertEquals(0.9, SettingsValues.parseDoubleOr("null", 0.9), 0.0);
        assertEquals(0.25, SettingsValues.parseDoubleOr("0.25", 0.9), 0.0);
        assertEquals(-1.0, SettingsValues.parseDoubleOr("-1", 0.9), 0.0);
    }

    @Test
    public void clampKeepsValuesInsideRange() {
        assertEquals(0.10, SettingsValues.clamp(0.01, 0.10, 0.95), 0.0);
        assertEquals(0.95, SettingsValues.clamp(1.5, 0.10, 0.95), 0.0);
        assertEquals(0.5, SettingsValues.clamp(0.5, 0.10, 0.95), 0.0);
        assertEquals(0, SettingsValues.clampInt(-5, 0, 60));
        assertEquals(60, SettingsValues.clampInt(99, 0, 60));
    }
}
