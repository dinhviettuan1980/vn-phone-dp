# PhoneIntel Android — "Tra Số VN"

Bản Android tương đương app iOS (`apps/ios`). Kotlin thuần, không AndroidX,
không XML layout. minSdk 29 (Android 10), cài qua cáp (adb), không lên Play.

## Tính năng & khác biệt so với iOS

| | iOS | Android |
|---|---|---|
| Nhận diện số đã biết | Call Directory: iOS hiện nhãn trên màn hình gọi | `CallScreeningService` + thông báo "Tra Số VN: <nhãn>" lúc gọi đến |
| Công tắc danh sách cuộc gọi (mặc định TẮT) | Tắt = nạp danh sách rỗng | Tắt = bỏ qua danh sách |
| Cuộc gọi số lạ | Không làm được trong app (chỉ setting iOS) | 3 chế độ: Đổ chuông (mặc định) / Im lặng / **Chặn hẳn** (không hiện gì, không thông báo nhỡ, vẫn có trong nhật ký) |
| Tin nhắn số lạ (mặc định BẬT) | Message Filter → vào Rác | `NotificationListenerService`: **ẩn thông báo + bấm "Đánh dấu đã đọc"**. Tin **vẫn nằm trong inbox** — chỉ app SMS mặc định mới dời/xoá được tin |
| Brandname (Tất cả / Đã chọn / Không) | Có | Có, cùng danh sách preset, nút Lưu |
| Chẩn đoán "lần lọc gần nhất" | Có | Có (tin nhắn + cuộc gọi) |
| Thông báo của app khác (mặc định TẮT) | Không làm được (chỉ Tập trung / Thông báo trong Cài đặt iOS) | **"Chỉ cho app đã chọn hiện thông báo"**: danh sách mọi app trên máy, tick app được báo (lần đầu tự tick Zalo, Grab, Be, Đồng hồ, Lịch); app khác bị gỡ thông báo ngay và ghi vào **"Thông báo đã chặn"** (500 cái gần nhất, chạm để cho phép app đó). Gọi điện, SMS, báo thức, nhạc/tải xuống đang chạy không bị chặn ở đây |

"Số lạ" = không có trong Danh bạ (cần quyền Danh bạ; thiếu quyền thì không lọc gì).
Android chỉ đưa cuộc gọi từ số KHÔNG có trong Danh bạ cho app screening.

## Build & cài

```bash
cd apps/android
export JAVA_HOME=~/Library/Java/JavaVirtualMachines/jbr-17.0.14/Contents/Home   # JDK 17
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Ký bằng debug key của máy Mac đang build — build lại từ Mac khác thì phải gỡ app cũ trước.

## Bật trên điện thoại (một lần)

Mở app, rồi:
1. Cho phép **Danh bạ** (và Thông báo) khi app hỏi.
2. Bấm **"Cấp quyền đọc thông báo"** → bật **Tra Số VN**.
3. Bấm **"Đặt Tra Số VN làm app chặn cuộc gọi"** → chọn Tra Số VN
   (Cài đặt → Ứng dụng mặc định → "Ứng dụng ID người gọi & spam").

## Đã thử (emulator Pixel 4, Android 11, Google Messages)

- SMS từ `0987654321` (không trong danh bạ) → thông báo bị huỷ.
- SMS từ `Vietcombank` (chế độ Tất cả) → vẫn thông báo.
- Gọi từ `0911222333` ở chế độ Chặn hẳn → không đổ chuông, bị từ chối.
- Bật "Chỉ cho app đã chọn hiện thông báo" → thông báo đang có của app không tick bị gỡ ngay, thông báo mới bị gỡ và ghi vào nhật ký; chạm dòng nhật ký → "Cho phép" → thông báo sau của app đó hiện bình thường.
