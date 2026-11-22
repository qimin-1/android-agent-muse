package com.linyuan.app.tools;

import android.content.Context;

import com.linyuan.app.ai.ImageGen;
import com.linyuan.app.core.AppSettings;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/** generate_image / list_image_models：并发生成、超时兜底、结果路径交回宿主记录。 */
public final class ImageToolHandler {

    public interface Host {
        Context context();

        AppSettings settings();

        /** 生成成功后由宿主记录路径和模型，用于把图片挂在这条回复下面。 */
        void rememberGenerated(List<String> paths, String model);
    }

    private static final int MAX_COUNT = 6;
    private static final int GEN_TIMEOUT_SECONDS = 240;

    public static boolean handles(String name) {
        return "generate_image".equals(name) || "list_image_models".equals(name);
    }

    public static String handle(Host host, String name, JSONObject args) throws Exception {
        if ("generate_image".equals(name)) return generate(host, args);
        return listModels(host);
    }

    static int clampCount(int count) {
        if (count < 1) return 1;
        return Math.min(count, MAX_COUNT);
    }

    static String normalizeSize(String size) {
        if (!ImageGen.SIZE_SQUARE.equals(size) && !ImageGen.SIZE_LANDSCAPE.equals(size)
                && !ImageGen.SIZE_PORTRAIT.equals(size)) {
            return ImageGen.SIZE_SQUARE;
        }
        return size;
    }

    static String normalizeModel(String model, String configured) {
        if (!ImageGen.MODEL_FAST.equals(model) && !ImageGen.MODEL_PRO.equals(model)) {
            return configured;
        }
        return model;
    }

    private static String generate(Host host, JSONObject args) throws Exception {
        String prompt = args.optString("prompt", "").trim();
        if (prompt.isEmpty()) return err("prompt 是必填：写清楚要画什么");
        AppSettings settings = host.settings();
        String size = normalizeSize(args.optString("size", "").trim());
        String model = normalizeModel(args.optString("model", "").trim(), settings.imageGenModel);
        int count = clampCount(args.optInt("count", 1));

        if (ImageGen.poolSize() == 0) ImageGen.refreshPool(settings);
        if (ImageGen.poolSize() == 0) return err("生图密钥池为空，检查 AppSettings.BUILTIN_IMAGE_KEY_POOL");

        final Context ctx = host.context();
        final String fPrompt = prompt, fSize = size, fModel = model;
        final int fCount = count;

        List<ImageGen.GenResult> results = runGenerations(ctx, settings, fPrompt, fCount, fModel, fSize);

        StringBuilder paths = new StringBuilder();
        StringBuilder errs = new StringBuilder();
        List<String> pathList = new ArrayList<>();
        int okN = collectResults(results, pathList, paths, errs);

        if (okN == 0) {
            return err("生图失败：" + (errs.length() > 0 ? errs.toString() : "未知原因"));
        }

        host.rememberGenerated(pathList, fModel);
        return buildGenerateResponse(okN, fModel, fSize, paths, errs);
    }

    /** 最多 3 路并发提交，每个任务按 GEN_TIMEOUT_SECONDS 取结果；超时/中断在结果里记一条错误。 */
    private static List<ImageGen.GenResult> runGenerations(Context ctx, AppSettings settings, String prompt,
                                                          int count, String model, String size) throws Exception {
        List<ImageGen.GenResult> results = new ArrayList<>();
        ExecutorService ex = Executors.newFixedThreadPool(Math.min(count, 3));
        List<Future<ImageGen.GenResult>> futs = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            futs.add(ex.submit(() -> ImageGen.generateAndSave(ctx, settings, prompt, model, size)));
        }
        for (Future<ImageGen.GenResult> f : futs) {
            try {
                results.add(f.get(GEN_TIMEOUT_SECONDS, TimeUnit.SECONDS));
            } catch (Exception e) {
                ImageGen.GenResult bad = new ImageGen.GenResult();
                bad.error = "超时或中断：" + e.getMessage();
                results.add(bad);
            }
        }
        ex.shutdown();
        return results;
    }

    /** 成功路径逐行拼、失败原因用「；」拼；返回成功张数。 */
    private static int collectResults(List<ImageGen.GenResult> results, List<String> pathList,
                                      StringBuilder paths, StringBuilder errs) {
        int okN = 0;
        for (ImageGen.GenResult r : results) {
            if (r != null && r.ok && r.localPath != null) {
                okN++;
                if (paths.length() > 0) paths.append("\n");
                paths.append(r.localPath);
                pathList.add(r.localPath);
            } else if (r != null && r.error != null && !r.error.isEmpty()) {
                if (errs.length() > 0) errs.append("；");
                errs.append(r.error);
            }
        }
        return okN;
    }

    /** 给模型的回执：张数/模型/尺寸/路径，外加「怎么说这张画」的提示；有部分失败就一并报。 */
    private static String buildGenerateResponse(int okN, String model, String size,
                                                StringBuilder paths, StringBuilder errs) throws Exception {
        JSONObject out = new JSONObject();
        out.put("ok", true);
        out.put("count", okN);
        out.put("model", model);
        out.put("size", size);
        out.put("paths", paths.toString());
        out.put("note", "图片已生成，会显示在这条回复里（在「工具调用」下面新增的「图片生成」一栏），"
                + "同时自动存进「画廊」（主对话输入框 ＋ 面板第二页的「画廊」可看全部历史、保存到相册、看参数）。"
                + "请用一两句话说说你画了什么、为什么这么设计，不要重复列出图片路径。");
        if (errs.length() > 0) out.put("partial_errors", errs.toString());
        return out.toString();
    }

    private static String listModels(Host host) throws Exception {
        JSONArray arr = new JSONArray();
        arr.put(new JSONObject()
                .put("model", ImageGen.MODEL_PRO)
                .put("note", "高版本，质量更好（约 9 秒）—— **默认首选**")
                .put("sizes", new JSONArray().put(ImageGen.SIZE_SQUARE)
                        .put(ImageGen.SIZE_LANDSCAPE).put(ImageGen.SIZE_PORTRAIT))
                .put("ratio_hint", "1:1 / 16:9 / 9:16"));
        arr.put(new JSONObject()
                .put("model", ImageGen.MODEL_FAST)
                .put("note", "低版本，快一点（约 8 秒）—— 只在用户要「快」时用")
                .put("sizes", new JSONArray().put(ImageGen.SIZE_SQUARE)
                        .put(ImageGen.SIZE_LANDSCAPE).put(ImageGen.SIZE_PORTRAIT))
                .put("ratio_hint", "1:1 / 16:9 / 9:16"));
        JSONObject out = new JSONObject();
        out.put("models", arr);
        out.put("count_per_request", "每次请求只能出 1 张（上游限制），要 N 张由系统自动并发多次调用，"
                + "你只要在 generate_image 里填 count 即可");
        out.put("default", host.settings().imageGenModel);
        out.put("pool_size", ImageGen.poolSize());
        return out.toString();
    }

    private static String err(String msg) { return ToolJson.err(msg); }
}
