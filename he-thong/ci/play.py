"""Chơi thử trên máy ảo với bản APK đã đóng gói, chụp lại từng màn.

Mở dữ liệu của bản 3.0.0, rồi chơi mới trọn một ngày (Thứ 3, 22/12/2026, không có buổi tập), mở camera, kết bạn, thử khóa AI, sao lưu,
sang Thứ 4 có buổi Chân, bấm bừa, reset.
Dùng: play.py <mức API> <thư mục ảnh> <file APK>. Mã thoát 0 khi mọi bước đều chạy đúng.
"""
import base64
import datetime
import json
import re
import sys
import time
import traceback
import zlib

from phone import PKG, Dead, Missing, Phone

DAY = "2026-12-22"
NEXT = "2026-12-23"
OLD_DAY = "2026-12-11"
OLD_FILE = "he-thong/core/src/test/resources/ban-3-dang-hoc.json"
phone = Phone(int(sys.argv[1]), sys.argv[2], sys.argv[3])
# Thư viện đo dáng người cần Android 9. Máy cũ hơn thì không mời dùng camera, việc tập ghi tay như cũ.
CAMERA = phone.api >= 28
STEPS = []


def step(fn):
    STEPS.append(fn)
    return fn


def must(text, why, seconds=10):
    if not phone.has(text, seconds):
        phone.fail(f"{why}: không thấy \"{text}\". Đang có: {' | '.join(phone.texts())[:500]}")


def below(text, why):
    """Như [must], nhưng chữ có thể nằm khuất phía dưới nên phải cuộn tới."""
    if phone.scroll_to(text) is None:
        must(text, why, 0)


def home():
    """Về màn chính từ bất cứ đâu."""
    phone.open_app()
    # Bàn phím che thanh dưới nhưng máy đọc vẫn thấy thanh đó, bấm vào là bấm nhầm phím chữ.
    phone.hide_keyboard()
    for _ in range(6):
        nodes = phone.dump()
        # Đang mở khung thì máy đọc không thấy thanh dưới, nên thấy nút này là không còn khung nào.
        if phone.match(nodes, "Màn chính", exact=True) is not None:
            phone.tap("Màn chính", exact=True, scroll=False, sure=False)
            phone.quiet()
            return
        phone.back()
    raise Missing("không về được màn chính")


def tab(name):
    """Mở một màn trên thanh dưới."""
    home()
    phone.tap(name, exact=True, last=True, scroll=False)


def settings():
    home()
    phone.tap("Hồ sơ", exact=True, scroll=False)
    phone.tap("Cài đặt", exact=True, scroll=False)


def quest(mission):
    tab("Nhiệm vụ")
    phone.tap(f"{mission}, ")


def booked(mission, state="đã xong"):
    if phone.scroll_to(f"{mission}, {state}") is None:
        phone.fail(f"{mission.lower()} không chuyển sang \"{state}\"")


def menu(*picks, find=None):
    """Mở Menu, gõ tìm nếu cần, bấm cộng từng món đủ số lượng rồi xác nhận một lần."""
    phone.tap("Menu", exact=True)
    must("Tìm món", "bấm Menu mà danh sách món không mở")
    if find:
        phone.tap("Tìm món", exact=True)
        phone.type(find)
        phone.hide_keyboard()
    for food, times in picks:
        for _ in range(times):
            phone.tap(f"Thêm {food}", exact=True)
    phone.shot(f"menu-{len(picks)}-mon", 0.5)
    phone.tap("Xác nhận ", scroll=False)
    must("Món đã chọn", "xác nhận xong không về lại khung bữa ăn")


def eat(mission, clock, *picks, find=None):
    phone.set_clock(DAY, clock)
    quest(mission)
    menu(*picks, find=find)
    phone.tap("Ghi nhận", exact=True, last=True)
    time.sleep(1)
    booked(mission)


def friend_code(ident, name, xp, today, streak, day, face, age, job):
    """Dòng cuối trong tin nhắn gửi ID, viết lại theo đúng cách của app (FriendCode.of)."""
    days = (datetime.date.fromisoformat(day) - datetime.date(1970, 1, 1)).days
    body = f"{ident}|{xp}|{today}|{streak}|{days}|{face}|{age}|{name}\n{job}".encode()
    return "HT2-" + base64.urlsafe_b64encode(body + (zlib.crc32(body) & 0xFFFFFF).to_bytes(3, "big")).decode().rstrip("=")


