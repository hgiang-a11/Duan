"""Điều khiển máy ảo Android bằng adb: tìm chữ trên màn hình rồi chạm, gõ, chụp lại."""
import datetime
import os
import re
import subprocess
import time
import xml.etree.ElementTree as ET

PKG = "vn.hethong.kimloai"
BOX = f"/data/data/{PKG}/files/he-thong.json"
VN = datetime.timezone(datetime.timedelta(hours=7))
EMULATOR = "-port 5554 -avd test -no-window -gpu swiftshader_indirect -noaudio -no-boot-anim -camera-back emulated -camera-front emulated -no-snapshot"


class Missing(Exception):
    pass


class Dead(Exception):
    """Chương trình máy ảo trên máy chủ đã tắt, không phải app."""


class Phone:
    def __init__(self, api, out, apk):
        self.api = api
        self.out = out
        self.apk = apk
        self.count = 0
        self.deaths = 0
        self.clock = None
        self.saved = b""
        self.problems = []
        os.makedirs(out, exist_ok=True)

    # --- lệnh gốc -----------------------------------------------------------

    def adb(self, *args, timeout=90):
        try:
            done = subprocess.run(["adb", *args], capture_output=True, timeout=timeout)
        except subprocess.TimeoutExpired:
            if self.online():
                raise
            raise Dead(" ".join(args)[:120]) from None
        if done.returncode and re.search(rb"no devices|offline|not found|closed|refused", done.stderr) and not self.online():
            raise Dead(" ".join(args)[:120])
        return done.stdout

    @staticmethod
    def online():
        for _ in range(4):
            try:
                if subprocess.run(["adb", "get-state"], capture_output=True, timeout=20).stdout.strip() == b"device":
                    return True
            except subprocess.TimeoutExpired:
                pass
            time.sleep(2)
        return False

    def sh(self, command, timeout=90):
        return self.adb("shell", command, timeout=timeout).decode("utf-8", "replace").strip()

    def fail(self, text):
        self.problems.append(text)
        print(f"::error title=Android API {self.api}::{text}", flush=True)

    def note(self, text):
        print(f"[{time.strftime('%H:%M:%S')}] {text}", flush=True)

    # --- màn hình -----------------------------------------------------------

    def dump(self):
        for _ in range(6):
            self.sh("rm -f /sdcard/ui.xml; uiautomator dump /sdcard/ui.xml >/dev/null 2>&1", timeout=60)
            data = self.adb("exec-out", "cat", "/sdcard/ui.xml")
            try:
                root = ET.fromstring(data.decode("utf-8", "replace"))
            except ET.ParseError:
                time.sleep(0.7)
                continue
            if self.close_system_dialog(root):
                continue
            return [n for n in root.iter("node")]
        return []

    def close_system_dialog(self, root):
        texts = {n.get("text", ""): n for n in root.iter("node")}
        if not any("t responding" in t or "keeps stopping" in t for t in texts):
            return False
        title = next(t for t in texts if "t responding" in t or "keeps stopping" in t)
        if "HỆ THỐNG" in title:
            self.fail(f"Hệ điều hành báo: {title}")
        for label in ("Wait", "Close app", "Close"):
            if label in texts:
                self.touch(*self.center(texts[label]))
                break
        time.sleep(1.5)
        return True

    @staticmethod
    def box(node):
        return [int(v) for v in re.findall(r"-?\d+", node.get("bounds", "[0,0][0,0]"))]

    def center(self, node):
        l, t, r, b = self.box(node)
        return (l + r) // 2, (t + b) // 2

    @staticmethod
    def label(node):
        return node.get("text", "") or node.get("content-desc", "")

    def match(self, nodes, text, exact=False, last=False):
        found = [n for n in nodes if text in (n.get("text", ""), n.get("content-desc", ""))]
        if not found and not exact:
            found = [n for n in nodes if text in n.get("text", "") or text in n.get("content-desc", "")]
        found = [n for n in found if self.box(n)[3] > self.box(n)[1] and self.box(n)[2] > self.box(n)[0]]
        return (found[-1] if last else found[0]) if found else None

    def find(self, text, seconds=12, exact=False, last=False):
        end = time.time() + seconds
        while True:
            node = self.match(self.dump(), text, exact, last)
            if node is not None:
                return node
            if time.time() > end:
                return None
            time.sleep(0.6)

    def has(self, text, seconds=6, exact=False):
        return self.find(text, seconds, exact) is not None

    def texts(self):
        return [self.label(n) for n in self.dump() if self.label(n)]

    def size(self):
        w, h = re.findall(r"(\d+)x(\d+)", self.sh("wm size"))[-1]
        return int(w), int(h)

    def touch(self, x, y):
        self.sh(f"input tap {x} {y}")

    def press(self, x, y):
        """Chạm qua màn cảm ứng của máy ảo như ngón tay thật. Trình chọn file của Android 11 bỏ qua cú chạm của lệnh input."""
        wide, tall = re.findall(r"(\d+)x(\d+)", self.sh("wm size"))[0]
        w, h = self.size()
        for down in (1, 0):
            self.adb("emu", "event", "mouse", str(x * int(wide) // w), str(y * int(tall) // h), "0", str(down))
            time.sleep(0.1)

    @staticmethod
    def worked():
        """Chương trình máy ảo đã tính toán bao nhiêu giây, cộng mọi nhân của máy chủ."""
        total = 0
        for pid in subprocess.run(["pgrep", "-f", "qemu-system"], capture_output=True).stdout.split():
            try:
                with open(f"/proc/{int(pid)}/stat") as f:
                    parts = f.read().rsplit(")", 1)[1].split()
            except OSError:
                continue
            total += int(parts[11]) + int(parts[12])
        return total / os.sysconf("SC_CLK_TCK")

    def quiet(self, limit=8.0):
        """Chờ máy ảo vẽ xong. Trang còn trượt mà chạm thì app chỉ dừng trượt, y như trên điện thoại thật."""
        end, calm, before = time.time() + limit, 0, self.worked()
        while calm < 2 and time.time() < end:
            time.sleep(0.4)
            now = self.worked()
            calm = calm + 1 if now - before < 0.36 else 0
            before = now

    def face(self, nodes):
        """Những gì đang hiện, để biết cú chạm có làm màn hình đổi hay không."""
        return [(self.label(n), n.get("bounds"), n.get("checked"), n.get("focused"), n.get("selected")) for n in nodes]

    def tap(self, text, seconds=12, exact=False, last=False, scroll=True, sure=True):
        """Tìm chữ rồi chạm. Chạm xong mà màn không đổi gì thì chạm lại."""
        node = self.find(text, 2 if scroll else seconds, exact, last)
        if node is None and scroll:
            node = self.scroll_to(text, exact, last)
        if node is None:
            node = self.find(text, seconds, exact, last)
        if node is None:
            raise Missing(f"không thấy \"{text}\"; đang có: {' | '.join(self.texts())[:900]}")
        for turn in range(3):
            node, seen = self.ready(text, node, exact, last, scroll)
            (self.press if turn == 2 else self.touch)(*self.center(node))
            self.note(f"chạm {text}" + (" lần nữa" if turn else ""))
            if not sure:
                return
            self.quiet()
            nodes = self.dump()
            node = self.match(nodes, text, exact, last)
            if node is None or self.face(nodes) != seen:
                return

    def switched(self, text):
        """Công tắc trên dòng có chữ [text] đang bật hay tắt."""
        self.scroll_to(text)
        nodes = self.dump()
        x, y = self.center(self.match(nodes, text))
        rows = [n for n in nodes if n.get("checkable") == "true" and self.box(n)[1] <= y <= self.box(n)[3] and self.box(n)[0] <= x]
        if not rows:
            raise Missing(f"dòng \"{text}\" không có công tắc")
        return min(rows, key=lambda n: self.box(n)[3] - self.box(n)[1]).get("checked") == "true"

    def swipe(self, up=True, share=0.40):
        """Kéo trang. Cả hai chiều đều bắt đầu gần giữa màn, là chỗ khung đang mở nào cũng nằm trên đó."""
        w, h = self.size()
        a, b = (0.57, 0.57 - share) if up else (0.42, 0.42 + share)
        self.sh(f"input swipe {w // 2} {int(h * a)} {w // 2} {int(h * b)} 420")
        self.quiet(6)

    def scroll_to(self, text, exact=False, last=False):
        """Cuộn xuống tới cuối, rồi cuộn ngược lên, tới khi thấy chữ cần tìm."""
        for up in (True, False):
            before = None
            for _ in range(14):
                nodes = self.dump()
                node = self.match(nodes, text, exact, last)
                if node is not None:
                    return node
                now = [(self.label(n), n.get("bounds")) for n in nodes]
                if now == before:
                    break
                before = now
                self.swipe(up)
        return None

    def ready(self, text, node, exact, last, scroll):
        """Chờ chỗ cần chạm đứng yên và lộ ra: trang có thể còn trượt, thanh phím dưới hay bảng tin có thể đang che."""
        low = self.size()[1] * 0.76
        before, pulled, told = node.get("bounds"), None, False
        for _ in range(24):
            nodes = self.dump()
            now = self.match(nodes, text, exact, last)
            if now is None:
                return node, None
            node, spot = now, now.get("bounds")
            if spot != before:
                before = spot
                continue
            x, y = self.center(node)
            # Đang mở khung thì thanh dưới không che được phím, khỏi cần kéo.
            framed = self.match(nodes, "Đóng", exact=True) is not None
            if scroll and not framed and y > low and spot != pulled:
                pulled, before = spot, None
                self.swipe(True, 0.25)
                continue
            boxes = [self.box(n) for n in nodes[nodes.index(node) + 1:] if n.get("clickable") == "true"]
            if not any(left <= x <= right and top <= y <= bottom for left, top, right, bottom in boxes):
                break
            if not told:
                self.note(f"có thứ đang che \"{text}\", chờ nó đi")
                told = True
            time.sleep(1)
        return node, self.face(nodes)

    def type(self, text):
        """Đợi bàn phím lên rồi gõ. Máy ảo chậm hay làm rơi chữ: gõ xong đọc lại, thiếu thì xóa đi gõ từng chữ một."""
        for _ in range(12):
            if "mInputShown=true" in self.sh("dumpsys input_method | grep mInputShown"):
                break
            time.sleep(0.5)
        self.quiet()
        for size in (6, 1):
            for i in range(0, len(text), size):
                self.sh("input text '" + text[i:i + size].replace(" ", "%s") + "'")
            self.quiet()
            if any(text.replace(",", ".") in n.get("text", "").replace(",", ".") for n in self.dump()):
                return
            if size > 1:
                self.note(f"gõ \"{text}\" bị rơi chữ, xóa đi gõ lại")
                self.sh("input keyevent 123" + " 67" * (len(text) + 10))
                self.quiet()

    def back(self):
        self.sh("input keyevent 4")
        time.sleep(0.5)
        self.quiet(5)

    def hide_keyboard(self):
        if "mInputShown=true" in self.sh("dumpsys input_method | grep mInputShown"):
            self.back()

    def shot(self, name, wait=0.8, still=True):
        time.sleep(wait)
        if still:
            self.quiet(5)
        self.count += 1
        with open(f"{self.out}/{self.count:02d}-{name}.png", "wb") as f:
            f.write(self.adb("exec-out", "screencap", "-p"))

    # --- máy ---------------------------------------------------------------

    def prepare(self):
        """Chờ Android bật xong rồi chỉnh máy ảo cho hợp với việc chơi thử. Bật lại máy ảo thì gọi lại."""
        subprocess.run(["adb", "wait-for-device"], timeout=300)
        for _ in range(150):
            if self.sh("getprop sys.boot_completed") == "1":
                break
            time.sleep(2)
        subprocess.run(["adb", "root"], capture_output=True, timeout=60)
        time.sleep(2)
        subprocess.run(["adb", "wait-for-device"], timeout=120)
        for line in (
            "settings put global hide_error_dialogs 1", "settings put global auto_time 0", "settings put global auto_time_zone 0",
            "settings put system screen_off_timeout 1800000", "svc power stayon true",
            "setprop persist.sys.timezone Asia/Ho_Chi_Minh", "service call alarm 3 s16 Asia/Ho_Chi_Minh", "input keyevent 82",
        ):
            self.sh(line)
        if self.api >= 33:
            # Cỡ 360 x 600 dp nhưng ít điểm ảnh, vì từng điểm đều do bộ xử lý thường tính.
            self.sh("wm size 480x800")
            self.sh("wm density 213")
        elif self.api >= 28:
            # Còn phải chừa sức cho phần đo dáng người. Cỡ 411 x 914 dp như điện thoại thật, chỉ bớt điểm ảnh.
            self.sh("wm size 540x1200")
            self.sh("wm density 210")
        self.adb("logcat", "-G", "8M")
        # Vừa bật máy thì Android còn bận nạp dịch vụ: chờ rảnh bớt rồi mới bấm.
        load = "?"
        for _ in range(36):
            load = self.sh("cat /proc/loadavg").split(" ")[0]
            if load and float(load) < 2.5:
                break
            time.sleep(5)
        self.note(f"máy ảo đã rảnh, tải trung bình {load}")

    def revive(self):
        """Máy ảo tự tắt thì ghi lại lý do rồi bật lại, dữ liệu trong máy còn nguyên."""
        self.deaths += 1
        why = subprocess.run("sudo dmesg | grep -iE 'qemu|emulator|oom|killed|segfault|trap' | tail -6; free -m | head -2", shell=True, capture_output=True).stdout.decode("utf-8", "replace")
        print(f"::warning title=Android API {self.api}::máy ảo tự tắt lần {self.deaths}: {why.strip()[:1200]!r}", flush=True)
        if self.deaths > 3:
            raise SystemExit("máy ảo tắt quá nhiều lần, không chơi thử tiếp được")
        subprocess.run(["pkill", "-9", "-f", "qemu-system"])
        subprocess.run("rm -f ~/.android/avd/test.avd/*.lock ~/.android/avd/test.avd/*/*.lock", shell=True)
        home = os.environ.get("ANDROID_HOME") or os.environ["ANDROID_SDK_ROOT"]
        with open(f"{self.out}/bat-lai-{self.deaths}.txt", "wb") as log:
            subprocess.Popen([f"{home}/emulator/emulator", *EMULATOR.split()], stdout=log, stderr=log, start_new_session=True)
        self.prepare()
        self.install()
        self.give_back()

    def install(self):
        """Cài app nếu chưa có. Máy ảo tắt đột ngột ngay sau khi cài thì lúc bật lại có khi mất app."""
        if "package:" in self.sh(f"pm path {PKG}"):
            return
        said = self.adb("install", "-r", self.apk, timeout=180).decode("utf-8", "replace")
        if "Success" not in said:
            raise SystemExit(f"không cài được APK: {said[-400:]}")
        self.sh("sync", timeout=60)

    def keep(self):
        """Chép dữ liệu của app ra trước mỗi bước, để máy ảo có tắt giữa chừng thì chơi lại đúng từ đầu bước đó."""
        self.saved = self.adb("exec-out", f"cat {BOX} 2>/dev/null")

    def put_state(self, data):
        """Thay file dữ liệu của app bằng [data], giữ đúng chủ file để app còn ghi tiếp được."""
        self.stop_app()
        with open("/tmp/he-thong.json", "wb") as f:
            f.write(data)
        self.adb("push", "/tmp/he-thong.json", "/data/local/tmp/he-thong.json")
        home, files = f"/data/data/{PKG}", os.path.dirname(BOX)
        owner = self.sh(f"stat -c %U {home}")
        self.sh(f"mkdir -p {files}; cat /data/local/tmp/he-thong.json > {BOX}; chown {owner}:{owner} {files} {BOX}; restorecon -R {files}")

    def give_back(self):
        self.stop_app()
        if not self.saved:
            return
        self.put_state(self.saved)
        self.set_clock(*self.clock)
        self.open_app()

    def burden(self):
        """Máy ảo đang chiếm bao nhiêu bộ nhớ của máy chủ."""
        said = subprocess.run("ps -C qemu-system-x86_64-headless,qemu-system-x86_64,qemu-system-x86 -o rss= | sort -n | tail -1; free -m | awk 'NR==2{print $7}'", shell=True, capture_output=True).stdout.decode().split()
        return f"máy ảo chiếm {int(said[0]) // 1024} MB, máy chủ còn {said[1]} MB" if len(said) == 2 else ""

    def set_clock(self, day, clock):
        """Đặt giờ của máy ảo theo giờ Việt Nam."""
        self.clock = (day, clock)
        at = datetime.datetime.fromisoformat(f"{day}T{clock}:00").replace(tzinfo=VN).astimezone(datetime.timezone.utc)
        self.sh(f"date -u {at.strftime('%m%d%H%M%Y.%S')}")
        got = int(self.sh("date +%s") or 0)
        if abs(got - at.timestamp()) > 20:
            self.fail(f"không đặt được giờ {day} {clock}, máy đang là {got}")
        self.note(f"giờ máy: {day} {clock}")
        time.sleep(1.5)

    def in_front(self):
        return PKG in self.sh("dumpsys activity activities | grep -E 'topResumedActivity|mResumedActivity|ResumedActivity:' | head -3")

    def open_app(self):
        for turn in range(4):
            said = self.sh(f"am start -W -n {PKG}/vn.hethong.app.MainActivity")
            for _ in range(8):
                if self.in_front():
                    time.sleep(0.8)
                    self.quiet()
                    return
                time.sleep(1)
            self.note(f"mở app lần {turn + 1} chưa lên: {' / '.join(said.splitlines())[:300]}")
        self.fail("mở app 4 lần vẫn không lên màn hình")

    def stop_app(self):
        self.sh(f"am force-stop {PKG}")
        time.sleep(0.8)

    def alive(self):
        return bool(self.sh(f"pidof {PKG}"))

    def as_if_rebooted(self):
        """Máy vừa khởi động lại: đồng hồ đếm từ lúc bật máy không còn dùng được, báo thức mất hết, rồi Android báo đã bật xong."""
        self.stop_app()
        self.sh(f"sed 's/,\"startElapsed\":[0-9]*//g' {BOX} > /data/local/tmp/he-thong.json && cat /data/local/tmp/he-thong.json > {BOX}")
        if "startElapsed" in self.sh(f"cat {BOX}"):
            self.fail("không sửa được file lưu trên máy ảo")
        if self.alarms():
            self.fail("tắt hẳn app rồi mà báo thức vẫn còn, bước khởi động lại máy không thử được gì")
        self.sh(f"am broadcast -a android.intent.action.BOOT_COMPLETED -p {PKG} --include-stopped-packages")
        for _ in range(15):
            if self.alarms():
                return
            time.sleep(1)
        self.fail("máy khởi động lại mà app không đặt lại nhắc giờ")

    def rhythm(self):
        """Nhịp vẽ của app trong bước vừa rồi, theo số đo của chính Android."""
        said = self.sh(f"dumpsys gfxinfo {PKG} reset")
        got = dict(re.findall(r"(Total frames rendered|50th percentile|90th percentile|50th gpu percentile|90th gpu percentile): (\d+)", said))
        if int(got.get("Total frames rendered", 0)):
            self.note("nhịp vẽ: " + ", ".join(f"{name.lower()} {value}" for name, value in got.items()))

    def alarms(self):
        """Báo thức app đang đặt, không tính báo thức đã hủy mà Android còn ghi lại."""
        return re.findall(rf"^\s*(?:RTC|ELAPSED)\w* #\d+: Alarm\{{.*{re.escape(PKG)}.*$", self.sh("dumpsys alarm"), re.M)

    def read_log(self, step):
        """Lấy nhật ký của máy sau mỗi bước: app sập hay đơ thì biết ngay là ở bước nào."""
        text = self.adb("logcat", "-b", "all", "-d", timeout=60).decode("utf-8", "replace")
        with open(f"{self.out}/logcat.txt", "a") as f:
            f.write(f"\n===== {step} =====\n{text}")
        self.adb("logcat", "-b", "all", "-c")
        crash = [line.split("AndroidRuntime:", 1)[1].strip() for line in text.splitlines() if "AndroidRuntime:" in line]
        for i, line in enumerate(crash):
            # App khác sập (bàn phím mẫu của Android 8 chẳng hạn) thì không phải lỗi của mình.
            if line.startswith("FATAL EXCEPTION") and any(f"Process: {PKG}," in near for near in crash[i + 1:i + 3]):
                self.fail(f"app sập ở bước {step}: " + " / ".join(crash[i:i + 16])[:1500])
        # Sập ở phần đồ họa của máy thì không có dòng AndroidRuntime, chỉ có am_crash.
        if not any("app sập" in said for said in self.problems) and re.search(rf"am_crash.*{re.escape(PKG)}", text):
            self.fail(f"app sập ở bước {step}: " + " / ".join(line[:300] for line in text.splitlines() if "am_crash" in line or "Fatal signal" in line)[:1200])
        if re.search(rf"ANR in {re.escape(PKG)}|am_anr.*{re.escape(PKG)}", text):
            self.fail(f"app bị đơ ở bước {step}")
        words = ("Fatal signal", "am_crash", "am_anr", "am_kill", "am_proc_died", "am_proc_start", "Force finishing", "has died", ">>> ")
        for line in text.splitlines():
            if re.search(r" [WEI] HeThong", line) or (PKG in line and any(w in line for w in words)):
                self.note("nhật ký máy: " + line[:300])
        return text
