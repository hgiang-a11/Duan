# HỆ THỐNG

App Android chạy đúng hai file cấu hình `luatvalich.txt` (luật và lịch) và `bangxephang.txt` (8 người chơi ảo).
Giao diện kiểu trung cổ: khung gỗ, giấy da, túi da, dấu sáp.

- Android 8 trở lên, riêng đếm bằng camera cần Android 9 trở lên (máy cũ hơn thì phím đó ẩn đi). Dữ liệu chỉ nằm trên điện thoại.
- App chạy được không cần mạng. Quyền mạng chỉ dùng khi người chơi nhờ Claude đo món ăn hoặc kiểm tra khóa.
- Quyền camera dùng để chụp ảnh và để đếm số cái lúc tập. Hình lúc tập chỉ xử lý trên máy, không lưu, không gửi đi đâu.
- Cài đè được lên mọi bản từ 3.0.0 tới 4.3.1, giữ nguyên điểm. Cài song song được với bản HeThong 2.0 cũ (khác tên gói).

## Dùng app

1. Mở app, chọn **Bắt đầu chơi**, hoặc **Chơi tiếp từ dự án chat** rồi dán dòng TỔNG KẾT mới nhất để mang XP, chỉ số, vật phẩm sang.
2. Dấu sáp ở giữa thanh dưới mở màn chính, có nút ngày và đúng một ô cho việc nên làm ngay, không có phần cuộn. Mỗi sáng bấm **Mở ngày**. Ngày đếm mãi từ ngày bắt đầu, không có hạn cuối.
3. **Nhiệm vụ**: một khung gồm calo đã ăn và các việc trong ngày. Phím **Phạt** ở góc phải khung mở các hình phạt đang chờ và Vùng trừng phạt. Toán và lập trình nhập đáp số ngay trong app. Các môn khác và Tiếng Anh cần 1 ảnh chụp hôm nay.
4. **Ghi bữa ăn**: bấm **Menu** để chọn nhiều món một lần kèm số lượng (1 chén cơm, 1 trứng gà…). Món mỗi nơi nấu một khác (phở, bún, xôi, cơm phần…) thì bấm **Chụp món** để Claude đo, đo xong món đó nằm luôn trong Menu ở nhóm Món quen. Không bật **Giờ ăn** thì lấy đúng lúc bấm **Ghi nhận**.
   **Tập đếm bằng camera** (đợt 1: hít đất và squat): trong khung Vận động bấm **Đếm bằng camera**, xem hình hướng dẫn rồi bấm **Bắt đầu**. Đúng thứ nào thì chọn sẵn bài của thứ đó, tuần đếm từ Ngày 1 của hệ thống. Đủ hiệp và số cái thì việc tự xác nhận. Hình phạt hít đất, squat cũng đếm được như vậy. **Đếm thử** thì không tính vào việc nào. Thấy đếm sai thì bấm **Số đo** để xem góc máy đo được.
5. **Túi**: ô trang bị, chỉ số, thanh kinh nghiệm và các ô đồ (thẻ, rương thưởng, trang bị), bấm vào thì hiện công dụng và nút dùng. Nút **Hiệu ứng** cho xem hiệu ứng tốt và xấu của món đang mặc.
6. Tối bấm **Tổng kết cuối ngày** để chốt điểm, quay thẻ thưởng hoặc rút hình phạt.
7. **Xếp hạng**: tấm bảng gắn biển tên của mọi người theo điểm, ba hạng đầu là biển vàng, bạc, đồng. Chạm vào một biển thì hiện hồ sơ của người đó. Người chơi ảo không có ID và không kết bạn được.
8. **Kết bạn**: nhờ bạn mở Hồ sơ, bấm **Gửi ID**, rồi dán cả tin nhắn đó vào ô tìm. Gõ tên hoặc ID thì tìm trong những bạn đã thêm.
9. Nút hồ sơ luôn ở góc phải trên: ảnh đại diện (tải từ máy lên hoặc chọn hình có sẵn), tên, tuổi, nghề nghiệp, cấp, ID. Trong đó có Cài đặt: nhắc giờ, sức khỏe (báo ốm), lịch và cân nặng, khóa AI, sao lưu và **Reset**.

