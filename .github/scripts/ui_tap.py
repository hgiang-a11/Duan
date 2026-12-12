#!/usr/bin/env python3
"""Thao tac tren man hinh may ao theo chu hien thi (dung uiautomator dump).

Cach dung:
  ui_tap.py "Lịch tuần"                 bam vao phan tu co chu nay (khop dung truoc, roi khop mot phan)
  ui_tap.py --has "Hôm nay"             ma 0 neu tren man hinh co phan tu ghi DUNG chu nay
  ui_tap.py --swipe-up "8h" 300         dat ngon tay vao phan tu do roi vuot len 300 diem anh
  ui_tap.py --dump file.xml             luu cay giao dien hien tai ra file
Tra ve ma 0 neu lam duoc, 1 neu khong tim thay.
"""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET


def dump_raw():
    subprocess.run(["adb", "shell", "uiautomator", "dump", "/sdcard/taskflow-ui.xml"],
                   capture_output=True, timeout=60)
    return subprocess.run(["adb", "exec-out", "cat", "/sdcard/taskflow-ui.xml"],
                          capture_output=True, timeout=30).stdout


def dump():
    return ET.fromstring(dump_raw().decode("utf-8", "replace"))


def center(node):
    numbers = [int(n) for n in re.findall(r"-?\d+", node.get("bounds", ""))]
    if len(numbers) != 4:
        return None
    return (numbers[0] + numbers[2]) // 2, (numbers[1] + numbers[3]) // 2


def find(root, target, exact_only=False):
    nodes = list(root.iter("node"))
    for node in nodes:  # trung khop chinh xac truoc
        if target in (node.get("text", ""), node.get("content-desc", "")):
            return node
    if exact_only:
        return None
    for node in nodes:  # sau do moi tim chuoi con
        if target in node.get("text", "") or target in node.get("content-desc", ""):
            return node
    return None


# Hop thoai he thong "... isn't responding" (vi du Pixel Launcher bi treo tren may ao cham)
# che het man hinh va lam moi lan bam deu truot: bam "Wait" de dong no roi lam tiep.
ANR_MARKERS = ("t responding", "not responding", "không phản hồi")
WAIT_LABELS = ("Wait", "Chờ", "Đợi")


def dismiss_system_dialog(root):
    """Dong hop thoai "khong phan hoi" neu dang hien. Tra ve True neu da dong."""
    title = next((t for t in (n.get("text", "") for n in root.iter("node"))
                  if any(m in t for m in ANR_MARKERS)), None)
    if title is None:
        return False
    for label in WAIT_LABELS:
        node = find(root, label, exact_only=True)
        point = center(node) if node is not None else None
        if point:
            subprocess.run(["adb", "shell", "input", "tap", str(point[0]), str(point[1])], timeout=30)
            print(f"dong hop thoai he thong '{title}' (bam '{label}')")
            break
    else:
        subprocess.run(["adb", "shell", "input", "keyevent", "4"], timeout=30)
        print(f"dong hop thoai he thong '{title}' (phim Back)")
    time.sleep(2)
    return True


def with_node(target, action, exact_only=False, tries=8):
    attempt = 0
    dialogs = 0
    while attempt < tries:
        try:
            root = dump()
        except Exception:  # man hinh dang chuyen canh, thu lai
            attempt += 1
            time.sleep(1.5)
            continue
        if dialogs < 6 and dismiss_system_dialog(root):
            dialogs += 1
            continue
        node = find(root, target, exact_only)
        point = center(node) if node is not None else None
        if point:
            action(point)
            return 0
        attempt += 1
        time.sleep(1.5)
    print(f"khong tim thay '{target}' tren man hinh")
    return 1


def main():
    args = sys.argv[1:]
    if not args:
        print(__doc__)
        return 2
    if args[0] == "--dump":
        for _ in range(6):
            data = dump_raw()
            try:
                if dismiss_system_dialog(ET.fromstring(data.decode("utf-8", "replace"))):
                    continue
            except ET.ParseError:
                pass
            break
        with open(args[1], "wb") as f:
            f.write(data)
        return 0 if data else 1
    if args[0] == "--has":
        return with_node(args[1], lambda p: print(f"co '{args[1]}' tai {p[0]},{p[1]}"), exact_only=True, tries=4)
    if args[0] == "--swipe-up":
        distance = int(args[2]) if len(args) > 2 else 300

        def swipe(point):
            x, y = point
            subprocess.run(["adb", "shell", "input", "swipe", str(x), str(y), str(x), str(max(0, y - distance)), "450"],
                           timeout=30)
            print(f"vuot len tu '{args[1]}' ({x},{y}) {distance}px")

        return with_node(args[1], swipe, exact_only=True)

    target = args[0]

    def tap(point):
        subprocess.run(["adb", "shell", "input", "tap", str(point[0]), str(point[1])], timeout=30)
        print(f"tap '{target}' at {point[0]},{point[1]}")

    return with_node(target, tap)


if __name__ == "__main__":
    sys.exit(main())
