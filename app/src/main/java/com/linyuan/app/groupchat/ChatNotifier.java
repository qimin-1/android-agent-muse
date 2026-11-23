package com.linyuan.app.groupchat;

import com.linyuan.app.MainActivity;
import com.linyuan.app.R;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

public final class ChatNotifier {

    private ChatNotifier() { }

    public static final String CH_GROUP = "vc_gm_done";
    public static final String CH_CHAT = "vc_chat_reply";

    private static String channelIdFor(Context ctx, String baseId, boolean group) {
        Uri u = soundUri(ctx, group);
        if (u == null) return baseId;
        int h = u.toString().hashCode();
        return baseId + "_" + Integer.toHexString(h).replace("-", "n");
    }

    public static boolean isChannelBlocked(Context ctx, boolean group) {
        if (Build.VERSION.SDK_INT < 26) return false;
        try {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return false;
            String id = channelIdFor(ctx, group ? CH_GROUP : CH_CHAT, group);
            NotificationChannel ch = nm.getNotificationChannel(id);
            if (ch == null) return false;
            return ch.getImportance() == NotificationManager.IMPORTANCE_NONE;
        } catch (Exception e) {
            return false;
        }
    }

    public static final String KEY_GROUP_ENABLED = "groupNotifyEnabled";
    public static final String KEY_GROUP_SOUND = "groupNotifySound";
    public static final String KEY_CHAT_ENABLED = "chatNotifyEnabled";
    public static final String KEY_CHAT_SOUND = "chatNotifySound";

    public static boolean isEnabled(Context ctx, boolean group) {
        SharedPreferences sp = ctx.getSharedPreferences("voice_companion", Context.MODE_PRIVATE);
        return sp.getBoolean(group ? KEY_GROUP_ENABLED : KEY_CHAT_ENABLED, false);
    }

    public static final String KEY_GROUP_TONE = "groupNotifyToneIndex";
    public static final String KEY_CHAT_TONE = "chatNotifyToneIndex";

    public static int toneIndex(Context ctx, boolean group) {
        SharedPreferences sp = ctx.getSharedPreferences("voice_companion", Context.MODE_PRIVATE);
        int i = sp.getInt(group ? KEY_GROUP_TONE : KEY_CHAT_TONE, 0);
        return (i < 0 || i >= BUILTIN_TONES.length) ? 0 : i;
    }

    public static void setToneIndex(Context ctx, boolean group, int index) {
        int i = (index < 0 || index >= BUILTIN_TONES.length) ? 0 : index;
        ctx.getSharedPreferences("voice_companion", Context.MODE_PRIVATE)
                .edit().putInt(group ? KEY_GROUP_TONE : KEY_CHAT_TONE, i).apply();
    }

    public static String toneName(Context ctx, boolean group) {
        return builtinToneName(toneIndex(ctx, group));
    }

    @Deprecated
    public static Uri soundUri(Context ctx, boolean group) {
        SharedPreferences sp = ctx.getSharedPreferences("voice_companion", Context.MODE_PRIVATE);
        String s = sp.getString(group ? KEY_GROUP_SOUND : KEY_CHAT_SOUND, "");
        if (s == null || s.isEmpty()) return null;
        try {
            return Uri.parse(s);
        } catch (Exception e) {
            return null;
        }
    }

    public static Uri defaultSoundUri() {
        return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
    }

    public static String soundName(Context ctx, Uri uri) {
        if (uri == null) return ChatNotifyText.ringtoneSystem();
        try {
            Ringtone r = RingtoneManager.getRingtone(ctx, uri);
            String t = r == null ? null : r.getTitle(ctx);
            return (t == null || t.isEmpty()) ? ChatNotifyText.ringtoneChosen() : t;
        } catch (Exception e) {
            return ChatNotifyText.ringtoneChosen();
        }
    }

