"""Điều khiển máy ảo Android bằng adb: tìm chữ trên màn hình rồi chạm, gõ, chụp lại."""
import datetime
import os
import re
import subprocess
import time
import xml.etree.ElementTree as ET

PKG = "vn.hethong.kimloai"
VN = datetime.timezone(datetime.timedelta(hours=7))


class Missing(Exception):
    pass


class Phone:
    def __init__(self, api, out):
        self.api = api
        self.out = out
        self.count = 0
        self.problems = []
        os.makedirs(out, exist_ok=True)

    # --- lệnh gốc -----------------------------------------------------------

    def adb(self, *args, timeout=90):
        return subprocess.run(["adb", *args], capture_output=True, timeout=timeout).stdout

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

    def tap(self, text, seconds=12, exact=False, last=False, scroll=True):
        node = self.find(text, 2 if scroll else seconds, exact, last)
        if scroll:
            node = self.scroll_to(text, exact, last) if node is None else self.away_from_edge(text, node, exact, last)
        if node is None:
            node = self.find(text, seconds, exact, last)
        if node is None:
            raise Missing(f"không thấy \"{text}\"; đang có: {' | '.join(self.texts())[:900]}")
        self.touch(*self.center(node))
        self.note(f"chạm {text}")
        time.sleep(0.8)

    def swipe(self, up=True, share=0.40):
        """Kéo trang. Lên thì bắt đầu trên bảng tin, xuống thì bắt đầu dưới mép trên của tờ trượt."""
        w, h = self.size()
        a, b = (0.57, 0.57 - share) if up else (0.42, 0.42 + share)
        self.sh(f"input swipe {w // 2} {int(h * a)} {w // 2} {int(h * b)} 420")
        time.sleep(0.7)

    def scroll_to(self, text, exact=False, last=False):
        """Cuộn xuống tới cuối, rồi cuộn ngược lên, tới khi thấy chữ cần tìm."""
        for up in (True, False):
            before = None
            for _ in range(14):
                nodes = self.dump()
                node = self.match(nodes, text, exact, last)
                if node is not None:
                    return self.away_from_edge(text, node, exact, last)
                now = [(self.label(n), n.get("bounds")) for n in nodes]
                if now == before:
                    break
                before = now
                self.swipe(up)
        return None

    def away_from_edge(self, text, node, exact, last):
        """Thanh phím dưới che phần cuối trang: kéo chữ vào giữa màn rồi mới chạm."""
        _, h = self.size()
        if self.center(node)[1] > h * 0.76:
            self.swipe(True, 0.25)
            moved = self.match(self.dump(), text, exact, last)
            return node if moved is None else moved
        return node

    def type(self, text):
        self.sh("input text '" + text.replace(" ", "%s") + "'")
        time.sleep(0.6)

    def back(self):
        self.sh("input keyevent 4")
        time.sleep(0.9)

    def hide_keyboard(self):
        if "mInputShown=true" in self.sh("dumpsys input_method | grep mInputShown"):
            self.back()

    def shot(self, name, wait=1.2):
        time.sleep(wait)
        self.count += 1
        with open(f"{self.out}/{self.count:02d}-{name}.png", "wb") as f:
            f.write(self.adb("exec-out", "screencap", "-p"))

    # --- máy ---------------------------------------------------------------

    def set_clock(self, day, clock):
        """Đặt giờ của máy ảo theo giờ Việt Nam."""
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
                    time.sleep(1.2)
                    return
                time.sleep(1)
            self.note(f"mở app lần {turn + 1} chưa lên: {' / '.join(said.splitlines())[:300]}")
        self.fail("mở app 4 lần vẫn không lên màn hình")

    def stop_app(self):
        self.sh(f"am force-stop {PKG}")
        time.sleep(0.8)

    def alive(self):
        return bool(self.sh(f"pidof {PKG}"))

    def log(self, name="logcat"):
        text = self.adb("logcat", "-b", "all", "-d", timeout=60).decode("utf-8", "replace")
        with open(f"{self.out}/{name}.txt", "w") as f:
            f.write(text)
        return text
