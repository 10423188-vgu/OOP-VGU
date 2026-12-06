# Clothing Rental System

Hệ thống cho thuê trang phục gồm hai phần chạy cùng nhau:

| Phần                            | Thư mục   | Vai trò                                                                             |
| ------------------------------- | --------- | ----------------------------------------------------------------------------------- |
| **Backend** (Java + PostgreSQL) | `server/` | REST API, lưu toàn bộ dữ liệu vào database `rental`.                                |
| **Giao diện** (Java Swing)      | `client/` | Màn hình cho nhân viên cửa hàng: danh mục, khách hàng, tạo phiếu thuê, sổ thuê–trả. |

```text
ClothingRentalUI (Swing)  ──HTTP/JSON──▶  ApiServer :8080  ──JDBC──▶  PostgreSQL (database "rental")
```

Giao diện **không tự lưu dữ liệu**. Mọi thao tác (thêm/sửa/xóa khách, tạo phiếu thuê, ghi nhận trả đồ) đều gọi API, và backend ghi vào PostgreSQL. Đóng giao diện rồi mở lại vẫn thấy đủ dữ liệu.

## 1. Chuẩn bị lần đầu

1. Cài **JDK 17+** (kiểm tra bằng `java -version`) và **PostgreSQL** kèm **pgAdmin 4**. Biến `JAVA_HOME` phải trỏ tới **thư mục JDK**, không phải thư mục `bin`.
2. Chuẩn bị database `rental` theo **một trong hai cách**:
   - **Cách A: nạp dataset có sẵn (nhanh nhất).** Tạo database trống `rental` rồi nạp [rental_dataset.sql](rental_dataset.sql), xem mục 1.1. File đã có đủ 11 bảng, dữ liệu demo và tài khoản đăng nhập.
   - **Cách B: tạo từ đầu.** Làm theo **[server/database.md](server/database.md)** để tạo database `rental`, chạy `schema.sql`, (tùy chọn) nạp `sample-data.sql`, rồi đăng ký tài khoản **ADMIN** đầu tiên.

### 1.1. Nạp `rental_dataset.sql`

Mở PowerShell ở thư mục `OOP-VGU` (đổi `19` thành phiên bản PostgreSQL trên máy):

```powershell
$bin = "C:\Program Files\PostgreSQL\19\bin"
& "$bin\psql.exe" -h localhost -U postgres -c "CREATE DATABASE rental"
& "$bin\psql.exe" -h localhost -U postgres -d rental -f rental_dataset.sql
```

Hoặc dùng pgAdmin 4: tạo database `rental` (Bước 3 trong `database.md`), mở **Query Tool** trên `rental`, nhấn **Open File** chọn `rental_dataset.sql`, rồi nhấn **F5**.

> Chỉ nạp vào database **trống**. Không chạy `schema.sql` trước, vì dataset tự tạo bảng và sẽ báo lỗi nếu bảng đã có.

| Bảng                            | Số dòng | Nội dung                                                                            |
| ------------------------------- | ------- | ----------------------------------------------------------------------------------- |
| `users`                         | 2       | 1 admin, 1 nhân viên                                                                |
| `customers`                     | 7       | Khách thuê nhập tại quầy                                                            |
| `categories`, `clothing_items`  | 7, 8    | Danh mục và trang phục, gồm cả 6 món của `sample-data.sql`                          |
| `discounts`                     | 3       | `WELCOME10`, `TET2027` đang dùng; `SUMMER26` đã tắt                                 |
| `rental_orders`, `rental_items` | 6, 8    | Đủ 4 trạng thái: 2 `COMPLETED`, 2 `CONFIRMED`, 1 `PENDING`, 1 `CANCELLED`           |
| `payments`                      | 11      | Cọc, tiền thuê (có đơn mới trả một nửa), phí hư hỏng, hoàn cọc                      |
| `return_records`                | 3       | 2 món trả tốt, 1 món `DAMAGED` có phí 50.000 VND (tồn kho món đó đã giảm tương ứng) |

Tài khoản đăng nhập có sẵn trong dataset:

