package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Set;

import org.junit.Test;

/** Behavior tests for comma-separated positive id lists. */
public class IdSetTextTest {

    @Test
    public void nullAndEmptyInputsBecomeEmptySets() {
        assertTrue(IdSetText.parse(null).isEmpty());
        assertTrue(IdSetText.parse("").isEmpty());
        assertTrue(IdSetText.parse("   ").isEmpty());
    }

    @Test
    public void idsAreParsedAndWhitespaceIsTrimmed() {
        Set<Long> ids = IdSetText.parse("12, 34 ,35");
        assertEquals(3, ids.size());
        assertTrue(ids.contains(12L));
        assertTrue(ids.contains(34L));
        assertTrue(ids.contains(35L));
    }

    @Test
    public void zeroAndNegativeIdsAreSkipped() {
        assertTrue(IdSetText.parse("0,-1,-99").isEmpty());
        assertEquals(1, IdSetText.parse("0,-1,7").size());
    }

    @Test
    public void malformedTokensDoNotHideValidOnes() {
        Set<Long> ids = IdSetText.parse("abc,2,1.0,3x,4");
        assertEquals(2, ids.size());
        assertTrue(ids.contains(2L));
        assertTrue(ids.contains(4L));
    }

    @Test
    public void overflowAndEmptyTokensAreSkipped() {
        Set<Long> ids = IdSetText.parse("99999999999999999999,,5,");
        assertEquals(1, ids.size());
        assertTrue(ids.contains(5L));
    }

    @Test
    public void duplicatesCollapse() {
        assertEquals(2, IdSetText.parse("8,8,9,9,8").size());
    }

    @Test
    public void plusSignAndLongMaxStillParse() {
        Set<Long> ids = IdSetText.parse("+3," + Long.MAX_VALUE);
        assertEquals(2, ids.size());
        assertTrue(ids.contains(3L));
        assertTrue(ids.contains(Long.MAX_VALUE));
    }
}