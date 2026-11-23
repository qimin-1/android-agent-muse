package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 通用按钮文案的唯一定义处。 */
public class CommonLabelsTest {

    @Test
    public void labelsAreExact() {
        assertEquals("取消", CommonLabels.cancel());
        assertEquals("确定", CommonLabels.confirm());
        assertEquals("关闭", CommonLabels.close());
        assertEquals("保存", CommonLabels.save());
        assertEquals("完成", CommonLabels.done());
        assertEquals("删除", CommonLabels.delete());
        assertEquals("编辑", CommonLabels.edit());
        assertEquals("创建", CommonLabels.create());
        assertEquals("知道了", CommonLabels.acknowledge());
    }

    @Test
    public void hasNoAndroidDependencies() throws Exception {
        String src = new String(Files.readAllBytes(
                Path.of("src/main/java/com/linyuan/app/core/CommonLabels.java")),
                StandardCharsets.UTF_8);
        assertFalse(src.contains("import android."));
    }
}
