package com.linyuan.app;

import android.test.InstrumentationTestCase;

/**
 * Device-only smoke test for the instrumentation wiring.
 *
 * <p>CI compiles this APK but cannot execute it: the app ships only arm64-v8a
 * and armeabi-v7a native libraries, so an x86_64 emulator cannot install it.
 * Run with {@code ./gradlew :app:connectedDebugAndroidTest} on an ARM device.
 */
public class AppSmokeInstrumentedTest extends InstrumentationTestCase {

    public void testTargetPackageName() {
        assertEquals("com.voicecompanion.app",
                getInstrumentation().getTargetContext().getPackageName());
    }
}