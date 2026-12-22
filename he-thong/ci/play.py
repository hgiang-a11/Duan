"""Chơi thử một ngày trên máy ảo với bản APK đã đóng gói (Thứ 3, 22/12/2026), chụp lại từng màn.

Dùng: play.py <mức API> <thư mục ảnh> <file APK>. Mã thoát 0 khi mọi bước đều chạy đúng.
"""
import re
import sys
import time
import traceback

from phone import PKG, Dead, Missing, Phone

DAY = "2026-12-22"
NEXT = "2026-12-23"
phone = Phone(int(sys.argv[1]), sys.argv[2], sys.argv[3])
STEPS = []


def step(fn):
    STEPS.append(fn)
    return fn


def must(text, why, seconds=10):
    if not phone.has(text, seconds):
        phone.fail(f"{why}: không thấy \"{text}\". Đang có: {' | '.join(phone.texts())[:500]}")


def today():
    """Về màn Hôm nay từ bất cứ đâu."""
    phone.open_app()
    for _ in range(6):
        if phone.find("Hôm nay", 1.5, exact=True) is not None and phone.find("Đóng tờ đang mở", 0.1) is None:
            phone.tap("Hôm nay", exact=True, scroll=False, sure=False)
            phone.quiet()
            for _ in range(5):
                if phone.match(phone.dump(), "Cài đặt", exact=True) is not None:
                    break
                phone.swipe(up=False)
            return
        phone.back()
    raise Missing("không về được màn Hôm nay")


def booked(mission):
    if phone.scroll_to(f"{mission}, đã xong") is None:
        phone.fail(f"check {mission.lower()} không vào sổ")


def eat(mission, button, kcal, clock):
    phone.set_clock(DAY, clock)
    today()
    phone.tap(f"{mission}, ")
    phone.tap("Số kcal nhập thẳng")
    phone.type(str(kcal))
    phone.hide_keyboard()
    phone.tap(button, last=True)
    time.sleep(1)
    booked(mission)


# ---------------------------------------------------------------------------


@step
def lan_dau():
    phone.sh(f"pm clear {PKG}")
    phone.set_clock(DAY, "05:40")
    phone.open_app()
    must("Bắt đầu lượt mới", "màn chào không hiện", 30)
    phone.shot("chao", 3)
    phone.tap("Bắt đầu lượt mới")
    phone.shot("luot-moi")
    phone.tap("Ví dụ 45,5")
    phone.type("45.5")
    phone.shot("go-can-nang")
    phone.hide_keyboard()
    phone.tap("Bắt đầu Thứ 3")
    if phone.api >= 33:
        phone.shot("xin-quyen")
        phone.tap("Allow", exact=True, scroll=False)
        if "POST_NOTIFICATIONS: granted=true" not in phone.sh(f"dumpsys package {PKG}"):
            phone.fail("bấm Cho phép rồi mà quyền thông báo chưa bật")
    must("Hôm nay chưa mở hệ thống", "không vào được màn Hôm nay")
    phone.shot("hom-nay-chua-mo")
    phone.tap("Mở ngày 1")
    phone.shot("hom-nay", 3)


@step
def an_sang():
    phone.set_clock(DAY, "06:10")
    phone.tap("Ăn sáng, ")
    phone.shot("an-sang")
    phone.tap("Xôi · ")
    phone.tap("Số kcal nhập thẳng")
    phone.type("250")
    phone.shot("an-sang-da-chon")
    phone.hide_keyboard()
    phone.tap("Check ăn sáng", last=True)
    phone.shot("an-sang-xong", 0.8)
    booked("Ăn sáng")


