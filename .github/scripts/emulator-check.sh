#!/usr/bin/env bash
# Chay thu TaskFlow tren may ao Android (GitHub Actions):
#  1) nap du lieu mau, mo cac man hinh chinh va chup lai (lich tuan: 7 ngay, 5 ngay, cuon xuong)
#  2) cho thong bao nhac viec hien len
#  3) dat thu hai tien ich man hinh chinh (2x2 va 4x2): luot danh sach, bam doi tuan, chup lai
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
has() { python3 .github/scripts/ui_tap.py --has "$1" >/dev/null; }
back() { adb shell input keyevent 4; sleep 1.5; }

# Vuot len giua man hinh (cuon noi dung xuong).
swipe_page() {
  local size w h
  size=$(adb shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1)
  w=${size%x*}; h=${size#*x}
  adb shell input swipe $((w / 2)) $((h * 3 / 4)) $((w / 2)) $((h / 4)) 500
  sleep 1.5
}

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
# May ao cham hay lam trinh man hinh chinh (Pixel Launcher) bi treo va hien hop thoai
# "isn't responding" che het man hinh. Tat hop thoai loi cua he thong; ui_tap.py van tu dong
# bam "Wait" neu hop thoai van hien.
adb shell settings put global hide_error_dialogs 1 || true
note "Android API $(adb shell getprop ro.build.version.sdk | tr -d '\r'), mui gio $(adb shell getprop persist.sys.timezone | tr -d '\r')"

note "Cai ban tu kiem tra"
if ! adb install -r -g artifacts/TaskFlow-selftest.apk; then
  fail "Khong cai duoc TaskFlow-selftest.apk"
  exit 1
fi
adb logcat -c

note "1) Du lieu mau va chup man hinh"
start_selftest seed
seed=$(wait_log seed 60)
echo "$seed"
case "$seed" in *"SELFTEST OK seed"*) ;; *) fail "Khong nap duoc du lieu mau: $seed" ;; esac
adb shell am start -W -n "$MAIN" >/dev/null
shot 01-home 4
if tap "Lịch tuần"; then
  shot 02-calendar 3
  has "LỊCH DẠNG TUẦN" || fail "Man hinh lich khong co khung LICH DANG TUAN"
  if tap "5 ngày"; then shot 03-calendar-5days 3; tap "7 ngày" >/dev/null; sleep 1; else fail "Khong bam duoc nut 5 ngay"; fi
  swipe_page
  shot 04-calendar-scrolled 1
  back
else
  fail "Khong mo duoc man hinh Lich tuan"
fi
if tap "Lịch học"; then
  shot 05-board 3
  if tap "Mỹ thuật cơ bản"; then shot 06-editor 3; back; else fail "Khong mo duoc man hinh sua viec"; fi
  back
else
  fail "Khong mo duoc danh sach Lich hoc"
fi

note "2) Thong bao nhac viec"
got=0
for i in $(seq 1 120); do
  if adb shell dumpsys notification 2>/dev/null | grep -q "pkg=$PKG"; then got=1; break; fi
  sleep 1
done
if [ "$got" = 1 ]; then
  note "Da co thong bao nhac viec sau ${i}s"
  adb shell cmd statusbar expand-notifications >/dev/null 2>&1 || true
  shot 07-notification 3
  adb shell cmd statusbar collapse >/dev/null 2>&1 || true
else
  fail "Khong thay thong bao nhac viec sau 120 giay"
  adb shell dumpsys alarm | grep -A3 "$PKG" | head -40 || true
fi
adb shell dumpsys notification --noredact 2>/dev/null | grep -A20 "pkg=$PKG" | head -40 > "$OUT/notification.txt" || true

note "3) Tien ich man hinh chinh (2x2 va 4x2)"
adb shell appwidget grantbind --package "$PKG" --user 0 || fail "Khong cap duoc quyen gan tien ich cho ban tu kiem tra"
start_selftest widgets
widgets=$(wait_log widgets 40)
echo "$widgets"
case "$widgets" in
  *"SELFTEST OK widgets"*)
    sleep 6 # cho danh sach trong tien ich tai xong
    shot 08-widgets 1
    python3 .github/scripts/ui_tap.py --dump "$OUT/widgets-ui.xml" >/dev/null || true
    if grep -qiE "Problem loading widget|Can.t load widget|Couldn.t add widget" "$OUT/widgets-ui.xml"; then
      fail "Tien ich bao loi khi hien (Problem/Can't load widget)"
    fi
    # Tien ich 2x2 cao vua 3 viec dau tien cua hom nay (Day som, Tap the duc, An sang)
    has "Tập thể dục" || fail "Tien ich 2x2 khong hien viec cua hom nay (Tap the duc)"
    has "7h" || fail "Tien ich 4x2 khong hien luoi gio"
    grep -q 'text="Tuần [0-9]' "$OUT/widgets-ui.xml" || fail "Tien ich 4x2 khong co dong tuan"
    # Luot luoi lich tuan len de xem cac gio sau, luot danh sach 2x2 xuong cac ngay sau
    python3 .github/scripts/ui_tap.py --swipe-up "9h" 260 || fail "Khong luot duoc tien ich 4x2"
    python3 .github/scripts/ui_tap.py --swipe-up "Ăn sáng" 300 || fail "Khong luot duoc tien ich 2x2"
    shot 09-widgets-scrolled 2
    python3 .github/scripts/ui_tap.py --dump "$OUT/widgets-scrolled-ui.xml" >/dev/null || true
    grep -qE 'text="(1[1-9]|2[0-3])h"' "$OUT/widgets-scrolled-ui.xml" \
      || fail "Luot tien ich 4x2 nhung khong thay cac gio sau (11h tro di)"
    grep -qE 'text="(Ngày mai · |T[2-7] [0-9]{2}/|CN [0-9]{2}/)' "$OUT/widgets-scrolled-ui.xml" \
      || fail "Luot tien ich 2x2 nhung khong thay cac ngay sau"
    # Sang tuan sau: nut "Hôm nay" phai hien ra
    if tap "›"; then
      sleep 3
      shot 10-widgets-next-week 1
      has "Hôm nay" || fail "Bam tuan sau nhung khong thay nut Hom nay tren tien ich 4x2"
    else
      fail "Khong bam duoc nut tuan sau tren tien ich 4x2"
    fi
    ;;
  *)
    fail "Khong dat duoc tien ich: $(echo "$widgets" | cut -c1-300)"
    adb logcat -d -s TaskFlowSelfTest:* AndroidRuntime:E | tail -40
    ;;
esac

adb logcat -d > "$OUT/logcat-selftest.txt"
check_crash "$OUT/logcat-selftest.txt" "$PKG"

note "4) Ban release that"
if adb install -r -g artifacts/TaskFlow-release.apk; then
  adb logcat -c
  adb shell am start -W -n "$RELEASE_PKG/com.dgnl.taskflow.MainActivity" >/dev/null
  shot 11-release-home 4
  if tap "Lịch tuần"; then shot 12-release-calendar 3; back; else fail "Ban release: khong mo duoc Lich tuan"; fi
  adb shell pidof "$RELEASE_PKG" >/dev/null || fail "Ban release da bi tat"
  adb logcat -d > "$OUT/logcat-release.txt"
  check_crash "$OUT/logcat-release.txt" "$RELEASE_PKG"
else
  fail "Khong cai duoc TaskFlow-release.apk"
fi

ls -la "$OUT"
exit $FAILED
