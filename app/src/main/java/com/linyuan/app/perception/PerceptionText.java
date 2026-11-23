package com.linyuan.app.perception;

/**
 * 「感知树」弹窗、节点编辑器、详情页与归档页的固定文案（r515 收口）。
 *
 * <p>四块：主弹窗（标题、新建、缩放工具、归档入口、空态）、节点编辑（标题/内容标签、三种标题、校验与保存回执）、
 * 详情（路径、空内容、元信息、固定节点锁、四个按钮、删除确认与回执）、归档（标题、空态、卡片、恢复、彻底删除、翻页页脚）。
 *
 * <p>两处「🗂」前缀不同源：详情页用节点当前路径，归档卡片用删除时的快照路径（快照为空才退回标题）。
 * 「彻底删除」在归档里出现两次（按钮与确认按钮），确认正文必须写明不可恢复。
 */
public final class PerceptionText {

    private PerceptionText() {
    }

    // ==== 主弹窗 ====

    public static String title() {
        return "\ud83d\uddfa 感知树";
    }

    public static String newButton() {
        return "＋ 新建";
    }

    public static String emptyTree() {
        return "还没有记录。";
    }

    public static String zoomOut() {
        return "−";
    }

    public static String zoomIn() {
        return "＋";
    }

    public static String fit() {
        return "⟳ 适应";
    }

    public static String archiveButton() {
        return "📦 归档";
    }

    // ==== 节点编辑 ====

    public static String titleLabel() {
        return "标题";
    }

    public static String contentLabel() {
        return "内容";
    }

    public static String newChildHeader(String parentPath) {
        return "新建子级 → " + parentPath;
    }

    public static String newRootHeader() {
        return "新建主标题";
    }

    public static String editHeader(String title) {
        return "修改：" + title;
    }

    public static String needTitle() {
        return "标题不能空";
    }

    public static String reservedName(String name) {
        return "「" + name + "」是固定标准节点的保留名，换一个";
    }

    public static String saveFailed() {
        return "保存失败";
    }

    public static String savedNew() {
        return "已新建";
    }

    public static String saved() {
        return "已保存";
    }

    // ==== 详情 ====

    public static String gone() {
        return "这条已经不在了";
    }

    public static String pathLine(String path) {
        return "\ud83d\uddc2 " + path;
    }

    public static String noContent() {
        return "（这条还没有内容）";
    }

    /** 元信息：建于必有；改于只在真的改过时追加（updated 传 null 或空串表示没改过）。 */
    public static String nodeMeta(long id, String created, String updated) {
        return "节点 #" + id + " · 建于 " + created
                + (updated == null || updated.isEmpty() ? "" : " · 改于 " + updated);
    }

    public static String frameworkLock() {
        return "\ud83d\udd12 内置的建档标准（固定节点）：不可修改、不可删除。";
    }

    public static String addChild() {
        return "＋子级";
    }

    public static String edit() {
        return "修改";
    }

    public static String deleteTitle(String title) {
        return "删除「" + (title == null ? "" : title) + "」？";
    }

    public static String subtreeNote(int children) {
        return "连它下面的 " + children + " 个子级一起删。";
    }

    public static String archiveNote() {
        return "删除的内容会进归档，可以找回；归档只有你能彻底删。";
    }

    public static String fixedUndeletable() {
        return "这是固定标准节点，删不掉";
    }

    public static String archiveFailed() {
        return "归档失败，没有删除";
    }

    public static String archived(String path) {
        return "已移入归档（" + path + "）";
    }

    // ==== 归档 ====

    public static String archiveTitle() {
        return "📦 归档";
    }

    public static String archiveEmpty() {
        return "归档是空的。";
    }

    public static String cardTitle(String path, String title) {
        return "\ud83d\uddc2 " + (path == null || path.isEmpty() ? (title == null ? "" : title) : path);
    }

    public static String cardMeta(String deletedAt, int nodes) {
        return "删除于 " + deletedAt + " · 含 " + nodes + " 个节点";
    }

    public static String ellipsis() {
        return "…";
    }

    public static String fixedCopy() {
        return "\ud83d\udd12 内置建档标准的旧拷贝（无需恢复）。";
    }

    public static String restore() {
        return "恢复到档案树";
    }

    public static String unreadable() {
        return "这条归档读不出来了";
    }

    public static String restored(int nodes) {
        return "已恢复到档案树：" + nodes + " 个节点";
    }

    public static String purge() {
        return "彻底删除";
    }

    public static String purgeTitle() {
        return "彻底删除这条归档？";
    }

    public static String purgeMessage(String path) {
        return "「" + (path == null ? "" : path) + "」会被永久删除，这一步无法恢复。";
    }

    public static String purged() {
        return "已彻底删除";
    }

    public static String loadMore(int more, int shown, int total) {
        return "⟳ 载入更早的 " + more + " 项（当前显示 " + shown + " / 共 " + total + " 项）";
    }

    public static String allListed(int total) {
        return "已全部列出 " + total + " 项。";
    }
}