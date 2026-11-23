package com.linyuan.app.core;

import static org.junit.Assert.fail;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.Test;

/**
 * 第 494 轮：常用按钮文案守卫。
 *
 * <p>锁住 r487–r493 的收口结果：所有按钮/确认弹窗/文本按钮的「取消、确定、关闭、保存、完成、删除、编辑」
 * 都必须来自 {@link CommonLabels} 或委托它的 helper，源码里不能再出现这些字面量。白名单只有
 * {@code core/CommonLabels.java} 自身。新增按钮时如果又写了字面量，这里会立刻红。
 */
public class CommonLabelUsageStructureTest {

    private static final Pattern BUTTON_LABEL = Pattern.compile(
            "(?:ghostBtn|primaryBtn|primaryButton|ghostButton|smallButton|smallBtn|flexBtn|mkSheetBtn|mkRowBtn|"
                    + "sheetBtn|rowActionButton|smallCardButton|confirmDanger|setNegativeButton|setPositiveButton"
                    + "|setText)\\(\\s*\"(取消|确定|关闭|保存|完成|删除|编辑)\"");

    @Test
    public void noButtonCallsHardcodeCommonLabels() throws Exception {
        List<String> bad = new ArrayList<String>();
        List<Path> files = new ArrayList<Path>();
        try (Stream<Path> walk = Files.walk(Path.of("src/main/java"))) {
            walk.filter(p -> p.toString().endsWith(".java")).forEach(files::add);
        }
        for (Path p : files) {
            if (p.toString().endsWith("core/CommonLabels.java")) continue;
            List<String> lines = Files.readAllLines(p, StandardCharsets.UTF_8);
            for (int i = 0; i < lines.size(); i++) {
                if (BUTTON_LABEL.matcher(lines.get(i)).find()) {
                    bad.add(p + ":" + (i + 1) + ": " + lines.get(i).trim());
                }
            }
        }
        if (!bad.isEmpty()) {
            fail("common labels must come from CommonLabels: " + bad);
        }
    }
}