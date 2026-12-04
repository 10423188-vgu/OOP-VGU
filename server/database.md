# Tạo database PostgreSQL bằng pgAdmin 4 và kết nối với dự án

Tài liệu này hướng dẫn từng bước, từ lúc mở pgAdmin 4 cho tới khi giao diện Swing đăng nhập được và đọc dữ liệu từ database.

Thứ tự tổng quát:

1. Kiểm tra PostgreSQL đang chạy.
2. Mở pgAdmin 4 và kết nối server.
3. Tạo database `rental`.
4. Chạy `schema.sql` để tạo bảng.
5. (Tùy chọn) Chạy `sample-data.sql` để có dữ liệu mẫu.
6. Chạy backend để kết nối với database.
7. Đăng ký tài khoản quản trị đầu tiên.
8. Mở giao diện và đăng nhập.

> **Hai loại mật khẩu, đừng nhầm.**
>
> - **Master password của pgAdmin**: chỉ để mở khóa pgAdmin, do bạn tự đặt lần đầu mở pgAdmin.
> - **Mật khẩu tài khoản `postgres`**: đặt lúc cài PostgreSQL. Đây là mật khẩu mà `dev.ps1` hỏi.

---

## Bước 1. Kiểm tra PostgreSQL đang chạy

1. Nhấn **Win + R**, gõ `services.msc`, nhấn Enter.
2. Tìm dòng **postgresql-x64-19** (số cuối là phiên bản, máy bạn có thể khác).
3. Cột **Status** phải là **Running**. Nếu chưa chạy, nhấn chuột phải chọn **Start**.

Cách khác là dùng PowerShell:

```powershell
Get-Service *postgres*
```

## Bước 2. Mở pgAdmin 4 và kết nối server

1. Mở **pgAdmin 4** từ Start menu. Lần đầu mở, pgAdmin yêu cầu đặt **master password**; hãy đặt và ghi nhớ mật khẩu này.
2. Ở cây bên trái (**Object Explorer**), mở **Servers**, rồi nhấn vào **PostgreSQL 19**.
3. Nhập **mật khẩu của tài khoản `postgres`**. Có thể tick **Save Password** để lần sau khỏi nhập.
4. Kết nối thành công thì bên dưới hiện ra các mục **Databases**, **Login/Group Roles**, …

> Nếu không thấy server nào: nhấn chuột phải **Servers**, chọn **Register → Server…**
>
> - Tab **General**: Name = `Local`.
> - Tab **Connection**: Host = `localhost`, Port = `5432`, Username = `postgres`, Password = mật khẩu `postgres`.
>
> Nhấn **Save**.

## Bước 3. Tạo database `rental`

1. Nhấn chuột phải vào **Databases**, chọn **Create → Database…**
2. Tab **General**:
   - **Database**: `rental` (viết thường, đúng chính tả; backend mặc định tìm tên này)
   - **Owner**: `postgres`
3. Nhấn **Save**. Trong **Databases** sẽ xuất hiện `rental`.

Cách khác là mở Query Tool trên database `postgres` rồi chạy:

```sql
CREATE DATABASE rental;
```

## Bước 4. Tạo bảng bằng `schema.sql`

1. Nhấn vào database **rental** để chọn nó. **Quan trọng:** phải chọn `rental`, không phải `postgres`.
2. Mở menu **Tools → Query Tool**, hoặc nhấn chuột phải vào `rental` và chọn **Query Tool**. Thanh tiêu đề tab phải ghi `rental/postgres@PostgreSQL 19`.
3. Trong Query Tool, nhấn biểu tượng **Open File** (hình thư mục 📂), rồi chọn file trong dự án:
   ```text
   OOP-VGU\server\src\app\shared\db\schema.sql
   ```
4. Nhấn **Execute script** (nút ▶) hoặc phím **F5**.
5. Ô **Messages** bên dưới báo `COMMIT` / `Query returned successfully` là xong.
6. Kiểm tra: mở **rental → Schemas → public → Tables**, nhấn chuột phải **Tables** và chọn **Refresh**. Phải có **11 bảng**:

| Bảng                                    | Chứa gì                                                           |
| --------------------------------------- | ----------------------------------------------------------------- |
| `users`                                 | Tài khoản nhân viên (`ADMIN`, `STAFF`, `STAFF_PENDING`)            |
| `customers`                             | Hồ sơ khách thuê do nhân viên nhập tại quầy                      |
| `auth_sessions`, `auth_refresh_history` | Phiên đăng nhập, token                                            |
| `categories`                            | Danh mục quần áo                                                  |
| `clothing_items`                        | Quần áo cho thuê: tên, size, màu, giá/ngày, số lượng tồn          |
| `discounts`                             | Mã giảm giá                                                       |
| `rental_orders`                         | Đơn thuê: khách, ngày nhận, ngày trả, tổng tiền, trạng thái       |
| `rental_items`                          | Từng món trong một đơn thuê                                       |
| `payments`                              | Thanh toán                                                        |
| `return_records`                        | Ghi nhận trả đồ, phí trễ hạn, phí hư hỏng                         |

