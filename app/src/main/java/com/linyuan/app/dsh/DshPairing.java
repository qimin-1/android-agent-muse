package com.linyuan.app.dsh;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/** 解析 dsh1://pair 二维码并领取一次性设备令牌（只走 HTTPS）。 */
public final class DshPairing {

    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");
    private static final OkHttpClient HTTP = new OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public interface Callback {
        void onDone(boolean ok, String error, JSONObject result);
    }

    public static class Payload {
        public String baseUrl;
        public String code;
        public String serverName;
    }

    private DshPairing() { }

    /** 配对码永远不是网址（是 dsh1:// 深链或一长串随机码）。 */
    public static boolean looksLikeUrl(String raw) {
        if (raw == null) return false;
        return raw.trim().contains("://");
    }

    /**
     * 面板上「CA 证书」那个二维码的内容：证书下载地址，要用手机浏览器打开。
     * App 自己装不了系统证书（Android 不给应用这个权限），只能指路。
     */
    public static boolean isCaDownloadUrl(String raw) {
        if (raw == null) return false;
        String t = raw.trim().toLowerCase(java.util.Locale.ROOT);
        return (t.startsWith("http://") || t.startsWith("https://")) && t.contains("/companion/ca");
    }

    public static Payload parse(String raw) {
        if (raw == null) return null;
        String text = raw.trim();
        if (text.isEmpty()) return null;
        Payload p = new Payload();
        if (text.startsWith("dsh1://")) {
            Uri uri;
            try {
                uri = Uri.parse(text);
            } catch (Throwable t) {
                return null;
            }
            if (!"pair".equals(uri.getHost())) return null;
            p.baseUrl = uri.getQueryParameter("u");
            p.code = uri.getQueryParameter("c");
            p.serverName = uri.getQueryParameter("n");
        } else {
            // 只有"一长串配对码"才走这条路。带 :// 的是地址、不是码：
            // 面板上「CA 证书」那个二维码就是证书下载地址，用 App 扫它会被当成码发出去，
            // 服务端回 invalid_or_expired，用户看到的是「配对没有完成 · 二维码已过期或已被使用」
            // （用户 2026-10-21 反馈）。地址一律不当码。
            if (looksLikeUrl(text)) return null;
            p.baseUrl = DshStore.DEFAULT_BASE_URL;
            p.code = text;
            p.serverName = "";
        }
        if (p.baseUrl == null) return null;
        p.baseUrl = p.baseUrl.trim();
        while (p.baseUrl.endsWith("/")) p.baseUrl = p.baseUrl.substring(0, p.baseUrl.length() - 1);
        if (!p.baseUrl.startsWith("https://")) return null;
        if (p.baseUrl.length() > 300) return null;
        if (p.code == null) return null;
        p.code = p.code.trim();
        if (p.code.length() < 16 || p.code.length() > 200) return null;
        return p;
    }

    private static final long CLAIM_WAIT_MS = 160_000L;
    private static final long POLL_INTERVAL_MS = 1500L;

    private static final class Outcome {
        JSONObject result;
        String error;
    }

    /**
     * 把底层异常翻译成用户能照做的话。
     * 局域网直连用的是电脑自签的证书：手机没装那个 CA 时，OkHttp 抛的是
     * "Trust anchor for certification path not found." 这种英文技术句，
     * 直接甩给用户等于没说（用户 2026-10-21 反馈「说什么东西想不清楚」）。
     */
    private static String describeFailure(Throwable t) {
        for (Throwable c = t; c != null; c = c.getCause()) {
            String name = c.getClass().getSimpleName();
            boolean cert = c instanceof javax.net.ssl.SSLHandshakeException
                    || c instanceof java.security.cert.CertificateException
                    || name.contains("SSL")
                    || name.contains("Certificate");
            if (cert) {
                return DshPairingText.caTrustGuide();
            }
        }
        String m = t.getMessage();
        return DshPairingText.connectFailed(m, t);
    }

    public static void claim(Context ctx, Payload p, Callback cb) {
        final Context app = ctx.getApplicationContext();
        new Thread(() -> {
            Outcome out;
            try {
                out = claimOnce(app, p);
            } catch (Throwable t) {
                out = errorOutcome(describeFailure(t));
            }
            final JSONObject r = out.result;
            final String e = out.error;
            MAIN.post(() -> cb.onDone(r != null, e, r));
        }, "dsh-pair-claim").start();
    }

