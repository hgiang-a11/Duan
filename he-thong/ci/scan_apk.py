"""Soát file APK đã đóng gói: phần tự gửi số liệu sử dụng của Google phải vắng mặt, quyền xin phải đúng danh sách.

python3 scan_apk.py <file.apk>... Có gì sai thì in ra và thoát với mã 1. Đưa nhiều file thì chúng chỉ được khác nhau ở mã máy (lib/).
"""
import re
import sys
import zipfile

# Dấu vết của gói gửi số liệu (com.google.android.datatransport) và các bộ thống kê hay đi kèm thư viện Google.
FORBIDDEN = [
    "CctTransportBackend", "TransportBackendDiscovery", "firebaselogging", "datatransport/cct/internal", "datatransport/runtime/scheduling",
    "JobInfoSchedulerService", "AlarmManagerSchedulerBroadcastReceiver", "com.google.android.datatransport.events", "play.googleapis.com/log",
    "clearcut", "firelog", "app-measurement", "google-analytics", "crashlytics",
]
# Mọi quyền app được phép xin.
RIGHTS = {
    "android.permission." + n for n in (
        "INTERNET", "CAMERA", "POST_NOTIFICATIONS", "RECEIVE_BOOT_COMPLETED", "SCHEDULE_EXACT_ALARM", "USE_EXACT_ALARM", "VIBRATE",
    )
}


def main(paths):
    wrong = []
    shapes = []
    for path in paths:
        with zipfile.ZipFile(path) as z:
            hosts = set()
            for name in z.namelist():
                data = z.read(name)
                # Trong AndroidManifest.xml đã đóng gói, chữ có thể nằm ở dạng 2 byte.
                for text in (data, data.decode("utf-16-le", "ignore").encode("utf-8", "ignore")) if name.endswith(".xml") else (data,):
                    wrong += [f"{path}: {name} có {w}" for w in FORBIDDEN if w.lower().encode() in text.lower()]
                    if name == "AndroidManifest.xml":
                        found = {r.decode() for r in re.findall(rb"android\.permission\.[A-Z_]+", text)}
                        extra = found - RIGHTS - {"android.permission.DUMP", "android.permission.BIND_JOB_SERVICE"}
                        wrong += [f"{path}: xin thêm quyền {r}" for r in sorted(extra)]
                        if found:
                            print(f"{path}: quyền {', '.join(sorted(r.split('.')[-1] for r in found))}")
                if name.endswith((".dex", ".so")):
                    hosts |= {h.decode().lower() for h in re.findall(rb"https?://([A-Za-z0-9.-]+\.[a-z]{2,})", data)}
            print(f"{path}: địa chỉ có trong mã: {', '.join(sorted(hosts))}")
            chips = sorted({n.split("/")[1] for n in z.namelist() if n.startswith("lib/")})
            print(f"{path}: chip {', '.join(chips)}; {sum(i.compress_size for i in z.infolist()) / 1e6:.1f} MB")
            shapes.append({i.filename: i.CRC for i in z.infolist() if not i.filename.startswith(("lib/", "META-INF/"))})
    for path, shape in list(zip(paths, shapes))[1:]:
        wrong += [f"{path}: khác bản đầu ở {n}" for n in sorted(shapes[0].keys() | shape.keys()) if shapes[0].get(n) != shape.get(n)]
    for w in wrong:
        print(f"::error title=Soát APK::{w}")
    print("Soát APK: sạch" if not wrong else f"Soát APK: {len(wrong)} chỗ sai")
    return 1 if wrong else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
