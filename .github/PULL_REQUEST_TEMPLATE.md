## 改了什么

<!-- 一两句话说清；涉及多个文件时列出重点。 -->

## 为什么

<!-- 解决的问题、相关 Issue/讨论。 -->

## 怎么验证

- [ ] `bash scripts/verify.sh` 通过（构建 + 2,260 个 JVM 单测）
- [ ] `bash scripts/check-repo.sh` 通过
- [ ] 真机冒烟（机型 / Android 版本 / 步骤）：
- [ ] 对照 `docs/REGRESSION.md` 的「最小冒烟」
- [ ] 没测到的部分：

## 边界检查

- [ ] 没改 `applicationId` / `namespace` / 数据库 schema / 权限声明
- [ ] 没搬 Android 组件（Activity/Service/Receiver/IME/无障碍/通知监听/FileProvider）
- [ ] 没提交密钥、令牌、私有域名、`local.properties`、`.zcode/`、`CHANGELOG_DEV.md`
- [ ] 行为变更（如果有）已单独说明，重构 PR 只搬代码
- [ ] commit 使用 `type(scope): summary`，并带 DCO `Signed-off-by`（`git commit -s`）

## 风险与回滚

<!-- 影响范围、可能出问题的路径、怎么撤回。 -->

## 截图 / 录屏

<!-- UI 改动附上；没有可删掉本节。 -->
