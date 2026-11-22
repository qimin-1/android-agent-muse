package com.linyuan.app.core;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class ProviderPickerPlansTest {

    @Test
    public void providerSubsJoinsBaseAndModelCount() {
        String[] subs = ProviderPickerPlans.providerSubs(
                Arrays.asList("https://a.example", "https://b.example"),
                Arrays.asList(3, 0));
        assertArrayEquals(new String[]{
                "https://a.example　·　3 个模型",
                "https://b.example　·　0 个模型"
        }, subs);
    }

    @Test
    public void indexOfBaseMatchesExactly() {
        List<String> bases = Arrays.asList("https://a", "", "https://b");
        assertEquals(2, ProviderPickerPlans.indexOfBase(bases, "https://b"));
        assertEquals(-1, ProviderPickerPlans.indexOfBase(bases, "https://c"));
        assertEquals(-1, ProviderPickerPlans.indexOfBase(bases, ""));
        assertEquals(-1, ProviderPickerPlans.indexOfBase(bases, null));
    }

    @Test
    public void modelMenuPutsBackRowFirstAndSelectsCurrent() {
        ProviderPickerPlans.Menu menu = ProviderPickerPlans.modelMenu(
                Arrays.asList("m1", "m2", "m3"), "m2");
        assertEquals("← 返回上一层：重新选服务商", menu.items[0]);
        assertEquals("", menu.subs[0]);
        assertEquals(4, menu.items.length);
        assertEquals("m3", menu.items[3]);
        assertEquals(2, menu.selected);
    }

    @Test
    public void modelMenuNoCurrentMeansNothingSelected() {
        ProviderPickerPlans.Menu menu = ProviderPickerPlans.modelMenu(
                Collections.singletonList("only"), null);
        assertEquals(-1, menu.selected);
        assertEquals("only", menu.items[1]);
    }

    @Test
    public void modelMenuEmptyReturnsNull() {
        assertNull(ProviderPickerPlans.modelMenu(Collections.emptyList(), "x"));
        assertNull(ProviderPickerPlans.modelMenu(null, "x"));
    }

    @Test
    public void choiceNormalizesNulls() {
        ProviderPickerPlans.Choice c = new ProviderPickerPlans.Choice(null, null, null, null);
        assertEquals("", c.name);
        assertEquals("", c.baseUrl);
        assertEquals("", c.apiKey);
        assertEquals(0, c.models.size());
    }
}