Mục con nào cũng mở trong một khung giữa màn hình. Chạm ra ngoài khung, bấm dấu X hoặc nút quay lại của máy thì đóng.

Máy Xiaomi, Oppo, Vivo, Realme hay chặn app nhắc giờ: vào Cài đặt của máy, cho app **Tự khởi chạy** và tắt tiết kiệm pin cho app này.

## Mã nguồn

| Thư mục | Nội dung |
|---|---|
| `core/` | Luật chơi, thuần Kotlin: điểm, bữa ăn, buổi học, hình phạt, vật phẩm, trang bị, thử thách, bảng xếp hạng, bạn bè, khung đăng nhập, lớp đếm số cái (`RepCounter.kt`). Có bài kiểm tra lấy từ ví dụ trong hai file cấu hình. |
| `app/ui/` | Các màn hình. `app/ui/craft/` là chất liệu gỗ, giấy, da, sáp, biển tên. |
| `app/` | Phần dính tới Android: lưu dữ liệu, nhắc giờ, máy ảnh, gọi Claude, cất khóa, nối camera với phần đo dáng người (`platform/PoseCamera.kt`). |
| `ci/` | Kịch bản chơi thử trên máy ảo. |

Số liệu của luật nằm ở `core/.../Catalog.kt`, lịch theo thứ ở `Plan.kt`, 8 người chơi ảo ở `Rivals.kt`. Lịch, giờ ăn, giờ học còn sửa được ngay trong app.
Lịch Đẩy, Chân, Bụng, số hiệp × số cái và các góc tính 1 cái của phần camera nằm chung ở `core/.../CamPlan.kt`.

## Những chỗ luật chưa ghi rõ, app hiểu như sau

- Bữa ăn tính theo món đếm được trong Menu, món gõ chữ, hoặc món Claude đo từ ảnh. Người chơi xem lại rồi mới ghi nhận. Chưa có khóa AI hoặc mất mạng thì món chung chung được tạm tính theo bảng.
  Toán và lập trình chấm bằng đáp số nhập trong app, không đòi ảnh bài giải. Bài của lớp thì tự chấm từng bài rồi nộp ảnh.
- Đúng giờ (+5 XP): bữa ăn trong khung hoặc lệch tối đa 30 phút; học, môn phụ, vận động, tổng kết cuối ngày lệch tối đa 60 phút.
- Mở ngày muộn: việc đã qua giờ được bỏ qua, không tính lỗi.
- Bấm xong học khi chưa đủ 30 phút: lần đầu nhắc, lần hai mới tính là khai gian. Ảnh trùng cũng vậy.
- Tổng kết mở từ 60 phút trước giờ dự kiến tới 23:59; hôm sau mới chốt thì thêm 1 lỗi.
- Ngày có lỗi: số hình phạt = số lỗi + chuỗi ngày lỗi (tối đa 3).
- App không bao giờ tự reset. Những lỗi trước đây bắt chơi lại từ đầu nay mở Vùng trừng phạt.
- Reset do người chơi bấm: về Ngày 1, giữ hồ sơ, mức ăn, mức tập, cân nặng, món quen, bạn bè, lịch và cài đặt. App tự lưu một bản sao ngay trước đó.
- Trang bị mở theo hạng. Mỗi món có hiệu ứng tốt và hiệu ứng xấu, chỉ đổi chỉ số hiện trong túi, không đổi luật tính điểm.
- Ảnh đại diện tải lên được thu nhỏ rồi cất chung với dữ liệu trên máy, không gửi đi đâu.
- 8 người chơi ảo tính theo bảng số ngẫu nhiên như trong `bangxephang.txt`: mỗi ca 3 giờ tính đúng một lần rồi lưu lại, mở lại app không làm điểm đổi.

## Đếm bằng camera

