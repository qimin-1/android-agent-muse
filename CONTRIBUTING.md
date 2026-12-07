# 参与开发

感谢愿意一起改。这个项目是一个人长期迭代出来的 Android AI 助手，现在按开源协作的方式维护：公开树就是开发主树，改动通过 PR 合入。

## 1. 环境

- JDK 17 或更高（Android Studio 自带的 JBR 21 实测可用）。
- Android SDK Platform 35 + Build Tools。
- 不需要本机装 Gradle：仓库已带 `gradlew`（Gradle 8.7 wrapper）。

首次构建前在仓库根目录建 `local.properties`（已在 `.gitignore`）：

```properties
sdk.dir=C\:\\path\\to\\Android\\Sdk
```

## 2. 可选大依赖（不装也能编译/跑单测）

| 依赖 | 位置 | 大小 | 不装的影响 |
|---|---|---|---|
| 高德地图/导航/定位/搜索四合一 SDK | `app/libs/amap-navi-map-loc-search-11.3.100.jar` | ~106MB | 自动走 `noAmap` 桩，地图工具返回「未启用」 |
| SenseVoice 离线转写模型（含 tokens.txt） | `app/src/main/assets/sensevoice/` | ~229MB | 离线转写提示「模型未就绪」，其它功能正常 |

