# Báo tiền – ứng dụng Android đọc thông báo chuyển/nhận tiền

Kotlin + Jetpack Compose. Dùng `NotificationListenerService` để đọc thông báo của app ngân hàng,
tách số tiền, lưu lại, và đọc to bằng giọng nói.

Menu: **Trang chủ**, **Giao dịch báo cáo**, **Cài đặt** (nghe thử giọng, cấp quyền, danh sách app ngân hàng).

## Cách 1: Build APK bằng GitHub (không cần máy tính cài gì)
1. Tạo repository mới, upload toàn bộ nội dung thư mục này (giữ nguyên thư mục `.github`).
2. Vào tab **Actions** → workflow **Build APK** → chờ chạy xong (vài phút).
3. Mở lần chạy đó, tải mục **Artifacts → bao-tien-apk**, giải nén ra `app-debug.apk`.
4. Chép APK sang điện thoại, cài đặt (cho phép cài từ nguồn không xác định).

## Cách 2: Build bằng Android Studio
Mở thư mục này bằng Android Studio (Koala trở lên), chờ Sync, bấm Run.

## Sau khi cài
1. Vào **Cài đặt → Cấp tất cả quyền** và cho phép từng hộp thoại.
2. Mở **cài đặt truy cập thông báo**, bật cho "Báo tiền".
   Android 13+ với APK cài ngoài Play: nếu công tắc bị mờ, vào *Thông tin ứng dụng → ⋮ → Cho phép cài đặt bị hạn chế*, rồi bật lại.
3. Chọn **Bỏ tối ưu pin** để dịch vụ không bị hệ điều hành tắt.
4. Bấm **Tạo giao dịch thử** để kiểm tra giao diện và giọng đọc.

## Lưu ý
- Ngôn ngữ giao diện, giọng đọc, định dạng ngày và số tiền theo ngôn ngữ của máy. Đã có tiếng Việt và tiếng Anh (máy dùng ngôn ngữ khác sẽ hiện tiếng Anh). Thêm ngôn ngữ: tạo thư mục `app/src/main/res/values-XX/strings.xml`.
- Không có danh sách ngân hàng mặc định: ở **Cài đặt** app liệt kê các app đang cài trên máy, bạn bật công tắc cho app ngân hàng/ví muốn đọc (có nút tự chọn app giống ngân hàng). Nếu app nào không bắt được, bật **Đọc mọi app (thử nghiệm)** để kiểm tra.
- Bộ tách số tiền (`Parser` trong `Core.kt`) dựa vào mẫu như `+1,500,000 VND` hoặc từ khoá "nhận/chuyển". Mỗi ngân hàng có định dạng riêng, nên có thể cần chỉnh theo thông báo thật.
- Chỉ đọc thông báo ngay trên máy của bạn; dữ liệu lưu trong bộ nhớ ứng dụng, không gửi đi đâu.
