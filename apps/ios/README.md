# PhoneIntel iOS — Caller ID cho iPhone cá nhân

App SwiftUI + CallKit Call Directory Extension. Không cài từ App Store —
build và cài trực tiếp lên iPhone của bạn qua Xcode.

## Cách hoạt động

iOS **không** cho app truy cập mạng lúc có cuộc gọi đến — mọi nhãn tên phải
nạp sẵn trên máy trước đó. Vì vậy:

1. App chính gọi `GET /api/v1/export/call-directory` để tải toàn bộ danh
   sách số + nhãn, lưu vào **App Group container** (thư mục dùng chung giữa
   app và extension).
2. App gọi `CXCallDirectoryManager.reloadExtension(...)` để báo iOS nạp lại.
3. Extension (`CallDirectoryHandler`) chạy trong tiến trình riêng của iOS,
   đọc dữ liệu đã lưu, gọi `addIdentificationEntry(...)` cho từng số.
4. Khi có cuộc gọi đến (hoặc xem lịch sử cuộc gọi), iOS tự hiển thị
   **"Tra Số VN: <nhãn>"** cạnh số điện thoại — hoàn toàn do iOS xử lý,
   không cần app đang chạy.

## Trạng thái hiện tại (2026-09-04)

**Đã cài thành công lên iPhone của Tuan** (iPhone 13 Pro Max), ký bằng
team trả phí **HD INVESTMENT TRADING PRODUCTION COMPANY LIMITED**
(`DEVELOPMENT_TEAM: V88TR24Z7K` trong `project.yml`, Apple ID
`tuandv@gmail.com` có role Developer ở team này) — **không phải** Personal
Team miễn phí, nên **không bị giới hạn hết hạn 7 ngày**.

Toàn bộ build + cài + mở app đã làm qua dòng lệnh (`xcodebuild` +
`xcrun devicectl`), không cần mở Xcode GUI. Việc duy nhất còn lại luôn cần
thao tác tay trên máy (Apple bắt buộc, không tự động hoá được): bật
extension trong **Cài đặt → Ứng dụng → Điện thoại → Chặn cuộc gọi & Nhận diện → Tra
Số VN**.

**Lưu ý về signing đã thử qua** (để nhớ nếu cần build lại):
- Personal Team miễn phí của `tuan.dinhviet1980@gmail.com`: bị lỗi
  "missing Xcode-Token" (credential hết hạn trong keychain).
- Personal Team miễn phí của `tuandv@gmail.com`: bị lỗi "reached the
  maximum number of registered iPhone devices" (giới hạn ~3 thiết bị/năm
  của free account).
- 2026-12-02: chuyển từ team **IMIP** (`GXSFH7K2X5`) sang **HD INVESTMENT
  TRADING** (`V88TR24Z7K`) vì chủ tài khoản IMIP chưa đồng ý PLA mới của
  Apple → không đăng ký được bundle ID mới (extension lọc SMS). Đổi team nên
  bundle ID cũng đổi `phoneintel` → `phoneintelhd` (cài thành app mới).
- → Trước đó chuyển sang team **IMIP** (trả phí, đã có sẵn quyền Developer) — build
  thành công ngay.

## Build & cài lên iPhone qua dòng lệnh (đã dùng thành công)

```bash
cd apps/ios
xcodegen generate

# Build cho thiết bị thật (thay device id bằng của bạn, xem qua `xcrun xctrace list devices`)
xcodebuild -project PhoneIntel.xcodeproj -scheme PhoneIntel \
  -destination 'id=<DEVICE_ID>' -allowProvisioningUpdates build

# Cài lên máy
APP_PATH="$(find ~/Library/Developer/Xcode/DerivedData -name PhoneIntel.app -path '*Debug-iphoneos*' | head -1)"
xcrun devicectl device install app --device <DEVICE_ID> "$APP_PATH"

# Mở app
xcrun devicectl device process launch --device <DEVICE_ID> id.vn.tuandv.phoneintelhd
```

Yêu cầu: `DEVELOPMENT_TEAM` trong `project.yml` phải là team ID hợp lệ mà
Apple ID đang đăng nhập trong Xcode (Settings → Apple Accounts) có quyền
truy cập — lấy team ID qua:
```bash
plutil -p ~/Library/Preferences/com.apple.dt.Xcode.plist | grep -B3 -A3 "<tên team>"
```

Nếu vẫn muốn làm qua Xcode GUI thay vì dòng lệnh: mở `PhoneIntel.xcodeproj`,
chọn target → **Signing & Capabilities** → chọn Team, cắm cáp, bấm Run (▶).
Lần đầu trên thiết bị mới, iPhone hỏi **"Untrusted Developer"** — vào
**Cài đặt → Cài đặt chung → VPN & Quản lý thiết bị** để tin cậy.

Sau khi cài: mở app, bấm **"Đồng bộ dữ liệu ngay"**, rồi vào **Cài đặt →
Điện thoại → Chặn cuộc gọi & Nhận diện**, bật **Tra Số VN**.

## Giới hạn của chữ ký Apple ID miễn phí (Personal Team)

Chỉ áp dụng nếu dùng Personal Team thay vì team trả phí như hiện tại:
- App tự hết hạn sau **7 ngày** — cần cắm cáp build lại (chỉ re-sign, vài giây).
- Giới hạn ~3 thiết bị đăng ký/năm, không tự gỡ được qua dòng lệnh.

## Ẩn tin nhắn từ số lạ (Message Filter Extension)

Target `PhoneIntelMessageFilter` (IdentityLookup). iOS chỉ gửi cho extension
các SMS/MMS từ người gửi **không có trong Danh bạ**; extension trả `.junk` →
tin vào mục Rác, không thông báo. Người gửi brandname (có chữ cái, vd.
Vietcombank — nơi gửi OTP) mặc định vẫn cho qua. Cả hai là công tắc ở màn
hình chính: "Lờ tin nhắn từ số lạ" (mặc định BẬT) và "Vẫn nhận tin brandname"
(mặc định BẬT), lưu trong App Group UserDefaults, extension đọc mỗi lần có tin.
Cuộc gọi: công tắc "Nhận diện / chặn cuộc gọi theo danh sách" (mặc định TẮT).
BẬT → Call Directory Extension nạp danh sách đã đồng bộ (nhãn + số bị chặn);
TẮT → extension nạp danh sách rỗng. Đổi công tắc là reload extension ngay. Không lọc được iMessage (giới hạn của Apple) — dùng
toggle hệ thống "Lọc người gửi không xác định".

Bật một lần: **Cài đặt → Ứng dụng → Tin nhắn → Không xác định & Spam → Lọc SMS → Tra Số VN**.

## Đồng bộ dữ liệu

Không có nền tự động (background refresh) trong bản demo này — mở app và
bấm "Đồng bộ dữ liệu ngay" theo nhu cầu. Có thể thêm `BGAppRefreshTask` để
tự đồng bộ định kỳ nếu cần (chưa làm ở bản này).

## Cấu hình

- API export: `https://vn-phone.tuandv.id.vn/api/v1/export/call-directory`
  (sửa trong `PhoneIntel/App/SyncService.swift` nếu deploy nơi khác).
- Bundle ID: `id.vn.tuandv.phoneintelhd` (app), `id.vn.tuandv.phoneintelhd.CallDirectory` (extension).
- App Group: `group.id.vn.tuandv.phoneintelhd` — phải khớp giữa `project.yml`
  và cả 2 file `.entitlements`.
