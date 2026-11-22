package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r425：模型选择按钮标签的行为用例。 */
public class ModelButtonTextTest {

    @Test
    public void nullShowsPlaceholder() {
        assertEquals("选择模型  ▾", ModelButtonText.label(null));
    }

    @Test
    public void emptyShowsPlaceholder() {
        assertEquals("选择模型  ▾", ModelButtonText.label(""));
    }

    @Test
    public void spacesShowPlaceholder() {
        assertEquals("选择模型  ▾", ModelButtonText.label("   "));
    }

    @Test
    public void whitespaceOnlyShowsPlaceholder() {
        assertEquals("选择模型  ▾", ModelButtonText.label("\t\n"));
    }

    @Test
    public void modelNameGetsArrowSuffix() {
        assertEquals("gpt-4o  ▾", ModelButtonText.label("gpt-4o"));
    }

    @Test
    public void surroundingSpacesAreTrimmed() {
        assertEquals("gpt-4o  ▾", ModelButtonText.label("  gpt-4o  "));
    }

    @Test
    public void innerSpacesAreKept() {
        assertEquals("模型 名称  ▾", ModelButtonText.label("模型 名称"));
    }

    @Test
    public void fullWidthSpaceIsNotTrimmed() {
        assertEquals("　  ▾", ModelButtonText.label("　"));
    }
}