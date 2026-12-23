# HỆ THỐNG

App Android chạy đúng hai file cấu hình `luatvalich.txt` (luật và lịch) và `bangxephang.txt` (8 người chơi ảo).
Giao diện kiểu trung cổ: khung gỗ, giấy da, túi da, dấu sáp.

- Android 8 trở lên. Dữ liệu chỉ nằm trên điện thoại.
- App chạy được không cần mạng. Quyền mạng chỉ dùng khi người chơi nhờ Claude đọc bữa ăn hoặc kiểm tra khóa.
- Cài đè được lên bản 3.0.0 và 4.0.0, giữ nguyên điểm. Cài song song được với bản HeThong 2.0 cũ (khác tên gói).

## Dùng app

1. Mở app, chọn **Bắt đầu chơi**, hoặc **Chơi tiếp từ dự án chat** rồi dán dòng TỔNG KẾT mới nhất để mang XP, chỉ số, vật phẩm sang.
2. Dấu sáp ở giữa thanh dưới mở màn chính, có nút ngày. Mỗi sáng bấm **Mở ngày**. Ngày đếm mãi từ ngày bắt đầu, không có hạn cuối.
3. **Nhiệm vụ**: các việc trong ngày. Toán và lập trình nhập đáp số ngay trong app. Các môn khác và Tiếng Anh cần 1 ảnh chụp hôm nay.
4. **Túi**: ô trang bị, chỉ số, thanh kinh nghiệm và các ô đồ. Thẻ hoãn, thẻ phạt, rương thưởng đều nằm ở đây, bấm vào thì hiện công dụng và nút dùng.
5. Tối bấm **Check cuối ngày** để chốt điểm, quay thẻ hoặc rút thẻ phạt.
6. **Xếp hạng**: tấm bảng gắn biển tên của mọi người theo điểm, ba hạng đầu là biển vàng, bạc, đồng. Chạm vào một biển thì hiện hồ sơ của người đó.
7. **Kết bạn**: tìm theo tên hoặc ID. Bạn ở máy khác thì nhờ họ mở Hồ sơ, bấm **Gửi ID**, rồi dán cả tin nhắn vào ô tìm.
8. Nút hồ sơ luôn ở góc phải trên: ảnh đại diện, tên, tuổi, nghề nghiệp, cấp, ID. Trong đó có Cài đặt: nhắc giờ, lịch, khóa AI, sao lưu và **Reset**.

Mục con nào cũng mở trong một khung giữa màn hình. Chạm ra ngoài khung, bấm dấu X hoặc nút quay lại của máy thì đóng.

Máy Xiaomi, Oppo, Vivo, Realme hay chặn app nhắc giờ: vào Cài đặt của máy, cho app **Tự khởi chạy** và tắt tiết kiệm pin cho app này.

## Mã nguồn

| Thư mục | Nội dung |
|---|---|
| `core/` | Luật chơi, thuần Kotlin: điểm, bữa ăn, buổi học, thẻ phạt, vật phẩm, trang bị, thử thách, bảng xếp hạng, bạn bè, khung đăng nhập. Có bài kiểm tra lấy từ ví dụ trong hai file cấu hình. |
| `app/ui/` | Các màn hình. `app/ui/craft/` là chất liệu gỗ, giấy, da, sáp, biển tên. |
| `app/` | Phần dính tới Android: lưu dữ liệu, nhắc giờ, máy ảnh, gọi Claude, cất khóa. |
| `ci/` | Kịch bản chơi thử trên máy ảo. |

Số liệu của luật nằm ở `core/.../Catalog.kt`, lịch theo thứ ở `Plan.kt`, 8 người chơi ảo ở `Rivals.kt`. Lịch, giờ ăn, giờ học còn sửa được ngay trong app.

## Những chỗ luật chưa ghi rõ, app hiểu như sau

- Bữa ăn tính theo món đã chọn, món gõ chữ hoặc số kcal nhập thẳng. Có khóa AI thì Claude đọc ảnh hoặc lời kể, người chơi xem lại rồi mới check.
  Toán và lập trình chấm bằng đáp số nhập trong app, không đòi ảnh bài giải. Bài của lớp thì tự chấm từng bài rồi nộp ảnh.
- Đúng giờ (+5 XP): bữa ăn trong khung hoặc lệch tối đa 30 phút; học, môn phụ, vận động, check cuối ngày lệch tối đa 60 phút.
- Mở ngày muộn: việc đã qua giờ được bỏ qua, không tính lỗi.
- Bấm xong học khi chưa đủ 30 phút: lần đầu nhắc, lần hai mới tính là check giả. Ảnh trùng cũng vậy.
- Tổng kết mở từ 60 phút trước giờ dự kiến tới 23:59; hôm sau mới chốt thì thêm 1 lỗi.
- Ngày có lỗi: số thẻ phạt = số lỗi + chuỗi ngày lỗi (tối đa 3).
- App không bao giờ tự reset. Những lỗi trước đây bắt chơi lại từ đầu nay mở Vùng trừng phạt.
- Reset do người chơi bấm: về Ngày 1, giữ hồ sơ, mức ăn, mức tập, cân nặng, món quen, bạn bè, lịch và cài đặt. App tự lưu một bản sao ngay trước đó.
- Trang bị mở theo hạng, chỉ cộng vào chỉ số hiện trong túi, không đổi luật tính điểm.
- 8 người chơi ảo tính theo bảng số ngẫu nhiên như trong `bangxephang.txt`: mỗi ca 3 giờ tính đúng một lần rồi lưu lại, mở lại app không làm điểm đổi.

## Khóa AI Claude

Người chơi tự tạo khóa ở platform.claude.com rồi nhập trong Cài đặt. Khóa được mã hóa bằng kho khóa của Android, không nằm trong file sao lưu,
không ghi vào nhật ký. `ClaudeDesk.kt` hỏi danh sách mô hình và lấy bản Haiku mới nhất mà khóa đó dùng được. Không đặt khóa vào mã nguồn.

## Đăng nhập và bạn bè

Chưa có máy chủ (nơi nối các điện thoại với nhau) nên ô tìm ở mục Kết bạn chỉ thấy người có trên máy: 8 người chơi ảo và những bạn đã thêm.
Bạn ở máy khác trao đổi bằng tin nhắn **Gửi ID**, trong đó có dòng `HT2-…` chứa ID, tên, ảnh đại diện, tuổi, nghề và điểm lúc gửi. Dòng `HT1-…` của bản 4.0.0 vẫn đọc được.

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

## Giấy phép phông chữ

Grenze Gotisch, Alegreya, JetBrains Mono dùng theo SIL Open Font License, xem `app/src/main/assets/licenses/fonts-OFL.txt`.
