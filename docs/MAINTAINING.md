# 维护者说明 / Maintaining

本仓库是**公开开发树**，也是协作主树。私有密钥、私有服务地址、个人语音合成实现和内部开发日志都不在这里。

## 1. 分支与合并

- `master`（Gitee 默认分支）受保护：只接受 PR，不直接 push。
- 一个 PR 只做一件事；重构与行为变更分开。
- 合并前必须：`bash scripts/verify.sh` 通过、`bash scripts/check-repo.sh` 通过、受影响路径有真机冒烟记录。
- 提交信息用 `type(scope): summary`；每个 commit 带 DCO `Signed-off-by`（`git commit -s`）。
- 建议开启：禁止 force-push、要求至少 1 个 review、要求 CI 通过（GitHub 恢复后）。

## 2. 公开树与私有构建

公开树不包含：

- 任何可用的 API Key / 令牌 / 私有域名；
- `EdgeTts` / `EdgeTtsDrm` 等个人语音实现；
- `CHANGELOG_DEV.md`、`DEPLOY_STATUS.md`、`.zcode/`、`local.properties`。

维护者本地可以保留一个**未跟踪**的私有构建：

- 在 App 设置里填自己的服务地址与 Key（不要写进源码）；
- 需要语音合成时，实现 `Tts.Provider` 并在启动时 `Tts.install(...)`；
- 需要地图时，把高德 SDK jar 放进 `app/libs/`（已被 `.gitignore` 忽略）。

同步方向：公开树 → 私有构建。外部 PR 直接对公开树提交；合入后维护者按需同步到私有构建做真机验证。不要把私有构建的内容反向提交到公开树。

具体做法（两棵树的 git 历史独立，不能直接 `merge`）：

- 在公开仓库对合入提交执行 `git format-patch -1 <commit>`，到私有树执行 `git am -3`；遇到脱敏重命名（例如搜索服务的类名/字段名）冲突时手工解决，再跑私有构建与真机冒烟。
- 维护者本地的脱敏生成脚本只用于从私有树**重新生成**公开树（初次同步或批量搬迁）。公开树一旦有外部提交，不要直接重跑它，否则会覆盖这些提交；应先用 patch 把公开改动搬回私有树，再评估是否需要重新生成。

## 3. 发布流程

1. 更新 `app/build.gradle` 的 `versionCode` / `versionName`（semantic version）。
2. 更新 `CHANGELOG.md`（用户可见变更；不要复制内部开发日志）。
3. 跑一遍 `bash scripts/verify.sh`；如涉及系统集成，按 `docs/REGRESSION.md` 做真机回归。
4. 打 tag：`git tag -a vX.Y.Z -m "vX.Y.Z"`，推送 tag。
5. 在 Gitee/GitHub Releases 写发布说明，附上构建方式；不要把高德 SDK、SenseVoice 模型或任何密钥打进发布附件。
6. 发布后检查：`scripts/check-repo.sh` 通过（含 `scripts/check-desensitize.sh`），仓库中没有 `CHANGELOG_DEV.md` / `local.properties` / 私有域名 / 内网 IP / 本机绝对路径 / 对话记录。

## 4. 构建矩阵

| 构建 | 命令 | 说明 |
|---|---|---|
| 公开默认（无高德） | `./gradlew :app:assembleDebug` | 自动走 `noAmap` 桩；CI 用这条 |
| 显式无高德 | `./gradlew :app:assembleDebug -PnoAmap` | 即使本机有 jar 也强制用桩 |
| 完整地图 | 把高德 jar 放进 `app/libs/` 后 `./gradlew :app:assembleDebug` | jar 不被跟踪 |
| 真机测试包 | `bash scripts/verify.sh` | 构建 + 2,365 个 JVM 单测 |

## 5. 安全与合规

- 公开树只分发 AGPL-3.0 代码；高德 SDK、SenseVoice 模型、第三方语音实现不随仓库分发。
- `CREDITS.md` 记录第三方素材来源与许可证；新增依赖时同步更新。
- 安全问题走 `SECURITY.md`，不要开公开 Issue 贴细节。
- 发现历史提交里混入密钥时：先停止分发，评估影响面，再决定轮换密钥和清理历史；不要只删当前文件就宣布安全。