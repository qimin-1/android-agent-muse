package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r433：思考档位文案的行为用例。 */
public class ThinkLevelTextTest {

    @Test
    public void buttonKeepsLevelName() {
        assertEquals("🧠 思考档位：标准", ThinkLevelText.button("标准"));
    }

    @Test
    public void buttonKeepsNullAsText() {
        assertEquals("🧠 思考档位：null", ThinkLevelText.button(null));
    }

    @Test
    public void pickerTitleKeepsLabel() {
        assertEquals("蒸馏 · 思考档位", ThinkLevelText.pickerTitle("蒸馏"));
    }

    @Test
    public void appliedKeepsLabelAndLevel() {
        assertEquals("压缩思考档位：深入（已生效）", ThinkLevelText.applied("压缩", "深入"));
    }

    @Test
    public void personaLabelIsExact() {
        assertEquals("蒸馏", ThinkLevelText.personaLabel());
    }

    @Test
    public void compactLabelIsExact() {
        assertEquals("压缩", ThinkLevelText.compactLabel());
    }

    @Test
    public void memoryLabelIsExact() {
        assertEquals("记忆整理", ThinkLevelText.memoryLabel());
    }
}