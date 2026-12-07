package com.linyuan.app;

import android.app.Activity;
import android.content.Context;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.assistant.SubAgentRunner;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.tools.SubAgentToolCatalog;
import com.linyuan.app.ui.AsstDialogs;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import org.json.JSONArray;

import com.linyuan.app.assistant.AsstProviderStore;
import com.linyuan.app.data.SubAgentStore;

/** AssistantPanel 的 Host 适配器与三处弹窗入口（V3-018 从面板外提，逐行逻辑不变）。 */
final class AsstPanelWiring {

    private AsstPanelWiring() { }

    static AsstPlusPane plus(final AssistantPanel p) {
        return new AsstPlusPane(new AsstPlusPane.Host() {
            @Override public Activity activity() { return p.act; }
            @Override public int dp(int value) { return p.act.dp(value); }
            @Override public int col(int colorRes) { return p.act.col(colorRes); }
            @Override public TextView sheetBtn(String text) { return p.mkSheetBtn(text); }
            @Override public void pickAttachment(int kind) { p.convOps.pickAttachment(kind); }
            @Override public void showHistory() { p.convOps.showHistory(); }
            @Override public void showUsage() { AsstSheets.showUsage(p.act, p.convId); }
            @Override public void showAsstHub() { p.hub.showHub(); }
            @Override public void buildAgentGrid(LinearLayout grid, Runnable refresh) {
                p.hub.buildAgentGrid(grid, refresh);
            }
            @Override public boolean busy() { return p.busy; }
            @Override public void newConversation() {
                if (p.db == null) {
                    p.db = new AppDatabase(p.act);
                }
                p.setConversation(p.db.getFreshAssistantConversationId());
            }
            @Override public int conversationCount() {
                if (p.db == null) {
                    p.db = new AppDatabase(p.act);
                }
                return p.db.listAssistantConversations().size();
            }
            @Override public void applyToolIterations(int value) {
                p.act.getSharedPreferences("voice_companion", Context.MODE_PRIVATE)
                        .edit().putInt("maxToolIterations", value).apply();
                p.act.syncToolIterationsFromPrefs();
            }
            @Override public void toast(String text) { p.act.toast(text); }
            @Override public View inputView() { return p.input; }
            @Override public Button sendBtn() { return p.sendBtn; }
        });
    }

    static AsstTurnKit turn(final AssistantPanel p) {
        return new AsstTurnKit(new AsstTurnKit.Host() {
            @Override public MainActivity act() { return p.act; }
            @Override public AsstMsgView msgView() { return p.msgView; }
            @Override public List<AsstMsg> msgs() { return p.msgs; }
            @Override public void persist(AsstMsg m) { p.persist(m); }
            @Override public int nextSeq() { return ++p.msgSeq; }
            @Override public String inputText() { return p.input.getText().toString(); }
            @Override public void clearInput() { p.input.setText(""); }
            @Override public boolean busy() { return p.busy; }
            @Override public void busy(boolean value) { p.busy = value; }
            @Override public String model() { return p.model; }
            @Override public void streamingMsg(AsstMsg m) { p.streamingMsg = m; }
            @Override public void renderMsgs() { p.renderMsgs(); }
            @Override public void paintLiveStatus() { p.paintLiveStatus(); }
            @Override public void scrollToBottom() { p.scrollToBottom(); }
            @Override public void streamPhase(String phase) { p.streamPhase = phase; }
            @Override public void streamStart(long ms) { p.streamStartMs = ms; }
            @Override public void startStatusTick() {
                p.uiTicker.removeCallbacks(p.statusTick);
                p.uiTicker.post(p.statusTick);
            }
            @Override public void stopStatusTick() { p.uiTicker.removeCallbacks(p.statusTick); }
            @Override public AtomicBoolean stopFlag() { return p.stopFlag; }
            @Override public void stopFlag(AtomicBoolean flag) { p.stopFlag = flag; }
            @Override public void toast(String message) { p.act.toast(message); }
            @Override public void updateSendBtnMode() { p.updateSendBtnMode(); }
            @Override public void startAssistantTurn(AsstMsg am, String sendText, String promptText,
                                                     List<AppDatabase.MessageItem> hist, String imgB64) {
                p.startAssistantTurnFromHost(am, sendText, promptText, hist, imgB64);
            }
        });
    }

