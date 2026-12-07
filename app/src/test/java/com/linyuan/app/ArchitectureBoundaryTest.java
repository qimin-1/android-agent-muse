package com.linyuan.app;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

/**
 * V3-072：包级依赖边界守卫。
 *
 * <p>项目是单 Gradle 模块（ARCHITECTURE §2 的明确取舍），所以模块化靠包边界 +
 * 可执行断言，而不是拆模块。这里把「低层包不许反向依赖高层包」写成测试：
 * core 不许碰 data/ui/ai/...；data 不许碰 ui/groupchat；ai 不许碰 ui/groupchat；
 * tools/voice/perception/dsh/assistant/chat/auto 不许碰 ui/groupchat。
 *
 * <p>存量违规冻结在 {@code config/architecture-baseline.txt}（按「文件|目标包|条数」），
 * 只许减少、不许增加；新文件新增一条违规就会判红。修掉存量后重新生成基线即可。
 * 生成方式（只在本机跑一次）：
 * <pre>
 * ARCH_WRITE_BASELINE=1 ./gradlew :app:testDebugUnitTest \
 *     --tests com.linyuan.app.ArchitectureBoundaryTest -PasciiBuildDir
 * </pre>
 */
public class ArchitectureBoundaryTest {

    private static final Pattern IMPORT = Pattern.compile(
            "^import\\s+(?:static\\s+)?com\\.linyuan\\.app\\.([A-Za-z0-9_]+)(?:\\.|;)");

    /** 低层包 → 禁止依赖的目标包；<root> 表示 com.linyuan.app 根包。 */
    private static final Map<String, Set<String>> FORBIDDEN = new LinkedHashMap<String, Set<String>>();

    static {
        forbid("core", "data", "ui", "groupchat", "ai", "tools", "assistant", "dsh", "perception", "voice", "root");
        forbid("data", "ui", "groupchat", "ai", "assistant", "tools", "root");
        forbid("ai", "ui", "groupchat", "perception", "assistant", "voice");
        forbid("tools", "ui", "groupchat");
        forbid("voice", "ui", "groupchat");
        forbid("perception", "ui", "groupchat");
        forbid("dsh", "ui", "groupchat");
        forbid("assistant", "ui", "groupchat");
        forbid("chat", "ui", "groupchat");
        forbid("auto", "ui", "groupchat");
    }

    private static void forbid(String source, String... targets) {
        FORBIDDEN.put(source, new LinkedHashSet<String>(Arrays.asList(targets)));
    }

    private static File root;

    private static synchronized File root() {
        if (root != null) return root;
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            if (new File(dir, "app/src/main/java").isDirectory()) {
                root = dir;
                return dir;
            }
            dir = dir.getParentFile();
        }
        fail("repo root not found from " + new File("").getAbsolutePath());
        return null;
    }

    @Test
    public void noNewViolationsAgainstFrozenBaseline() throws Exception {
        Map<String, Integer> current = scan();
        if ("1".equals(System.getenv("ARCH_WRITE_BASELINE"))) {
            writeBaseline(current);
            return;
        }
        Map<String, Integer> baseline = readBaseline();
        List<String> additions = new ArrayList<String>();
        for (Map.Entry<String, Integer> e : current.entrySet()) {
            int allowed = baseline.containsKey(e.getKey()) ? baseline.get(e.getKey()) : 0;
            if (e.getValue() > allowed) {
                additions.add(e.getKey() + " 现 " + e.getValue() + " 条，基线允许 " + allowed);
            }
        }
        if (!additions.isEmpty()) {
            fail("包边界新增违规（低层包反向依赖高层包）：\n  " + String.join("\n  ", additions)
                    + "\n修掉依赖，或确认后重生成 config/architecture-baseline.txt。");
        }
        assertTrue("基线文件应存在", new File(root(), "config/architecture-baseline.txt").isFile());
    }

    private static Map<String, Integer> scan() throws Exception {
        File srcRoot = new File(root(), "app/src/main/java");
        Map<String, Integer> out = new TreeMap<String, Integer>();
        for (File f : javaSources(srcRoot)) {
            String pkg = packageOf(srcRoot, f);
            Set<String> forbidden = FORBIDDEN.get(pkg);
            if (forbidden == null) continue;
            String rel = srcRoot.toPath().relativize(f.toPath()).toString().replace('\\', '/');
            for (String line : Files.readAllLines(f.toPath(), StandardCharsets.UTF_8)) {
                Matcher m = IMPORT.matcher(line.trim());
                if (!m.find()) continue;
                String target = normalize(m.group(1));
                if (!forbidden.contains(target)) continue;
                String key = rel + "|" + target;
                out.put(key, out.containsKey(key) ? out.get(key) + 1 : 1);
            }
        }
        return out;
    }

    private static String packageOf(File srcRoot, File f) {
        String rel = srcRoot.toPath().relativize(f.toPath()).toString().replace('\\', '/');
        String prefix = "com/linyuan/app/";
        if (!rel.startsWith(prefix)) return "root";
        String rest = rel.substring(prefix.length());
        int slash = rest.indexOf('/');
        return slash < 0 ? "root" : rest.substring(0, slash);
    }

    /** 生成类 R/BuildConfig 等根包符号统一归到 generated（不是架构违规）。 */
    private static String normalize(String firstSegment) {
        if (firstSegment.isEmpty()) return "root";
        if ("R".equals(firstSegment) || "BuildConfig".equals(firstSegment)) return "generated";
        char c = firstSegment.charAt(0);
        if (Character.isUpperCase(c) || "root".equals(firstSegment)) return "root";
        return firstSegment;
    }

    private static Map<String, Integer> readBaseline() throws Exception {
        File file = new File(root(), "config/architecture-baseline.txt");
        Map<String, Integer> out = new TreeMap<String, Integer>();
        if (!file.isFile()) return out;
        for (String raw : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] parts = line.split("\\|");
            if (parts.length != 3) continue;
            try {
                out.put(parts[0] + "|" + parts[1], Integer.parseInt(parts[2].trim()));
            } catch (NumberFormatException ignored) {
            }
        }
        return out;
    }

    private static void writeBaseline(Map<String, Integer> current) throws Exception {
        File file = new File(root(), "config/architecture-baseline.txt");
        StringBuilder sb = new StringBuilder();
        sb.append("# 包边界存量违规（文件|目标包|条数）。只许减少；新增由 ArchitectureBoundaryTest 判红。\n");
        sb.append("# 生成：ARCH_WRITE_BASELINE=1 ./gradlew :app:testDebugUnitTest --tests com.linyuan.app.ArchitectureBoundaryTest -PasciiBuildDir\n");
        for (Map.Entry<String, Integer> e : current.entrySet()) {
            sb.append(e.getKey()).append('|').append(e.getValue()).append('\n');
        }
        file.getParentFile().mkdirs();
        Files.write(file.toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static List<File> javaSources(File dir) {
        List<File> out = new ArrayList<File>();
        collect(dir, out);
        return out;
    }

    private static void collect(File dir, List<File> out) {
        File[] kids = dir.listFiles();
        if (kids == null) return;
        Arrays.sort(kids);
        for (File f : kids) {
            if (f.isDirectory()) collect(f, out);
            else if (f.getName().endsWith(".java")) out.add(f);
        }
    }
}