高德 SDK 是专有软件，不能随仓库分发；需要地图时自行到[高德开放平台](https://lbs.amap.com/)下载。`sherpa-onnx` 的 AAR（Apache-2.0）已随仓库分发，无需处理。

## 3. 构建、测试与自检

```bash
# 默认：没有高德 jar 时自动使用 noAmap 桩
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest     # 4,125 个 JVM 单测
./gradlew :app:lintDebug             # Android Lint（冻结基线见 app/lint-baseline.xml）
./gradlew :app:checkstyleGate        # Checkstyle（冻结基线见 config/checkstyle/baseline.txt）
./gradlew :app:coverageGate          # JVM 单测覆盖率下限（当前 10% 行 / 11% 分支）
./gradlew :app:assembleDebugAndroidTest  # 编译 instrumented test APK（无 androidx）
# 真机（ARM）上执行：./gradlew :app:connectedDebugAndroidTest

# 一条命令：静态检查 + 构建 + 单测（推荐，PR 前必跑）
bash scripts/verify.sh

# 仓库卫生 / 密钥 / 私有地址检查
bash scripts/check-repo.sh
```

覆盖率只统计 JVM 单测能跑到的纯 Java 部分：Android framework 类在 JVM 下返回默认值，所以这个百分比不代表设备集成覆盖率；相机、无障碍、输入法、通知监听、电话/短信、地图、dsh 配对仍以真机回归为准（见 [docs/REGRESSION.md](docs/REGRESSION.md)）。

Windows 下可以用 Git Bash 跑 `./gradlew`，或直接 `gradlew.bat`。APK 在 `app/build/outputs/apk/debug/app-debug.apk`。

Windows 工程路径含中文时，Gradle 8.x 的 test worker 用 `@argfile` 传 classpath、JVM 按本地编码读取，测试类会报 `ClassNotFoundException`（[gradle/gradle#30304](https://github.com/gradle/gradle/issues/30304)，官方计划 9.7 修复）。`verify.sh` 会自动加 `-PasciiBuildDir`，把测试构建输出临时放到按工程路径哈希命名的 `~/.gradle/linyuan-ascii-build-<hash>`；`app/build.gradle` 还会把 `app/libs/` 下的本地 jar/aar 复制到 `~/.gradle/linyuan-local-libs`，避免中文项目路径进入 classpath。手动跑测试时加 `-PasciiBuildDir` 即可；在 IDE 里跑测试建议把仓库放到纯 ASCII 路径。

### x86_64 模拟器

APK 只带 `arm64-v8a` / `armeabi-v7a`（sherpa-onnx 与高德 SDK 的 so），直接装 x86 模拟器会 `INSTALL_FAILED_NO_MATCHING_ABIS`。做界面/聊天冒烟时可以临时剥掉 so 再重签名：

```bash
cp app/build/outputs/apk/debug/app-debug.apk /tmp/app-arm.apk
python - <<'PY'
import zipfile, shutil
src = zipfile.ZipFile('/tmp/app-arm.apk')
out = zipfile.ZipFile('/tmp/app-x86.apk', 'w', allowZip64=True)
for e in src.infolist():
    if e.filename.startswith('lib/'):
        continue
    with src.open(e) as fi, out.open(e, 'w') as fo:
        shutil.copyfileobj(fi, fo, 1 << 20)
out.close(); src.close()
PY
$ANDROID_HOME/build-tools/36.1.0/zipalign -f 4 /tmp/app-x86.apk /tmp/app-x86-aligned.apk
$ANDROID_HOME/build-tools/36.1.0/apksigner sign --ks ~/.android/debug.keystore \
  --ks-pass pass:android --key-pass pass:android --ks-key-alias androiddebugkey /tmp/app-x86-aligned.apk
adb install -r /tmp/app-x86-aligned.apk
```

这样装出来的包**离线语音识别、声纹、地图不可用**（缺 so），聊天、设置、历史等纯 Java 路径正常。真机回归仍以 ARM 包为准。

## 4. 代码规则

- Java 17，4 空格缩进，跟随现有文件风格；不要整文件重排。
- **生产代码不引 androidx**（Robolectric 只在测试 classpath 带入 `androidx.test:monitor`，故 Gradle 开关为 `android.useAndroidX=true`），也不默认引入 Room/Hilt/Compose/协程。需要新依赖先在 Issue 里说明理由。
- 注释可以中文；涉及边界情况的原因要写清楚。**搬代码时注释跟着走**，不要删。
- 不要改 `applicationId`、`namespace`、数据库 schema、权限声明。
- **不要搬 Android 组件**（Activity/Service/Receiver/IME/无障碍/通知监听/FileProvider）。组件的完整类名是系统识别它的身份，搬了会丢用户已授予的权限。完整清单见 `ARCHITECTURE.md` 第 5 节。
- 新工具要同时确认「主助手工具集」和「无人值守工具集」是否都该加；不要默认全开。
- 新增/修改业务逻辑要带 JVM 单测；修 bug 要带回归测试。
- 新增代码不能增加 Lint / Checkstyle 违规。`app/lint-baseline.xml` 与 `config/checkstyle/baseline.txt` 冻结了存量问题；确需调整基线时单独提 PR，并在描述里说明原因和数量变化。

## 5. 行为不能变（重构 PR）

重构 PR 只搬代码，不顺手改逻辑、提示词、文案和工具授权。行为变更单独提 PR，并在描述里写清楚动机与影响。

行为基线由单测、`docs/REGRESSION.md` 和 git 历史共同约束。有些看起来"多余"的判断，是之前真机回归修出来的，删之前先查历史。

## 6. 测试与 PR 清单

每个 PR 至少：

- [ ] `bash scripts/verify.sh` 通过（Lint + Checkstyle 基线 + 覆盖率下限 + 构建 + 4,125 个 JVM 单测）。
- [ ] `:app:assembleDebugAndroidTest` 通过；有 ARM 真机时跑 `:app:connectedDebugAndroidTest` 并写明结果（x86_64 模拟器装不了本包，见 §3）。
- [ ] `bash scripts/check-repo.sh` 通过（含脱敏检查：私有域名 / API 凭据 / 内网 IP / 本机绝对路径 / 对话记录）。
- [ ] 受影响路径在真机上冒烟（写明机型、Android 版本、操作步骤）；UI/系统集成改动没跑真机要说明。
- [ ] 涉及相机/无障碍/输入法/通知监听/电话短信/地图/dsh 配对时，说明怎么测的；没测到的部分要写出来。
- [ ] 没有提交密钥、令牌、私有域名、`local.properties`、`.zcode/`、`CHANGELOG_DEV.md`。
- [ ] 一个 PR 只做一件事；大改先开 Issue 对齐。
- [ ] 提交信息用 `type(scope): summary`（`feat` / `fix` / `refactor` / `test` / `docs` / `chore`），主题 ≤72 字符。
- [ ] 每个 commit 带 `Signed-off-by: Name <email>`（DCO，`git commit -s`）。

真机回归清单见 `docs/REGRESSION.md`。模拟器覆盖不了系统集成，别只测模拟器。

## 7. 公开树与私有配置

这个仓库是**公开开发树**：不含任何私有密钥、私有服务地址或个人语音合成实现。

- 不要往代码、示例、测试里写可用的 Key；用 App 设置或本机未跟踪的配置文件。
- 语音合成只提供 `Tts.Provider` 插座；需要时自己实现并在启动时 `Tts.install(...)`。
- 维护者可能把公开树的改动同步到自己的私有构建做真机验证；这不影响 PR 的合并流程。

## 8. CI

仓库带 `.github/workflows/ci.yml`：push/PR 会跑 `scripts/check-repo.sh` + `lintDebug` + `checkstyleGate` + `assembleDebugAndroidTest` + `testDebugUnitTest` + `coverageGate` + `assembleDebug -PnoAmap`。GitHub 一侧由 Actions 自动运行；Gitee 目前没有为个人公开仓库默认开通托管 CI，在 Gitee 提交 PR 前请在本地跑一遍 `bash scripts/verify.sh`；维护者合并前会再跑一次。

## 9. 许可与行为准则

- 项目使用 AGPL-3.0。提交 PR 即表示你同意以同一许可证发布你的贡献；提交请带 DCO `Signed-off-by`。
- 引用的第三方代码/提示词素材要在 `CREDITS.md` 里补来源和许可证。
- 参与讨论请遵守 [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md)；安全问题不要开公开 Issue，见 [SECURITY.md](SECURITY.md)。