@step
def nhac_gio():
    """Thoát app, tới giờ ăn trưa phải có thông báo; chạm vào thì mở đúng phần check."""
    phone.sh("input keyevent 3")
    phone.set_clock(DAY, "11:29")
    if not phone.alarms():
        phone.fail("chưa đặt báo thức nhắc giờ")
    shown = ""
    for i in range(110):
        shown = phone.sh("dumpsys notification --noredact")
        if PKG in shown and "Ăn trưa" in shown:
            phone.note(f"có lời nhắc sau {i} giây")
            break
        time.sleep(1)
    else:
        phone.fail("tới giờ ăn trưa mà không có thông báo")
        return
    phone.sh("cmd statusbar expand-notifications")
    phone.shot("loi-nhac", 2.5)
    if phone.find("Ăn trưa", 8) is None:
        phone.fail("không thấy lời nhắc trong bảng thông báo")
        phone.sh("cmd statusbar collapse")
        return
    phone.tap("Ăn trưa", scroll=False)
    must("Check ăn trưa", "chạm lời nhắc không mở phần check ăn trưa", 20)
    phone.shot("mo-tu-loi-nhac")


@step
def an_trua_go_chu():
    """Gõ món bằng bàn phím của máy, không dấu."""
    phone.open_app()
    if phone.find("Gõ món đã ăn", 3) is None:
        today()
        phone.tap("Ăn trưa, ")
    phone.tap("Gõ món đã ăn")
    phone.type("2 chen com, 1 trung chien")
    phone.shot("go-mon")
    phone.tap("Thêm món vừa gõ", scroll=False)
    phone.hide_keyboard()
    phone.tap("Số kcal nhập thẳng")
    phone.type("250")
    phone.hide_keyboard()
    phone.shot("an-trua")
    phone.tap("Check ăn trưa", last=True)
    booked("Ăn trưa")


@step
def hoc_toan():
    eat("Phụ 1", "Check phụ 1", 330, "13:05")
    phone.set_clock(DAY, "13:32")
    today()
    phone.tap("Học chính, ")
    phone.shot("bat-dau-hoc")
    phone.tap("Bắt đầu 13:32")
    phone.shot("dang-hoc", 2)
    must("Bài 1", "không có đề bài")
    # Trả lời bài đầu tiên theo đúng dạng của đề.
    slot = phone.find("Nhập đáp số", 2)
    if slot is not None:
        phone.touch(*phone.center(slot))
        time.sleep(1)
        phone.tap("7", exact=True)
        phone.shot("ban-phim-so")
        phone.tap("Xong", exact=True)
    # Tắt hẳn app giữa buổi: mở lại vẫn còn buổi học.
    phone.stop_app()
    phone.open_app()
    must("Mở buổi đang làm", "tắt app giữa buổi thì mất buổi học", 20)
    phone.shot("mo-lai-giua-buoi", 2)


@step
def nop_bai_toan():
    """Chỉnh giờ máy không ăn gian được phút học. Máy khởi động lại giữa buổi thì buổi học vẫn còn và tính theo giờ đồng hồ."""
    phone.set_clock(DAY, "14:12")
    phone.open_app()
    phone.tap("Mở buổi đang làm")
    must("Nộp được từ", "vặn đồng hồ tới 40 phút mà app cho nộp bài luôn")
    phone.shot("van-dong-ho")
    phone.as_if_rebooted()
    phone.open_app()
    phone.tap("Mở buổi đang làm")
    must("Xong, nộp bài", "đủ 30 phút mà chưa nộp được bài")
    phone.shot("du-gio-hoc")
    phone.tap("Xong, nộp bài", scroll=False)
    if phone.find("Khoan đã", 3) is not None:
        phone.shot("hoi-lai-truoc-khi-nop")
        phone.tap("Đồng ý", exact=True, scroll=False)
    must("Về màn chính", "nộp bài xong không ra kết quả")
    phone.shot("ket-qua-hoc")
    phone.swipe()
    phone.shot("ket-qua-hoc-cuon")
    phone.tap("Về màn chính", scroll=False)
    booked("Học chính")


def pick(p):
    """Chạm ảnh đầu tiên trong trình chọn ảnh của Android."""
    for _ in range(12):
        nodes = p.dump()
        for n in nodes:
            text = n.get("content-desc", "")
            rid = n.get("resource-id", "")
            if text.startswith("Photo taken") or "icon_thumbnail" in rid or rid.endswith("/icon_thumb") or "bai-lam" in p.label(n):
                p.touch(*p.center(n))
                time.sleep(2)
                return
        time.sleep(1)
    raise Missing("trình chọn ảnh không có ảnh nào: " + " | ".join(p.texts())[:400])