| Vai trò | Email                     | Mật khẩu         |
| ------- | ------------------------- | ---------------- |
| `ADMIN` | `admin@vgu.edu.vn`        | `Hello1234`      |
| `STAFF` | `staff.demo@rental.local` | `StaffDemo2026!` |

Bảng `auth_sessions` và `auth_refresh_history` được để trống có chủ ý: token đăng nhập không được đưa vào dataset.

## 2. Chạy dự án bằng terminal

Cần **hai terminal PowerShell** chạy cùng lúc: một cho backend, một cho giao diện. Trong VS Code, mở thư mục `OOP-VGU`, vào **Terminal → New Terminal**; muốn mở terminal thứ hai thì bấm nút **+** ở góc phải khung Terminal. Terminal mới mở sẵn ở thư mục `OOP-VGU`, nên các lệnh dưới đây chép vào là chạy được.

**Terminal 1: backend** (giữ terminal này mở, nhấn **Ctrl+C** để dừng):

```powershell
.\server\dev.ps1
```

Script tự biên dịch Java và hỏi mật khẩu PostgreSQL. Khi thấy dòng sau là backend đã chạy:

```text
Clothing rental API listening at http://127.0.0.1:8080
```

Kiểm tra nhanh bằng lệnh `curl.exe http://127.0.0.1:8080/health`, kết quả đúng là `{"status":"ok"}`.

**Terminal 2: giao diện** (mở terminal **mới**; terminal 1 đang bận chạy backend nên không gõ lệnh được nữa):

```powershell
cd client
.\Run-Windows.cmd
```

`Run-Windows.cmd` ưu tiên chạy `target\ClothingRentalUI.jar` (bản build mới nhất), nếu không có thì chạy `ClothingRentalUI.jar`. Cửa sổ **Sign in** hiện ra; có thể chuyển sang **Register** để tạo tài khoản nhân viên. Tài khoản đầu tiên là `ADMIN`; tài khoản tiếp theo ở trạng thái chờ cho đến khi admin duyệt tại màn **Staff**. Khách thuê do nhân viên nhập ở màn **Customers**, không đăng nhập.

### Build lại giao diện sau khi sửa code

```powershell
cd client
New-Item -ItemType Directory -Force .\target\classes | Out-Null
$javaSources = (Get-ChildItem .\src\main\java -Recurse -Filter *.java -File).FullName
javac --release 17 -encoding UTF-8 -d .\target\classes $javaSources
if ($LASTEXITCODE -eq 0) {
    jar --create --file .\target\ClothingRentalUI.jar --main-class rental.Main -C .\target\classes .
}
```

Nếu dùng Maven: `mvn package` (JAR nằm ở `target/ClothingRentalUI.jar`). Trong IntelliJ: **File → Open** thư mục `client`, chọn SDK là JDK 17, rồi chạy `rental.Main`.

### Biến môi trường (tùy chọn)

Đặt **trước khi** chạy lệnh, chỉ đặt biến cần thay đổi:

| Biến             | Dùng cho                       | Mặc định                                  |
| ---------------- | ------------------------------ | ----------------------------------------- |
| `DB_URL`         | Backend                        | `jdbc:postgresql://localhost:5432/rental` |
| `DB_USER`        | Backend                        | `postgres`                                |
| `DB_PASSWORD`    | Backend                        | Hỏi khi chạy `server/dev.ps1`             |
| `HTTP_PORT`      | Backend                        | `8080`                                    |
| `CORS_ORIGIN`    | Backend (frontend web, nếu có) | `http://localhost:5173`                   |
| `RENTAL_API_URL` | Giao diện                      | `http://127.0.0.1:8080`                   |

Ví dụ: `$env:HTTP_PORT = '9090'` cho backend và `$env:RENTAL_API_URL = 'http://127.0.0.1:9090'` cho giao diện. Backend chỉ nghe trên `127.0.0.1` để phát triển cục bộ. **Không đưa mật khẩu database lên Git.**

## 3. Sử dụng giao diện

