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
                return "电脑用的是自签证书，这台手机还没信任它。\n\n"
                        + "注意：光把证书文件下载下来不算装好，还要走一遍系统安装——\n"
                        + "设置 → 密码与安全 → 系统安全 → 凭据存储 → 从存储设备安装证书 → 选「CA 证书」"
                        + "（不是「VPN 和应用用户证书」，也不是「WLAN 证书」）→ 仍然安装 → 从「下载」里挑那个 .crt。\n\n"
                        + "装完把本 App 完全退掉（后台划掉）再打开，然后重新扫配对码。\n\n"
                        + "想确认装没装上：凭据存储 → 信任的证书 → 「用户」标签页，能看到 DSH Companion LAN CA 就是装好了。";
            }
        }
        String m = t.getMessage();
        return "连不上电脑：" + (m == null ? t.getClass().getSimpleName() : m);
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
                return errorOutcome("电脑返回的配对信息不完整");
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
                                return errorOutcome("电脑返回的配对信息不完整");
                            }
                            Outcome out = new Outcome();
                            out.result = obj;
                            return out;
                        }
                        return errorOutcome("电脑返回了未知的配对状态");
                    }
                    String code = obj.optString("error", "");
                    if ("rejected".equals(code)) return errorOutcome("电脑端拒绝了这次配对。");
                    if ("revoked".equals(code)) return errorOutcome("这次配对已被电脑取消。");
                    if ("expired".equals(code)) {
                        return errorOutcome("电脑端没有在 3 分钟内确认，配对已失效，请重新生成二维码。");
                    }
                    if ("invalid".equals(code)) return errorOutcome("配对凭据无效，请重新扫码。");
                    if (resp.code() == 429) return errorOutcome("等待电脑确认时请求太频繁，请稍后重试。");
                    if (resp.code() < 500) {
                        return errorOutcome(friendlyError(resp.code(), code));
                    }
                    lastError = friendlyError(resp.code(), code);
                }
            } catch (Throwable t) {
                lastError = "等待电脑确认时连接中断，仍在重试…";
            }
        }
        if (lastError != null) return errorOutcome("电脑端没有确认配对，请重试。");
        return errorOutcome("电脑端没有确认配对，已超时，请重新生成二维码。");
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
            return "二维码已过期或已被使用。请在电脑的设置页重新点「显示配对二维码」。";
        }
        if ("rate_limited".equals(code) || http == 429) {
            return "尝试得太频繁了，等一分钟再扫。";
        }
        if ("too_many_pending".equals(code) || http == 409) {
            return "电脑上还有没确认的配对请求，请先在电脑上允许或拒绝。";
        }
        if ("rejected".equals(code)) return "电脑端拒绝了这次配对。";
        if ("revoked".equals(code)) return "这次配对已被电脑取消。";
        if (http == 403) return "电脑端的配对入口拒绝了这次请求。";
        if (http == 404) return "电脑端没有配对接口，确认 dsh 插件已启动。";
        if (http >= 500) return "电脑端出错了（HTTP " + http + "）。";
        return "配对失败（HTTP " + http + (code.isEmpty() ? "" : " · " + code) + "）";
    }
}