@step
def anh_tieng_anh():
    """Tiếng Anh cần ảnh: lấy 1 ảnh trong thư viện rồi chụp thêm 1 ảnh bằng máy ảnh của máy ảo."""
    phone.sh("mkdir -p /sdcard/Pictures")
    phone.adb("push", "he-thong/ci/bai-lam.jpg", "/sdcard/Pictures/bai-lam.jpg")
    phone.sh("am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Pictures/bai-lam.jpg")
    phone.sh("content call --method scan_volume --uri content://media --arg external_primary")
    phone.set_clock(DAY, "14:20")
    today()
    phone.tap("Tiếng Anh, ")
    phone.shot("tieng-anh")
    phone.tap("Chọn ảnh")
    phone.shot("chon-anh", 3)
    pick(phone)
    must("Ảnh đã chọn", "chọn ảnh xong mà không thấy ảnh trong app", 15)
    phone.shot("da-co-anh")
    # App Máy ảnh của máy ảo mà phải hỏi quyền lần đầu thì quên mất đang chụp hộ app khác: cấp quyền trước cho nó.
    for right in ("CAMERA", "RECORD_AUDIO", "READ_EXTERNAL_STORAGE", "WRITE_EXTERNAL_STORAGE", "ACCESS_COARSE_LOCATION", "ACCESS_FINE_LOCATION", "READ_MEDIA_IMAGES", "READ_MEDIA_VIDEO"):
        phone.sh(f"pm grant com.android.camera2 android.permission.{right}")
    phone.tap("Chụp thêm")
    took = take_photo()
    phone.shot("sau-khi-chup")
    if not took or len([n for n in phone.dump() if phone.label(n) == "Ảnh đã chọn"]) < 2:
        phone.fail("chụp xong mà app không nhận được ảnh")
    phone.tap("Check Tiếng Anh")
    booked("Tiếng Anh")


def take_photo():
    """Bấm máy ảnh của Android: cho phép, chụp, nhận ảnh. Trả về đúng khi đã quay lại app."""
    time.sleep(3)
    trail = []
    for _ in range(18):
        nodes = phone.dump()
        if trail and phone.match(nodes, "Check Tiếng Anh") is not None:
            return True
        for wanted in ("done_button", "btn_done", "permission_allow_foreground_only_button", "permission_allow_button", "confirm_button", "shutter_button"):
            target = next((n for n in nodes if n.get("resource-id", "").endswith("/" + wanted)), None)
            if target is not None:
                break
        else:
            asks = [phone.match(nodes, word, True) for word in ("While using the app", "ALLOW", "Allow", "NEXT", "Next", "OK")]
            target, wanted = next((n for n in asks if n is not None), None), "hỏi"
        if target is None:
            trail.append("chờ")
            time.sleep(1)
            continue
        trail.append(wanted)
        phone.shot(f"may-anh-{len(trail)}-{wanted}", 0)
        phone.touch(*phone.center(target))
        time.sleep(2.5)
    seen = [f"{n.get('resource-id', '').split('/')[-1]}={phone.label(n)}" for n in phone.dump() if n.get("resource-id") or phone.label(n)]
    phone.note(f"máy ảnh: đã bấm {', '.join(trail)}; đang có {' | '.join(seen)[:900]}")
    for _ in range(4):
        if phone.in_front():
            break
        phone.back()
    return False


@step
def van_dong():
    phone.set_clock(DAY, "14:40")
    today()
    phone.tap("Vận động, ")
    phone.shot("van-dong")
    phone.tap("Tập theo bài")
    phone.shot("buoi-tap", 2)
    phone.back()
    today()
    phone.tap("Vận động, ")
    phone.tap("Check vận động")
    booked("Vận động")


@step
def an_toi():
    eat("Ăn tối", "Check ăn tối", 640, "18:20")
    eat("Phụ 2", "Check phụ 2", 330, "19:40")


