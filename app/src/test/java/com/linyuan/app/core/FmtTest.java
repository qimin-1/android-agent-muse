package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 聊天和用量面板共用的数字短写法，边界不能随搬家漂移。 */
public class FmtTest {

    @Test
    public void smallNumbersStayAsIs() {
        assertEquals("0", Fmt.num(0));
        assertEquals("9999", Fmt.num(9999));
        assertEquals("-1", Fmt.num(-1));
    }

    @Test
    public void tenThousandStartsWithOneWan() {
        assertEquals("1万", Fmt.num(10000));
        assertEquals("1.5万", Fmt.num(15000));
    }

    @Test
    public void tenthsTruncateDown() {
        assertEquals("1.4万", Fmt.num(14999));
        assertEquals("9.9万", Fmt.num(99999));
    }

    @Test
    public void hundredThousandIsTenWan() {
        assertEquals("10万", Fmt.num(100000));
        assertEquals("12.3万", Fmt.num(123456));
    }
}
