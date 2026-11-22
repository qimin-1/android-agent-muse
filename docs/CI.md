# CI 与本地门禁

## 本地（所有贡献者都能跑）

```bash
bash scripts/verify.sh       # 静态检查 + 构建 + 2,965 个 JVM 单测；没有高德 jar 时自动 -PnoAmap
bash scripts/check-repo.sh   # 脱敏 / 密钥 / 私有地址 / 内网 IP / 本机路径 / 对话记录 / 大文件 / wrapper 检查
```

`verify.sh` 会依次跑：

1. `:app:lintDebug`（Android Lint，存量问题冻结在 `app/lint-baseline.xml`）
2. `:app:checkstyleGate`（Checkstyle，存量问题按文件冻结在 `config/checkstyle/baseline.txt`）
3. `:app:assembleDebug`
4. `:app:assembleDebugAndroidTest`（instrumented test APK 只编译；执行需 ARM 真机）
5. `:app:testDebugUnitTest`
6. `:app:coverageGate`（JVM 单测覆盖率下限：当前 10% 行 / 11% 分支）

Windows 中文路径下 `verify.sh` 会自动加 `-PasciiBuildDir`，避免 Gradle test worker 的 argfile 编码问题。

## 静态检查基线

两个门禁都只阻止**新增**问题，不要求一次修完 300 个文件的存量：

- **Android Lint**：`app/lint-baseline.xml` 记录现存 1,016 条 issue；新增 error 或 warning 会让 `lintDebug` 失败。`app/lint.xml` 单独豁免 noAmap 构建下清单里的高德 `APSService`（专有 SDK 不在公开树，类找不到是预期行为）。
- **Checkstyle**：规则集在 `config/checkstyle/checkstyle.xml`；`config/checkstyle/baseline.txt` 按文件记录存量违规数（当前 280 个文件 / 5,151 条）。`checkstyleGate` 比较最新报告与基线，任何文件违规数增加都会失败。
- 确需接受新的存量问题：先修到不再增加，再单独提“基线更新”PR，并写明数量变化。更新 Checkstyle 基线：
  ```bash
  ./gradlew :app:checkstyleMain
  python scripts/update-checkstyle-baseline.py
  ```
- **覆盖率**：`coverageGate` 用 JaCoCo 统计 JVM 单测，noAmap 下当前基线是行覆盖 11.13% / 分支 12.62%（完整高德构建约 10.87% / 12.33%），门禁下限设为 10% / 11%（留出小型重构的波动空间）。Android framework 类在 JVM 测试里返回默认值，因此这个数字只代表纯 Java 部分；设备集成仍看 `docs/REGRESSION.md`。生成 HTML 报告：
  ```bash
  ./gradlew :app:jacocoTestReport -PnoAmap
  ```
  报告在 `app/build/reports/jacoco/jacocoTestReport/html/index.html`（中文路径下测试请加 `-PasciiBuildDir`，报告会落到 `~/.gradle/linyuan-ascii-build-<hash>/app/reports/...`）。

## GitHub Actions

`.github/workflows/ci.yml` 在 push / PR 时运行：

1. `scripts/check-repo.sh`
2. `./gradlew :app:lintDebug :app:checkstyleGate -PnoAmap`
3. `./gradlew :app:assembleDebugAndroidTest -PnoAmap`
4. `./gradlew :app:testDebugUnitTest :app:coverageGate :app:assembleDebug -PnoAmap`

它不需要高德 SDK（走 stub），也不需要 SenseVoice 模型（assets 里没有模型时编译照常，只是离线转写不可用）。这样外部贡献者不需要私有依赖就能拿到绿色检查。

## Gitee

当前公开仓库在 Gitee。Gitee 的个人公开仓库默认不提供与 GitHub Actions 等价的托管 CI（Gitee Go 主要面向企业版/流水线开通），因此：

- PR 提交前请在本地跑 `bash scripts/verify.sh`；
- 维护者合并前再跑一次；
- 如果以后开通 Gitee Go 或接入自托管 runner，把上面的两条命令原样接进去即可。

## 高德 / SenseVoice 的处理

- 高德 SDK 是专有软件，不能随仓库分发。没有 jar 时 `app/build.gradle` 自动使用 `app/libs/noamap-stub.jar`（源码在 `app/src/noAmap/`），地图工具返回明确的「未启用」错误；其余代码和单测完全可跑。
- SenseVoice 模型约 239MB，不入库；没有模型时编译/单测不受影响，只影响离线转写。
- 需要完整地图构建时，把 jar 放到 `app/libs/` 再 `./gradlew :app:assembleDebug`（不要提交 jar）。