    private static Outcome claimOnce(Context app, Payload p) throws Exception {
        JSONObject body = new JSONObject()
                .put("code", p.code)
                .put("deviceName", DshStore.deviceName(app));
        Request req = new Request.Builder()
                .url(p.baseUrl + "/companion/public/pair/claim")
                .post(RequestBody.create(body.toString(), JSON))
                .header("Accept", "application/json")
                .build();
        try (Response resp = HTTP.newCall(req).execute()) {
            JSONObject obj = parseBody(resp);
            if (!resp.isSuccessful() || !obj.optBoolean("ok", false)) {
                return errorOutcome(friendlyError(resp.code(), obj.optString("error", "")));
            }
            if (!obj.optString("deviceToken", "").isEmpty()
                    && !obj.optString("deviceId", "").isEmpty()) {
                Outcome out = new Outcome();
                out.result = obj;
                return out;
            }
            String claimId = obj.optString("claimId", "");
            String claimSecret = obj.optString("claimSecret", "");
            if (!obj.optBoolean("pending", false) || claimId.isEmpty() || claimSecret.isEmpty()) {
                return errorOutcome(DshPairingText.payloadIncomplete());
            }
            return awaitApproval(p.baseUrl, claimId, claimSecret);
        }
    }

    private static Outcome awaitApproval(String baseUrl, String claimId, String claimSecret) {
        long deadline = System.currentTimeMillis() + CLAIM_WAIT_MS;
        String lastError = null;
        while (System.currentTimeMillis() < deadline) {
            try {
                Thread.sleep(POLL_INTERVAL_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
            try {
                JSONObject body = new JSONObject()
                        .put("claimId", claimId)
                        .put("claimSecret", claimSecret);
                Request req = new Request.Builder()
                        .url(baseUrl + "/companion/public/pair/status")
                        .post(RequestBody.create(body.toString(), JSON))
                        .header("Accept", "application/json")
                        .build();
                try (Response resp = HTTP.newCall(req).execute()) {
                    JSONObject obj = parseBody(resp);
                    if (resp.isSuccessful() && obj.optBoolean("ok", false)) {
                        String status = obj.optString("status", "");
                        if ("pending".equals(status)) continue;
                        if ("approved".equals(status)) {
                            if (obj.optString("deviceId", "").isEmpty()
                                    || obj.optString("deviceToken", "").isEmpty()) {
                                return errorOutcome(DshPairingText.payloadIncomplete());
                            }
                            Outcome out = new Outcome();
                            out.result = obj;
                            return out;
                        }
                        return errorOutcome(DshPairingText.unknownStatus());
                    }
                    String code = obj.optString("error", "");
                    if ("rejected".equals(code)) return errorOutcome(DshPairingText.rejected());
                    if ("revoked".equals(code)) return errorOutcome(DshPairingText.revoked());
                    if ("expired".equals(code)) {
                        return errorOutcome(DshPairingText.approvalExpired());
                    }
                    if ("invalid".equals(code)) return errorOutcome(DshPairingText.invalidCredential());
                    if (resp.code() == 429) return errorOutcome(DshPairingText.approvalPollTooFast());
                    if (resp.code() < 500) {
                        return errorOutcome(friendlyError(resp.code(), code));
                    }
                    lastError = friendlyError(resp.code(), code);
                }
            } catch (Throwable t) {
                lastError = DshPairingText.approvalReconnect();
            }
        }
        if (lastError != null) return errorOutcome(DshPairingText.approvalNotConfirmed());
        return errorOutcome(DshPairingText.approvalTimeout());
    }

    private static JSONObject parseBody(Response resp) throws Exception {
        String text = resp.body() == null ? "" : resp.body().string();
        try {
            return new JSONObject(text);
        } catch (Throwable t) {
            return new JSONObject();
        }
    }

    private static Outcome errorOutcome(String message) {
        Outcome out = new Outcome();
        out.error = message;
        return out;
    }

    private static String friendlyError(int http, String code) {
        if ("invalid_or_expired".equals(code)) {
            return DshPairingText.qrExpiredUsed();
        }
        if ("rate_limited".equals(code) || http == 429) {
            return DshPairingText.scanRateLimited();
        }
        if ("too_many_pending".equals(code) || http == 409) {
            return DshPairingText.pendingRequests();
        }
        if ("rejected".equals(code)) return DshPairingText.rejected();
        if ("revoked".equals(code)) return DshPairingText.revoked();
        if (http == 403) return DshPairingText.entryForbidden();
        if (http == 404) return DshPairingText.noEndpoint();
        if (http >= 500) return DshPairingText.serverError(http);
        return DshPairingText.failed(http, code);
    }
}
