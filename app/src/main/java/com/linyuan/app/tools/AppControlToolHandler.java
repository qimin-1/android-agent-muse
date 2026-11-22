package com.linyuan.app.tools;

import android.content.Context;

import com.linyuan.app.LinYuanImeService;
import com.linyuan.app.ai.AiClient;
import com.linyuan.app.ai.ImageGen;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.core.ImeSwitcher;

import org.json.JSONObject;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** app_control：通话、切页、打字通道开关和设置项的读写。 */
public final class AppControlToolHandler {

    public interface Host {
        Context context();

        AppSettings settings();

        /** 把任务投递到主线程执行（ime_off 要等服务在主线程回话）。 */
        void runOnUi(Runnable r);

        /** 界面动作用主线程投递，处理器只管表达意图。 */
        void startCallIfIdle();

        void endCallIfActive();

        void newChat();

        void switchTab(int tab);

        void showHistory();

        String maskKey(String key);

        boolean applySetting(String key, String value);
    }

    public static String handle(Host host, JSONObject args) throws Exception {
        String action = args.optString("action", "");
        switch (action) {
            case "start_call":
                host.startCallIfIdle();
                return ok("已打开语音通话");
            case "end_call":
                host.endCallIfActive();
                return ok("已挂断电话");
            case "new_chat":
                host.newChat();
                return ok("已新建对话");
            case "show_settings":
                host.switchTab(1);
                return ok("已打开设置页");
            case "show_chat":
                host.switchTab(0);
                return ok("已回到对话页");
            case "show_history":
                host.showHistory();
                return ok("已打开历史对话列表");
            case "ime_on":
                return imeOn(host);
            case "ime_off":
                return imeOff(host);
            case "ime_status":
                return imeStatus(host);
            case "get_settings":
                return ok("当前设置：\n" + settingsJson(host));
            case "set_setting": {
                String key = args.optString("key", "").trim();
                String value = args.optString("value", "").trim();
                if (key.isEmpty()) return err("set_setting 需要 key 参数");
                boolean applied = host.applySetting(key, value);
                return applied
                        ? ok("已把 " + key + " 改为 " + (value.isEmpty() ? "（空）" : value))
                        : err("不支持的设置项：" + key);
            }
            default:
                return err("未知 app_control 操作");
        }
    }

    private static String imeOn(Host host) {
        Context ctx = host.context();
        if (!LinYuanImeService.isEnabledInSystem(ctx)) {
            return err("打字通道还没在系统里启用。请先在 设置→打字通道 里点「去开启」，"
                    + "在系统输入法列表里勾选「lin渊打字通道」");
        }
        if (ImeSwitcher.canSwitchSilently(ctx)) {
            if (ImeSwitcher.switchToOurs(ctx)) {
                LinYuanImeService.noteAiSwitch();
                LinYuanImeService.setHeldByUser(true);
                return ok("已切到「lin渊打字通道」输入法，并且会一直保持（之后我打字不会再自动切回）。"
                        + "你可以连续让我输入；用完了对我说「切回我的输入法」即可");
            }
            return err("切换失败（没有权限或系统拒绝）");
        }

        host.runOnUi(() -> ImeSwitcher.showPicker(ctx));
        LinYuanImeService.setHeldByUser(true);
        return err("这台机器没给「自动切换输入法」的权限（系统级，App 申请不到），"
                + "已帮你弹出输入法选择器，请点「lin渊打字通道」——"
                + "点完它就会保持住，之后我打字不会再自动切回");
    }

    private static String imeOff(Host host) throws Exception {
        Context ctx = host.context();
        LinYuanImeService.setHeldByUser(false);

        if (!LinYuanImeService.isCurrentInSystem(ctx)) {
            String cur = ImeSwitcher.currentImeId(ctx);
            return ok("现在用的不是打字通道了（当前：" + cur + "），无需切换");
        }

        final boolean[] done = new boolean[]{false};
        final CountDownLatch latch = new CountDownLatch(1);
        host.runOnUi(() -> {
            LinYuanImeService svc = LinYuanImeService.instance();
            if (svc != null) {
                done[0] = svc.switchToUserImeNow();
            }
            latch.countDown();
        });
        try {
            latch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }

        if (done[0]) {
            String saved = AppSettings.getSavedUserIme(ctx);
            return ok("已切回你的输入法" + (saved == null || saved.isEmpty() ? "" : "（" + saved + "）"));
        }

        return err("没能自动切回：打字通道服务当前不在运行。"
                + "请到系统设置→输入法 里手动切回你的输入法，或先打开一下本 App 让服务起来再试");
    }

    private static String imeStatus(Host host) throws Exception {
        Context ctx = host.context();
        boolean enabled = LinYuanImeService.isEnabledInSystem(ctx);
        boolean isOurs = LinYuanImeService.isCurrentInSystem(ctx);
        boolean held = LinYuanImeService.isHeldByUser();
        boolean canSilent = ImeSwitcher.canSwitchSilently(ctx);
        JSONObject out = new JSONObject();
        out.put("打字通道已启用", enabled);
        out.put("现在是打字通道", isOurs);
        out.put("保持状态（打完不切回）", held);
        out.put("可自动切换（有权限）", canSilent);
        out.put("当前输入法", ImeSwitcher.currentImeId(ctx));
        out.put("你原来的输入法", String.valueOf(AppSettings.getSavedUserIme(ctx)));
        return ok(out.toString());
    }

    /** 只返回打码后的 key，任何完整密钥都不出现在工具输出里。 */
    static String settingsJson(Host host) throws Exception {
        AppSettings s = host.settings();
        JSONObject out = new JSONObject();
        out.put("model", s.model);
        out.put("base_url", s.baseUrl);
        out.put("api_key", host.maskKey(s.apiKey));
        out.put("system_prompt", s.systemPrompt == null ? "" : s.systemPrompt.substring(0, Math.min(80, s.systemPrompt.length())));
        out.put("max_tokens", s.maxTokens);
        out.put("temperature", s.temperature);
        out.put("top_p", s.topP);
        out.put("thinking", s.enableThinking);
        out.put("deep_thinking", s.enableDeepThinking);
        out.put("memory_enabled", s.memoryEnabled);
        out.put("memory_tools", s.useMemoryTools);
        out.put("web_search", s.webSearchEnabled);
        out.put("voice_rate", s.rate);

        JSONObject basic = new JSONObject();

        JSONObject emb = new JSONObject();
        emb.put("base_url", s.embeddingBaseUrl);
        emb.put("model", s.embeddingModel);
        emb.put("api_key", host.maskKey(s.embeddingApiKey));
        emb.put("enabled", s.memoryUseVector);
        basic.put("embedding", emb);
        JSONObject search = new JSONObject();
        search.put("base_url", s.searchBaseUrl);
        search.put("api_key", host.maskKey(s.searchApiKey));
        search.put("pool_size", AiClient.searchPoolSize());
        search.put("count", s.searchCount);
        basic.put("search", search);
        JSONObject img = new JSONObject();
        img.put("base_url", s.imageGenBaseUrl);
        img.put("model", s.imageGenModel);
        img.put("pool_size", ImageGen.poolSize());
        img.put("concurrency", s.imageGenConcurrency);
        basic.put("image", img);
        basic.put("amap_api_key", host.maskKey(s.amapApiKey));
        out.put("basic", basic);
        return out.toString();
    }

    private static String ok(String msg) { return ToolJson.ok(msg); }

    private static String err(String msg) { return ToolJson.err(msg); }
}
