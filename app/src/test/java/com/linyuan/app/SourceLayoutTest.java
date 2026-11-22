package com.linyuan.app;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.Test;

/**
 * 源码排版守则（第 162 轮整理过一次）。
 *
 * <p>历史上 data/ 下三个 store 里有一批方法声明被挤在「上一个方法的收尾花括号」后面，
 * 形如 `}    long insertGmRoom(...)` —— 编译没问题，但 grep / 折叠代码 / 数方法全都看不出来，
 * 一个文件里能藏十几处。这里把它钉成一条检查，以后谁再这么写就会直接红。
 */
public class SourceLayoutTest {

    /** `}` 后面隔两个以上空格跟一个「像方法声明」的东西。 */
    private static final Pattern GLUED = Pattern.compile(
            "^\\s*\\}\\s{2,}([A-Za-z_][\\w<>\\[\\], .]*\\s*\\(.*)$");

    /** 这些是合法的「块结束 + 控制流续写」，不算粘连。 */
    private static final String[] ALLOWED_HEADS = {
        "if", "for", "while", "switch", "catch", "else", "finally", "do",
    };

    @Test
    public void noMethodDeclarationSharesItsLineWithThePreviousClosingBrace() throws Exception {
        File root = sourceRoot();
        List<String> offenders = new ArrayList<String>();
        try (Stream<Path> paths = Files.walk(root.toPath())) {
            for (Path p : (Iterable<Path>) paths.filter(x -> x.toString().endsWith(".java"))::iterator) {
                List<String> lines = Files.readAllLines(p, StandardCharsets.UTF_8);
                for (int i = 0; i < lines.size(); i++) {
                    Matcher m = GLUED.matcher(lines.get(i));
                    if (!m.matches()) continue;
                    String head = m.group(1).split("\\s+")[0];
                    String word = head.contains("(") ? head.substring(0, head.indexOf('(')) : head;
                    boolean allowed = false;
                    for (String a : ALLOWED_HEADS) if (a.equals(word)) allowed = true;
                    if (!allowed) {
                        offenders.add(root.toPath().relativize(p).toString() + ":" + (i + 1)
                                + "  " + lines.get(i).trim());
                    }
                }
            }
        }
        assertTrue("方法声明不能和上一个方法的收尾花括号挤在同一行，共 " + offenders.size()
                        + " 处：\n" + join(offenders),
                offenders.isEmpty());
    }

    private static String join(List<String> xs) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < xs.size() && i < 20; i++) sb.append(xs.get(i)).append('\n');
        return sb.toString();
    }

    private static File sourceRoot() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            for (String rel : new String[]{"src/main/java", "app/src/main/java"}) {
                File f = new File(dir, rel);
                if (f.isDirectory()) return f;
            }
            dir = dir.getParentFile();
        }
        fail("src/main/java not found from " + new File("").getAbsolutePath());
        return new File(".");
    }
}