    static com.linyuan.app.ui.SubAgentManagerPanel.Host subAgentHost(final AssistantPanel p) {
        return new com.linyuan.app.ui.SubAgentManagerPanel.Host() {
            @Override public int dp(int value) { return p.act.dp(value); }
            @Override public int col(int resId) { return p.act.col(resId); }
            @Override public void toast(String message) { p.act.toast(message); }
            @Override public int dialogWidthPx(float fraction) { return p.act.dialogWidthPx(fraction); }
            @Override public void showStyledConfirm(String title, String message, String confirmText,
                                                    boolean danger, Runnable onConfirm) {
                p.act.showStyledConfirm(title, message, confirmText, danger, onConfirm);
            }
            @Override public void showAsstProviderModelPicker(String[] mo, String[] bo, String[] ko,
                                                              Runnable onDone) {
                p.act.showAsstProviderModelPicker(mo, bo, ko, onDone);
            }
            @Override public void showStyledListPicker(View anchor, String title, String[] items,
                                                       String[] subs, int currentIndex,
                                                       java.util.function.IntConsumer onPick) {
                p.act.showStyledListPicker(anchor, title, items, subs, currentIndex, onPick);
            }
            @Override public String agentName(String id) { return p.agentName(id); }
            @Override public String callerName(String id) { return p.callerName(id); }
            @Override public String[][] toolCatalog() { return SubAgentToolCatalog.TOOL_CATALOG; }
            @Override public boolean asstOnly(String tool) { return SubAgentToolCatalog.asstOnly(tool); }
            @Override public boolean isMainChatOnly(String tool) {
                return SubAgentToolCatalog.isMainChatOnly(tool);
            }
            @Override public String toolLabel(String tool) { return SubAgentToolCatalog.toolLabel(tool); }
            @Override public int defaultCtxTokens() { return SubAgentRunner.DEFAULT_CTX_TOKENS; }
        };
    }

    static void showMainToolPicker(final AssistantPanel p, final Runnable onSaved) {
        final List<String> sel = new ArrayList<>(p.mainGrantedTools());
        p.subAgentUi().showToolPicker(sel, false, () -> {
            p.saveGrantedTools(sel);
            p.act.toast(AssistantText.toolsGranted(sel.size()));
            if (onSaved != null) {
                onSaved.run();
            }
        });
    }

    static void showAsstProviderManager(AssistantPanel p, Runnable onChanged) {
        new com.linyuan.app.ui.AsstProviderPanel(p.act, p.act).showManager(onChanged);
    }

    static void showRolePromptDialog(final AssistantPanel p, final String agentId, final String aName,
                                     final Runnable onSaved) {
        AsstDialogs.showRolePrompt(p.convOps.dialogUi(), aName, p.rolePromptOf(agentId),
                p.act.defaultAssistantSystemPrompt(), t -> {
                    p.saveRolePrompt(agentId, t);
                    p.act.toast(AsstPanelPrefs.notBlank(p.rolePromptOf(agentId))
                            ? AssistantText.roleSaved(aName)
                            : AssistantText.roleReset(aName));
                }, onSaved);
    }
    static JSONArray buildTools(AssistantPanel p) throws Exception {
        JSONArray asstTools = SubAgentRunner.buildTools(p.act, p.mainGrantedTools());
        JSONArray subTools = SubAgentRunner.buildTool(
                SubAgentStore.list(p.act, p.activeAgent));
        for (int i = 0; i < subTools.length(); i++) {
            asstTools.put(subTools.get(i));
        }
        List<String> grantable = SubAgentToolCatalog.grantableNames(true);
        List<String> provNames = new ArrayList<>();
        for (AsstProviderStore.Prov pr : AsstProviderStore.list(p.act)) {
            provNames.add(pr.name + "（" + SubAgentRunner.joinText(pr.modelList()) + "）");
        }
        JSONArray mgTools = SubAgentRunner.buildManageTool(grantable, provNames);
        for (int i = 0; i < mgTools.length(); i++) {
            asstTools.put(mgTools.get(i));
        }
        return asstTools;
    }

}
