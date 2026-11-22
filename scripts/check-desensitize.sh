#!/usr/bin/env bash
# Desensitization gate for the public tree.
# Blocks maintainer-private endpoints, RFC1918 addresses, credential-looking
# literals, absolute user paths, and tracked conversation/dev-log files.
set -uo pipefail
cd "$(dirname "$0")/.."

fail=0
note() { echo "FAIL: $*"; fail=1; }

# 1. Known maintainer endpoints and hosts (never ship real infrastructure).
#    The list itself is private: it is read from an untracked file, so that
#    publishing this gate does not disclose the very hosts it protects.
#    Copy scripts/.private-hosts.example to scripts/.private-hosts and fill it in.
if [ -f scripts/.private-hosts ]; then
  private_re=$(grep -vE '^[[:space:]]*(#|$)' scripts/.private-hosts | paste -sd'|' -)
  if [ -n "$private_re" ]; then
    hits=$(git grep -nE "($private_re)" \
      -- . ':!scripts/check-desensitize.sh' ':!scripts/.private-hosts.example' 2>/dev/null || true)
    if [ -n "$hits" ]; then
      echo "$hits"
      note "出现了维护者的私有地址或域名"
    fi
  fi
else
  echo "note: scripts/.private-hosts 不存在，跳过私有主机检查"
  echo "      cp scripts/.private-hosts.example scripts/.private-hosts 然后填入你自己的主机"
fi

# 2. RFC1918 addresses. Loopback (127/8) and TEST-NET (192.0.2/24) are fine.
hits=$(git grep -nE '\b(10\.[0-9]{1,3}\.[0-9]{1,3}\.[0-9]{1,3}|192\.168\.[0-9]{1,3}\.[0-9]{1,3}|172\.(1[6-9]|2[0-9]|3[01])\.[0-9]{1,3}\.[0-9]{1,3})\b' \
  -- . ':!scripts/check-desensitize.sh' 2>/dev/null || true)
if [ -n "$hits" ]; then
  echo "$hits"
  note "出现了内网 IP（请改成 <lan-ip> 或 192.0.2.x）"
fi

# 3. Credential-looking literals (real keys, not placeholders).
hits=$(git grep -nE '(sk-[A-Za-z0-9_-]{20,}|ghp_[A-Za-z0-9]{20,}|xox[baprs]-[A-Za-z0-9-]{10,}|AIza[0-9A-Za-z_-]{35}|AKIA[0-9A-Z]{16}|ya29\.[0-9A-Za-z_-]{20,}|Bearer[[:space:]]+[A-Za-z0-9._-]{32,})' \
  -- . ':!scripts/check-desensitize.sh' 2>/dev/null || true)
if [ -n "$hits" ]; then
  echo "$hits"
  note "出现了疑似可用凭据字面量"
fi

# 4. Absolute user/home paths leak the maintainer's machine layout.
hits=$(git grep -nE '(C:[^A-Za-z0-9]+Users[^A-Za-z0-9]+|/home/[A-Za-z0-9._-]+|/Users/[A-Za-z0-9._-]+)' \
  -- . ':!scripts/check-desensitize.sh' 2>/dev/null || true)
if [ -n "$hits" ]; then
  echo "$hits"
  note "出现了本机绝对路径"
fi

# 5. Conversation archives and private development logs must never be tracked.
if git ls-files | grep -qE '(^|/)(项目对话|对话记录|聊天记录|CHANGELOG_DEV\.md|DEPLOY_STATUS\.md)(/|$)'; then
  note "对话记录或私有开发日志被跟踪了"
fi
if git ls-files | grep -qE '\.(log|ndjson)$'; then
  note "日志文件被跟踪了"
fi

if [ "$fail" -ne 0 ]; then
  echo "----"
  echo "check-desensitize: FAILED"
  exit 1
fi
echo "check-desensitize: OK"