    public static void notifyGroupDone(Context ctx, long roomId, String title, String summary) {
        if (!isEnabled(ctx, true)) return;
        String t = (title == null || title.isEmpty()) ? ChatNotifyText.roomFallback() : title;
        String text = (summary == null || summary.trim().isEmpty()) ? ChatNotifyText.doneSummaryFallback() : summary.trim();
        notify(ctx, CH_GROUP, ChatNotifyText.groupDoneChannel(), ChatNotifyText.groupDoneTitle(t), text,
                (int) (roomId + 7000), groupSoundFor(ctx), true);
    }

    private static final int CHAT_NOTIFY_ID = 2_147_482_000;

    public static void notifyChatReply(Context ctx, String reply) {
        if (!isEnabled(ctx, false)) return;
        String text = reply == null ? "" : reply.trim();
        notify(ctx, CH_CHAT, ChatNotifyText.chatChannel(), ChatNotifyText.chatTitle(), text,

                CHAT_NOTIFY_ID, groupSoundFor(ctx, false), false);
    }

    private static android.media.MediaPlayer tonePlayer;

    public static final String[][] BUILTIN_TONES = ChatNotifyText.tones();

    public static int builtinToneRes(Context ctx, int index) {
        int i = (index < 0 || index >= BUILTIN_TONES.length) ? 0 : index;
        String name = BUILTIN_TONES[i][1];
        return ctx.getResources().getIdentifier(name, "raw", ctx.getPackageName());
    }

    public static String builtinToneName(int index) {
        int i = (index < 0 || index >= BUILTIN_TONES.length) ? 0 : index;
        return BUILTIN_TONES[i][0];
    }

    public static int builtinToneCount() {
        return BUILTIN_TONES.length;
    }

    public static void playAlertInApp(Context ctx, boolean group) {
        try {

            releaseTonePlayer();

            int resId = builtinToneRes(ctx, toneIndex(ctx, group));
            if (resId == 0) {
                android.util.Log.w("VC_NOTIFY", ChatNotifyText.toneResMissingLog());
                return;
            }
            tonePlayer = new android.media.MediaPlayer();
            tonePlayer.setAudioAttributes(new android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build());

            android.content.res.AssetFileDescriptor toneAfd = ctx.getResources().openRawResourceFd(resId);
            if (toneAfd == null) {
                releaseTonePlayer();
                return;
            }
            try {
                tonePlayer.setDataSource(toneAfd);
            } finally {
                try { toneAfd.close(); } catch (Exception ignored) { }
            }
            tonePlayer.setOnCompletionListener(mp -> releaseTonePlayer());
            tonePlayer.setOnErrorListener((mp, what, extra) -> { releaseTonePlayer(); return true; });
            tonePlayer.prepare();
            tonePlayer.start();
            android.util.Log.i("VC_NOTIFY", ChatNotifyText.tonePlayedLog(
                    ChatNotifyText.groupLabel(group), toneName(ctx, group)));
        } catch (Exception e) {
            android.util.Log.w("VC_NOTIFY", ChatNotifyText.tonePlayFailedLog(e.getMessage()));
            releaseTonePlayer();
        }
    }

    public static void releaseTonePlayer() {
        try {
            if (tonePlayer != null) {
                if (tonePlayer.isPlaying()) tonePlayer.stop();
                tonePlayer.release();
            }
        } catch (Exception ignored) {
        } finally {
            tonePlayer = null;
        }
    }