| Màn hình          | Làm được gì                                                                                                    |
| ----------------- | -------------------------------------------------------------------------------------------------------------- |
| **Catalog**       | Xem quần áo trong `clothing_items` (đang `active`), lọc, xem còn trống hôm nay hay không, thêm vào phiếu nháp. |
| **Customers**     | Tìm khách; **thêm**, **sửa** (Edit), **xóa** (Delete) khách; chọn khách cho phiếu thuê.                        |
| **Staff**         | Admin xem và duyệt tài khoản nhân viên mới.                                                                    |
| **Inventory**     | Admin thêm danh mục, thêm/sửa trang phục, giá và số lượng tồn; ẩn món ngừng cho thuê.                          |
| **Discounts**     | Admin tạo, sửa, bật/tắt mã giảm giá theo phần trăm.                                                            |
| **New rental**    | Chọn khách, số lượng từng món, ngày trả và mã giảm giá; xem báo giá rồi xác nhận đơn.                          |
| **Rental ledger** | Xác nhận/hủy đơn chờ, ghi nhận trả từng dòng hàng, phí, tiền thuê, cọc và hoàn cọc.                            |

Mã hiển thị lấy từ khóa chính trong database: `C001` là `clothing_items.clothing_id = 1`, `CU001` là `customers.customer_id = 1`, `R001` là `rental_orders.order_id = 1`.

**Quy tắc ở màn hình Customers:**

- Số điện thoại có 10 số, bắt đầu bằng 0, hoặc viết dạng `+84`. Backend tự đổi `+84 900 000 003` thành `0900000003`.
- Hai khách không được trùng số điện thoại.
- Chọn một dòng rồi nhấn **Edit** để sửa trong khung bên phải. **Save changes** sẽ lưu, **Cancel** sẽ hủy.
- **Delete** hỏi xác nhận trước khi xóa. Khách đã có đơn thuê thì **không xóa được**, để giữ lịch sử thuê.

**Demo nhanh** (dùng được cả với `rental_dataset.sql` lẫn `sample-data.sql`; mã `C0xx` của món đồ khác nhau giữa hai cách nên chọn theo tên):

| Bước              | Thao tác                                                                              | Kết quả                                                                                        |
| ----------------- | ------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------- |
| 1 · Catalog       | Chọn **Silk slip dress**, nhấn **Add to rental**.                                     | Phiếu nháp có 1 món, 180.000 VND/ngày.                                                         |
| 2 · Customers     | Nhập **Linh Tran** và **0900000009**, nhấn **Save customer**, rồi **Use for rental**. | Khách mới được lưu vào bảng `customers`; New rental mở với khách đó.                           |
| 3 · New rental    | Đặt **Return due** sau hôm nay đúng hai ngày, nhấn **Confirm rental**.                | 3 ngày × 180.000 = **540.000 VND**. Đơn `R00x · Open` được lưu; món đồ chuyển sang **Rented**. |
| 4 · Rental ledger | Chọn đơn, nhấn **Record item return**, chọn tình trạng **GOOD** và nhập phí nếu có.   | Đơn chuyển **Returned**, món đồ trở lại **Available**.                                         |

Tính tiền: tính cả ngày nhận và ngày trả, nên thuê và trả trong cùng một ngày vẫn tính 1 ngày. Backend là nơi tính tổng tiền cuối cùng.

Số lượng trống được kiểm tra theo khoảng ngày khi thêm vào phiếu và khi lưu. Đơn đã xác nhận giữ hàng cho đến lúc ghi nhận trả, kể cả quá hạn. Hàng **DAMAGED** hoặc **LOST** bị trừ khỏi tồn kho; admin có thể chỉnh lại tồn sau khi sửa chữa hoặc nhập hàng mới. Một dòng thuê có số lượng nhiều sẽ được trả cùng lúc.

Thanh toán là ghi nhận thủ công tại quầy: tiền thuê và phí không thể ghi quá số phải thu; cọc chỉ thu khi đơn đang mở và chỉ hoàn sau khi đã trả đủ hàng. Phí trễ/hư hỏng do nhân viên nhập khi nhận trả. Chưa có tích hợp ngân hàng hoặc tự động tính phí trễ.

## 4. Cấu trúc thư mục

