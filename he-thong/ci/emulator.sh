#!/usr/bin/env bash
# Chạy trên máy ảo của GitHub Actions: cài bản đã đóng gói rồi bấm thử như người dùng.
set -uo pipefail
API="$1"
APK="${2:-artifacts/he-thong.apk}"
OUT="artifacts/may-ao/api$API"
mkdir -p "$OUT"
adb wait-for-device
adb shell 'while [ "$(getprop sys.boot_completed)" != "1" ]; do sleep 1; done'
adb root >/dev/null 2>&1; sleep 2; adb wait-for-device
adb shell settings put global hide_error_dialogs 1
adb shell settings put global auto_time 0
adb shell settings put global auto_time_zone 0
adb shell settings put system screen_off_timeout 1800000
adb shell svc power stayon true
adb shell setprop persist.sys.timezone Asia/Ho_Chi_Minh
adb shell service call alarm 3 s16 Asia/Ho_Chi_Minh >/dev/null 2>&1
adb shell input keyevent 82
adb logcat -G 8M
if [ "$API" -ge 33 ]; then
  # Máy ảo phải tính từng điểm ảnh bằng bộ xử lý thường: để màn hình nhỏ bớt cho kịp.
  adb shell wm size 720x1600
  adb shell wm density 280
fi
# Vừa bật máy thì Android còn bận nạp dịch vụ: chờ rảnh bớt rồi mới bấm.
for _ in $(seq 36); do
  LOAD=$(adb shell cat /proc/loadavg | cut -d' ' -f1)
  awk "BEGIN{exit !(${LOAD:-99} < 2.5)}" && break
  sleep 5
done
echo "Máy ảo đã rảnh, tải trung bình $LOAD"
adb install -r "$APK" || { echo "::error title=Android API $API::Không cài được APK"; exit 1; }
adb logcat -c
python3 he-thong/ci/play.py "$API" "$OUT"
CODE=$?
ls "$OUT"
exit $CODE
