package com.linyuan.app.dsh;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * 配对码解析（纯输入校验，不联网）：dsh1:// 深链、裸码两条入口，以及「地址不是码」的判定。
 *
 * <p>这一段决定「扫到什么会发出去」：只接受 https 面板、host 必须是 pair、码长度 16–200、
 * 地址长度 ≤300。写错的代价是发给服务端一个无效码（看到「二维码已过期」），或把 CA 证书
 * 下载地址当配对码发出去——两类都真实发生过。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DshPairingRobolectricTest {

    private static final String CODE16 = "0123456789abcdef";
    private static final String CODE200 = repeat('c', 200);

    @Test
    public void nullOrBlankIsNeverAPayload() {
        assertNull(DshPairing.parse(null));
        assertNull(DshPairing.parse(""));
        assertNull(DshPairing.parse("   "));
    }

    @Test
    public void deepLinkCarriesUrlCodeAndName() {
        DshPairing.Payload p = DshPairing.parse(
                "dsh1://pair?u=" + enc("https://ds.example.com") + "&c=" + CODE16 + "&n=书房电脑");
        assertNotNull(p);
        assertEquals("https://ds.example.com", p.baseUrl);
        assertEquals(CODE16, p.code);
        assertEquals("书房电脑", p.serverName);
    }

    @Test
    public void trailingSlashesAreStrippedFromTheBaseUrl() {
        DshPairing.Payload p = DshPairing.parse(
                "dsh1://pair?u=" + enc("https://ds.example.com///") + "&c=" + CODE16);
        assertNotNull(p);
        assertEquals("https://ds.example.com", p.baseUrl);
    }

    @Test
    public void onlyHttpsPanelsAreAccepted() {
        assertNull("http 明文面板不接受",
                DshPairing.parse("dsh1://pair?u=" + enc("http://ds.example.com") + "&c=" + CODE16));
        assertNull("只剩协议头也算无效地址",
                DshPairing.parse("dsh1://pair?u=" + enc("https://") + "&c=" + CODE16));
    }

    @Test
    public void deepLinkHostMustBePair() {
        assertNull(DshPairing.parse(
                "dsh1://claim?u=" + enc("https://ds.example.com") + "&c=" + CODE16));
        assertNull(DshPairing.parse(
                "dsh1://pairing?u=" + enc("https://ds.example.com") + "&c=" + CODE16));
    }

    @Test
    public void deepLinkWithoutUrlIsRejected() {
        assertNull(DshPairing.parse("dsh1://pair?c=" + CODE16));
    }

    @Test
    public void codeLengthIsBoundedAtBothEnds() {
        assertNotNull("16 位是下限且含下限",
                DshPairing.parse("dsh1://pair?u=" + enc("https://ds.example.com") + "&c=" + CODE16));
        assertNull("15 位太短",
                DshPairing.parse("dsh1://pair?u=" + enc("https://ds.example.com")
                        + "&c=" + repeat('c', 15)));
        assertNotNull("200 位是上限且含上限",
                DshPairing.parse("dsh1://pair?u=" + enc("https://ds.example.com") + "&c=" + CODE200));
        assertNull("201 位超限",
                DshPairing.parse("dsh1://pair?u=" + enc("https://ds.example.com")
                        + "&c=" + repeat('c', 201)));
    }

    @Test
    public void baseUrlLengthIsCappedAtThreeHundred() {
        String host = repeat('a', 290);
        String ok = "https://" + repeat('a', 180) + ".example.com";
        assertTrue(ok.length() <= 300);
        assertNotNull(DshPairing.parse("dsh1://pair?u=" + enc(ok) + "&c=" + CODE16));

        String tooLong = "https://" + host + ".example.com";
        assertTrue(tooLong.length() > 300);
        assertNull(DshPairing.parse("dsh1://pair?u=" + enc(tooLong) + "&c=" + CODE16));
    }

    @Test
    public void codeIsTrimmedBeforeLengthCheck() {
        DshPairing.Payload p = DshPairing.parse(
                "dsh1://pair?u=" + enc("https://ds.example.com") + "&c=" + enc(" " + CODE16 + " "));
        assertNotNull(p);
        assertEquals(CODE16, p.code);
    }

    @Test
    public void bareCodeIsRejectedWithoutADefaultServer() {
        assertNull("公开版不内置默认服务器，裸码不能配对",
                DshPairing.parse("  " + CODE16 + "  "));
    }

    @Test
    public void anythingWithASchemeIsAnAddressNotACode() {
        assertNull("CA 证书下载地址曾被当成配对码发出去",
                DshPairing.parse("https://ds.example.com/companion/ca"));
        assertNull(DshPairing.parse("http://ds.example.com/x"));
        assertNull(DshPairing.parse("dsh1://pair"));
    }

    @Test
    public void looksLikeUrlOnlyChecksForAScheme() {
        assertFalse(DshPairing.looksLikeUrl(null));
        assertFalse(DshPairing.looksLikeUrl("plain-code-0123456789"));
        assertTrue(DshPairing.looksLikeUrl("https://ds.example.com"));
        assertTrue("前后空白不影响判断", DshPairing.looksLikeUrl("  dsh1://pair  "));
    }

    @Test
    public void caDownloadUrlRequiresHttpAndTheCompanionPath() {
        assertFalse(DshPairing.isCaDownloadUrl(null));
        assertTrue(DshPairing.isCaDownloadUrl("https://ds.example.com/companion/ca"));
        assertTrue("大小写不敏感", DshPairing.isCaDownloadUrl("HTTPS://DS.EXAMPLE.COM/COMPANION/CA"));
        assertTrue("带查询参数也算",
                DshPairing.isCaDownloadUrl("http://ds.example.com/companion/ca?file=1"));
        assertFalse("ftp 不是可打开的地址", DshPairing.isCaDownloadUrl("ftp://ds.example.com/companion/ca"));
        assertFalse("普通页面不是证书地址",
                DshPairing.isCaDownloadUrl("https://ds.example.com/companion"));
    }

    private static String repeat(char c, int n) {
        StringBuilder sb = new StringBuilder(n);
        for (int i = 0; i < n; i++) {
            sb.append(c);
        }
        return sb.toString();
    }

    private static String enc(String raw) {
        return android.net.Uri.encode(raw);
    }
}