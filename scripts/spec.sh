#!/usr/bin/env bash
# 명세 정본(ieum-spec)을 이 저장소 안으로 가져온다.
# ./ieum-spec 은 .gitignore 대상이라 부모 저장소 커밋에 들어가지 않는다.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SPEC="$ROOT/ieum-spec"
REMOTE="git@github.com:kb-algorithm-study/ieum-spec.git"

if [ -d "$SPEC/.git" ]; then
  if [ -n "$(git -C "$SPEC" status --porcelain)" ]; then
    echo "⚠️  ieum-spec/ 에 커밋 안 된 변경이 있다 — pull 하지 않았다."
    echo "   커밋·푸시하고 다시 실행해라 (gitignore 대상이라 여기서 잃으면 복구 못 한다)."
    git -C "$SPEC" status --short
    exit 1
  fi
  git -C "$SPEC" pull --ff-only --quiet
else
  git clone --quiet "$REMOTE" "$SPEC"
fi
echo "✓ 정본: ieum-spec/shared/   @ $(git -C "$SPEC" log --oneline -1)"
echo "  명세를 고칠 때: cd ieum-spec && git switch -c <브랜치> → 커밋 → push → PR"
echo "  (부모 저장소 커밋에는 아무것도 안 들어간다)"
