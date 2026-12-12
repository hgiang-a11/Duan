# TaskFlow — App quản lý công việc cho Android

App to-do list dạng bảng 3 cột **kéo thả**, giao diện nền đen, viết bằng **Kotlin + Jetpack Compose**
(mã chạy thẳng trên máy, không qua lớp trung gian nào nên rất mượt, không giật).

---

## Tải file APK về cài

Sau khi mã nguồn được đẩy lên GitHub, máy chủ của GitHub sẽ tự động dựng file APK.

**Cách 1 — tải từ mục Releases (dễ nhất):**
mở trang repo trên GitHub → mục **Releases** → bản `taskflow-latest` → tải **`TaskFlow-release.apk`**.

**Cách 2 — tải từ tab Actions:**
tab **Actions** → chọn lần chạy **Build TaskFlow APK** mới nhất → kéo xuống mục **Artifacts** →
tải gói `TaskFlow-apk`, giải nén ra sẽ thấy file APK.

**Cài lên điện thoại:** mở file APK vừa tải → Android sẽ hỏi quyền → vào
*Cài đặt → Ứng dụng → Quyền đặc biệt → Cài ứng dụng không rõ nguồn gốc* → bật cho trình duyệt
hoặc app quản lý file đang dùng → quay lại và bấm Cài đặt.

### Cài bản mới lên máy đã có bản cũ

Bản 1.0 được ký (đóng dấu chữ ký số) bằng một khoá tạm đã bị mất, nên từ bản 1.1.0 app dùng
**tên gói mới** (`com.dgnl.taskflow.app`): cài vào sẽ thành **một app TaskFlow riêng**, bản 1.0 và
dữ liệu cũ vẫn còn nguyên.

Chưa đặt khoá ký riêng thì mỗi bản build trên GitHub lại ký bằng một khoá tạm khác, nên khi cài
bản mới (ví dụ 1.2.0 lên 1.1.0) Android sẽ báo **xung đột gói / không cài được**: cần **gỡ bản cũ**
rồi mới cài bản mới (dữ liệu trong bản cũ sẽ mất, nên ghi lại các việc quan trọng trước khi gỡ).

