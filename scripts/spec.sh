#!/usr/bin/env bash
# 명세 정본(ieum-spec)을 형제 폴더로 가져온다. 없으면 클론, 있으면 최신으로 당긴다.
set -euo pipefail
SPEC_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)/ieum-spec"
REMOTE="git@github.com:kb-algorithm-study/ieum-spec.git"

if [ -d "$SPEC_DIR/.git" ]; then
  git -C "$SPEC_DIR" pull --ff-only
else
  git clone "$REMOTE" "$SPEC_DIR"
fi
echo "정본: $SPEC_DIR/shared/  (원고: $SPEC_DIR/notion/)"
