package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Behavior tests for boolean and long parsing shared by settings and tools. */
public class SettingsValuesParsingTest {

    @Test
    public void booleanAcceptsEnglishForms() {
        assertTrue(SettingsValues.parseBool("true"));
        assertTrue(SettingsValues.parseBool("TRUE"));
        assertTrue(SettingsValues.parseBool("True"));
        assertTrue(SettingsValues.parseBool("1"));
    }

    @Test
    public void booleanAcceptsChineseForms() {
        assertTrue(SettingsValues.parseBool("开"));
        assertTrue(SettingsValues.parseBool("是"));
    }

    @Test
    public void booleanRejectsEverythingElse() {
        assertFalse(SettingsValues.parseBool(null));
        assertFalse(SettingsValues.parseBool(""));
        assertFalse(SettingsValues.parseBool("0"));
        assertFalse(SettingsValues.parseBool("yes"));
        assertFalse(SettingsValues.parseBool(" true "));
    }

    @Test
    public void longParsingTrimsAndKeepsSign() {
        assertEquals(42L, SettingsValues.parseLongOr(" 42 ", 0L));
        assertEquals(-7L, SettingsValues.parseLongOr("-7", 0L));
        assertEquals(0L, SettingsValues.parseLongOr("0", 9L));
    }

    @Test
    public void longParsingFallsBackOnBadInput() {
        assertEquals(5L, SettingsValues.parseLongOr(null, 5L));
        assertEquals(5L, SettingsValues.parseLongOr("", 5L));
        assertEquals(5L, SettingsValues.parseLongOr("abc", 5L));
        assertEquals(5L, SettingsValues.parseLongOr("999999999999999999999", 5L));
    }

    @Test
    public void longParsingUsesTheGivenFallback() {
        assertEquals(-99L, SettingsValues.parseLongOr("nope", -99L));
    }
}