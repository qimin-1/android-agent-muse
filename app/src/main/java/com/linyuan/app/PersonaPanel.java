package com.linyuan.app;

import android.graphics.drawable.GradientDrawable;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.assistant.PersonaLibrary;
import com.linyuan.app.data.AppDatabase;

import java.util.List;

/**
 * 「人格蒸馏」区：开关、三个模型入口、画像预览/复制/清除与后台蒸馏流程
 * （L-011 从 MainActivity 外提；宿主字段与工具走 {@code a.*}）。
 */
final class PersonaPanel {

    private final MainActivity a;

    private boolean personaDistilling = false;
    private TextView personaStatusText;

    PersonaPanel(MainActivity a) { this.a = a; }

    /** 绑定开关、按钮与模型输入框。 */
    void bind() { bindPersonaControls(); }

    /** 画像变化后刷新状态行。 */
    void updateStatus() { updatePersonaStatusUi(); }

    private void bindPersonaControls() {
        personaStatusText = a.findViewById(R.id.personaStatusText);
        Switch personaSw = a.findViewById(R.id.personaDistillSwitch);
        Button personaNowBtn = a.findViewById(R.id.personaDistillNowButton);
        Button personaViewBtn = a.findViewById(R.id.personaViewButton);
        Button personaClearBtn = a.findViewById(R.id.personaClearButton);
        EditText personaModelEt = a.findViewById(R.id.personaModelEdit);
        EditText personaBaseEt = a.findViewById(R.id.personaBaseUrlEdit);
        Button personaSaveBtn = a.findViewById(R.id.personaSaveModelButton);
        if (personaSw != null) {
            personaSw.setChecked(a.settings.personaDistillEnabled);
            personaSw.setOnCheckedChangeListener((v, checked) -> {
                a.settings.personaDistillEnabled = checked;
                a.getSharedPreferences(MainActivity.PREFS, android.content.Context.MODE_PRIVATE).edit()
                        .putBoolean("personaDistillEnabled", checked).apply();
                a.toast(com.linyuan.app.core.PersonaActionText.autoDistill(checked));
            });
        }
        if (personaNowBtn != null) personaNowBtn.setOnClickListener(v -> runPersonaDistillation(true));
        if (personaViewBtn != null) personaViewBtn.setOnClickListener(v -> showPersonaProfile());
        if (personaClearBtn != null) personaClearBtn.setOnClickListener(v -> confirmClearPersona());
        bindPersonaModelControls(personaModelEt, personaBaseEt, personaSaveBtn);
    }

    private void bindPersonaModelControls(EditText personaModelEt, EditText personaBaseEt, Button personaSaveBtn) {
        Button pickPersona = a.findViewById(R.id.pickPersonaProviderButton);
        if (pickPersona != null && personaBaseEt != null && personaModelEt != null) {
            final EditText pb = personaBaseEt, pm = personaModelEt;
            a.bindModelButton(pickPersona, a.settings.personaModel);
            pickPersona.setOnClickListener(v -> a.pickProviderThenModel(pb, null, pm, key -> {
                a.settings.personaApiKey = key;
                a.getSharedPreferences(MainActivity.PREFS, android.content.Context.MODE_PRIVATE).edit().putString("personaApiKey", key).apply();
            }));
        }
        if (personaModelEt != null) personaModelEt.setText(a.settings.personaModel);
        if (personaBaseEt != null) personaBaseEt.setText(a.settings.personaBaseUrl);
        a.bindAuxThinkButton(R.id.personaThinkButton, "personaThinkLevel", com.linyuan.app.core.ThinkLevelText.personaLabel());
        if (personaSaveBtn != null) {
            personaSaveBtn.setOnClickListener(v -> {
                a.settings.personaModel = personaModelEt == null ? "" : personaModelEt.getText().toString().trim();
                a.settings.personaBaseUrl = personaBaseEt == null ? "" : personaBaseEt.getText().toString().trim();
                a.getSharedPreferences(MainActivity.PREFS, android.content.Context.MODE_PRIVATE).edit()
                        .putString("personaModel", a.settings.personaModel)
                        .putString("personaBaseUrl", a.settings.personaBaseUrl)
                        .putString("personaApiKey", a.settings.personaApiKey)
                        .apply();
                a.toast(com.linyuan.app.core.ModelConfigText.personaSaved());
            });
        }
    }

    void maybeAutoDistill() {
        if (!a.settings.personaDistillEnabled || personaDistilling) return;
        a.bgExecute(() -> {
            try {
                int total = a.db.listRecentMessages(500).size() + a.db.listRecentGmMessages(500).size();
                if (total - a.settings.personaDistilledMsgCount >= Math.max(5, a.settings.personaDistillInterval)) {
                    runPersonaDistillation(false);
                }
            } catch (Exception ignored) {
            }
        });
    }

