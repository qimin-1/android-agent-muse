package com.linyuan.app;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;
import okio.ByteString;

/**
 * Edge-TTS（微软 Edge 浏览器"朗读"接口）在线免费通道。
 *
 * <p>非授权接口：微软改 Sec-MS-GEC 算法或 Chromium 版本号就会全量 403，崩了报错可见、不静默兜底。
 * 签名走 {@link EdgeTtsDrm}（v2，魔改 SHA-256 + CS64），固定时间戳已与 Python edge-tts 对拍通过。
 *
 * <p>WebSocket 协议（2026-10 抓包核对）：
 * <ol>
 *   <li>连 wss://speech.platform.bing.com/.../edge/v1?TrustedClientToken=...&ConnectionId=...&Sec-MS-GEC=...&Sec-MS-GEC-Version=2-143.0.3650.75</li>
 *   <li>发配置帧（text）：X-Timestamp / Content-Type:application/json / Path:speech.config + outputFormat=audio-24khz-48kbitrate-mono-mp3</li>
 *   <li>发 SSML 帧（text）：X-RequestId / Content-Type:application/ssml+xml / Path:ssml + SSML</li>
 *   <li>收二进制帧：前 2 字节大端 = header_length；解析 header 块（按 \r\n 分行、":" 分键值，Path:audio 在最后一行）；
 *       payload = raw[header_length+2 : ] 即 MP3 字节，累积。</li>
 *   <li>收文本帧 Path:turn.end → 结束。</li>
 * </ol>
 */
final class EdgeTts {

    private static final String WSS_URL =
            "wss://speech.platform.bing.com/consumer/speech/synthesize/readaloud/edge/v1"
                    + "?TrustedClientToken=6A5AA1D4EAFF4E9FB37E23D68491D6F4";
    private static final String SEC_MS_GEC_VERSION = "2-143.0.3650.75";
    private static final String DEFAULT_VOICE = "zh-CN-XiaoxiaoNeural"; // 晓晓（女，2026-10-18 用户定）
    /** 连不上或一帧音频都没拿到时抛的异常。 */
    private static final int CONNECT_TIMEOUT_MS = 15000;
    private static final int TOTAL_TIMEOUT_MS = 30000;

    private EdgeTts() { }

