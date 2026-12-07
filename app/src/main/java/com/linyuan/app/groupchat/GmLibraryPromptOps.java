package com.linyuan.app.groupchat;

/**
 * 角色提示词的「资产引用」解析（V3-035 从 GroupChatManager 外提）。
 *
 * <p>成员配置里的提示词有两种形态：直接写正文，或写 `@@ASSET:文件名` 指向打包进
 * assets 的提示词。本类只做选择与兜底：资产读不到时回落描述，不抛错、不产生空提示词。
 */
final class GmLibraryPromptOps {

    private GmLibraryPromptOps() { }

    /** 资产读取器：由宿主注入（真机读 assets，测试用桩）。 */
    interface AssetReader {
        String read(String file, String fallbackDesc);
    }

    static String resolve(String nm, String promptOrAsset, String desc, AssetReader reader) {
        String fallback = desc == null ? "" : desc;
        if (promptOrAsset == null) {
            return fallback;
        }
        if (!promptOrAsset.startsWith("@@ASSET:")) {
            return promptOrAsset;
        }
        String file = promptOrAsset.substring("@@ASSET:".length()).trim();
        String body = reader.read(file, null);
        if (body == null || body.trim().isEmpty()) {
            android.util.Log.w("VC_GM", GmRunLog.assetsPromptMissing(nm, file));
            return fallback;
        }
        return body;
    }
}