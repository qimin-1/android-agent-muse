package com.linyuan.app.core;

/** 输入框里拼进来的附件标记：`@@DOC:正文`（到下一个 @@ 或结尾）、`@@IMG:路径`（到换行或下一个 @@）。 */
public final class ComposedInput {

    public static final String DOC = "@@DOC:";
    public static final String IMG = "@@IMG:";
    public static final String FALLBACK_IMAGE = "请看这张图片";
    public static final String FALLBACK_DOC = "请看这份文档";

    public static final class Parts {
        public final String text;
        public final String imagePath;
        public final String docBody;

        Parts(String text, String imagePath, String docBody) {
            this.text = text;
            this.imagePath = imagePath;
            this.docBody = docBody;
        }
    }

    private ComposedInput() {
    }

    public static Parts parse(String rawInput) {
        String text = rawInput == null ? "" : rawInput;
        String imagePath = null;
        String docBody = null;

        int di = text.indexOf(DOC);
        if (di >= 0) {
            int end = text.indexOf("@@", di + DOC.length());
            docBody = (end < 0 ? text.substring(di + DOC.length()) : text.substring(di + DOC.length(), end)).trim();
            text = (text.substring(0, di) + (end < 0 ? "" : text.substring(end))).trim();
        }

        int ii = text.indexOf(IMG);
        if (ii >= 0) {
            int nl = text.indexOf('\n', ii);
            int end = text.indexOf("@@", ii + IMG.length());
            if (end < 0) end = text.length();
            if (nl >= 0 && nl < end) end = nl;
            imagePath = text.substring(ii + IMG.length(), end).trim();
            text = (text.substring(0, ii) + text.substring(end)).trim();
        }

        if (text.isEmpty()) {
            text = imagePath != null ? FALLBACK_IMAGE : (docBody != null ? FALLBACK_DOC : "");
        }
        return new Parts(text, imagePath, docBody);
    }
}