CameraX lấy hình, MediaPipe Pose Landmarker (bản lite, `app/src/main/assets/pose_landmarker_lite.task`) đo 33 điểm trên người, `RepCounter` đếm. Cả ba chạy trong máy.

- 1 cái: giữ tư thế bắt đầu 0,3 giây, góc chính xuống dưới mức sâu rồi duỗi lại quá mức bắt đầu. Hít đất còn cần vai hạ xuống thật và lưng thẳng trong phần lớn thời gian làm.
- Thiếu khớp hoặc quay sai hướng thì không đếm và nhắc ngắn. Mất dấu quá 1 giây thì bỏ cái đang làm.
- Đang nghỉ giữa hiệp (60 giây đầu) thì không đếm. Số cái lưu ngay sau mỗi cái, giữ tới hết ngày.
- Báo ốm, không khỏe, hoặc sau 22:30 thì không mở camera để tập.
- Đợt 1 chỉ có hít đất và squat ở mức tuần 1–4. Lịch A, B, C và phím ghi tay vẫn còn. Các bài còn lại và lịch mới làm ở đợt 2.
- Thư viện đo dáng người có kèm phần gửi số liệu sử dụng về Google. Phần đó đã gỡ khỏi app, và `ci/scan_apk.py` soát lại file đóng gói mỗi lần.

## Khóa AI Claude

Người chơi tự tạo khóa ở platform.claude.com rồi nhập trong Cài đặt. Khóa được mã hóa bằng kho khóa của Android, không nằm trong file sao lưu,
không ghi vào nhật ký. `ClaudeDesk.kt` hỏi danh sách mô hình và lấy bản Haiku mới nhất mà khóa đó dùng được. Không đặt khóa vào mã nguồn.

## Đăng nhập và bạn bè

Chưa có máy chủ (nơi nối các điện thoại với nhau) nên ô tìm ở mục Kết bạn chỉ thấy những bạn đã thêm trên máy này.
Bạn ở máy khác trao đổi bằng tin nhắn **Gửi ID**, trong đó có dòng `HT2-…` chứa ID, tên, hình đại diện có sẵn, tuổi, nghề và điểm lúc gửi. Ảnh tự tải lên quá nặng nên không đi kèm, bạn bè thấy hình có sẵn đã chọn gần nhất. Dòng `HT1-…` của bản 4.0.0 vẫn đọc được.

Phần lõi của đăng nhập có sẵn nhưng đang khóa (`AccountDesk(open = false)`) và chưa có màn hình. Khi có máy chủ: viết một `AccountServer` (xem `core/.../Account.kt`),
đưa vào `AccountDesk` trong `HeThongApp.kt`, đặt `open = true` rồi thêm màn đăng nhập. Lúc đó tìm được bạn ở mọi máy và điểm tự đồng bộ.

## Đóng gói

```
./gradlew :core:test :app:testDebugUnitTest   # bài kiểm tra
./gradlew :app:assembleRelease                # APK ở app/build/outputs/apk/release
```

GitHub Actions (`.github/workflows/he-thong.yml`) làm hai việc trên mỗi lần đẩy mã. Lời nhắn commit có `[may-ao]` thì chơi thử thêm một lượt trên máy ảo Android 8.

**Khóa ký.** Android chỉ cho cài đè khi bản mới cùng khóa với bản đang cài. Đặt `HETHONG_KEYSTORE`, `HETHONG_KEYSTORE_PASSWORD`,
`HETHONG_KEY_ALIAS`, `HETHONG_KEY_PASSWORD` thì APK ký bằng khóa đó (trên GitHub: đặt trong Secrets, riêng file khóa là
`HETHONG_KEYSTORE_BASE64`). Không đặt thì ký bằng khóa tạm. Không đưa file khóa vào kho mã.

## Giấy phép

CameraX, MediaPipe và mô hình đo dáng người dùng theo Apache License 2.0, xem `app/src/main/assets/licenses/camera-Apache-2.0.txt`.
Grenze Gotisch, Alegreya, JetBrains Mono dùng theo SIL Open Font License, xem `app/src/main/assets/licenses/fonts-OFL.txt`.