# ---------------------------------------------------------------------------


@step
def du_lieu_cu():
    """Máy đang có dữ liệu của bản 3.0.0: mở bằng bản mới phải còn nguyên, rồi mở rương, hoãn việc, làm hình phạt, mặc áo và xem hiệu ứng."""
    phone.sh(f"pm clear {PKG}")
    phone.set_clock(OLD_DAY, "09:20")
    phone.open_app()
    must("Bắt đầu chơi", "màn chào không hiện", 30)
    phone.shot("chao", 3)
    with open(OLD_FILE, encoding="utf-8") as f:
        old = json.load(f)
    # Thêm 1 Thẻ miễn phạt để thử được cả thẻ này.
    old["items"]["MIEN_PHAT"] = 1
    phone.put_state(json.dumps(old, ensure_ascii=False).encode())
    phone.open_app()
    must("Mở buổi đang làm", "dữ liệu bản 3.0.0 mất buổi học đang làm", 30)
    must("Ngày 14. ", "dữ liệu bản 3.0.0 mở ra sai ngày")
    phone.shot("ban-3-man-chinh", 2)
    tab("Túi")
    phone.shot("ban-3-tui", 2)

    phone.tap("Rương thưởng lên cấp")
    phone.shot("ruong-thuong")
    phone.tap("Nhận", exact=True)
    must("Còn 4 lượt chọn", "nhận thưởng mà rương không vơi")
    phone.tap("Đóng", exact=True, scroll=False)
    must("Thẻ hoãn, 3 cái", "nhận Thẻ hoãn mà túi không có thêm")

    phone.tap("Thẻ hoãn, ")
    must("Công dụng", "bấm vật phẩm không hiện công dụng")
    phone.shot("the-hoan")
    phone.tap("Dùng", exact=True)
    phone.tap("Vận động", exact=True, last=True)
    phone.tap("Lý do, ví dụ")
    phone.type("hop nhom")
    phone.hide_keyboard()
    phone.tap("Dùng 1 Thẻ hoãn")
    tab("Nhiệm vụ")
    booked("Vận động", "đã hoãn")

    tab("Nhiệm vụ")
    phone.shot("nhiem-vu-co-phat", 2)
    phone.tap("Phạt ")
    must("Vùng trừng phạt", "bấm phím Phạt mà khung không có Vùng trừng phạt")
    phone.shot("hinh-phat", 2)
    phone.tap("15 cái squat")
    if CAMERA:
        must("Đếm bằng camera", "hình phạt squat không mời đếm bằng camera")
        phone.shot("lam-hinh-phat")
        if phone.find("Đã làm đủ", 0) is not None:
            phone.fail("máy đếm được bằng camera mà hình phạt squat vẫn xác nhận tay")
        phone.tap("Dùng Thẻ miễn phạt")
        phone.tap("Đồng ý", exact=True)
    else:
        phone.tap("Hiệp 1: ")
        phone.shot("lam-hinh-phat")
        phone.tap("Đã làm đủ")
    must("Vùng trừng phạt", "xong hình phạt không về lại khung Phạt")
    # Chỉ dòng trong khung mới có chữ "Hạn", lời báo "Đã xóa hình phạt" thì không.
    if phone.find("15 cái squat, Hạn", 1) is not None:
        phone.fail("xong rồi mà hình phạt vẫn còn trong khung Phạt")

    tab("Túi")
    phone.tap("Áo vải thô")
    phone.shot("trang-bi")
    phone.tap("Mặc", exact=True)
    must("Ô trang bị, đang mặc Áo vải thô", "không mặc được áo")
    phone.shot("da-mac-ao", 2)
    phone.tap("Hiệu ứng", exact=True, scroll=False)
    must("Hiệu ứng xấu", "bấm nút Hiệu ứng mà khung không mở")
    phone.shot("hieu-ung")
    phone.tap("Đóng", exact=True, scroll=False)


