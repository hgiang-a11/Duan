#!/usr/bin/env bash
# Chay thu TaskFlow tren may ao Android (GitHub Actions):
#  1) tu kiem tra tro ly Claude voi may chu gia (khong ra mang, khong can khoa API)
#  2) nap du lieu mau, mo cac man hinh chinh va chup lai
#  3) cho thong bao nhac viec hien len
#  4) cai ban release that, mo thu, kiem tra khong bi crash
set -uo pipefail

API="${1:-0}"
OUT="artifacts/ci/api$API"
mkdir -p "$OUT"
PKG="com.dgnl.taskflow.app.selftest"
SELFTEST="$PKG/com.dgnl.taskflow.selftest.SelfTestActivity"
MAIN="$PKG/com.dgnl.taskflow.MainActivity"
RELEASE_PKG="com.dgnl.taskflow.app"
FAILED=0

note() { echo "== $*"; }
fail() { echo "::error title=May ao Android API $API::$*"; FAILED=1; }
shot() { sleep "${2:-2}"; adb exec-out screencap -p > "$OUT/$1.png" 2>/dev/null || true; }
tap() { python3 .github/scripts/ui_tap.py "$1"; }
back() { adb shell input keyevent 4; sleep 1.5; }

# Mo man hinh tu kiem tra o che do $1. Co "-S" (dung han app truoc khi mo): neu khong,
# lan mo thu hai chi dua cua so cu len truoc, Android bo qua che do moi va khong chay gi ca.
start_selftest() {
  adb shell am start -S -W -n "$SELFTEST" --es mode "$1" | grep -iE "warning|error" || true
}

wait_log() { # $1 = mode, $2 = so giay toi da
  local mode="$1" limit="$2" i line
  for i in $(seq 1 "$limit"); do
    line=$(adb logcat -d -s TaskFlowSelfTest:I | grep -E "SELFTEST (OK|FAIL) $mode" | head -1)
    if [ -n "$line" ]; then echo "$line"; return 0; fi
    sleep 1
  done
  echo "TIMEOUT $mode"
  return 1
}

check_crash() { # $1 = file logcat, $2 = ten goi
  if grep -A4 "FATAL EXCEPTION" "$1" | grep -q "Process: $2"; then
    fail "App $2 bi crash: $(grep -A6 'FATAL EXCEPTION' "$1" | grep -m1 -E 'Exception|Error' | cut -c1-250)"
    grep -A30 "FATAL EXCEPTION" "$1" | head -60
  fi
}

adb wait-for-device
adb shell 'while [ "$(getprop sys.boot_completed)" != "1" ]; do sleep 1; done'
adb shell input keyevent 82 || true
adb shell svc power stayon true || true
adb shell settings put system screen_off_timeout 1800000 || true
note "Android API $(adb shell getprop ro.build.version.sdk | tr -d '\r'), mui gio $(adb shell getprop persist.sys.timezone | tr -d '\r')"

note "Cai ban tu kiem tra"
if ! adb install -r -g artifacts/TaskFlow-selftest.apk; then
  fail "Khong cai duoc TaskFlow-selftest.apk"
  exit 1
fi
adb logcat -c

note "1) Tu kiem tra tro ly Claude (may chu gia tren 127.0.0.1)"
start_selftest sdk
result=$(wait_log sdk 240)
adb logcat -d -s TaskFlowSelfTest:* AndroidRuntime:E > "$OUT/selftest-sdk.txt"
echo "$result"
case "$result" in
  *"SELFTEST OK sdk"*) note "Tro ly Claude: OK" ;;
  *)
    fail "Tu kiem tra tro ly Claude that bai: $(grep -m1 -A2 'SELFTEST FAIL' "$OUT/selftest-sdk.txt" | tr '\n' ' ' | cut -c1-400)"
    tail -80 "$OUT/selftest-sdk.txt"
    ;;
esac

note "2) Du lieu mau va chup man hinh"
start_selftest seed
seed=$(wait_log seed 60)
echo "$seed"
case "$seed" in *"SELFTEST OK seed"*) ;; *) fail "Khong nap duoc du lieu mau: $seed" ;; esac
adb shell am start -W -n "$MAIN" >/dev/null
shot 01-home 4
if tap "Lịch tuần"; then shot 02-calendar 3; back; else fail "Khong mo duoc man hinh Lich tuan"; fi
if tap "Trợ lý Claude"; then shot 03-assistant 3; back; else fail "Khong mo duoc Tro ly Claude"; fi
if tap "Lịch học"; then
  shot 04-board 3
  if tap "Mỹ thuật cơ bản"; then shot 05-editor 3; back; else fail "Khong mo duoc man hinh sua viec"; fi
  back
else
  fail "Khong mo duoc danh sach Lich hoc"
fi

note "3) Thong bao nhac viec"
got=0
for i in $(seq 1 120); do
  if adb shell dumpsys notification 2>/dev/null | grep -q "pkg=$PKG"; then got=1; break; fi
  sleep 1
done
if [ "$got" = 1 ]; then
  note "Da co thong bao nhac viec sau ${i}s"
  adb shell cmd statusbar expand-notifications >/dev/null 2>&1 || true
  shot 06-notification 3
  adb shell cmd statusbar collapse >/dev/null 2>&1 || true
else
  fail "Khong thay thong bao nhac viec sau 120 giay"
  adb shell dumpsys alarm | grep -A3 "$PKG" | head -40 || true
fi
adb shell dumpsys notification --noredact 2>/dev/null | grep -A20 "pkg=$PKG" | head -40 > "$OUT/notification.txt" || true

adb logcat -d > "$OUT/logcat-selftest.txt"
check_crash "$OUT/logcat-selftest.txt" "$PKG"

note "4) Ban release that"
if adb install -r -g artifacts/TaskFlow-release.apk; then
  adb logcat -c
  adb shell am start -W -n "$RELEASE_PKG/com.dgnl.taskflow.MainActivity" >/dev/null
  shot 07-release-home 4
  if tap "Lịch tuần"; then shot 08-release-calendar 3; back; else fail "Ban release: khong mo duoc Lich tuan"; fi
  if tap "Trợ lý Claude"; then shot 09-release-assistant 3; back; else fail "Ban release: khong mo duoc Tro ly Claude"; fi
  adb shell pidof "$RELEASE_PKG" >/dev/null || fail "Ban release da bi tat"
  adb logcat -d > "$OUT/logcat-release.txt"
  check_crash "$OUT/logcat-release.txt" "$RELEASE_PKG"
else
  fail "Khong cai duoc TaskFlow-release.apk"
fi

ls -la "$OUT"
exit $FAILED
