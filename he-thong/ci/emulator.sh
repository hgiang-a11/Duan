#!/usr/bin/env bash
# Chạy trên máy ảo của GitHub Actions: cài bản đã đóng gói rồi bấm thử như người dùng.
set -uo pipefail
API="$1"
APK="${2:-artifacts/he-thong.apk}"
OUT="artifacts/may-ao/api$API${HETHONG_GPU:+-$HETHONG_GPU}"
mkdir -p "$OUT"
python3 he-thong/ci/play.py "$API" "$OUT" "$APK"
CODE=$?
ls "$OUT"
exit $CODE
