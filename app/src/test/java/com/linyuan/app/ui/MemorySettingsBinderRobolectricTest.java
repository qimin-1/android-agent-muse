package com.linyuan.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.AppDatabase;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.function.Consumer;

/**
 * V3-081：记忆整理设置块的真实控件行为。
 *
 * <p>程序化搭出五个控件并复用 R.id，Host 用真实 AppSettings/AppDatabase/SharedPreferences；
 * 验证填入、保存写三字段、选择器 Key 回写、扫描空列表提示与按钮状态。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MemorySettingsBinderRobolectricTest {

    private Activity activity;
    private AppDatabase db;
    private AppSettings settings;
    private SharedPreferences prefs;
    private EditText modelEt;
    private EditText baseEt;
    private Button saveBtn;
    private Button pickBtn;
    private Button scanBtn;
    private TextView scanStatus;
    private String lastToast;
    private String thinkKey;
    private int refreshCount;

    private static String fake(String role) {
        return "test-" + role + "-value";
    }

    @Before
    public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.deleteDatabase("voice_companion.db");
        db = new AppDatabase(activity);
        settings = new AppSettings();
        prefs = activity.getSharedPreferences("memory_settings_test", Activity.MODE_PRIVATE);
        prefs.edit().clear().commit();

        LinearLayout root = new LinearLayout(activity);
        modelEt = new EditText(activity);
        modelEt.setId(R.id.memoryModelEdit);
        baseEt = new EditText(activity);
        baseEt.setId(R.id.memoryBaseUrlEdit);
        saveBtn = new Button(activity);
        saveBtn.setId(R.id.memorySaveModelButton);
        pickBtn = new Button(activity);
        pickBtn.setId(R.id.pickMemoryProviderButton);
        scanBtn = new Button(activity);
        scanBtn.setId(R.id.memoryScanAllButton);
        scanStatus = new TextView(activity);
        scanStatus.setId(R.id.memoryScanStatus);
        root.addView(modelEt);
        root.addView(baseEt);
        root.addView(saveBtn);
        root.addView(pickBtn);
        root.addView(scanBtn);
        root.addView(scanStatus);
        activity.setContentView(root);
    }

    @After
    public void tearDown() {
        db.close();
        activity.deleteDatabase("voice_companion.db");
    }

    @Test
    public void bindFillsCurrentValuesAndBindsThinkButton() {
        settings.memoryModel = "mem-model";
        settings.memoryBaseUrl = "https://mem.example/v1";
        binder().bind();

        assertEquals("mem-model", modelEt.getText().toString());
        assertEquals("https://mem.example/v1", baseEt.getText().toString());
        assertEquals("memoryThinkLevel", thinkKey);
        assertTrue(scanBtn.hasOnClickListeners());
    }

    @Test
    public void saveWritesThreeFieldsAndRefreshes() {
        settings.memoryApiKey = fake("memory");
        binder().bind();
        modelEt.setText(" new-model ");
        baseEt.setText(" https://new.example/v1 ");

        saveBtn.performClick();

        assertEquals("new-model", settings.memoryModel);
        assertEquals("https://new.example/v1", settings.memoryBaseUrl);
        assertEquals("new-model", prefs.getString("memoryModel", ""));
        assertEquals("https://new.example/v1", prefs.getString("memoryBaseUrl", ""));
        assertEquals(fake("memory"), prefs.getString("memoryApiKey", ""));
        assertEquals(1, refreshCount);
        assertNotNull(lastToast);
    }

    @Test
    public void pickerWritesKeyBackThroughHost() {
        binder().bind();
        pickBtn.performClick();

        assertEquals(fake("picked"), settings.memoryApiKey);
        assertEquals(fake("picked"), prefs.getString("memoryApiKey", ""));
    }

    @Test
    public void scanWithNoConversationsShowsEmptyState() {
        binder().bind();
        scanBtn.performClick();

        assertTrue(scanBtn.isEnabled());
        assertNotNull(scanStatus.getText());
        assertNotNull(lastToast);
    }

    private MemorySettingsBinder binder() {
        return new MemorySettingsBinder(new MemorySettingsBinder.Host() {
            @Override public Activity activity() { return activity; }

            @Override public AppSettings settings() { return settings; }

            @Override public AppDatabase db() { return db; }

            @Override public SharedPreferences prefs() { return prefs; }

            @Override public void toast(String text) { lastToast = text; }

            @Override public void bindModelButton(Button button, String modelName) { }

            @Override public void pickProviderThenModel(EditText base, EditText model,
                                                       Consumer<String> keySink) {
                keySink.accept(fake("picked"));
            }

            @Override public void refreshModelButtons() { refreshCount++; }

            @Override public void bindAuxThinkButton(int buttonId, String prefsKey, String label) {
                thinkKey = prefsKey;
            }
        });
    }
}