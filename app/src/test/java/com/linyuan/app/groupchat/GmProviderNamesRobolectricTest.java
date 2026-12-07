package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import com.linyuan.app.data.AppDatabase;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * 服务商地址 → 显示名（GmProviderNames，0% → 实测）。
 *
 * <p>群里显示的是人名的服务商名而不是一长串 baseUrl；地址没登记过就老实回显地址，
 * 空地址显示「-」，读库抛错也不许把设置页弄崩。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class GmProviderNamesRobolectricTest {

    private AppDatabase db;

    @Before
    public void setUp() {
        db = new AppDatabase(RuntimeEnvironment.getApplication());
        db.insertGmProvider("甲乙中转", "https://relay.example/v1", "sk-x", "m1,m2");
    }

    @Test
    public void knownBaseUrlShowsTheProviderName() {
        assertEquals("甲乙中转", GmProviderNames.of(db, "https://relay.example/v1"));
    }

    @Test
    public void unknownBaseUrlFallsBackToItself() {
        assertEquals("https://other.example/v1",
                GmProviderNames.of(db, "https://other.example/v1"));
    }

    @Test
    public void blankBaseUrlShowsADash() {
        assertEquals("-", GmProviderNames.of(db, null));
        assertEquals("-", GmProviderNames.of(db, ""));
    }

}