    public static void notifyGroupFailure(Context ctx, long roomId, String roomTitle,
                                          String roleName, String reason) {
        String t = (roomTitle == null || roomTitle.isEmpty()) ? ChatNotifyText.roomFallback() : roomTitle;
        String rn = (roleName == null || roleName.isEmpty()) ? ChatNotifyText.roleFallback() : roleName;
        String why = (reason == null || reason.trim().isEmpty()) ? ChatNotifyText.reasonFallback() : reason.trim();
        String text = ChatNotifyText.failureText(rn, why);
        try {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationChannel ch = new NotificationChannel("vc_gm_fail", ChatNotifyText.failureChannelName(),
                        NotificationManager.IMPORTANCE_HIGH);
                ch.setDescription(ChatNotifyText.failureChannelDesc());
                ch.setSound(defaultSoundUri(),
                        new android.media.AudioAttributes.Builder()
                                .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                                .build());
                ch.enableVibration(true);
                nm.createNotificationChannel(ch);
            }

            Intent open = new Intent(ctx, MainActivity.class);
            open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;

            PendingIntent pi = PendingIntent.getActivity(ctx, (int) (roomId + 7100), open, flags);

            Notification n = new Notification.Builder(ctx, "vc_gm_fail")
                    .setSmallIcon(android.R.drawable.stat_notify_error)
                    .setContentTitle(ChatNotifyText.failureTitle(t, rn))
                    .setContentText(ChatNotifyText.failureContent())
                    .setStyle(new Notification.BigTextStyle().bigText(text))
                    .setAutoCancel(true)
                    .setContentIntent(pi)
                    .build();
            nm.notify((int) (roomId + 7100), n);
        } catch (Exception e) {
            android.util.Log.w("VC_NOTIFY", ChatNotifyText.failureLog(e.getMessage()));
        }
    }

    private static Uri groupSoundFor(Context ctx) { return soundUri(ctx, true); }
    private static Uri groupSoundFor(Context ctx, boolean group) { return soundUri(ctx, group); }

    private static void notify(Context ctx, String channelId, String channelName, String title,
                               String text, int id, Uri sound, boolean group) {
        try {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;

            if (Build.VERSION.SDK_INT >= 26) {

                channelId = channelIdFor(ctx, channelId, group);
                NotificationChannel ch = new NotificationChannel(channelId, channelName,
                        NotificationManager.IMPORTANCE_HIGH);
                ch.setDescription(ChatNotifyText.channelDesc(group));

                Uri s = sound;
                if (s != null) {
                    android.media.AudioAttributes attrs = new android.media.AudioAttributes.Builder()
                            .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build();
                    ch.setSound(s, attrs);
                } else {
                    ch.setSound(defaultSoundUri(),
                            new android.media.AudioAttributes.Builder()
                                    .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                                    .build());
                }
                ch.enableVibration(true);
                nm.createNotificationChannel(ch);
            }

            Intent open = new Intent(ctx, MainActivity.class);
            open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
            PendingIntent pi = PendingIntent.getActivity(ctx, id, open, flags);

            String shortText = text.length() > 120 ? text.substring(0, 120) + "…" : text;
            Notification n = new Notification.Builder(ctx, channelId)
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle(title)
                    .setContentText(shortText)
                    .setStyle(new Notification.BigTextStyle().bigText(text))
                    .setAutoCancel(true)
                    .setContentIntent(pi)
                    .build();
            nm.notify(id, n);

            if (Build.VERSION.SDK_INT < 26) {
                playSound(ctx, sound);
            }
        } catch (Exception e) {
            android.util.Log.w("VC_NOTIFY", ChatNotifyText.notifyLog(e.getMessage()));
        }
    }

    public static void previewTone(Context ctx, int index) {
        try {
            releaseTonePlayer();
            int resId = builtinToneRes(ctx, index);
            if (resId == 0) return;
            tonePlayer = new android.media.MediaPlayer();
            tonePlayer.setAudioAttributes(new android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build());

            android.content.res.AssetFileDescriptor toneAfd = ctx.getResources().openRawResourceFd(resId);
            if (toneAfd == null) {
                releaseTonePlayer();
                return;
            }
            try {
                tonePlayer.setDataSource(toneAfd);
            } finally {
                try { toneAfd.close(); } catch (Exception ignored) { }
            }
            tonePlayer.setOnCompletionListener(mp -> releaseTonePlayer());
            tonePlayer.setOnErrorListener((mp, what, extra) -> { releaseTonePlayer(); return true; });
            tonePlayer.prepare();
            tonePlayer.start();
        } catch (Exception e) {
            android.util.Log.w("VC_NOTIFY", ChatNotifyText.previewFailedLog(e.getMessage()));
            releaseTonePlayer();
        }
    }

    @Deprecated
    public static void playSound(Context ctx, Uri sound) {
        previewTone(ctx, toneIndex(ctx, false));
    }
}