`schema.sql` dùng `CREATE TABLE IF NOT EXISTS`, nên chạy lại cũng không mất dữ liệu.

## Bước 5. (Tùy chọn) Nạp dữ liệu mẫu

Bước này thêm 5 danh mục, 6 bộ quần áo (C001–C006) và 2 khách hàng (Mai Nguyen, An Le).

1. Vẫn trong Query Tool của database **rental**, nhấn **Open File** và chọn:
   ```text
   OOP-VGU\server\src\app\shared\db\sample-data.sql
   ```
2. Nhấn **F5**.
3. Kiểm tra bằng cách xóa nội dung Query Tool, gõ lệnh sau rồi nhấn **F5**:
   ```sql
   SELECT clothing_id, name, size, rental_price, stock_quantity FROM clothing_items;
   ```

File này chạy lại nhiều lần cũng không bị trùng dữ liệu.

> Admin cũng có thể mở màn **Inventory** trong giao diện để thêm danh mục, trang phục, giá và số lượng tồn. Không bắt buộc chạy SQL để thêm hàng.

## Bước 6. Chạy backend để kết nối với database

Backend đọc thông tin kết nối từ biến môi trường. Mặc định là:

| Thông số  | Giá trị mặc định                          | Đổi bằng biến |
| --------- | ----------------------------------------- | ------------- |
| Địa chỉ   | `jdbc:postgresql://localhost:5432/rental` | `DB_URL`      |
| Tài khoản | `postgres`                                | `DB_USER`     |
| Mật khẩu  | hỏi khi chạy                              | `DB_PASSWORD` |

Nếu bạn làm đúng các bước trên (máy local, port 5432, database `rental`, user `postgres`) thì **không cần đặt biến nào**. Mở PowerShell trong thư mục dự án và chạy:

```powershell
.\server\dev.ps1
```

Nhập **mật khẩu tài khoản `postgres`** khi được hỏi. Thành công khi thấy:

```text
Clothing rental API listening at http://127.0.0.1:8080
```

Kiểm tra trong một PowerShell khác:

```powershell
curl.exe http://127.0.0.1:8080/health
```

Kết quả `{"status":"ok"}` nghĩa là backend đang chạy. **Giữ cửa sổ backend mở** trong lúc dùng giao diện.

Nếu database ở chỗ khác (tên khác, port khác, user khác), đặt biến **trước khi** chạy:

```powershell
$env:DB_URL  = 'jdbc:postgresql://localhost:5433/ten_database'
$env:DB_USER = 'ten_tai_khoan'
.\server\dev.ps1
```

> **Database tạo từ `schema.sql` phiên bản cũ?** Không cần xóa dữ liệu. Khi khởi động, backend chuyển các hồ sơ khách cũ sang bảng `customers`, giữ nguyên mã khách trong đơn thuê, và chuyển tài khoản đăng nhập cũ sang mô hình nhân viên.

## Bước 7. Đăng ký tài khoản quản trị đầu tiên

Giao diện dành cho nhân viên. Tài khoản đăng ký đầu tiên là **ADMIN**; các tài khoản đăng ký sau có trạng thái `STAFF_PENDING`. Admin duyệt các tài khoản đó tại màn **Staff**, rồi nhân viên có thể đăng nhập với quyền `STAFF`. Khách thuê không đăng ký tài khoản; nhân viên thêm khách ở màn **Customers**.

**7.1. Đăng ký tài khoản.** Mở PowerShell thứ hai (backend vẫn đang chạy), đổi email và mật khẩu theo ý bạn (mật khẩu 8–128 ký tự):

```powershell
$body = @{ fullName = 'Quan tri vien'; email = 'admin@rental.local'; password = 'DoiMatKhauNay123' } | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri 'http://127.0.0.1:8080/api/users/register' -ContentType 'application/json' -Body $body
```

Kết quả đăng ký đầu tiên hiện `role : ADMIN`. Tài khoản tiếp theo hiện `role : STAFF_PENDING` cho đến khi được duyệt.

**7.2. Duyệt nhân viên:** admin đăng nhập, mở **Staff**, chọn tài khoản `STAFF_PENDING` rồi nhấn **Approve staff**. Không cần sửa role trực tiếp trong pgAdmin.

## Bước 8. Mở giao diện và đăng nhập

```powershell
cd client
.\Run-Windows.cmd
```