@step
def lan_dau():
    phone.sh(f"pm clear {PKG}")
    phone.set_clock(DAY, "05:40")
    phone.open_app()
    phone.tap("Bắt đầu chơi", seconds=30)
    phone.tap("Ví dụ 45,5")
    phone.type("45.5")
    phone.hide_keyboard()
    phone.shot("bat-dau-choi")
    phone.tap("Bắt đầu Thứ 3")
    if phone.api >= 33:
        phone.tap("Allow", exact=True, scroll=False)
        if "POST_NOTIFICATIONS: granted=true" not in phone.sh(f"dumpsys package {PKG}"):
            phone.fail("bấm Cho phép rồi mà quyền thông báo chưa bật")
    must("Hôm nay chưa mở hệ thống", "không vào được màn chính")
    phone.shot("chua-mo-ngay")
    phone.tap("Mở ngày 1", exact=True)
    phone.shot("man-chinh", 3)


@step
def an_sang():
    phone.set_clock(DAY, "06:10")
    tab("Nhiệm vụ")
    phone.shot("nhiem-vu", 2)
    phone.tap("Ăn sáng, ")
    must("Món đã chọn", "chạm Ăn sáng mà khung ghi bữa không mở")
    phone.shot("an-sang")
    for other in ("Ăn trưa", "Phụ 1", "Số kcal nhập thẳng"):
        if phone.find(other, 0) is not None:
            phone.fail(f"khung ăn sáng vẫn còn \"{other}\"")
    menu(("1 chén cơm", 1), ("1 ổ bánh mì không", 1), ("1 trứng gà", 2))
    phone.shot("an-sang-da-chon")
    phone.tap("Ghi nhận", exact=True, last=True)
    phone.shot("an-sang-xong", 0.8)
    booked("Ăn sáng")


@step
def nhac_gio():
    """Thoát app, tới giờ ăn trưa phải có thông báo; chạm vào thì mở đúng khung ghi bữa."""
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
    must("Món đã chọn", "chạm lời nhắc không mở khung ghi bữa trưa", 20)


@step
def an_trua():
    """Khung này mở từ lời nhắc. Tìm món trong Menu bằng bàn phím của máy, không dấu."""
    phone.open_app()
    if phone.find("Món đã chọn", 3) is None:
        quest("Ăn trưa")
    for gone in ("Gõ món đã ăn", "Phở, bún"):
        if phone.find(gone, 0) is not None:
            phone.fail(f"khung bữa ăn vẫn còn \"{gone}\"")
    menu(("1 chén cơm", 3))
    menu(("1 trứng chiên", 2), find="trung chien")
    must("3 chén · 600 calo", "thêm 2 lần từ Menu mà mất 3 chén cơm")
    phone.shot("an-trua")
    phone.tap("Ghi nhận", exact=True, last=True)
    booked("Ăn trưa")


@step
def hoc_toan():
    eat("Phụ 1", "13:05", ("1 quả chuối", 3))
    phone.set_clock(DAY, "13:32")
    quest("Học chính")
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
    phone.as_if_rebooted()
    phone.open_app()
    phone.tap("Mở buổi đang làm")
    must("Xong, nộp bài", "đủ 30 phút mà chưa nộp được bài")
    phone.tap("Xong, nộp bài", scroll=False)
    if phone.find("Khoan đã", 3) is not None:
        phone.tap("Đồng ý", exact=True, scroll=False)
    must("Về nhiệm vụ", "nộp bài xong không ra kết quả")
    phone.shot("ket-qua-hoc")
    phone.tap("Về nhiệm vụ", scroll=False)
    booked("Học chính")


def pick():
    """Chạm ảnh đầu tiên trong trình chọn ảnh của Android."""
    tries = 0
    for _ in range(12):
        for n in phone.dump():
            rid = n.get("resource-id", "")
            if n.get("content-desc", "").startswith("Photo taken") or "icon_thumbnail" in rid or rid.endswith("/icon_thumb") or "bai-lam" in phone.label(n):
                (phone.press if tries else phone.touch)(*phone.center(n))
                time.sleep(2)
                tries += 1
                if tries == 3 or phone.in_front():
                    return
                break
        time.sleep(1)
    raise Missing("trình chọn ảnh không có ảnh nào: " + " | ".join(phone.texts())[:400])


