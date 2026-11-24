package com.linyuan.app.ui;

import com.linyuan.app.R;
import com.linyuan.app.core.SoundLabelText;
import com.linyuan.app.groupchat.ChatNotifier;
import com.linyuan.app.voice.WorkSound;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

/**
 * 设置页的两块声音配置（r634 从 MainActivity 外提）：
 * 「聊天提示音」（内置音列表 + 系统铃声）与「工作音」（总开关 / 音量 / 逐事件音色）。
 *
 * <p>状态都存在各自的偏好里（{@link ChatNotifier} 与 {@link WorkSound}），本类只负责把
 * 当前值渲染到控件、把用户操作写回去，并在改动后刷新按钮文案与可用态。
 */
public final class WorkSoundUi {

    public static final int REQ_RINGTONE_GROUP = 8801;
    public static final int REQ_RINGTONE_CHAT = 8802;

    public interface Host {
        Activity activity();

        <T extends View> T find(int id);

        SharedPreferences prefs();

        TextView groupSoundButton();

        TextView chatSoundButton();

        int dp(int v);

        int col(int colorRes);

        void toast(String text);

        void showStyledListPicker(View anchor, String title, String[] items, String[] subs,
                                  int currentIndex, java.util.function.IntConsumer onPick);
    }

    private final Host host;

    public WorkSoundUi(Host host) {
        this.host = host;
    }

    public void pickRingtone(final boolean group) {
        final Activity act = host.activity();
        final int count = ChatNotifier.builtinToneCount();
        String[] items = new String[count];
        String[] subs = new String[count];
        for (int i = 0; i < count; i++) {
            items[i] = ChatNotifier.BUILTIN_TONES[i][0];
            subs[i] = ChatNotifier.BUILTIN_TONES[i][2];
        }
        final int cur = ChatNotifier.toneIndex(act, group);

        host.showStyledListPicker(null,
                group ? SoundLabelText.pickerTitle(true) : SoundLabelText.pickerTitle(false),
                items, subs, cur, (which) -> {
                    ChatNotifier.previewTone(act, which);
                    ChatNotifier.setToneIndex(act, group, which);
                    if (group) {
                        if (host.groupSoundButton() != null) {
                            host.groupSoundButton().setText(SoundLabelText.group(ChatNotifier.toneName(act, true)));
                        }
                    } else {
                        if (host.chatSoundButton() != null) {
                            host.chatSoundButton().setText(SoundLabelText.chat(ChatNotifier.toneName(act, false)));
                        }
                    }
                    host.toast(SoundLabelText.ringtoneSet(ChatNotifier.builtinToneName(which)));
                    refreshToneButtons();
                });
    }

    @SuppressWarnings("SetTextI18n")
    public void buildWorkSoundUi() {
        bindWorkSoundMaster();
        bindWorkSoundVolume();
        bindWorkSoundRows();
        applyWorkSoundEnabledState();
    }

    private void bindWorkSoundMaster() {
        Switch master = host.find(R.id.workSoundMasterSwitch);
        if (master != null) {
            master.setChecked(WorkSound.masterOn(host.activity()));

            applyWorkSoundEnabledState();
            master.setOnCheckedChangeListener((b, on) -> {
                WorkSound.setMaster(host.activity(), on);
                applyWorkSoundEnabledState();
            });
        }
    }

