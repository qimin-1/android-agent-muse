#!/usr/bin/env bash
# One-command local check for the public tree.
set -euo pipefail
cd "$(dirname "$0")/.."

fail() { echo "ERROR: $*" >&2; exit 1; }

if [ -z "${JAVA_HOME:-}" ] && ! command -v java >/dev/null 2>&1; then
  fail "需要 JDK 17+：设置 JAVA_HOME，或把 java 放进 PATH"
fi

[ -x ./gradlew ] || fail "缺少 gradlew（应在仓库根目录）"
[ -f local.properties ] || echo "WARN: 没有 local.properties，请配置 sdk.dir（见 CONTRIBUTING.md）"

args=()
if [ -f app/libs/amap-navi-map-loc-search-11.3.100.jar ]; then
  echo "==> 检测到高德 SDK，使用真实地图实现"
else
  echo "==> 未检测到高德 SDK，使用 noAmap 桩（地图工具会返回明确错误）"
  args+=("-PnoAmap")
fi

if [ ! -f app/src/main/assets/sensevoice/model.int8.onnx ]; then
  echo "WARN: 未安装 SenseVoice 模型，离线转写会提示未就绪（不影响编译与单测）"
fi

test_args=()
case "$(uname -s)" in
  MINGW*|MSYS*|CYGWIN*)
    if printf '%s' "$PWD" | LC_ALL=C grep -q '[^ -~]'; then
      echo "WARN: 工程路径含非 ASCII 字符，测试输出临时改到 Gradle 用户目录"
      test_args+=("-PasciiBuildDir")
    fi
    ;;
esac

echo "==> lintDebug ${args[*]:-}"
./gradlew :app:lintDebug --console=plain "${args[@]}"

echo "==> checkstyleGate"
./gradlew :app:checkstyleGate --console=plain

echo "==> assembleDebug"
./gradlew :app:assembleDebug --console=plain "${args[@]}"

echo "==> assembleDebugAndroidTest (compile only; run on an ARM device)"
./gradlew :app:assembleDebugAndroidTest --console=plain "${args[@]}"

echo "==> testDebugUnitTest"
./gradlew :app:testDebugUnitTest --console=plain "${args[@]}" "${test_args[@]}"

echo "==> coverageGate"
./gradlew :app:coverageGate --console=plain "${args[@]}" "${test_args[@]}"

echo "==> jacocoTestReport (XML 供工程化门禁 --coverage-xml 使用)"
./gradlew :app:jacocoTestReport --console=plain "${args[@]}" "${test_args[@]}"

APK=app/build/outputs/apk/debug/app-debug.apk
[ -f "$APK" ] || fail "构建结束但没找到 $APK"
echo "OK: $APK ($(du -h "$APK" | cut -f1))"