```text
rental_dataset.sql          Dataset PostgreSQL: cấu trúc 11 bảng và dữ liệu demo
server/
  dev.ps1                   Biên dịch và chạy backend
  BACKEND_PRESENTATION_NOTES.pdf  Ghi chú thuyết trình phần backend
  database.md               Hướng dẫn tạo database bằng pgAdmin 4
  lib/                      Driver PostgreSQL và thư viện Gson
  src/app/http/             Nhận HTTP request, xử lý JSON
  src/app/shared/db/        Kết nối database, schema.sql, sample-data.sql
  src/app/modules/          Tài khoản, khách hàng, danh mục, đơn thuê, giảm giá, thanh toán, trả đồ
client/
  Run-Windows.cmd           Chạy giao diện
  pom.xml                   Cấu hình Maven
  src/main/java/rental/     Mã nguồn Java Swing
  report/                   Báo cáo PDF của bản demo cũ, giữ lại để tham khảo
```

Luồng xử lý trong backend: **HTTP → Controller → Service → Repository → PostgreSQL**.

## 5. API

Địa chỉ gốc: `http://127.0.0.1:8080`. Request có body dùng `Content-Type: application/json`. API cần đăng nhập dùng header `Authorization: Bearer <accessToken>`.

| Nhóm                | Tính năng                                                        | API chính                                                            |
| ------------------- | ---------------------------------------------------------------- | -------------------------------------------------------------------- |
| Tài khoản nhân viên | Đăng ký, đăng nhập, duyệt nhân viên, xem/sửa hồ sơ, đổi mật khẩu | `/api/users/register`, `/api/users/login`, `/api/users/staff`        |
| Xác thực            | Cấp lại token, logout, thu hồi phiên                             | `/api/users/refresh`, `/api/users/logout`                            |
| Khách thuê (STAFF)  | Xem, thêm, sửa, xóa hồ sơ khách tại quầy                         | `GET/POST /api/customers`, `PUT/DELETE /api/customers/{id}`          |
| Danh mục & quần áo  | Xem công khai; admin thêm/sửa                                    | `/api/categories`, `/api/clothing`                                   |
| Số lượng còn        | Xem số lượng trống theo ngày                                     | `/api/clothing/{id}/availability?start=YYYY-MM-DD&end=YYYY-MM-DD`    |
| Giảm giá            | Admin tạo, xem, sửa mã                                           | `/api/discounts`                                                     |
| Đơn thuê            | Nhân viên tạo/xem/xác nhận/hủy đơn cho khách (`customerId`)      | `/api/orders`, `/api/orders/{id}/confirm`, `/api/orders/{id}/cancel` |
| Thanh toán          | Nhân viên ghi nhận thủ công                                      | `/api/payments`, `/api/orders/{id}/payments`                         |
| Trả đồ              | Nhân viên ghi nhận trả và phí                                    | `/api/returns`, `/api/orders/{id}/returns`                           |

- Access token sống 15 phút, refresh token sống 30 ngày. Giao diện tự gọi `/api/users/refresh` khi access token hết hạn.
- `ADMIN` duyệt nhân viên và quản lý danh mục; `STAFF` xử lý khách, đơn, thanh toán và trả đồ. Tài khoản mới sau admin ở trạng thái `STAFF_PENDING` cho tới khi được duyệt.
- Khách thuê nằm trong bảng `customers`, chỉ có hồ sơ liên hệ và **không đăng nhập**.
- Đơn thuê đi theo luồng `PENDING → CONFIRMED → COMPLETED`; đơn `PENDING` có thể hủy thành `CANCELLED`. Giao diện hiển thị lần lượt là _Pending_, _Open_, _Returned_, _Cancelled_.
- Server kiểm tra số lượng còn khi tạo đơn, tính tiền theo số ngày và áp dụng mã giảm giá nếu có. Thanh toán hiện là **ghi nhận thủ công**, chưa tích hợp cổng thanh toán.

## 6. Báo cáo

Báo cáo dự án được nộp riêng, không nằm trong repo này.

Thư mục `client/report` chỉ chứa báo cáo PDF của bản demo cũ, chưa có các màn Inventory, Discounts, Staff, thanh toán và trả từng món.
