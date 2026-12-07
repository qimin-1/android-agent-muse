#!/usr/bin/env bash
# Public-repository hygiene check (CI + local).
set -uo pipefail
cd "$(dirname "$0")/.."

fail=0
note() { echo "FAIL: $*"; fail=1; }

# 1. Local / private files must never be tracked.
for f in local.properties CHANGELOG_DEV.md DEPLOY_STATUS.md; do
  if git ls-files --error-unmatch "$f" >/dev/null 2>&1; then
    note "$f 被跟踪了"
  fi
done
if git ls-files | grep -qE '^\.zcode/|^\.playwright-mcp/'; then
  note "工作目录/浏览器日志被跟踪了"
fi
if git ls-files | grep -qE '(^|/)(\.env|.*\.jks|.*\.keystore)$'; then
  note "密钥/环境文件被跟踪了"
fi
if git ls-files | grep -qE '^app/libs/amap.*\.jar$'; then
  note "高德 SDK jar 被跟踪了（专有 SDK，不能随仓库分发）"
fi
if git ls-files | grep -qE '^app/src/main/assets/sensevoice/'; then
  note "SenseVoice 模型被跟踪了（239MB，不入库）"
fi

# 2. Obvious credential patterns.
hits=$(git grep -nE '(sk-[A-Za-z0-9_-]{20,}|ghp_[A-Za-z0-9]{20,}|xox[baprs]-[A-Za-z0-9-]{10,}|AIza[0-9A-Za-z_-]{35}|-----BEGIN (RSA |OPENSSH |EC )?PRIVATE KEY-----)' -- . ':!scripts/check-repo.sh' 2>/dev/null || true)
if [ -n "$hits" ]; then
  echo "$hits"
  note "跟踪的文件里出现了疑似密钥"
fi

# 3. Private endpoints — covered by check-desensitize.sh section 1, which reads
#    its pattern list from the untracked scripts/.private-hosts. Kept out of this
#    file on purpose: a hard-coded list would publish the hosts it protects.

# 4. Identity and build constraints must not be "unified" by drive-by edits.
grep -q "applicationId 'com.voicecompanion.app'" app/build.gradle || note "applicationId 被改了"
# Robolectric brings androidx.test:monitor on the *test* classpath only; AGP
# requires the switch.  Production sources must still have zero androidx imports.
grep -q 'android.useAndroidX=true' gradle.properties || note "android.useAndroidX 被改了"
hits=$(git grep -nE '^import +(androidx\.|android\.support\.)' -- app/src/main/java 2>/dev/null || true)
if [ -n "$hits" ]; then
  echo "$hits"
  note "生产源码引入了 androidx"
fi
[ -f gradlew ] && [ -f gradle/wrapper/gradle-wrapper.jar ] || note "Gradle wrapper 不完整"
[ -d app/src/test/java ] || note "单元测试目录缺失"

# 5. No tracked file above 50MB.
while IFS= read -r -d '' f; do
  [ -f "$f" ] || continue
  s=$(wc -c < "$f")
  if [ "$s" -gt 52428800 ]; then
    note "跟踪文件超过 50MB: $f ($s bytes)"
  fi
done < <(git ls-files -z)

# 6. Desensitization gate: private endpoints, RFC1918, credentials, user paths, logs.
if ! bash scripts/check-desensitize.sh; then
  fail=1
fi

if [ "$fail" -ne 0 ]; then
  echo "----"
  echo "check-repo: FAILED"
  exit 1
fi
echo "check-repo: OK"
