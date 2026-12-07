package com.linyuan.app;

import android.view.accessibility.AccessibilityNodeInfo;

/** 无障碍节点查找与取文（V3-019 从 AssistantAccessibilityService 外提，深度上限不变）。 */
final class AccessibilityNodeFinder {

    private AccessibilityNodeFinder() { }

    static AccessibilityNodeInfo findEditable(AccessibilityNodeInfo node, int depth) {
        if (node == null || depth > 40) {
            return null;
        }
        if (node.isEditable() || node.isFocused()) {
            return node;
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                AccessibilityNodeInfo found = findEditable(child, depth + 1);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    static AccessibilityNodeInfo findByText(AccessibilityNodeInfo node, String text, int depth) {
        if (node == null || depth > 40) {
            return null;
        }
        CharSequence t = node.getText();
        if (t != null && t.toString().contains(text)) {
            return node;
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                AccessibilityNodeInfo found = findByText(child, text, depth + 1);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    static String collectText(AccessibilityNodeInfo node, StringBuilder sb, int depth) {
        if (node == null || depth > 60) {
            return "";
        }
        CharSequence t = node.getText();
        if (t != null && !t.toString().trim().isEmpty()) {
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append(t);
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                collectText(child, sb, depth + 1);
            }
        }
        return sb.toString();
    }
}