@step
def anh_tieng_anh():
    """Tiếng Anh cần ảnh: lấy 1 ảnh trong thư viện rồi chụp thêm 1 ảnh bằng máy ảnh của máy ảo."""
    phone.sh("mkdir -p /sdcard/Pictures")
    phone.adb("push", "he-thong/ci/bai-lam.jpg", "/sdcard/Pictures/bai-lam.jpg")
    phone.sh("am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Pictures/bai-lam.jpg")
    phone.sh("content call --method scan_volume --uri content://media --arg external_primary")
    phone.set_clock(DAY, "14:20")
    quest("Tiếng Anh")
    phone.tap("Chọn ảnh")
    phone.shot("chon-anh", 3)
    pick()
    must("Ảnh đã chọn", "chọn ảnh xong mà không thấy ảnh trong app", 15)
    # App Máy ảnh của máy ảo mà phải hỏi quyền lần đầu thì quên mất đang chụp hộ app khác: cấp quyền trước cho nó.
    for right in ("CAMERA", "RECORD_AUDIO", "READ_EXTERNAL_STORAGE", "WRITE_EXTERNAL_STORAGE", "ACCESS_COARSE_LOCATION", "ACCESS_FINE_LOCATION", "READ_MEDIA_IMAGES", "READ_MEDIA_VIDEO"):
        phone.sh(f"pm grant com.android.camera2 android.permission.{right}")
    phone.tap("Chụp thêm")
    took = take_photo()
    phone.shot("sau-khi-chup")
    if not took or len([n for n in phone.dump() if phone.label(n) == "Ảnh đã chọn"]) < 2:
        phone.fail("chụp xong mà app không nhận được ảnh")
    phone.tap("Ghi nhận", exact=True)
    booked("Tiếng Anh")


def take_photo():
    """App hỏi quyền camera, rồi máy ảnh của Android mở: cho phép, chụp, nhận ảnh. Trả về đúng khi đã quay lại app."""
    time.sleep(3)
    trail = []
    for _ in range(18):
        nodes = phone.dump()
        # Vừa cho phép xong thì app còn hiện một nhịp trước khi máy ảnh mở, nên phải bấm chụp rồi mới tính.
        if "shutter_button" in trail and phone.match(nodes, "Ghi nhận", True) is not None:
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
        phone.touch(*phone.center(target))
        time.sleep(2.5)
    seen = [f"{n.get('resource-id', '').split('/')[-1]}={phone.label(n)}" for n in phone.dump() if n.get("resource-id") or phone.label(n)]
    phone.note(f"máy ảnh: đã bấm {', '.join(trail)}; đang có {' | '.join(seen)[:900]}")
    for _ in range(4):
        if phone.in_front():
            break
        phone.back()
    return False


def answer(yes):
    """Trả lời bảng hỏi quyền của Android."""
    wanted = ("permission_allow_foreground_only_button", "permission_allow_button") if yes else ("permission_deny_button",)
    for _ in range(12):
        target = next((n for n in phone.dump() if n.get("resource-id", "").split("/")[-1] in wanted), None)
        if target is not None:
            phone.touch(*phone.center(target))
            time.sleep(2)
            return
        time.sleep(1)
    raise Missing("Android không hỏi quyền camera: " + " | ".join(phone.texts())[:400])


def lens_on():
    """Camera của máy có đang mở không, hỏi thẳng Android."""
    return "is open. Client" in phone.sh("dumpsys media.camera")


def lens_off(why):
    for _ in range(12):
        if not lens_on():
            return
        time.sleep(1)
    phone.fail(f"{why} mà camera của máy vẫn mở")


