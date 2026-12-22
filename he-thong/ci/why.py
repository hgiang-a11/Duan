"""Đọc bản ghi lúc chương trình máy ảo sập (minidump): tín hiệu gì, ở thư viện nào, các hàm đang gọi dở."""
import bisect
import glob
import os
import struct
import subprocess


def symbols(path):
    """Tên hàm có trong thư viện, xếp theo địa chỉ."""
    said = subprocess.run(["nm", "-DC", "--defined-only", path], capture_output=True).stdout.decode("utf-8", "replace")
    rows = [line.split(" ", 2) for line in said.splitlines()]
    return sorted((int(r[0], 16), r[2]) for r in rows if len(r) == 3 and r[1] in "TtWw")


def tell(path):
    d = open(path, "rb").read()
    if d[:4] != b"MDMP":
        return [f"{path}: không phải bản ghi sập"]
    count, at = struct.unpack_from("<II", d, 8)
    parts = {}
    for i in range(count):
        kind, size, rva = struct.unpack_from("<III", d, at + 12 * i)
        parts.setdefault(kind, (rva, size))
    modules = []
    if 4 in parts:
        rva = parts[4][0]
        for i in range(struct.unpack_from("<I", d, rva)[0]):
            base, size, _, _, name = struct.unpack_from("<QIIII", d, rva + 4 + 108 * i)
            length = struct.unpack_from("<I", d, name)[0]
            modules.append((base, size, d[name + 4:name + 4 + length].decode("utf-16-le", "replace")))
    modules.sort()
    names, tables = {}, {}
    if 24 in parts:
        rva = parts[24][0]
        for i in range(struct.unpack_from("<I", d, rva)[0]):
            tid, name = struct.unpack_from("<IQ", d, rva + 4 + 12 * i)
            length = struct.unpack_from("<I", d, name)[0]
            names[tid] = d[name + 4:name + 4 + length].decode("utf-16-le", "replace")

    def where(address, strict=False):
        i = bisect.bisect_right([m[0] for m in modules], address) - 1
        if i < 0 or address >= modules[i][0] + modules[i][1]:
            return None if strict else f"{address:#x} (ngoài mọi thư viện, thường là mã sinh lúc chạy)"
        base, _, path = modules[i]
        if path not in tables:
            tables[path] = symbols(path) if os.path.exists(path) else []
        table, off = tables[path], address - base
        j = bisect.bisect_right([a for a, _ in table], off) - 1
        near = f" {table[j][1][:110]}+{off - table[j][0]:#x}" if j >= 0 else ""
        return f"{os.path.basename(path)}+{off:#x}{near}"

    out = [f"{os.path.basename(path)} {len(d) // 1024} KB, {len(modules)} thư viện"]
    if 6 not in parts:
        return out + ["không ghi lý do sập"]
    rva = parts[6][0]
    tid, _, signal, code, _, fault = struct.unpack_from("<IIIIQQ", d, rva)
    context = struct.unpack_from("<II", d, rva + 160)[1]
    rsp, rip = struct.unpack_from("<Q", d, context + 0x98)[0], struct.unpack_from("<Q", d, context + 0xF8)[0]
    out.append(f"luồng {tid} \"{names.get(tid, '?')}\", tín hiệu {signal} (mã {code}), địa chỉ lỗi {fault:#x}, lệnh tại {where(rip)}")
    rva = parts[3][0]
    for i in range(struct.unpack_from("<I", d, rva)[0]):
        t, _, _, _, _, start, size, mem = struct.unpack_from("<IIIIQQII", d, rva + 4 + 48 * i)
        if t != tid:
            continue
        shown = 0
        for off in range(max(0, rsp - start) & ~7, size - 8, 8):
            spot = where(struct.unpack_from("<Q", d, mem + off)[0], strict=True)
            if spot:
                out.append(f"  ngăn xếp +{off - (rsp - start):#x}: {spot}")
                shown += 1
                if shown >= 45:
                    break
    return out


def newest():
    found = [p for p in glob.glob("/tmp/android-*/emu-crash-*/**/*.dmp", recursive=True)]
    return max(found, key=os.path.getmtime) if found else None


if __name__ == "__main__":
    import sys
    print("\n".join(tell(sys.argv[1] if len(sys.argv) > 1 else newest())))
