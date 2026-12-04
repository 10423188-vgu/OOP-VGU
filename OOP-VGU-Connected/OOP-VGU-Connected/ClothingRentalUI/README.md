# Clothing Rental System · Java Swing UI (Connected to Backend API)

Giao diện Java Swing kết nối trực tiếp tới Backend REST API (`http://127.0.0.1:8080`) và PostgreSQL mà **không cần sửa bất kỳ file nào của Backend**.

## 1. Chuẩn bị trước khi chạy UI

1. Cài **JDK 17+** và **PostgreSQL**, chạy `src/app/shared/db/schema.sql` trong database `rental`.
2. Khởi động Backend ở thư mục gốc dự án:
   ```powershell
   .\dev.ps1
   ```
   Đảm bảo `http://127.0.0.1:8080/health` trả về `{"status":"ok"}`.
3. (Khuyến nghị) Mở `ClothingRentalUI/seed.sql` trong pgAdmin để thêm danh mục và trang phục mẫu.
   - Đăng ký tài khoản `admin@shop.local` trên UI (tab **Register Customer**), sau đó chạy dòng `UPDATE users SET role = 'ADMIN' WHERE email = 'admin@shop.local';` trong `seed.sql` để có tài khoản quản trị.

## 2. Chạy trên Windows

Nhấp đúp **`Run-Windows.cmd`** trong thư mục `ClothingRentalUI`. Script tự động biên dịch mã nguồn Java 17 kèm `lib\gson-2.15.0.jar` và mở ứng dụng.

Hoặc mở dự án trong **IntelliJ IDEA** (chọn `ClothingRentalUI/pom.xml` làm Maven project) và chạy `rental.Main`.

## 3. Luồng sử dụng chuẩn với Backend

1. **Đăng ký / Đăng nhập (`CUSTOMER`)**: Vào tab **Register Customer** (hoặc màn hình **Account**) tạo tài khoản khách hàng và đăng nhập.
2. **Chọn đồ & Đặt đơn (`Catalog` → `New rental`)**: Chọn trang phục, chọn ngày nhận/trả (`YYYY-MM-DD`), bấm **Confirm rental** → hệ thống gọi `POST /api/orders` tạo đơn trạng thái `PENDING`.
3. **Quản trị (`ADMIN`)**: Bấm nút tài khoản ở góc trên phải để đăng nhập bằng tài khoản `ADMIN`, vào **Rental ledger**:
   - **Confirm order** (`POST /api/orders/{id}/confirm`) → chuyển đơn sang `CONFIRMED`.
   - **Record payment** (`POST /api/payments`) → ghi nhận thanh toán.
   - **Mark returned** (`POST /api/returns`) → ghi nhận trả từng món; khi trả đủ, đơn tự động chuyển `COMPLETED`.
   - Tại **Catalog**, tài khoản `ADMIN` có nút **+ Add garment** (`POST /api/clothing`) để thêm đồ mới.