@step
def dem_bang_camera():
    """Từ chối quyền camera thì báo rõ, cấp lại thì có hình và phần đo dáng người chạy được. Ra khỏi màn là camera phải tắt."""
    phone.set_clock(DAY, "14:32")
    if not CAMERA:
        quest("Vận động")
        must("Ghi việc đã làm", "khung Vận động không mở")
        if phone.has("bằng camera"):
            phone.fail("Android dưới 9 mà vẫn hiện phím đếm bằng camera")
        phone.shot("van-dong-khong-camera")
        phone.back()
        return
    phone.sh(f"pm revoke {PKG} android.permission.CAMERA")
    quest("Vận động")
    must("Hoặc ghi việc đã làm", "ngày trống mà khung Vận động không ghi tay được")
    phone.shot("van-dong-ngay-trong")
    phone.tap("Tập 1 bài bằng camera")
    must("Đếm bằng camera", "bấm tập bằng camera mà khung hướng dẫn không mở")
    below("Thế nào là 1 cái", "khung hướng dẫn hít đất không có hình một cái")
    phone.shot("huong-dan-hit-dat", 2)
    phone.tap("Bụng", exact=True)
    phone.tap("Plank", exact=True)
    must("2 hiệp × 20 giây", "chọn Plank mà mức tập không đổi")
    phone.shot("huong-dan-plank", 2)
    phone.tap("Bắt đầu", exact=True, scroll=False)
    answer(False)
    must("Chưa có quyền camera", "từ chối quyền mà app không báo")
    phone.shot("tu-choi-camera")
    phone.tap("Cấp quyền camera", exact=True, scroll=False)
    answer(True)
    # Có hình nghĩa là phần đo dáng người đã chạy xong ít nhất một lượt.
    must("Hình từ camera", "cấp quyền rồi mà camera không lên hình", 45)
    if not lens_on():
        phone.fail("đang có hình mà Android báo camera đóng, cách hỏi camera không còn đúng")
    must("Vào khung hình", "không có ai trước camera mà app không nhắc", 15)
    phone.tap("Số đo", exact=True, scroll=False, sure=False)
    phone.shot("man-camera", 4)
    phone.adb("emu", "rotate")
    phone.shot("man-camera-ngang", 6)
    picture = phone.find("Hình từ camera", 20)
    if picture is None:
        phone.fail("xoay máy thì mất hình camera")
    else:
        left, top, right, bottom = phone.box(picture)
        phone.note(f"xoay máy: khung hình {right - left} x {bottom - top}")
        w, h = (int(v) for v in re.search(r"app=(\d+)x(\d+)", phone.sh("dumpsys window displays")).groups())
        if w < h:
            phone.note("máy ảo không xoay được bằng cảm biến")
    for _ in range(3):
        phone.adb("emu", "rotate")
        time.sleep(1)
    # Thoát ra ngoài giữa chừng: camera tắt, mở lại app thì hình về.
    phone.sh("input keyevent 3")
    lens_off("thoát app")
    phone.open_app()
    must("Hình từ camera", "mở lại app mà camera không lên hình", 45)
    phone.shot("man-camera-mo-lai", 2)
    phone.tap("Đóng camera", exact=True, scroll=False, sure=False)
    must("Đếm bằng camera", "đóng camera mà không về lại khung hướng dẫn")
    lens_off("đóng màn tập")


@step
def van_dong():
    """Ngày trống: đi bộ 15 phút, ghi tay là đạt."""
    phone.set_clock(DAY, "14:40")
    quest("Vận động")
    phone.tap("Ghi nhận", exact=True)
    booked("Vận động")


@step
def an_toi():
    eat("Ăn tối", "18:20", ("1 chén cơm", 2), ("1 trứng gà", 2))
    eat("Phụ 2", "19:40", ("1 hộp sữa tươi 180 ml", 2), find="sua tuoi")


@step
def tong_ket():
    phone.set_clock(DAY, "22:03")
    quest("Tổng kết cuối ngày")
    phone.shot("tong-ket")
    if phone.find("Trả lời câu hỏi ở trên", 1.5) is not None:
        phone.fail("đã học và nộp bài mà lúc tổng kết còn hỏi có học không")
        phone.tap("Có học", exact=True)
    phone.tap("Chốt Ngày 1", scroll=False, sure=False)
    phone.shot("chot-ngay-1", 0.1, still=False)
    phone.shot("chot-ngay-2", 1.0, still=False)
    phone.shot("chot-ngay-3", 5.0)
    phone.tap("Xong", exact=True, scroll=False)
    must("Ngày 1. ", "chốt ngày xong không về màn chính")
    phone.shot("sau-tong-ket", 2)