@step
def tong_ket():
    phone.set_clock(DAY, "22:03")
    today()
    phone.shot("truoc-tong-ket")
    phone.tap("Check cuối ngày, ")
    phone.shot("tong-ket")
    if phone.find("Trả lời câu hỏi ở trên", 1.5) is not None:
        phone.fail("đã học và nộp bài mà lúc tổng kết còn hỏi có học không")
        phone.tap("Có học", exact=True)
    phone.tap("Chốt Ngày 1", scroll=False, sure=False)
    phone.shot("chot-ngay-1", 0.1, still=False)
    phone.shot("chot-ngay-2", 1.0, still=False)
    phone.shot("chot-ngay-3", 5.0)
    phone.swipe()
    phone.shot("chot-ngay-4", 0.5)
    phone.tap("Xong", exact=True, scroll=False)
    phone.shot("sau-tong-ket", 2)


@step
def cac_man():
    today()
    for tab in ("Lịch", "Xếp hạng", "Kho"):
        phone.tap(tab, exact=True, scroll=False)
        phone.shot(f"the-{tab}", 2)
        phone.swipe()
        phone.shot(f"the-{tab}-cuon", 0.6)
    today()
    phone.tap("Cài đặt", scroll=False)
    phone.shot("cai-dat")
    for name, inside in (("Lịch theo thứ", "Đổi thời khóa biểu"), ("Luật chơi", "Chạm vào từng mục"), ("Nhật ký", "mới nhất trước")):
        phone.tap(name, exact=True)
        must(inside, f"chạm {name} mà trang không mở")
        phone.shot(f"cd-{name}")
        phone.back()
    must("Cài đặt", "xem xong các trang con thì không về lại Cài đặt")


@step
def o_lenh():
    today()
    phone.tap("Mở ô Lệnh", scroll=False)
    phone.tap("Gõ lệnh", scroll=False, last=True)
    phone.type("trang thai")
    phone.sh("input keyevent 66")
    phone.shot("o-lenh", 2)
    phone.hide_keyboard()
    phone.shot("o-lenh-2")
    today()


@step
def sao_luu():
    """Lưu ra file bằng trình chọn của Android rồi mở lại đúng file đó."""
    phone.tap("Cài đặt", scroll=False)
    phone.tap("Dữ liệu")
    phone.shot("du-lieu")
    phone.tap("Lưu file")
    time.sleep(3)
    phone.shot("noi-luu-file")
    save = phone.find("SAVE", 6, exact=True)
    if save is None:
        save = phone.find("Save", 3, exact=True)
    if save is None:
        phone.fail("trình lưu file không có nút lưu: " + " | ".join(phone.texts())[:300])
        return
    phone.touch(*phone.center(save))
    must("Đã lưu file", "lưu file xong không có thông báo", 12)
    phone.tap("Mở file")
    time.sleep(3)
    phone.shot("chon-file")
    # Android 11 có thêm nút xem trước mang tên file, nên phải tìm đúng dòng tên.
    phone.tap("he-thong-2026-12-22.json", scroll=False)
    must("Khôi phục", "mở file sao lưu nhưng app không đọc được", 12)
    phone.shot("file-vua-mo")
    phone.tap("Khôi phục", exact=True)
    must("Đã khôi phục dữ liệu", "khôi phục không thành", 8)


@step
def thep_chi_tiet():
    """Máy ảo không có chip đồ họa nên app hay tự chuyển sang kiểu nhẹ. Bật lại kiểu chi tiết để xem trên Android thật."""
    if phone.api < 33:
        return
    today()
    phone.tap("Cài đặt", scroll=False)
    kept = phone.switched("Mặt thép chi tiết")
    phone.note("app vẫn đang vẽ kiểu chi tiết, máy ảo theo kịp" if kept else "app đã tự chuyển sang kiểu nhẹ")
    if not kept:
        phone.tap("Mặt thép chi tiết")
        if not phone.switched("Mặt thép chi tiết"):
            phone.fail("bật lại mặt thép chi tiết không được")
    phone.shot("chi-tiet-cai-dat", 5)
    phone.back()
    time.sleep(3)
    today()
    phone.shot("chi-tiet-hom-nay", 5)
    phone.swipe()
    phone.shot("chi-tiet-hom-nay-cuon", 5)
    for tab in ("Lịch", "Xếp hạng", "Kho"):
        phone.tap(tab, exact=True, scroll=False)
        phone.shot(f"chi-tiet-{tab}", 6)
    today()
    phone.tap("Mở ô Lệnh", scroll=False)
    phone.shot("chi-tiet-to-truot", 6)
    phone.back()
    if kept:
        return
    today()
    phone.tap("Cài đặt", scroll=False)
    phone.tap("Mặt thép chi tiết")
    time.sleep(2)
    today()


