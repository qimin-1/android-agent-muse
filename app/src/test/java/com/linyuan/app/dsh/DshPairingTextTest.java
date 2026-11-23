package com.linyuan.app.dsh;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class DshPairingTextTest {

    @Test
    public void failureGuideAndConnectError() {
        String guide = DshPairingText.caTrustGuide();
        assertTrue(guide.startsWith("电脑用的是自签证书，这台手机还没信任它。\n\n"));
        assertTrue(guide.contains("设置 → 密码与安全 → 系统安全 → 凭据存储 → 从存储设备安装证书 → 选「CA 证书」"));
        assertTrue(guide.endsWith("能看到 DSH Companion LAN CA 就是装好了。"));
        assertEquals("连不上电脑：ConnectException",
                DshPairingText.connectFailed(null, new java.net.ConnectException("refused")));
        assertEquals("连不上电脑：timeout",
                DshPairingText.connectFailed("timeout", new RuntimeException()));
    }

    @Test
    public void claimAndApprovalErrors() {
        assertEquals("电脑返回的配对信息不完整", DshPairingText.payloadIncomplete());
        assertEquals("电脑返回了未知的配对状态", DshPairingText.unknownStatus());
        assertEquals("电脑端拒绝了这次配对。", DshPairingText.rejected());
        assertEquals("这次配对已被电脑取消。", DshPairingText.revoked());
        assertEquals("电脑端没有在 3 分钟内确认，配对已失效，请重新生成二维码。",
                DshPairingText.approvalExpired());
        assertEquals("配对凭据无效，请重新扫码。", DshPairingText.invalidCredential());
        assertEquals("等待电脑确认时请求太频繁，请稍后重试。", DshPairingText.approvalPollTooFast());
    }

    @Test
    public void approvalRetryAndTimeout() {
        assertEquals("等待电脑确认时连接中断，仍在重试…", DshPairingText.approvalReconnect());
        assertEquals("电脑端没有确认配对，请重试。", DshPairingText.approvalNotConfirmed());
        assertEquals("电脑端没有确认配对，已超时，请重新生成二维码。", DshPairingText.approvalTimeout());
    }

    @Test
    public void friendlyHttpErrors() {
        assertEquals("二维码已过期或已被使用。请在电脑的设置页重新点「显示配对二维码」。",
                DshPairingText.qrExpiredUsed());
        assertEquals("尝试得太频繁了，等一分钟再扫。", DshPairingText.scanRateLimited());
        assertEquals("电脑上还有没确认的配对请求，请先在电脑上允许或拒绝。", DshPairingText.pendingRequests());
        assertEquals("电脑端的配对入口拒绝了这次请求。", DshPairingText.entryForbidden());
        assertEquals("电脑端没有配对接口，确认 dsh 插件已启动。", DshPairingText.noEndpoint());
        assertEquals("电脑端出错了（HTTP 502）。", DshPairingText.serverError(502));
        assertEquals("配对失败（HTTP 400）", DshPairingText.failed(400, ""));
        assertEquals("配对失败（HTTP 400 · bad_request）", DshPairingText.failed(400, "bad_request"));
    }
}