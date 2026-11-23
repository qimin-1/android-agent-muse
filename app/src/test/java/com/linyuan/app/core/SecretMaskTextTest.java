package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import org.junit.Test;

/** Behavior tests for the secret masking rule. */
public class SecretMaskTextTest {

    @Test
    public void nullAndEmptyBecomeEmpty() {
        assertEquals("", SecretMaskText.mask(null));
        assertEquals("", SecretMaskText.mask(""));
    }

    @Test
    public void shortValuesAreHiddenCompletely() {
        assertEquals("****", SecretMaskText.mask("a"));
        assertEquals("****", SecretMaskText.mask("1234567890"));
    }

    @Test
    public void elevenCharacterValueKeepsSixAndFour() {
        assertEquals("123456****8901", SecretMaskText.mask("12345678901"));
    }

    @Test
    public void longValueKeepsOnlyOuterCharacters() {
        assertEquals("abcdef****wxyz", SecretMaskText.mask("abcdefghijklmnopqrstuvwxyz"));
    }

    @Test
    public void maskedValueNeverContainsTheFullSecret() {
        String key = "0123456789abcdefghij";
        String masked = SecretMaskText.mask(key);
        assertFalse(masked.contains(key));
        assertEquals("012345****ghij", masked);
    }

    @Test
    public void emptyPlaceholderIsExact() {
        assertEquals("(空)", SecretMaskText.empty());
    }
}