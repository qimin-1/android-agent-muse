package com.linyuan.app;

import static org.junit.Assert.assertEquals;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import org.junit.Test;

import com.linyuan.app.voice.VoiceActivityDetector;

/**
 * 第 165 轮把采集循环里的「噪声自适应 + 阈值」和「静音帧计数」抽成方法之后，用反射直接跑真公式
 * （纯算术，不碰 AudioRecord）。
 *
 * <p>这几个常数决定 VAD 的灵敏度：阈值太低会在空调声里一直「听到」说话，太高又喊不应；
 * 静音帧计数错一位就会把一句话从中间切成两段。它们是整段代码里唯一能脱离硬件验的部分，所以钉死。
 */
public class VoiceActivityDetectorThresholdBehaviorTest {

    private static VoiceActivityDetector detector() {
        return new VoiceActivityDetector(null, null);
    }

    private static void set(Object o, String field, Object value) throws Exception {
        Field f = VoiceActivityDetector.class.getDeclaredField(field);
        f.setAccessible(true);
        if (value instanceof Double) f.setDouble(o, (Double) value);
        else if (value instanceof Boolean) f.setBoolean(o, (Boolean) value);
        else if (value instanceof Integer) f.setInt(o, (Integer) value);
        else throw new IllegalArgumentException(field);
    }

    private static double getD(Object o, String field) throws Exception {
        Field f = VoiceActivityDetector.class.getDeclaredField(field);
        f.setAccessible(true);
        return f.getDouble(o);
    }

    private static int getI(Object o, String field) throws Exception {
        Field f = VoiceActivityDetector.class.getDeclaredField(field);
        f.setAccessible(true);
        return f.getInt(o);
    }

    private static double threshold(Object o, double rms) throws Exception {
        Method m = VoiceActivityDetector.class.getDeclaredMethod("adaptNoiseAndThreshold", double.class);
        m.setAccessible(true);
        return (Double) m.invoke(o, rms);
    }

    private static void countSilence(Object o, boolean loud, boolean stillLoud) throws Exception {
        Method m = VoiceActivityDetector.class.getDeclaredMethod("countSilence", boolean.class, boolean.class);
        m.setAccessible(true);
        m.invoke(o, loud, stillLoud);
    }

    @Test
    public void thresholdNeverGoesBelowTheMinimum() throws Exception {
        Object d = detector();
        assertEquals(1200.0, threshold(d, 0.0), 0.001);   // 地板 200 × 2 = 400 → 被 MIN_THRESHOLD 抬到 1200
        assertEquals(1200.0, threshold(d, 5000.0), 0.001);
    }

    @Test
    public void quietFramesPullTheNoiseFloorDown() throws Exception {
        Object d = detector();
        set(d, "noiseFloor", 200.0);
        threshold(d, 100.0);
        assertEquals("更安静的一帧直接把地板拉下来", 100.0, getD(d, "noiseFloor"), 0.001);
    }

    @Test
    public void loudFramesOnlyNudgeTheNoiseFloor() throws Exception {
        Object d = detector();
        set(d, "noiseFloor", 200.0);
        threshold(d, 2000.0);
        assertEquals("往上只按 NOISE_ADAPT_RATE=0.002 慢慢学", 203.6, getD(d, "noiseFloor"), 0.001);
    }

    @Test
    public void noiseFloorIsClampedAtThirty() throws Exception {
        Object d = detector();
        set(d, "noiseFloor", 10.0);
        threshold(d, 1.0);
        assertEquals(30.0, getD(d, "noiseFloor"), 0.001);
    }

    @Test
    public void speakingFreezesTheNoiseFloor() throws Exception {
        Object d = detector();
        set(d, "noiseFloor", 200.0);
        set(d, "inSpeech", true);
        threshold(d, 2000.0);
        assertEquals("说话中不许改地板，否则说到一半会把自己当噪声", 200.0, getD(d, "noiseFloor"), 0.001);
        assertEquals(1200.0, threshold(d, 2000.0), 0.001);
    }

    @Test
    public void highNoiseFloorRaisesTheThresholdAboveTheMinimum() throws Exception {
        Object d = detector();
        set(d, "noiseFloor", 5000.0);
        set(d, "inSpeech", true);
        assertEquals(10000.0, threshold(d, 3000.0), 0.001);
    }

    @Test
    public void playingRaisesTheThresholdOnlyWhenEchoCancellationIsOn() throws Exception {
        Object d = detector();
        set(d, "noiseFloor", 200.0);
        set(d, "inSpeech", true);
        set(d, "playing", true);
        set(d, "aecAvailable", true);
        assertEquals(1200.0 * 1.4, threshold(d, 100.0), 0.001);

        set(d, "aecAvailable", false);
        assertEquals("没有回声消除时不抬阈值（抬手会被自己的声音喂回来）", 1200.0, threshold(d, 100.0), 0.001);
    }

    @Test
    public void loudFramesDoNotCountAsSilence() throws Exception {
        Object d = detector();
        set(d, "silentFrames", 5);
        countSilence(d, true, true);
        assertEquals(5, getI(d, "silentFrames"));
        countSilence(d, true, false);
        assertEquals(5, getI(d, "silentFrames"));
    }

    @Test
    public void quietFramesAccumulate() throws Exception {
        Object d = detector();
        set(d, "silentFrames", 0);
        countSilence(d, false, false);
        countSilence(d, false, false);
        assertEquals(2, getI(d, "silentFrames"));
    }

    @Test
    public void stillLoudResetsTheCountOnlyWhileSpeaking() throws Exception {
        Object d = detector();
        set(d, "silentFrames", 7);
        set(d, "inSpeech", true);
        countSilence(d, false, true);
        assertEquals("句中稍微响一下不能算静音，否则会被切断", 0, getI(d, "silentFrames"));

        set(d, "silentFrames", 7);
        set(d, "inSpeech", false);
        countSilence(d, false, true);
        assertEquals("还没开口时不重置", 7, getI(d, "silentFrames"));
    }
}
