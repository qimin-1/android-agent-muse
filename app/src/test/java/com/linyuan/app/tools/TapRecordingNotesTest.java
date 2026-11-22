package com.linyuan.app.tools;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class TapRecordingNotesTest {

    @Test
    public void alreadyRecordingMentionsCountAndStopAction() {
        String s = TapRecordingNotes.alreadyRecording(3);
        assertTrue(s.contains("已记 3 个点"));
        assertTrue(s.contains("stop_recording"));
    }

    @Test
    public void startNoteTeachesCorrectionsAndDescribe() {
        String s = TapRecordingNotes.startRecordingNote(true);
        assertTrue(s.contains("按住某个点位拖动"));
        assertTrue(s.contains("松手删除"));
        assertTrue(s.contains("清空重录"));
        assertTrue(s.contains("describe"));
    }

    @Test
    public void startNoteAddsAccessibilityWarningOnlyWhenDisabled() {
        assertFalse(TapRecordingNotes.startRecordingNote(true).contains("无障碍服务现在没开着"));
        assertTrue(TapRecordingNotes.startRecordingNote(false).contains("无障碍服务现在没开着"));
    }

    @Test
    public void stopNoteCarriesCountAndNextStep() {
        String s = TapRecordingNotes.stopRecordingNote(5);
        assertTrue(s.contains("共 5 个点"));
        assertTrue(s.contains("describe"));
    }
}
