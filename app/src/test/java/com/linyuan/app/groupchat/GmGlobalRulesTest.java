package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.junit.Test;

public class GmGlobalRulesTest {

    private static String sha256(String text) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] digest = md.digest(text.getBytes(StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        for (byte b : digest) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    @Test
    public void devRulesKeepTheirExactWording() throws Exception {
        assertEquals(985, GmGlobalRules.DEV.length());
        assertEquals("40a0877429cc6d71b5bcab068774ef1cdce76c4bd909c957025fb872b171edbb",
                sha256(GmGlobalRules.DEV));
        assertTrue(GmGlobalRules.DEV.startsWith("【本群目的】"));
        assertTrue(GmGlobalRules.DEV.contains("ask_user"));
        assertTrue(GmGlobalRules.DEV.endsWith("验收标准。"));
    }

    @Test
    public void sceneRulesKeepTheirExactWording() throws Exception {
        assertEquals(244, GmGlobalRules.SCENE.length());
        assertEquals("a2a047989f8d9e7b7bdc5bd996d82b950ee7a26907f805a6df313273e2658987",
                sha256(GmGlobalRules.SCENE));
        assertTrue(GmGlobalRules.SCENE.startsWith("【讨论纪律】"));
        assertFalse(GmGlobalRules.SCENE.contains("【本群目的】"));
    }

    @Test
    public void personalRulesKeepTheirExactWording() throws Exception {
        assertEquals(448, GmGlobalRules.PERSONAL.length());
        assertEquals("f304cab1a33f612552ff1298bb5b82a8bbbe827889cd1b0ae6d5c02cf5fe2c09",
                sha256(GmGlobalRules.PERSONAL));
        assertTrue(GmGlobalRules.PERSONAL.contains("【本群阵容】"));
        assertTrue(GmGlobalRules.PERSONAL.endsWith("验收标准。"));
    }

    @Test
    public void threeRoutesStayDistinct() {
        assertNotEquals(GmGlobalRules.DEV, GmGlobalRules.SCENE);
        assertNotEquals(GmGlobalRules.DEV, GmGlobalRules.PERSONAL);
        assertNotEquals(GmGlobalRules.SCENE, GmGlobalRules.PERSONAL);
    }
}