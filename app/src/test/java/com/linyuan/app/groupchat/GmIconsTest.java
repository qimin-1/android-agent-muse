package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 群聊图标常量的精确值。 */
public class GmIconsTest {

    @Test
    public void iconsAreExact() {
        assertEquals("\ud83d\udccc", GmIcons.pin());
        assertEquals("\ud83d\udd22", GmIcons.numbered());
        assertEquals("\u26a0\ufe0f", GmIcons.warn());
        assertEquals("\u25b6\ufe0f", GmIcons.play());
        assertEquals("\u2699\ufe0f", GmIcons.gear());
        assertEquals("\ud83d\ude4b", GmIcons.hand());
        assertEquals("\ud83d\udd17", GmIcons.link());
        assertEquals("\u2753", GmIcons.question());
        assertEquals("\u2705", GmIcons.check());
        assertEquals("\ud83e\udd1d", GmIcons.handshake());
        assertEquals("\u23e9", GmIcons.fastForward());
        assertEquals("\ud83e\udd16", GmIcons.robot());
        assertEquals("\u3001", GmIcons.separator());
    }
}