Nhập email và mật khẩu nhân viên ở bước 7. Sau khi đăng nhập, góc dưới bên phải hiện `Signed in as admin@rental.local · http://127.0.0.1:8080`, nghĩa là giao diện đã kết nối backend.

Thử kết nối: thêm một khách ở màn hình **Customers**, rồi vào pgAdmin chạy

```sql
SELECT customer_id, full_name, phone FROM customers ORDER BY customer_id;
```

Khách vừa thêm sẽ có trong bảng `customers`. Mã `CU005` trên giao diện tương ứng với `customer_id = 5`.

## Xem và sửa dữ liệu trong pgAdmin

- **Xem nhanh một bảng:** mở **rental → Schemas → public → Tables**, nhấn chuột phải vào bảng và chọn **View/Edit Data → All Rows**.
- **Câu truy vấn hữu ích:**

```sql
-- Đơn thuê kèm tên khách
SELECT o.order_id, u.full_name, o.rental_date, o.expected_return_date, o.total_price, o.order_status
FROM rental_orders o JOIN customers u ON u.customer_id = o.customer_id
ORDER BY o.order_id DESC;

-- Món của các đơn đã xác nhận nhưng chưa được trả
SELECT ci.clothing_id, ci.name, SUM(ri.quantity) AS dang_thue
FROM rental_items ri
JOIN rental_orders o ON o.order_id = ri.order_id
JOIN clothing_items ci ON ci.clothing_id = ri.clothing_id
LEFT JOIN return_records rr ON rr.rental_item_id = ri.rental_item_id
WHERE o.order_status = 'CONFIRMED' AND rr.return_id IS NULL
GROUP BY ci.clothing_id, ci.name;

-- Ẩn một bộ quần áo khỏi Catalog (không xóa để giữ lịch sử thuê)
UPDATE clothing_items SET active = FALSE WHERE clothing_id = 6;
```

## Lỗi thường gặp

| Thông báo                                               | Nguyên nhân                                                     | Cách sửa                                                                                                            |
| ------------------------------------------------------- | --------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------- |
| `password authentication failed for user "postgres"`    | Sai mật khẩu `postgres` khi chạy `dev.ps1`                      | Chạy lại và nhập đúng mật khẩu đặt lúc cài PostgreSQL (không phải master password pgAdmin).                         |
| `database "rental" does not exist`                      | Chưa tạo database hoặc gõ sai tên                               | Làm lại Bước 3.                                                                                                     |
| `relation "users" does not exist`                       | Chưa chạy `schema.sql`, hoặc chạy nhầm trên database `postgres` | Làm lại Bước 4, nhớ chọn đúng database `rental`.                                                                    |
| `Connection to localhost:5432 refused`                  | PostgreSQL chưa chạy hoặc dùng port khác                        | Làm lại Bước 1; nếu port khác thì đặt `DB_URL`.                                                                     |
| `JDK 17+ not found`                                     | Chưa đặt `JAVA_HOME`                                            | Đặt `JAVA_HOME` trỏ tới thư mục JDK (ví dụ `C:\Program Files\Java\jdk-26...`).                                      |
| `Address already in use`                                | Port 8080 đang bị chiếm (thường do backend cũ chưa tắt)         | Tắt cửa sổ backend cũ, hoặc đặt `$env:HTTP_PORT` khác cho backend và `$env:RENTAL_API_URL` tương ứng cho giao diện. |
| Giao diện báo `Cannot reach the backend`                | Backend chưa chạy                                               | Chạy `.\server\dev.ps1` trước rồi mở giao diện.                                                                     |
| Giao diện báo tài khoản đang chờ duyệt                   | Tài khoản nhân viên có trạng thái `STAFF_PENDING`               | Admin mở màn **Staff** và nhấn **Approve staff**.                                                                    |
| Giao diện báo `The email or password is incorrect`      | Sai email/mật khẩu                                              | Kiểm tra lại; email không phân biệt hoa thường.                                                                     |
| `This customer has rental orders and cannot be deleted` | Khách đã có đơn thuê                                            | Đây là chủ ý, để giữ lịch sử thuê. Chỉ sửa thông tin khách, không xóa.                                              |
| Catalog trống                                           | Chưa có quần áo đang bật trong `clothing_items`                 | Chạy Bước 5 hoặc nhờ admin thêm/bật hàng ở màn **Inventory**.                                                       |

## Làm lại database từ đầu

> ⚠️ Cách này **xóa toàn bộ dữ liệu** trong database `rental`.

1. Tắt backend (Ctrl+C) và đóng giao diện.
2. Trong pgAdmin, nhấn chuột phải **rental**, chọn **Delete (Force)** (bản cũ ghi là **Drop/Delete**), rồi xác nhận.
3. Làm lại từ **Bước 3** tới **Bước 7**.