    private void bindWorkSoundVolume() {
        final Activity act = host.activity();
        android.widget.SeekBar volBar = host.find(R.id.workSoundVolumeBar);
        if (volBar != null) {
            volBar.setProgress(WorkSound.volume(act));
            volBar.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(android.widget.SeekBar sb, int p, boolean fromUser) {
                    WorkSound.setVolume(act, p);
                }
                @Override public void onStartTrackingTouch(android.widget.SeekBar sb) { }
                @Override public void onStopTrackingTouch(android.widget.SeekBar sb) {

                    WorkSound.preview(act, WorkSound.toneOf(act, WorkSound.EV_DONE));
                }
            });
        }
    }

    private void bindWorkSoundRows() {
        final Activity act = host.activity();
        int[] rowIds = {R.id.workSoundRow0, R.id.workSoundRow1, R.id.workSoundRow2,
                R.id.workSoundRow3, R.id.workSoundRow4, R.id.workSoundRow5};
        for (int ev = 0; ev < WorkSound.EV_COUNT; ev++) {
            if (ev >= rowIds.length) {
                android.util.Log.w("VC_SETTINGS",
                        SoundLabelText.eventRowSkipped(ev, rowIds.length));
                break;
            }
            LinearLayout row = host.find(rowIds[ev]);
            if (row == null) {
                continue;
            }
            row.removeAllViews();
            final int event = ev;

            Switch sw = new Switch(act);
            sw.setText(WorkSound.evName(ev));
            sw.setTextColor(host.col(R.color.text));
            sw.setTextSize(13);
            sw.setChecked(WorkSound.isEnabled(act, ev));
            row.addView(sw, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            final Button pick = new Button(act);
            pick.setText(WorkSound.toneLabel(WorkSound.toneOf(act, ev)));
            pick.setTextSize(12);
            pick.setAllCaps(false);
            pick.setTextColor(host.col(R.color.accent));
            pick.setBackgroundResource(R.drawable.btn_secondary);
            pick.setMinHeight(0);
            pick.setMinimumHeight(0);
            pick.setPadding(host.dp(10), host.dp(6), host.dp(10), host.dp(6));
            pick.setOnClickListener(v -> showWorkSoundTonePicker(pick, event));
            row.addView(pick);

            sw.setOnCheckedChangeListener((b, on) -> {
                WorkSound.setEnabled(act, event, on);
                if (on) {
                    WorkSound.preview(act, WorkSound.toneOf(act, event));
                }
            });
        }
    }

    private void showWorkSoundTonePicker(Button pick, int event) {
        final Activity act = host.activity();
        int n = WorkSound.toneCount();
        String[] labels = new String[n];
        String[] descs = new String[n];
        for (int i = 0; i < n; i++) {
            labels[i] = WorkSound.toneLabel(i);
            descs[i] = WorkSound.toneDesc(i);
        }
        host.showStyledListPicker(pick, SoundLabelText.workToneTitle(WorkSound.evName(event)),
                labels, descs, WorkSound.toneOf(act, event), (which) -> {
                    WorkSound.setTone(act, event, which);
                    WorkSound.preview(act, which);
                    pick.setText(WorkSound.toneLabel(which));
                    host.toast(SoundLabelText.workToneSet(WorkSound.evName(event), WorkSound.toneLabel(which)));
                });
    }

    private void applyWorkSoundEnabledState() {
        boolean master = WorkSound.masterOn(host.activity());
        int[] rowIds = {R.id.workSoundRow0, R.id.workSoundRow1, R.id.workSoundRow2,
                R.id.workSoundRow3, R.id.workSoundRow4, R.id.workSoundRow5};
        for (int rowId : rowIds) {
            LinearLayout row = host.find(rowId);
            if (row == null) {
                continue;
            }
            row.setAlpha(master ? 1f : 0.4f);
            row.setEnabled(master);
            for (int i = 0; i < row.getChildCount(); i++) {
                row.getChildAt(i).setEnabled(master);
            }
        }
    }

    @android.annotation.SuppressLint("SetTextI18n")
    public void refreshToneButtons() {
        if (host.groupSoundButton() != null) {
            String extra = SoundLabelText.blockedSuffix(ChatNotifier.isChannelBlocked(host.activity(), true));
            host.groupSoundButton().setText(SoundLabelText.group(ChatNotifier.toneName(host.activity(), true)) + extra);
        }
        if (host.chatSoundButton() != null) {
            String extra = SoundLabelText.blockedSuffix(ChatNotifier.isChannelBlocked(host.activity(), false));
            host.chatSoundButton().setText(SoundLabelText.chat(ChatNotifier.toneName(host.activity(), false)) + extra);
        }
    }

    public void handleRingtonePicked(int requestCode, int resultCode, Intent data) {
        if (resultCode != Activity.RESULT_OK || data == null) {
            return;
        }
        boolean group = (requestCode == REQ_RINGTONE_GROUP);
        android.net.Uri picked = data.getParcelableExtra(android.media.RingtoneManager.EXTRA_RINGTONE_PICKED_URI);

        String store = (picked == null) ? "" : picked.toString();
        host.prefs().edit()
                .putString(group ? ChatNotifier.KEY_GROUP_SOUND : ChatNotifier.KEY_CHAT_SOUND, store)
                .apply();

        String name = (picked == null) ? SoundLabelText.silent() : ChatNotifier.soundName(host.activity(), picked);
        if (group) {
            if (host.groupSoundButton() != null) {
                host.groupSoundButton().setText(SoundLabelText.group(name));
            }
        } else {
            if (host.chatSoundButton() != null) {
                host.chatSoundButton().setText(SoundLabelText.chat(name));
            }
        }
        if (picked != null) {
            ChatNotifier.playSound(host.activity(), picked);
        }
        host.toast(SoundLabelText.picked(group, name));
    }
}