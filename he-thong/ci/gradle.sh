#!/usr/bin/env bash
# Chạy gradle cho máy đóng gói. Kho thư viện công cộng từ chối tải vì quá tải (mã 429 hoặc 5xx) thì đợi rồi thử lại.
# Mọi lỗi khác, kể cả bài kiểm tra hỏng, thì dừng ngay.
set -uo pipefail
log="${RUNNER_TEMP:-/tmp}/gradle.log"
for turn in 1 2 3; do
  gradle "$@" --console=plain --stacktrace 2>&1 | tee "$log"
  code=${PIPESTATUS[0]}
  [ "$code" -eq 0 ] && exit 0
  grep -qE "Could not (GET|HEAD) .*status code (429|5[0-9][0-9])" "$log" || exit "$code"
  echo "Kho thư viện đang quá tải (lần $turn), đợi rồi thử lại."
  [ "$turn" -lt 3 ] && sleep $((turn * 45))
done
exit "$code"