@step
def xoay_va_chu_to():
    today()
    phone.sh("settings put system accelerometer_rotation 0")
    phone.sh("settings put system user_rotation 1")
    phone.shot("xoay-ngang", 3)
    if not phone.alive():
        phone.fail("xoay máy thì app tắt")
    phone.sh("settings put system user_rotation 0")
    phone.sh("settings put system font_scale 1.3")
    phone.shot("chu-to", 3)
    phone.sh("settings put system font_scale 1.0")
    time.sleep(2)


@step
def ngay_hom_sau():
    phone.set_clock(NEXT, "05:35")
    today()
    must("Mở ngày 2", "sang ngày mới không hiện phím mở ngày 2")
    phone.shot("ngay-2")
    phone.tap("Mở ngày 2")
    phone.shot("ngay-2-da-mo", 2)


@step
def bam_lung_tung():
    """Công cụ monkey của Android bấm bừa vào app: không được sập, không được đơ."""
    phone.open_app()
    many = 1500 if phone.api < 33 else 700
    # App khác sập thì vẫn bấm tiếp; app mình sập hay đơ thì ngoài chỗ này, nhật ký máy cũng cho biết.
    said = phone.sh(
        f"monkey -p {PKG} --pct-syskeys 0 --pct-appswitch 0 --pct-anyevent 0 --pct-flip 0 --ignore-crashes --ignore-timeouts --throttle 90 -s 21 {many}", timeout=420)
    if re.search(rf"(CRASH|NOT RESPONDING): {re.escape(PKG)}", said):
        phone.fail("bấm bừa làm app hỏng: " + said[-600:].replace("\n", " / "))
    if f"Events injected: {many}" not in said:
        phone.fail("chưa bấm đủ số lần: " + said[-400:].replace("\n", " / "))
    phone.open_app()
    phone.shot("sau-khi-bam-lung-tung", 2)


def play(fn):
    """Chạy một bước. Trả về sai khi máy ảo tắt giữa chừng, để bật lại rồi chơi lại bước đó."""
    try:
        fn()
    except Dead:
        return False
    except Missing as e:
        phone.fail(f"{fn.__name__}: {e}")
        phone.shot(f"loi-{fn.__name__}", 0)
    except Exception:  # noqa: BLE001 - lỗi của kịch bản cũng phải báo rồi chạy tiếp bước sau
        phone.fail(f"{fn.__name__}: {traceback.format_exc()[-600:]}")
    if not phone.alive():
        phone.fail(f"app đã tắt sau bước {fn.__name__}")
    phone.rhythm()
    phone.read_log(fn.__name__)
    return True


def main():
    phone.prepare()
    phone.install()
    phone.adb("logcat", "-b", "all", "-c")
    for fn in STEPS:
        phone.keep()
        while True:
            phone.note(f"== {fn.__name__}: {fn.__doc__ or ''} ({phone.burden()})")
            before = len(phone.problems)
            try:
                if play(fn):
                    break
            except Dead:
                pass
            # Máy ảo tắt thì những gì báo hỏng ngay trước đó không đáng tin: bỏ đi, bật lại máy và chơi lại bước này.
            del phone.problems[before:]
            phone.revive()
        if fn is lan_dau and phone.problems:
            phone.note("không qua được phần thiết lập, chơi tiếp cũng vô ích")
            break
    print(f"xong, {len(phone.problems)} lỗi, máy ảo tự tắt {phone.deaths} lần")
    return 1 if phone.problems else 0


sys.exit(main())