    private void runPersonaDistillation(boolean manual) {
        if (personaDistilling) { if (manual) a.toast(com.linyuan.app.core.PersonaActionText.distilling()); return; }
        if (!a.settings.personaDistillEnabled && !manual) return;
        personaDistilling = true;
        if (manual) a.toast(com.linyuan.app.core.PersonaActionText.start());

        a.bgExecute(() -> {
            try {
                final PersonaDialogue dialogue = buildPersonaDialogue();
                if (dialogue == null) {
                    personaDistilling = false;
                    a.runOnUiThread(() -> { if (manual) a.toast(com.linyuan.app.core.PersonaActionText.tooFew()); });
                    return;
                }

                String model = a.isBlank(a.settings.personaModel) ? a.settings.chatModel : a.settings.personaModel;
                String baseUrl = a.isBlank(a.settings.personaBaseUrl) ? a.settings.chatBaseUrl : a.settings.personaBaseUrl;
                String apiKey = a.isBlank(a.settings.personaApiKey) ? a.settings.chatApiKey : a.settings.personaApiKey;
                String profile = AiClient.distillUserPersona(model, baseUrl, apiKey,
                        a.settings.personaProfile, dialogue.text, dialogue.privateCount, dialogue.groupCount,
                        a.settings.personaThinkLevel);

                persistPersonaProfile(profile, dialogue.privateCount + dialogue.groupCount);
                syncSelfPersonaToGroup();
                personaDistilling = false;
                final int pc = dialogue.privateCount, gc = dialogue.groupCount;
                a.runOnUiThread(() -> {
                    if (manual) a.toast(com.linyuan.app.core.PersonaActionText.done(pc, gc));
                    updatePersonaStatusUi();
                });
            } catch (Exception e) {
                failPersonaDistillation(e, manual);
            }
        });
    }

    private PersonaDialogue buildPersonaDialogue() {
        List<AppDatabase.MessageItem> msgs = a.db.listRecentMessages(300);
        List<AppDatabase.GmMessage> gmMsgs = a.db.listRecentGmMessages(300);
        StringBuilder sb = new StringBuilder();
        int privateCount = 0, groupCount = 0;
        for (AppDatabase.MessageItem m : msgs) {
            String role = com.linyuan.app.core.GmExportText.roleLabel("user".equals(m.role));
            String content = com.linyuan.app.core.PersonaDialogueText.stripInternalMarkers(m.content);
            if (content.isEmpty()) continue;
            sb.append("[").append(role).append("] ").append(content).append("\n");
            privateCount++;
        }
        if (!gmMsgs.isEmpty()) {
            sb.append(com.linyuan.app.core.GmExportText.groupHeader());
            for (AppDatabase.GmMessage g : gmMsgs) {
                if ("system".equals(g.kind)) continue;
                sb.append("[").append(g.speaker == null
                        ? com.linyuan.app.core.GmExportText.memberFallback() : g.speaker).append("] ")
                        .append(g.content).append("\n");
                groupCount++;
            }
        }
        if (!com.linyuan.app.core.PersonaDialogueText.hasEnough(privateCount, groupCount)) return null;

        String dialogue = com.linyuan.app.core.PersonaDialogueText.cap(sb.toString());
        return new PersonaDialogue(dialogue, privateCount, groupCount);
    }

    private void persistPersonaProfile(String profile, int totalCount) {
        a.settings.personaProfile = profile;
        a.settings.personaDistilledMsgCount = totalCount;
        a.settings.personaLastDistillAt = System.currentTimeMillis();
        a.getSharedPreferences(MainActivity.PREFS, android.content.Context.MODE_PRIVATE).edit()
                .putString("personaProfile", profile)
                .putInt("personaDistilledMsgCount", a.settings.personaDistilledMsgCount)
                .putLong("personaLastDistillAt", a.settings.personaLastDistillAt)
                .apply();
    }

    private void failPersonaDistillation(Exception e, boolean manual) {
        personaDistilling = false;
        final String err = e.getMessage();
        a.runOnUiThread(() -> { if (manual) a.toast(com.linyuan.app.core.PersonaActionText.failed(err)); });
    }

