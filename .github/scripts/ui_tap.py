#!/usr/bin/env python3
"""Bam vao phan tu tren man hinh may ao theo chu hien thi (dung uiautomator dump).

Cach dung: ui_tap.py "Lịch tuần"
Tra ve ma 0 neu bam duoc, 1 neu khong tim thay.
"""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET


def dump():
    subprocess.run(["adb", "shell", "uiautomator", "dump", "/sdcard/taskflow-ui.xml"],
                   capture_output=True, timeout=60)
    out = subprocess.run(["adb", "exec-out", "cat", "/sdcard/taskflow-ui.xml"],
                         capture_output=True, timeout=30).stdout
    return ET.fromstring(out.decode("utf-8", "replace"))


def center(node):
    numbers = [int(n) for n in re.findall(r"-?\d+", node.get("bounds", ""))]
    if len(numbers) != 4:
        return None
    return (numbers[0] + numbers[2]) // 2, (numbers[1] + numbers[3]) // 2


def find(root, target):
    nodes = list(root.iter("node"))
    for node in nodes:  # trung khop chinh xac truoc
        if target in (node.get("text", ""), node.get("content-desc", "")):
            return node
    for node in nodes:  # sau do moi tim chuoi con
        if target in node.get("text", "") or target in node.get("content-desc", ""):
            return node
    return None


def main():
    target = sys.argv[1]
    for _ in range(8):
        try:
            root = dump()
        except Exception:  # man hinh dang chuyen canh, thu lai
            time.sleep(1.5)
            continue
        node = find(root, target)
        point = center(node) if node is not None else None
        if point:
            subprocess.run(["adb", "shell", "input", "tap", str(point[0]), str(point[1])], timeout=30)
            print(f"tap '{target}' at {point[0]},{point[1]}")
            return 0
        time.sleep(1.5)
    print(f"khong tim thay '{target}' tren man hinh")
    return 1


if __name__ == "__main__":
    sys.exit(main())