Muốn các bản sau **cài đè lên được mà không mất dữ liệu**, cần đặt một khoá ký riêng một lần —
xem mục [Khoá ký APK](#khoá-ký-apk) bên dưới.

---

## Tính năng mới ở bản 1.2.0

### Lịch tuần gọn trong một khung
Lịch không còn chiếm cả màn hình mà nằm trong **một khung có viền**, giống trang thời khoá biểu
của trường:
- Trên cùng là tiêu đề **LỊCH DẠNG TUẦN** và ô chọn tuần
  **"Tuần 50 [từ ngày 07/12/2026 đến ngày 13/12/2026]"** — bấm vào để chọn nhanh các tuần trước
  / sau, hoặc mở **lịch tháng** để nhảy tới tuần bất kỳ.
- **Chữ nhỏ gọn** hơn để một hàng ngang xem được cả 7 ngày. Nút **7 ngày | 5 ngày** đổi giữa cả
  tuần và chỉ thứ 2 – thứ 6 (ô to hơn, dễ đọc hơn).
- Cả trang cuộn lên xuống; dưới cùng của lưới lặp lại hàng thứ/ngày cho dễ dò.
- Mũi tên **←** / **→** ở hai góc hàng thứ để sang tuần trước / sau, nút **Hôm nay** để quay về.

### Hai tiện ích (widget) cho màn hình chính
Cách thêm: **giữ ngón tay lên chỗ trống ở màn hình chính → Tiện ích (Widgets) → TaskFlow** → kéo
tiện ích muốn dùng ra màn hình. Có thể giữ lên tiện ích để kéo to / nhỏ.

| Tiện ích | Kích thước | Hiển thị |
|---|---|---|
| **Lịch sắp tới** | ô vuông 2x2 | Việc của **hôm nay và các ngày sau** (30 ngày), mỗi ngày một tiêu đề "Hôm nay · T7 12/12", "Ngày mai · CN 13/12"... **Lướt xuống** để xem các ngày tiếp theo. |
| **Lịch tuần** | hình chữ nhật 4x2 | Lưới thời khoá biểu của cả tuần: 7 cột ngày × các hàng giờ, việc kéo dài nhiều giờ tô liền thành một khối (hàng đầu ghi tên, hàng sau ghi giờ rồi phòng học). **Lướt lên / xuống** để xem các giờ khác. Nút **‹ ›** đổi tuần, **Hôm nay** quay về tuần này. |

- Chạm vào một việc trên tiện ích để mở thẳng việc đó trong app; chạm vào tên ngày, ô trống hoặc
  tiêu đề để mở màn hình lịch đúng tuần đó.
- Việc đã xong bị gạch ngang; việc của danh sách lặp lại mỗi ngày chỉ hiện "đã xong" cho hôm nay.
- Trên tiện ích 4x2, nếu trong cùng một giờ có nhiều việc bắt đầu, ô chỉ đủ chỗ ghi tên việc đầu
  tiên kèm "+1", "+2"... cho số việc còn lại; mở màn hình lịch trong app để xem đủ.
- Tiện ích tự cập nhật ngay khi bạn thêm / sửa việc trong app, và tự chuyển sang ngày mới lúc 0h.

### Bỏ trợ lý Claude
Phần trợ lý Claude đã được gỡ khỏi app: app không còn xin quyền truy cập mạng, không cần khoá API,
mọi dữ liệu chỉ nằm trên máy.

---

## Tính năng có từ bản 1.1.0

### Danh sách lặp lại mỗi ngày
Ở trang chủ bấm **⋮** trên một danh sách (hoặc **⋮** ở góc trên khi đang mở danh sách) → chọn
**Lặp lại mỗi ngày**. Đúng **0 giờ** mỗi đêm, mọi việc trong danh sách đó tự quay về **Chưa làm** —
hợp cho thói quen hằng ngày (tập thể dục, uống thuốc, học từ vựng...). Danh sách này có nhãn
"Hằng ngày · 0h đặt lại". Nếu điện thoại tắt qua đêm thì lần mở app sau sẽ tự đặt lại ngay.

### Giờ và nhắc việc bằng thông báo
Trong màn hình sửa việc có thêm:
- **Giờ bắt đầu / Giờ kết thúc** (có nút chọn nhanh thời lượng 30 phút, 1 giờ, 2 giờ...).
- **Nhắc nhở**: đúng giờ, trước 5 / 10 / 15 / 30 phút, trước 1 giờ, 2 giờ hoặc 1 ngày.

Đến giờ, điện thoại hiện thông báo kèm nút **Đã xong**; chạm vào thông báo là mở đúng việc đó.
Việc trong danh sách lặp lại mỗi ngày sẽ nhắc **mỗi ngày** (từ "Lặp từ ngày" đến "Lặp đến ngày").
Lần đầu đặt nhắc, app xin quyền gửi thông báo — hãy bấm **Cho phép**. Khởi động lại máy hay đổi
giờ máy thì các lời nhắc vẫn được đặt lại tự động.

### Lịch tuần kiểu thời khoá biểu
Ở trang chủ bấm ô **Lịch tuần** (cách dùng khung lịch mới xem ở phần bản 1.2.0 phía trên).
- Mỗi việc có giờ là một ô màu (theo màu danh sách), ghi tên, giờ và ghi chú (ví dụ phòng học).
- Hai việc trùng giờ có viền vàng và chữ "Trùng giờ"; vạch đỏ chỉ giờ hiện tại.
- Việc không có giờ nhưng có hạn hiện ở hàng **Hạn** phía trên.
- **Chạm vào ô trống** để thêm việc đúng giờ đó; chạm vào một việc để sửa.

---

## Các tính năng

### Nhiều danh sách công việc
- Tạo (nút **+** ở thanh trên cùng), đổi tên, đổi màu nhãn, nhân bản, sắp xếp lại thứ tự,
  xoá (có nút **Hoàn tác**).
- Mỗi danh sách hiển thị thanh tiến độ, số việc theo từng trạng thái và số việc quá hạn.
- Ba ô thống kê nhanh ở đầu màn hình: tổng việc, đang làm, quá hạn.

### Tìm kiếm
Bấm kính lúp là mở ra **một trang tìm kiếm riêng chiếm trọn màn hình** — mũi tên quay lại ở góc
trái, ô gõ chữ trống trơn không khung viền, bàn phím tự bật lên, kết quả hiện ngay bên dưới.
Chạm một kết quả là nhảy thẳng tới nó.

Phạm vi tìm bám đúng chỗ bạn đang đứng:

| Đang ở màn hình | Tìm được gì |
|---|---|
| Trang chủ | Chỉ tìm **tên các danh sách** |
| Trong một danh sách | Chỉ tìm **việc của riêng danh sách đó** (theo tên hoặc mô tả) |

### Thanh tiến độ ba phần
Thanh dưới tên mỗi danh sách ở trang chủ chia đúng theo tỉ lệ số việc:

| Phần | Ý nghĩa |
|---|---|
| **Tô đặc** (màu nhãn) | Việc **đã làm** |
| **Vạch chéo đang chạy** (cam) | Việc **đang làm** |
| **Để trống** (xám) | Việc **chưa làm** |

### Bảng 3 mục kéo thả
- Ba mục cố định: **Chưa làm → Đang làm → Đã làm**.
- **Giữ ngón tay lên một thẻ khoảng nửa giây** rồi kéo: thẻ nhấc lên bay theo tay, mục đích sáng
  viền, có vạch màu chỉ đúng chỗ thẻ sẽ rơi vào.
- Kéo ra sát mép thì bảng **tự trượt** để đi tiếp.
- **Chạm vào vòng tròn bên trái thẻ** là đổi trạng thái ngay tại chỗ
  (Chưa làm → Đang làm → Đã làm → quay lại Chưa làm), không cần mở ra sửa rồi lưu.
- Hoặc bấm dấu **⋮** trên thẻ để chọn thẳng trạng thái muốn chuyển sang.
- Thả trong cùng một mục để đổi thứ tự các việc.

### Hai kiểu giao diện, đổi bằng một nút
Nút ba vạch ở thanh trên cùng (cạnh kính lúp) đổi qua lại giữa hai kiểu — biểu tượng xoay 90 độ
theo kiểu đang dùng:

| Kiểu | Cách hiển thị |
|---|---|
| **Cột dọc** | Ba cột đứng cạnh nhau, vuốt ngang để đổi cột |
| **Hàng ngang** | Ba khối xếp chồng, nhìn thấy cả ba cùng lúc |

Ở cả hai kiểu, **việc luôn xếp dọc từ trên xuống** và chiếm trọn bề ngang của khối.

Ở kiểu **hàng ngang**, ba khối **tự chia nhau đúng chiều cao màn hình** nên không phải lướt cả
trang. Khối nào nhiều việc thì được chia nhiều chiều cao hơn, khối trống chỉ lấy một phần nhỏ.
Nếu việc trong một khối nhiều quá không hiện hết thì **chính khối đó cuộn lên xuống bên trong**,
các khối khác vẫn đứng yên.

Kiểu đang chọn được **ghi nhớ riêng cho từng danh sách** — lần sau mở lại vẫn đúng kiểu đó.

Mục nào chưa có việc thì hiện **một ô duy nhất**, chạm vào là thêm việc luôn. Khi đã có việc rồi
thì ô đó biến mất, thêm việc bằng dấu **+** ở đầu mục.

### Công việc
- Tên việc, mô tả, **ngày bắt đầu** (bỏ trống thì tự lấy ngày tạo việc), **ngày đến hạn** (không bắt buộc).
- Mức ưu tiên: Thấp / Bình thường / Cao / Khẩn cấp — hiện thành vạch màu bên trái thẻ.
- Thẻ tự đổi màu cảnh báo khi **quá hạn** (viền đỏ) hoặc **đến hạn hôm nay** (nhãn vàng).
- Việc đã xong được gạch ngang chữ.
- Nhân bản việc, xoá việc (có Hoàn tác), xem giờ tạo / giờ sửa / giờ hoàn thành.

### Lọc và sắp xếp
- Lọc nhanh: Tất cả · Hôm nay · Quá hạn · Ưu tiên cao.
- Sắp xếp: thủ công · hạn gần nhất · mức ưu tiên · mới tạo trước · tên A→Z.
- Tìm việc theo tên hoặc mô tả ngay trong bảng.
- Lệnh **dời tất cả việc quá hạn sang hôm nay** và **xoá sạch cột Đã làm** (đều có Hoàn tác).

---

## Vì sao app chạy mượt

| Việc đã làm | Lý do |
|---|---|
| Kotlin + Jetpack Compose chạy trực tiếp trên máy | Không dùng WebView hay lớp trung gian như React Native / Flutter bridge |
| Dữ liệu nằm sẵn trong bộ nhớ, ghi file ở luồng nền | Giao diện không bao giờ phải đợi đọc/ghi ổ cứng |
| Dùng `LazyColumn` (chỉ dựng những thẻ đang nhìn thấy) | Danh sách vài trăm việc vẫn cuộn êm |
| Lúc kéo thả, vị trí ngón tay chỉ được đọc ở bước đo đạc | Không vẽ lại toàn màn hình 60 lần mỗi giây |
| Hiệu ứng chạy bằng `graphicsLayer` (lớp vẽ riêng) | Thẻ phóng to/thu nhỏ mà không phải đo lại bố cục |
| Bản release bật rút gọn mã và tài nguyên (R8) | File APK nhỏ, khởi động nhanh hơn |
| Ít thư viện | Chỉ Compose + thư viện chuẩn của Android |
| Tiện ích màn hình chính dùng cơ chế sẵn có của Android | Không chạy nền liên tục, chỉ vẽ lại khi dữ liệu đổi hoặc lúc 0h |

---

## Dữ liệu được lưu ở đâu

Toàn bộ nằm trong một file `taskflow.json` ở vùng nhớ riêng của app trên máy bạn.
Không có tài khoản, không cần mạng. File được ghi theo kiểu an toàn
(ghi ra file tạm rồi mới đổi tên) nên mất điện giữa chừng cũng không hỏng dữ liệu.
Nếu file bị hỏng, app giữ lại một bản sao (`taskflow.json.broken-...`) thay vì xoá mất.
App không xin quyền truy cập mạng nên dữ liệu không rời khỏi máy.

---

## Tự build trên máy tính

Cần **Android Studio** (bản Ladybug trở lên) hoặc Android SDK kèm JDK 17.

Cách dễ nhất: mở thư mục `todo-app` bằng Android Studio rồi bấm nút Run — Android Studio tự lo
phần còn lại.

Nếu thích dùng dòng lệnh (cần cài sẵn Gradle 8.9 trở lên):

```bash
cd todo-app
gradle wrapper          # chỉ cần chạy một lần, tạo ra ./gradlew
./gradlew :app:assembleRelease
# File nằm ở: app/build/outputs/apk/release/app-release.apk
```

Cắm điện thoại vào máy và cài thẳng:

```bash
./gradlew :app:installRelease
```

> Kho mã không kèm file `gradle-wrapper.jar` (file nhị phân), nên lần đầu cần chạy `gradle wrapper`
> hoặc để Android Studio tự tạo.

Chạy các bài kiểm thử tự động (unit test — đoạn mã tự kiểm tra từng phần nhỏ):

```bash
./gradlew :app:testDebugUnitTest
```

### Kiểm tra tự động trên GitHub
Mỗi lần đẩy mã lên, GitHub Actions sẽ: chạy unit test → build bản release → mở **máy ảo Android
8.0 và 14** → nạp dữ liệu mẫu, chụp màn hình các trang chính (cả lịch tuần 7 ngày / 5 ngày) →
chờ thông báo nhắc việc hiện lên → đặt thử hai tiện ích màn hình chính, lướt và bấm đổi tuần →
rồi mới đưa APK lên mục Releases. Ảnh chụp nằm ở bản phát hành `taskflow-ci`.

Bản build `selftest` (thư mục `app/src/selftest`) chỉ dùng cho bước kiểm tra này, không phát hành.

### Khoá ký APK
Android chỉ cho cài bản mới đè lên bản cũ khi cả hai được ký (đóng dấu chữ ký số) bằng **cùng một
khoá**. Mặc định GitHub tạo một khoá tạm mới cho mỗi lần build, nên bản sau **không cài đè** được
lên bản trước (phải gỡ app, mất dữ liệu trên máy).

Khoá ký là bí mật nên **không được để trong kho mã** (kho mã này công khai). Để có khoá cố định:

1. Tạo khoá trên máy tính có cài Java:
   `keytool -genkeypair -keystore taskflow.p12 -storetype PKCS12 -alias taskflow -keyalg RSA -keysize 3072 -validity 10950`
2. Đổi file sang chữ: `base64 -w0 taskflow.p12 > taskflow.txt`
3. Trên GitHub: kho mã → **Settings → Secrets and variables → Actions → New repository secret**,
   tạo 4 mục: `TASKFLOW_KEYSTORE_BASE64` (nội dung file `taskflow.txt`),
   `TASKFLOW_KEYSTORE_PASSWORD` và `TASKFLOW_KEY_PASSWORD` (mật khẩu đã đặt ở bước 1),
   `TASKFLOW_KEY_ALIAS` (`taskflow`).
4. Cất file `taskflow.p12` cẩn thận. Từ lần build sau, mọi bản đều ký bằng khoá này.

Lần đầu chuyển sang khoá riêng vẫn phải gỡ app một lần (nhớ ghi lại các việc quan trọng trước
khi gỡ).

---

## Thông số kỹ thuật

| Mục | Giá trị |
|---|---|
| Ngôn ngữ | Kotlin 2.0.21 |
| Giao diện | Jetpack Compose (Material 3) |
| Android thấp nhất | 8.0 (API 26) |
| Android biên dịch theo | 15 (API 35) |
| Công cụ build | Gradle 8.9 + Android Gradle Plugin 8.7.3 |
| Lưu trữ | File JSON trong bộ nhớ riêng của app |
| Nhắc việc | AlarmManager (bộ hẹn giờ của Android) + thông báo |
| Tiện ích màn hình chính | App Widget của Android (RemoteViews — giao diện app vẽ hộ lên màn hình chính) |

### Cấu trúc thư mục

```
todo-app/app/src/main/java/com/dgnl/taskflow/
├── MainActivity.kt          màn hình gốc (mở đúng việc / đúng tuần khi chạm thông báo, tiện ích)
├── TaskFlowApp.kt           khởi tạo kho dữ liệu, bộ nhắc việc, cập nhật tiện ích
├── data/
│   ├── Models.kt            Board, Task, TaskStatus, Priority
│   ├── Palette.kt           bảng màu nhãn dùng chung (app, thông báo, tiện ích)
│   ├── Schedule.kt          tính giờ, lần nhắc kế tiếp, đặt lại lúc 0h
│   ├── TaskJson.kt          chuyển dữ liệu sang JSON và ngược lại
│   └── TaskRepository.kt    đọc/ghi file + phát dữ liệu cho giao diện
├── notify/
│   ├── ReminderScheduler.kt đặt/huỷ báo thức nhắc việc và báo thức 0h
│   ├── Notifications.kt     tạo thông báo (nút "Đã xong")
│   └── AlarmReceiver.kt     nhận báo thức, khởi động lại máy, đổi giờ
├── widget/
│   ├── WidgetModel.kt       tính nội dung hai tiện ích (danh sách theo ngày, lưới tuần)
│   ├── AgendaWidget.kt      tiện ích 2x2 "Lịch sắp tới"
│   ├── WeekWidget.kt        tiện ích 4x2 "Lịch tuần" (nút đổi tuần)
│   └── WidgetSupport.kt     màu, lệnh bấm, cập nhật mọi tiện ích
└── ui/
    ├── AppRoot.kt           điều hướng giữa các màn hình
    ├── home/                danh sách các to-do list + lối tắt Lịch tuần
    ├── board/               bảng 3 cột + toàn bộ phần kéo thả
    ├── task/                màn hình nhập/sửa việc (giờ, nhắc nhở)
    ├── calendar/            lịch tuần trong khung (chọn tuần, 7/5 ngày) + lịch tháng
    ├── common/              thành phần dùng chung, định dạng ngày tháng
    └── theme/               bảng màu nền đen
```