    private void syncSelfPersonaToGroup() {
        try {
            if (a.groupChat == null) return;

            for (AppDatabase.GmRoom room : a.db.listGmRooms()) {
                for (AppDatabase.GmMember m : a.db.listGmMembers(room.id)) {
                    if (PersonaLibrary.SELF_PERSONA_NAME.equals(m.name)) {
                        m.prompt = com.linyuan.app.core.SystemPromptText.selfPersonaPrompt(
                                PersonaLibrary.SELF_PERSONA_NAME, a.settings.personaProfile);
                        m.roleDesc = com.linyuan.app.core.SystemPromptText.selfPersonaRoleDesc();
                        a.db.updateGmMember(m);
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void updatePersonaStatusUi() {
        if (personaStatusText == null) return;
        personaStatusText.setText(com.linyuan.app.core.PersonaStatusText.build(
                a.settings.personaProfile, a.settings.personaDistilledMsgCount, a.settings.personaLastDistillAt));
    }

    private void showPersonaProfile() {
        if (a.isBlank(a.settings.personaProfile)) {
            a.toast(com.linyuan.app.core.PersonaActionText.noProfilePrompt());
            return;
        }
        LinearLayout box = buildPersonaProfileCard();
        showPersonaProfileDialog(box);
    }

    private LinearLayout buildPersonaProfileCard() {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(a.col(R.color.surface));
        bg.setCornerRadius(a.dp(20));
        bg.setStroke(a.dp(1), a.col(R.color.border));
        box.setBackground(bg);
        box.setPadding(a.dp(18), a.dp(18), a.dp(18), a.dp(14));
        box.addView(buildPersonaProfileHeader());
        ScrollView sv = new ScrollView(a);
        final TextView body = new TextView(a);
        body.setText(a.settings.personaProfile);
        body.setTextColor(a.col(R.color.text));
        body.setTextSize(13);
        body.setLineSpacing(a.dp(3), 1f);
        body.setTextIsSelectable(true);
        sv.addView(body);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        slp.setMargins(0, a.dp(10), 0, 0);
        box.addView(sv, slp);
        box.addView(buildPersonaProfileCopyRow());
        return box;
    }

    private TextView buildPersonaProfileHeader() {
        TextView h = new TextView(a);
        h.setText(com.linyuan.app.core.PersonaActionText.profileTitle());
        h.setTextColor(a.col(R.color.text));
        h.setTextSize(16);
        h.setTypeface(null, android.graphics.Typeface.BOLD);
        return h;
    }

    private LinearLayout buildPersonaProfileCopyRow() {
        LinearLayout row = new LinearLayout(a);
        row.setGravity(android.view.Gravity.END);
        Button copy = new Button(a);
        copy.setText(com.linyuan.app.core.PersonaActionText.copyAllButton());
        copy.setTextColor(a.col(R.color.accent));
        copy.setTextSize(13);
        copy.setAllCaps(false);
        copy.setBackgroundResource(R.drawable.btn_ghost);
        copy.setMinHeight(0);
        copy.setOnClickListener(v -> {
            android.content.ClipboardManager cm = (android.content.ClipboardManager)
                    a.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(android.content.ClipData.newPlainText("persona", a.settings.personaProfile));
            a.toast(com.linyuan.app.core.PersonaActionText.copiedToClipboard());
        });
        row.addView(copy);
        return row;
    }

    private void showPersonaProfileDialog(LinearLayout box) {
        final android.app.Dialog dlg = new android.app.Dialog(a);
        dlg.setContentView(box);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            android.view.WindowManager.LayoutParams lp = dlg.getWindow().getAttributes();
            lp.width = a.dialogWidthPx(0.92F);
            lp.height = (int) (a.getResources().getDisplayMetrics().heightPixels * 0.8f);
            dlg.getWindow().setAttributes(lp);
        }
        dlg.show();
    }

    private void confirmClearPersona() {
        if (a.isBlank(a.settings.personaProfile)) { a.toast(com.linyuan.app.core.PersonaActionText.noProfile()); return; }
        a.showStyledConfirm(
                com.linyuan.app.core.DestructiveConfirmText.personaClearTitle(),
                com.linyuan.app.core.DestructiveConfirmText.personaClearBody(),
                com.linyuan.app.core.DestructiveConfirmText.clearButton(), true,
                () -> {
                    a.settings.personaProfile = "";
                    a.settings.personaDistilledMsgCount = 0;
                    a.settings.personaLastDistillAt = 0;
                    a.getSharedPreferences(MainActivity.PREFS, android.content.Context.MODE_PRIVATE).edit()
                            .putString("personaProfile", "")
                            .putInt("personaDistilledMsgCount", 0)
                            .putLong("personaLastDistillAt", 0)
                            .apply();
                    updatePersonaStatusUi();
                    a.toast(com.linyuan.app.core.PersonaActionText.profileCleared());
                });
    }


    private static final class PersonaDialogue {
        final String text;
        final int privateCount;
        final int groupCount;

        PersonaDialogue(String text, int privateCount, int groupCount) {
            this.text = text;
            this.privateCount = privateCount;
            this.groupCount = groupCount;
        }
    }
}
