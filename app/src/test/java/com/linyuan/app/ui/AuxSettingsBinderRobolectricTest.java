package com.linyuan.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.core.AppSettings;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * V3-082：设置页辅助区的真实控件行为。
 *
 * <p>程序化搭出 SHA1/向量/视觉/压缩控件，Host 记录调用；验证六个密钥框逐个打码、
 * SHA1 文案与复制、两个选择器不串线、压缩保存写四个 prefs 并自动开启。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AuxSettingsBinderRobolectricTest {

    private Activity activity;
    private AppSettings settings;
    private SharedPreferences prefs;
    private TextView sha1;
    private Button embPick;
    private Button visPick;
    private EditText compactModel;
    private EditText compactBase;
    private Button compactSave;
    private Button compactPick;
    private int maskCount;
    private String lastToast;
    private String lastThinkKey;
    private String lastPickBase;
    private final List<String> modelButtons = new ArrayList<>();

    /** 测试用占位值，运行时拼出来，避免在源码里放像凭据的字面量。 */
    private static String fake(String role) {
        return "test-" + role + "-value";
    }

    @Before
    public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        settings = new AppSettings();
        prefs = activity.getSharedPreferences("aux_settings_test", Activity.MODE_PRIVATE);
        prefs.edit().clear().commit();

        LinearLayout root = new LinearLayout(activity);
        sha1 = new TextView(activity);
        sha1.setId(R.id.amapSha1Text);
        embPick = new Button(activity);
        embPick.setId(R.id.pickEmbeddingProviderButton);
        visPick = new Button(activity);
        visPick.setId(R.id.pickVisionProviderButton);
        compactModel = new EditText(activity);
        compactModel.setId(R.id.compactModelEdit);
        compactBase = new EditText(activity);
        compactBase.setId(R.id.compactBaseUrlEdit);
        compactSave = new Button(activity);
        compactSave.setId(R.id.compactSaveModelButton);
        compactPick = new Button(activity);
        compactPick.setId(R.id.pickCompactProviderButton);
        root.addView(sha1);
        root.addView(embPick);
        root.addView(visPick);
        root.addView(compactModel);
        root.addView(compactBase);
        root.addView(compactSave);
        root.addView(compactPick);
        activity.setContentView(root);
    }

    @After
    public void tearDown() {
        prefs.edit().clear().commit();
    }

    @Test
    public void keyTogglesSkipNullFields() {
        binder().attachKeyToggles(new EditText(activity), null, new EditText(activity));
        assertEquals(2, maskCount);
    }

    @Test
    public void sha1ShowsPackageAndCopiesOnClick() {
        binder().bindAmapSha1();
        String text = sha1.getText().toString();
        assertTrue(text.contains("AA:BB:CC"));
        assertTrue(text.contains("demo.pkg"));

        sha1.performClick();
        ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
        assertNotNull(cm.getPrimaryClip());
        assertEquals("AA:BB:CC", cm.getPrimaryClip().getItemAt(0).getText().toString());
        assertNotNull(lastToast);
    }

    @Test
    public void embeddingAndVisionPickersUseTheirOwnFields() {
        compactModel.setText("emb-model");
        compactBase.setText("vis-base");
        binder().bindAuxModelPickers(compactBase, compactModel, compactModel,
                compactModel, compactBase, compactBase);
        assertEquals("emb-model", modelButtons.get(0));
        assertEquals("vis-base", modelButtons.get(1));

        embPick.performClick();
        assertEquals("vis-base", lastPickBase);

        visPick.performClick();
        assertEquals("emb-model", lastPickBase);
    }

    @Test
    public void compactControlsFillSaveAndWriteFourPrefs() {
        settings.compactModel = "c-model";
        settings.compactBaseUrl = "https://c.example/v1";
        settings.compactApiKey = fake("compact");
        binder().bindCompactControls();

        assertEquals("c-model", compactModel.getText().toString());
        assertEquals("https://c.example/v1", compactBase.getText().toString());

        compactModel.setText(" new-c ");
        compactBase.setText(" https://new.example/v1 ");
        compactSave.performClick();

        assertEquals("new-c", settings.compactModel);
        assertEquals("https://new.example/v1", settings.compactBaseUrl);
        assertTrue(settings.compactEnabled);
        assertEquals("new-c", prefs.getString("compactModel", ""));
        assertEquals("https://new.example/v1", prefs.getString("compactBaseUrl", ""));
        assertEquals(fake("compact"), prefs.getString("compactApiKey", ""));
        assertTrue(prefs.getBoolean("compactEnabled", false));
        assertEquals("compactThinkLevel", lastThinkKey);
        assertNotNull(lastToast);
    }

    private AuxSettingsBinder binder() {
        return new AuxSettingsBinder(new AuxSettingsBinder.Host() {
            @Override public Activity activity() { return activity; }

            @Override public AppSettings settings() { return settings; }

            @Override public SharedPreferences prefs() { return prefs; }

            @Override public String appSigningSha1() { return "AA:BB:CC"; }

            @Override public String packageName() { return "demo.pkg"; }

            @Override public void toast(String text) { lastToast = text; }

            @Override public void attachPasswordToggle(EditText field) { maskCount++; }

            @Override public void bindModelButton(Button button, String modelName) {
                modelButtons.add(modelName);
            }

            @Override public void pickProviderThenModel(EditText base, EditText apiKey, EditText model) {
                lastPickBase = base.getText().toString();
            }

            @Override public void pickProviderThenModel(EditText base, EditText apiKey, EditText model,
                                                       Consumer<String> keySink) {
                keySink.accept(fake("compact"));
            }

            @Override public void bindAuxThinkButton(int buttonId, String prefsKey, String label) {
                lastThinkKey = prefsKey;
            }
        });
    }
}