    /**
     * 合成到 .mp3 文件。
     *
     * @param text  要念的文字（中文/英文均可）
     * @param voice 音色，空则用 {@link #DEFAULT_VOICE}
     * @param outMp3 输出文件（建议 .mp3 扩展名）
     * @return 实际写出的绝对路径
     */
    public static String synthesize(String text, String voice, File outMp3) throws Exception {
        if (text == null || text.trim().isEmpty()) {
            throw new Exception("没有要合成的文字");
        }
        final String v = (voice == null || voice.trim().isEmpty()) ? DEFAULT_VOICE : voice.trim();
        final String cid = uuidHex();
        final String gec = EdgeTtsDrm.generateSecMsGecV2();
        final String url = WSS_URL
                + "&ConnectionId=" + cid
                + "&Sec-MS-GEC=" + gec
                + "&Sec-MS-GEC-Version=" + SEC_MS_GEC_VERSION;

        OkHttpClient client = new OkHttpClient.Builder()
                .connectTimeout(CONNECT_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                .readTimeout(TOTAL_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                .pingInterval(5, TimeUnit.SECONDS)
                .build();
        Request req = new Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                        + "(KHTML, like Gecko) Chrome/143.0.0.0 Safari/537.36 Edg/143.0.0.0")
                .header("Origin", "chrome-extension://jdiccldimpdaibmpdkjnbmckianbfold")
                .header("Pragma", "no-cache")
                .header("Cache-Control", "no-cache")
                .header("Accept-Language", "en-US,en;q=0.9")
                .build();

        final CountDownLatch done = new CountDownLatch(1);
        final AtomicReference<String> error = new AtomicReference<String>(null);
        final java.io.ByteArrayOutputStream audio = new java.io.ByteArrayOutputStream(64 * 1024);
        final AtomicReference<Integer> httpCode = new AtomicReference<Integer>(null);

        WebSocket ws = client.newWebSocket(req, new WebSocketListener() {
            @Override public void onOpen(WebSocket w, Response response) {
                try {
                    // 配置帧
                    String cfg = "X-Timestamp:" + dateString() + "\r\n"
                            + "Content-Type:application/json; charset=utf-8\r\n"
                            + "Path:speech.config\r\n\r\n"
                            + "{\"context\":{\"synthesis\":{\"audio\":{\"metadataoptions\":"
                            + "{\"sentenceBoundaryEnabled\":\"false\",\"wordBoundaryEnabled\":\"false\"},"
                            + "\"outputFormat\":\"audio-24khz-48kbitrate-mono-mp3\"}}}}\r\n";
                    w.send(cfg);
                    // SSML 帧
                    String ssml = "<speak version='1.0' xmlns='http://www.w3.org/2001/10/synthesis' xml:lang='en-US'>"
                            + "<voice name='" + v + "'>"
                            + "<prosody pitch='+0Hz' rate='+50%' volume='+0%'>" // 1.5 倍速（2 倍太快、1 倍太慢，2026-10-18 用户定）
                            + escapeXml(text.trim())
                            + "</prosody></voice></speak>";
                    String ssmlFrame = "X-RequestId:" + cid + "\r\n"
                            + "Content-Type:application/ssml+xml\r\n"
                            + "X-Timestamp:" + dateString() + "Z\r\n"
                            + "Path:ssml\r\n\r\n" + ssml;
                    w.send(ssmlFrame);
                } catch (Throwable t) {
                    error.set("发送 SSML 失败：" + t.getMessage());
                    done.countDown();
                }
            }

            @Override public void onMessage(WebSocket w, String text) {
                if (text != null && text.contains("Path:turn.end")) {
                    done.countDown();
                }
            }

            @Override public void onMessage(WebSocket w, ByteString bytes) {
                byte[] raw = bytes.toByteArray();
                if (raw.length < 2) return;
                int headerLen = ((raw[0] & 0xFF) << 8) | (raw[1] & 0xFF);
                if (headerLen > raw.length) return;
                // payload = raw[headerLen+2 : ]（前缀2字节 + header块 + \r\n 分隔）
                int payloadStart = headerLen + 2;
                if (payloadStart >= raw.length) return;
                // 仅当 header 含 Path:audio 才收（终止帧 Path:audio 但无 Content-Type 无 data 时跳过）
                if (!containsAscii(raw, 0, headerLen, "Path:audio")) return;
                audio.write(raw, payloadStart, raw.length - payloadStart);
            }

            @Override public void onFailure(WebSocket w, Throwable t, Response response) {
                if (response != null) {
                    httpCode.set(response.code());
                    error.set("HTTP " + response.code()
                            + (t != null && t.getMessage() != null ? " / " + t.getMessage() : ""));
                } else if (t != null) {
                    error.set(t.getClass().getSimpleName() + "：" + t.getMessage());
                } else {
                    error.set("WebSocket 失败（无响应）");
                }
                done.countDown();
            }

            @Override public void onClosed(WebSocket w, int code, String reason) {
                done.countDown();
            }
        });

        boolean finished = done.await(TOTAL_TIMEOUT_MS, TimeUnit.MILLISECONDS);
        try { ws.cancel(); } catch (Throwable ignored) { }
        client.dispatcher().executorService().shutdown();

        if (error.get() != null) {
            String msg = error.get();
            if (httpCode.get() != null && (httpCode.get() == 401 || httpCode.get() == 403)) {
                msg = "Edge-TTS 被拒（" + httpCode.get()
                        + "）：签名或 Chromium 版本号失效，需要更新 EdgeTtsDrm / SEC_MS_GEC_VERSION";
            }
            throw new Exception(msg);
        }
        if (!finished) {
            throw new Exception("Edge-TTS 超时（" + TOTAL_TIMEOUT_MS + "ms 没收到 turn.end）");
        }
        byte[] mp3 = audio.toByteArray();
        if (mp3.length == 0) {
            throw new Exception("Edge-TTS 没产出音频（文本可能过长或被风控）");
        }
        File parent = outMp3.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        FileOutputStream fos = new FileOutputStream(outMp3);
        try { fos.write(mp3); } finally { fos.close(); }
        return outMp3.getAbsolutePath();
    }

    private static String uuidHex() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private static String dateString() {
        SimpleDateFormat f = new SimpleDateFormat(
                "EEE MMM dd yyyy HH:mm:ss 'GMT+0000 (Coordinated Universal Time)'",
                Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(new Date());
    }

    private static String escapeXml(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '<': sb.append("&lt;"); break;
                case '>': sb.append("&gt;"); break;
                case '&': sb.append("&amp;"); break;
                case '\'': sb.append("&apos;"); break;
                case '"': sb.append("&quot;"); break;
                default: sb.append(c);
            }
        }
        return sb.toString();
    }

    /** 在 raw[off, off+len) 范围内查找 ASCII 子串。 */
    private static boolean containsAscii(byte[] raw, int off, int len, String needle) {
        byte[] n = needle.getBytes(StandardCharsets.US_ASCII);
        int end = off + len;
        outer:
        for (int i = off; i <= end - n.length; i++) {
            for (int j = 0; j < n.length; j++) {
                if ((raw[i + j] & 0xFF) != (n[j] & 0xFF)) continue outer;
            }
            return true;
        }
        return false;
    }

    /** 独立自测：合成一句话到 ./edge_test.mp3，验证整条链路。 */
    public static void main(String[] args) throws Exception {
        File out = new File("edge_test.mp3");
        long t0 = System.currentTimeMillis();
        String path = synthesize("你好，这是一段测试。", null, out);
        System.out.println("out=" + path + " size=" + out.length()
                + " 耗时=" + (System.currentTimeMillis() - t0) + "ms");
    }
}