@step
def cac_man():
    home()
    # Màn chính không cuộn: kéo lên hay kéo xuống thì mọi thứ vẫn đứng nguyên chỗ.
    def spots():
        return [phone.box(n) for n in phone.dump() if phone.label(n).startswith(("Ngày 1. ", "Cấp bậc "))]
    still = spots()
    for up in (True, False):
        phone.swipe(up)
        if len(still) != 2 or spots() != still:
            phone.fail(f"màn chính vẫn cuộn được: {still} rồi {spots()}")
            break
    tab("Nhiệm vụ")
    phone.tap("Phạt")
    must("Không có hình phạt nào", "ngày hoàn hảo mà khung Phạt không trống")
    phone.shot("khung-phat")
    home()
    for name in ("Kết bạn", "Xếp hạng", "Túi"):
        phone.tap(name, exact=True, last=True, scroll=False)
        phone.shot(name, 2)
        phone.swipe()
        phone.shot(f"{name}-cuon", 0.6)
    home()
    phone.tap("Hồ sơ", exact=True, scroll=False)
    must("Chép ID", "bấm nút hồ sơ mà khung không mở")
    phone.shot("ho-so")
    phone.tap("Sửa hồ sơ", exact=True)
    phone.tap("Ninja", exact=True)
    for name, words in (("Tuổi", "20"), ("Nghề nghiệp", "Tho moc")):
        phone.tap(name, exact=True, last=True)
        phone.type(words)
        phone.hide_keyboard()
    phone.shot("sua-ho-so")
    phone.tap("Tải ảnh lên", exact=True)
    pick()
    must("Dùng ảnh này", "chọn ảnh xong mà không mở trang cắt ảnh", 15)
    phone.tap("Phóng to ảnh", exact=True, scroll=False)
    phone.shot("cat-anh")
    phone.tap("Dùng ảnh này", exact=True, scroll=False)
    must("Đổi ảnh khác", "cắt ảnh xong không về lại trang sửa hồ sơ")
    phone.shot("anh-dai-dien")
    phone.keep()
    if b'"playerPhoto":"' not in phone.saved:
        phone.fail("ảnh đại diện chưa được lưu vào dữ liệu")
    phone.tap("Xong", exact=True, scroll=False)
    must("20 tuổi · Tho moc", "sửa hồ sơ xong mà hồ sơ không đổi")
    phone.shot("ho-so-moi")
    settings()
    phone.shot("cai-dat")
    for name, inside in (("Sức khỏe", "Báo ốm hôm nay"), ("Lịch", "chơi từ"), ("Lịch theo thứ", "Đổi thời khóa biểu"), ("Luật chơi", "Chạm vào từng mục"), ("Nhật ký", "mới nhất trước")):
        phone.tap(name, exact=True)
        must(inside, f"chạm {name} mà trang không mở")
        phone.shot(f"cd-{name}")
        phone.back()
    # Gạt công tắc đi rồi gạt lại.
    for _ in range(2):
        before = phone.switched("Rung khi bấm phím")
        phone.tap("Rung khi bấm phím", exact=True)
        time.sleep(1)
        if phone.switched("Rung khi bấm phím") == before:
            phone.fail("gạt công tắc mà không đổi")


@step
def ket_ban():
    """Người chơi ảo không tìm được; dán tin nhắn của bạn thì họ phải vào bảng xếp hạng, chạm vào ai thì hiện hồ sơ người đó."""
    tab("Kết bạn")
    phone.tap("Tìm tên hoặc ID", exact=True)
    phone.type("kevin")
    phone.hide_keyboard()
    must("Không thấy ai có tên hoặc ID này", "tìm tên người chơi ảo mà vẫn ra")
    phone.shot("tim-ten")
    phone.tap("Xóa chữ đang tìm", exact=True, scroll=False)
    phone.tap("Tìm tên hoặc ID", exact=True)
    phone.type(friend_code("AB23CD45", "Minh", 5400, 120, 4, DAY, "HIEP_SI", 19, "Sinh vien"))
    phone.hide_keyboard()
    phone.shot("dan-tin-nhan")
    phone.tap("Kết bạn với Minh", exact=True)
    must("Minh, cấp", "dán tin nhắn rồi kết bạn mà không có trong danh sách bạn bè")
    phone.shot("ban-be")
    tab("Xếp hạng")
    if phone.scroll_to("Minh, 5400 XP") is None:
        phone.fail("kết bạn xong mà bạn không vào bảng xếp hạng")
    phone.shot("ban-trong-bang", 2)
    phone.tap("Minh, 5400 XP")
    must("19 tuổi · Sinh vien", "chạm vào bạn trên bảng mà không hiện hồ sơ")
    phone.shot("ho-so-ban")
    # Hồ sơ mở từ bảng: của mình thì không kèm phím Cài đặt, của người chơi ảo thì không có ID và không có nút kết bạn.
    for name, shows, hidden in ((", Bạn, ", "Chép ID", ("Cài đặt",)), ("Ethan Walker, ", "Cấp bậc", ("Chép ID", "Kết bạn", "Cài đặt"))):
        tab("Xếp hạng")
        phone.tap(name)
        must(shows, f"chạm \"{name}\" trên bảng mà không hiện hồ sơ")
        phone.shot("ho-so-tu-bang" if "Bạn" in name else "ho-so-nguoi-choi-ao")
        for word in hidden:
            if phone.find(word, 0, exact=True) is not None:
                phone.fail(f"hồ sơ mở từ bảng ({name.strip(', ')}) vẫn còn \"{word}\"")


