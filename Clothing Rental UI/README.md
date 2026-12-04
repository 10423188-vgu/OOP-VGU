### Backend-OOP

### Chuẩn bị lần đầu

1. Cài JDK 17+ và PostgreSQL. PostgreSQL phải đang chạy. `JAVA_HOME` là đường dẫn đến **thư mục JDK** (không phải thư mục `bin`); script sẽ báo nếu chưa tìm thấy JDK.
2. Trong pgAdmin, tạo database tên **`rental`**.
3. Mở Query Tool của database `rental`, chạy file [schema.sql](src/app/shared/db/schema.sql) để tạo bảng. Chỉ cần làm một lần trên mỗi database.

### Mỗi lần chạy

Mở thư mục dự án trong File Explorer, gõ `powershell` vào thanh địa chỉ và nhấn Enter. Trong cửa sổ PowerShell vừa mở, chạy:

```powershell
.\dev.ps1
```

Script tự biên dịch Java, hỏi mật khẩu PostgreSQL nếu cần, rồi chạy server. Khi thấy dòng dưới đây là đã khởi động thành công:

```text
Clothing rental API listening at http://127.0.0.1:8080
```

Mở `http://127.0.0.1:8080/health` để kiểm tra; kết quả là `{"status":"ok"}`. **Giữ cửa sổ PowerShell mở** khi dùng API; nhấn **Ctrl+C** để dừng.

Mặc định server kết nối `localhost:5432/rental` bằng tài khoản PostgreSQL `postgres`. Nếu database hoặc frontend ở địa chỉ khác, đặt biến môi trường **trước khi** chạy script:

```powershell
$env:DB_URL = 'jdbc:postgresql://DIA_CHI_DB:5432/rental'
$env:DB_USER = 'TEN_TAI_KHOAN_DB'
$env:CORS_ORIGIN = 'http://localhost:5173'
.\dev.ps1
```

Chỉ đặt những biến cần thay đổi. `DB_PASSWORD` sẽ được hỏi nếu chưa đặt; `HTTP_PORT` mặc định là `8080`. Server chỉ nghe trên `127.0.0.1` để phát triển cục bộ. Không đưa mật khẩu database lên Git.

## Cấu trúc thư mục

```text
dev.ps1             Lệnh biên dịch và chạy backend
lib/                Driver PostgreSQL và thư viện Gson
src/app/http/       Nhận HTTP request, xử lý JSON
src/app/shared/db/  Kết nối database và schema.sql
src/app/modules/
  user/             Tài khoản và token đăng nhập
  catalog/          Danh mục, quần áo
  rental/           Đơn thuê, kiểm tra số lượng còn
  discount/         Mã giảm giá
  payment/          Ghi nhận thanh toán
  returns/          Ghi nhận trả đồ và phí
```

Luồng xử lý: **HTTP → Controller → Service → Repository → PostgreSQL**.

## Tính năng và API chính

Địa chỉ gốc của API: `http://127.0.0.1:8080`. Request có body dùng `Content-Type: application/json`.

| Nhóm | Tính năng | API chính |
|---|---|---|
| Tài khoản | Đăng ký, đăng nhập, xem/sửa hồ sơ, đổi mật khẩu | `/api/users/register`, `/api/users/login`, `/api/users/me` |
| Xác thực | Cấp lại token, logout, thu hồi phiên | `/api/users/refresh`, `/api/users/logout` |
| Danh mục & quần áo | Xem công khai; admin thêm/sửa | `/api/categories`, `/api/clothing` |
| Số lượng còn | Xem số lượng trống theo ngày | `/api/clothing/{id}/availability?start=YYYY-MM-DD&end=YYYY-MM-DD` |
| Giảm giá | Admin tạo, xem, sửa mã | `/api/discounts` |
| Đơn thuê | Khách tạo/xem/hủy; admin xác nhận | `/api/orders`, `/api/orders/{id}/confirm`, `/api/orders/{id}/cancel` |
| Thanh toán | Admin ghi nhận thủ công; chủ đơn xem | `/api/payments`, `/api/orders/{id}/payments` |
| Trả đồ | Admin ghi nhận trả và phí; chủ đơn xem | `/api/returns`, `/api/orders/{id}/returns` |

API cần đăng nhập dùng header `Authorization: Bearer <accessToken>`. Đăng nhập trả access token và refresh token; gọi `/api/users/refresh` để nhận cặp token mới, `/api/users/logout` để thu hồi phiên. Các tài khoản đăng ký mới có quyền `CUSTOMER`; thao tác quản trị cần quyền `ADMIN`.

Đơn thuê có luồng `PENDING → CONFIRMED → COMPLETED`; đơn `PENDING` có thể hủy thành `CANCELLED`. Server kiểm tra số lượng còn khi tạo đơn, tính tiền theo số ngày thuê và áp dụng mã giảm giá nếu có. Thanh toán hiện là **ghi nhận thủ công**, chưa tích hợp cổng thanh toán.
