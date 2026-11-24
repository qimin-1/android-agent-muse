package com.linyuan.app.ui;

import com.linyuan.app.R;
import com.linyuan.app.core.IslandStatusText;
import com.linyuan.app.core.WebLinkText;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.style.ClickableSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.text.style.UnderlineSpan;
import android.view.View;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 顶部灵动岛与工具日志富文本（r637 从 MainActivity 外提）：
 * 把流式状态/思考/工具/正文推到岛视图，把工具日志里的链接染成可点击。
 *
 * <p>岛视图可能来自系统服务，也可能回落到浏览器面板内嵌的那个；宿主只负责取到它。
 */
public final class IslandBridge {

    public interface Host {
        BrowserIslandView island();

        String liveContent();

        boolean generating();

        Activity activity();

        int col(int resId);

        void toast(String text);
    }

    private final Host host;

    public IslandBridge(Host host) {
        this.host = host;
    }

    public void pushStatus(String status) {
        BrowserIslandView v = host.island();
        if (v == null) {
            return;
        }
        v.pushStatus(IslandStatusText.normalize(status));
    }

    public void pushThink() {
        BrowserIslandView v = host.island();
        if (v != null) {
            v.pushThink();
        }
    }

    public void pushTool(String name, String argSummary) {
        BrowserIslandView v = host.island();
        if (v != null) {
            v.pushTool(name, argSummary);
        }
    }

    public void pushToolDone(String name) {
        BrowserIslandView v = host.island();
        if (v != null) {
            v.pushToolDone(name);
        }
    }

    public void pushStream(String delta) {
        BrowserIslandView v = host.island();
        if (v != null) {
            v.pushStream(delta);
        }
    }

    public void pushReset() {
        BrowserIslandView v = host.island();
        if (v != null) {
            v.pushReset();
        }
    }

    public void pushDone() {
        BrowserIslandView v = host.island();
        if (v != null) {
            v.pushDone();
        }
    }

    public void primeBrowserIsland() {
        BrowserIslandView v = host.island();
        if (v == null) {
            return;
        }
        try {
            String c = host.liveContent();
            if (!c.isEmpty()) {
                v.setStream(c);
            } else if (host.generating()) {
                v.pushStatus(IslandStatusText.processing());
            }
            v.refreshNow();
        } catch (Throwable ignored) { }
    }

    public CharSequence buildColoredToolLog(String toolLog) {
        SpannableStringBuilder sb = new SpannableStringBuilder();
        String[] lines = toolLog.split("\n");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            boolean isNew = line.startsWith("[WS] ");
            if (isNew) {
                line = line.substring(5);
            }
            int start = sb.length();
            sb.append(line);
            if (isNew) {
                sb.setSpan(new ForegroundColorSpan(host.col(R.color.searchAccent)),
                        start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }

            applyClickableLinks(sb, start, sb.length(), isNew ? host.col(R.color.searchAccent) : host.col(R.color.accent));
            if (i < lines.length - 1) {
                sb.append("\n");
            }
        }
        return sb;
    }

    public void applyClickableLinks(SpannableStringBuilder sb, int from, int to, final int linkColor) {
        String seg = sb.subSequence(from, to).toString();
        Matcher m = Pattern
                .compile("https?://[^\\s，。；、）】\"'<>\\]]+")
                .matcher(seg);
        while (m.find()) {
            final String url = m.group();
            int s = from + m.start();
            int e = from + m.end();
            sb.setSpan(new ForegroundColorSpan(linkColor), s, e,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new UnderlineSpan(), s, e,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new StyleSpan(android.graphics.Typeface.BOLD), s, e,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new ClickableSpan() {
                @Override public void onClick(View widget) {
                    openUrlInBrowser(url);
                }
                @Override public void updateDrawState(TextPaint ds) {
                    ds.setColor(linkColor);
                    ds.setUnderlineText(true);
                }
            }, s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    void openUrlInBrowser(String url) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            host.activity().startActivity(i);
        } catch (Exception e) {
            host.toast(WebLinkText.openFailed(e.getMessage()));
        }
    }
}