@step
def khoa_ai():
    """Khóa AI không có thật: app phải hỏi được máy chủ của Claude, báo khóa sai, rồi xóa được khóa."""
    settings()
    phone.tap("Khóa Claude", exact=True)
    phone.type("sk-ant-khong-co-that-0000")
    phone.hide_keyboard()
    phone.shot("nhap-khoa")
    phone.tap("Lưu khóa", exact=True, sure=False)
    if phone.find("Khóa không đúng", 45) is None:
        phone.shot("khoa-lan-1", 0)
        phone.tap("Kiểm tra khóa", exact=True, sure=False)
        must("Khóa không đúng", "hỏi máy chủ của Claude không ra kết quả", 45)
    phone.shot("khoa-sai", 0)
    phone.tap("Xóa khóa", exact=True)
    phone.tap("Đồng ý", exact=True)
    must("Lưu khóa", "xóa khóa không được")


@step
def sao_luu():
    """Lưu ra file bằng trình chọn của Android rồi mở lại đúng file đó."""
    settings()
    phone.tap("Dữ liệu", exact=True)
    phone.shot("du-lieu")
    phone.tap("Lưu file")
    time.sleep(3)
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
    # Android 11 có thêm nút xem trước mang tên file, nên phải tìm đúng dòng tên.
    phone.tap(f"he-thong-{DAY}.json", scroll=False)
    must("Khôi phục", "mở file sao lưu nhưng app không đọc được", 12)
    phone.tap("Khôi phục", exact=True)
    # Dòng báo chỉ hiện chưa tới 3 giây, máy ảo đọc không kịp. Khôi phục xong thì app tự về màn chính.
    must("Ngày hoàn hảo", "khôi phục không thành", 12)


@step
def xoay_va_chu_to():
    home()
    phone.sh("settings put system accelerometer_rotation 0")
    phone.sh("settings put system user_rotation 1")
    phone.shot("xoay-ngang", 3)
    # Xoay ngang thì thanh điều hướng nằm bên phải, "app=" là phần màn hình ngoài thanh đó.
    key, room = phone.find("Hồ sơ", 6, exact=True), re.search(r"app=(\d+)x", phone.sh("dumpsys window displays"))
    if key is not None and room and phone.box(key)[2] > int(room[1]):
        phone.fail("xoay ngang thì phím hồ sơ bị thanh điều hướng che")
    phone.tap("Hồ sơ", exact=True, scroll=False)
    phone.shot("xoay-ngang-ho-so", 1)
    phone.back()
    if not phone.alive():
        phone.fail("xoay máy thì app tắt")
    phone.sh("settings put system user_rotation 0")
    phone.sh("settings put system font_scale 1.3")
    phone.shot("chu-to", 3)
    tab("Túi")
    phone.shot("chu-to-tui", 2)
    phone.sh("settings put system font_scale 1.0")
    time.sleep(2)


@step
def ngay_hom_sau():
    phone.set_clock(NEXT, "05:35")
    home()
    must("Mở ngày 2", "sang ngày mới không hiện phím mở ngày 2")
    phone.tap("Mở ngày 2", exact=True)
    phone.shot("ngay-2", 2)


