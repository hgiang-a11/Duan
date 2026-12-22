# HỆ THỐNG

App Android chạy đúng hai file cấu hình `luatvalich.txt` (luật và lịch) và `bangxephang.txt` (8 người chơi ảo).
Giao diện tông đen, mọi tấm, phím và chữ đều là thép xước, đồng, có mép vát và bóng đổ. Cả app chỉ có một ngọn đèn:
nghiêng điện thoại thì vệt sáng chạy trên mặt thép.

- Android 8 trở lên. Từ Android 13, mặt thép được tính từng điểm ảnh trên chip đồ họa; máy cũ hơn dùng cách vẽ gọn. Máy vẽ không kịp thì app
  tự chuyển sang cách vẽ gọn; bật lại trong Cài đặt, mục Ánh sáng và rung.
- Không cần mạng, app không xin quyền mạng. Dữ liệu chỉ nằm trên điện thoại.
- Cài song song được với bản HeThong 2.0 cũ (khác tên gói).

## Dùng app

1. Mở app, chọn **Bắt đầu lượt mới**, hoặc **Chơi tiếp từ dự án chat** rồi dán dòng TỔNG KẾT mới nhất để mang XP, chỉ số, vật phẩm sang.
2. Mỗi sáng bấm **Mở ngày**. Màn Hôm nay luôn chỉ ra việc cần làm lúc này.
3. Toán và lập trình: nhập đáp số ngay trong app. Các môn khác và Tiếng Anh cần 1 ảnh: chụp ngay trong app hoặc chọn ảnh chụp hôm nay.
4. Tối bấm **Check cuối ngày** để chốt điểm, quay thẻ hoặc rút thẻ phạt.
5. Núm tròn ở giữa là ô Lệnh: gõ như trong chat, có dấu hay không dấu đều được (`check ăn trưa cơm tấm`, `xong học`, `bxh`).

Máy Xiaomi, Oppo, Vivo, Realme hay chặn app nhắc giờ: vào Cài đặt của máy, cho app **Tự khởi chạy** và tắt tiết kiệm pin cho app này.

## Mã nguồn

| Thư mục | Nội dung |
|---|---|
| `core/` | Luật chơi, thuần Kotlin: điểm, bữa ăn, buổi học, thẻ phạt, vật phẩm, thử thách, bảng xếp hạng, ô Lệnh. Có bài kiểm tra lấy từ ví dụ trong hai file cấu hình. |
| `app/ui/` | Các màn hình. `app/ui/metal/` là chất liệu kim loại và ánh sáng. |
| `app/` | Phần dính tới Android: lưu dữ liệu, nhắc giờ, máy ảnh, cảm biến nghiêng. |
| `ci/` | Kịch bản chơi thử một ngày trên máy ảo. |

Số liệu của luật nằm ở `core/.../Catalog.kt`, lịch theo thứ ở `Plan.kt`, 8 người chơi ảo ở `Rivals.kt`. Lịch, giờ ăn, giờ học còn sửa được ngay trong app.

## Những chỗ luật chưa ghi rõ, app hiểu như sau

- App chạy không cần mạng nên không đọc được nội dung ảnh. Bữa ăn tính theo món đã chọn, món gõ chữ hoặc số kcal nhập thẳng.
  Toán và lập trình chấm bằng đáp số nhập trong app, không đòi ảnh bài giải. Bài của lớp thì tự chấm từng bài rồi nộp ảnh.
- Đúng giờ (+5 XP): bữa ăn trong khung hoặc lệch tối đa 30 phút; học, môn phụ, vận động, check cuối ngày lệch tối đa 60 phút.
- Mở ngày muộn: việc đã qua giờ được bỏ qua, không tính lỗi.
- Bấm xong học khi chưa đủ 30 phút: lần đầu nhắc, lần hai mới tính là check giả. Ảnh trùng cũng vậy.
- Tổng kết mở từ 60 phút trước giờ dự kiến tới 23:59; hôm sau mới chốt thì thêm 1 lỗi.
- Ngày có lỗi: số thẻ phạt = số lỗi + chuỗi ngày lỗi (tối đa 3).
- Reset (xóa điểm, chơi lại từ Ngày 1): giữ mức ăn, mức tập, cân nặng, món quen, bảng xếp hạng, lịch và cài đặt. App tự lưu một bản sao ngay trước đó.
- 8 người chơi ảo tính theo bảng số ngẫu nhiên như trong `bangxephang.txt`: mỗi ca 3 giờ tính đúng một lần rồi lưu lại, mở lại app không làm điểm đổi.

## Đóng gói

```
./gradlew :core:test :app:testDebugUnitTest   # bài kiểm tra
./gradlew :app:assembleRelease                # APK ở app/build/outputs/apk/release
```

GitHub Actions (`.github/workflows/he-thong.yml`) làm hai việc trên rồi chơi thử trên máy ảo của nhiều đời Android.

**Khóa ký.** Android chỉ cho cài đè khi bản mới cùng khóa với bản đang cài. Đặt `HETHONG_KEYSTORE`, `HETHONG_KEYSTORE_PASSWORD`,
`HETHONG_KEY_ALIAS`, `HETHONG_KEY_PASSWORD` thì APK ký bằng khóa đó (trên GitHub: đặt trong Secrets, riêng file khóa là
`HETHONG_KEYSTORE_BASE64`). Không đặt thì ký bằng khóa tạm. Không đưa file khóa vào kho mã.

## Giấy phép phông chữ

Saira Condensed, Be Vietnam Pro, JetBrains Mono dùng theo SIL Open Font License, xem `app/src/main/assets/licenses/fonts-OFL.txt`.