@step
def buoi_tap():
    """Thứ 4 của tuần 1 có buổi Chân: camera đếm đủ mới đạt nên không ghi tay được. Đau thì dời buổi, không tính lỗi, khỏe lại thì tập tiếp."""
    phone.set_clock(NEXT, "10:05")
    quest("Vận động")
    if not CAMERA:
        must("Ghi việc đã làm", "Android dưới 9 mà không ghi tay được")
        phone.shot("buoi-tap-ghi-tay")
        return
    must("Hôm nay có buổi Chân", "Thứ 4 tuần 1 mà khung Vận động không có buổi Chân")
    below("Squat, 2 hiệp × 10 cái", "buổi Chân thiếu bài Squat")
    below("Lunge, 2 hiệp × 6 cái mỗi chân", "buổi Chân thiếu bài Lunge")
    if phone.find("Ghi nhận", 0, exact=True) is not None:
        phone.fail("ngày có buổi tập mà vẫn ghi tay được")
    phone.shot("buoi-chan")
    phone.tap("Bắt đầu: Squat")
    below("Đủ 2 bài của buổi", "khung hướng dẫn không nói rõ cả buổi có mấy bài")
    phone.shot("huong-dan-squat", 2)
    quest("Vận động")
    phone.tap("Không khỏe", exact=True)
    phone.shot("suc-khoe")
    phone.tap("Dừng việc thể lực", exact=True)
    booked("Vận động", "bỏ qua")
    phone.shot("doi-buoi")
    quest("Vận động")
    must("Hôm nay nghỉ tập", "báo đau mà khung Vận động không nói buổi tập được dời")
    phone.tap("Sức khỏe", exact=True)
    phone.tap("Đã khỏe lại", exact=True)
    quest("Vận động")
    below("Bắt đầu: Squat", "khỏe lại mà không tập tiếp được")


@step
def bam_lung_tung():
    """Công cụ monkey của Android bấm bừa vào app: không được sập, không được đơ."""
    phone.open_app()
    many = 1500
    # App khác sập thì vẫn bấm tiếp; app mình sập hay đơ thì ngoài chỗ này, nhật ký máy cũng cho biết.
    said = phone.sh(
        f"monkey -p {PKG} --pct-syskeys 0 --pct-appswitch 0 --pct-anyevent 0 --pct-flip 0 --ignore-crashes --ignore-timeouts --throttle 90 -s 21 {many}", timeout=420)
    if re.search(rf"(CRASH|NOT RESPONDING): {re.escape(PKG)}", said):
        phone.fail("bấm bừa làm app hỏng: " + said[-600:].replace("\n", " / "))
    if f"Events injected: {many}" not in said:
        phone.fail("chưa bấm đủ số lần: " + said[-400:].replace("\n", " / "))
    phone.open_app()
    phone.shot("sau-khi-bam-lung-tung", 2)


@step
def choi_lai():
    """Nút reset hỏi lại một lần rồi đưa về Ngày 1."""
    settings()
    # Tiêu đề và phím cùng chữ "Reset": thấy tờ giấy kế dưới thì phím đã lộ ra, lấy cái nằm dưới.
    phone.scroll_to("Về app", exact=True)
    phone.tap("Reset", exact=True, last=True)
    phone.shot("hoi-truoc-khi-reset")
    phone.tap("Đồng ý", exact=True, last=True)
    must("Mở ngày 1", "reset xong không về Ngày 1", 15)
    phone.shot("sau-reset", 2)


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
        before = len(phone.problems)
        while True:
            phone.note(f"== {fn.__name__}: {fn.__doc__ or ''} ({phone.burden()})")
            try:
                if play(fn):
                    break
            except Dead:
                pass
            # Máy ảo tắt thì những gì báo hỏng ngay trước đó không đáng tin: bỏ đi, bật lại máy và chơi lại bước này.
            del phone.problems[before:]
            phone.revive()
        if fn is lan_dau and len(phone.problems) > before:
            phone.note("không qua được phần thiết lập, chơi tiếp cũng vô ích")
            break
    print(f"xong, {len(phone.problems)} lỗi, máy ảo tự tắt {phone.deaths} lần")
    return 1 if phone.problems else 0


sys.exit(main())
