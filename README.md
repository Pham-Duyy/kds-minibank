# MiniBank

Backend REST API cho một ngân hàng thu nhỏ: quản lý khách hàng, tài khoản, nạp, rút, chuyển tiền nội bộ và tra cứu lịch sử giao dịch. Kèm giao diện web cho khách hàng và nhân viên.

Java 21 · Spring Boot · PostgreSQL 17 · Flyway · Spring Security + JWT · Testcontainers

| Tài liệu | Nội dung |
| :--- | :--- |
| [docs/srs.md](docs/srs.md) | Nghiệp vụ, quy tắc, mô hình dữ liệu, mã lỗi |
| [docs/api-design.md](docs/api-design.md) | Request và response của từng API |
| [CLAUDE.md](CLAUDE.md) | Quy ước kỹ thuật |

Các lệnh dưới đây dùng cho PowerShell, chạy trong thư mục dự án.

## 1. Cần cài sẵn

- Docker Desktop (đang chạy)
- JDK 21, chỉ khi chạy ứng dụng hoặc test bằng Maven. Không cần cài Maven.

## 2. Cấu hình

Tạo file `.env` từ file mẫu:

```powershell
Copy-Item .env.example .env
```

Sinh khóa ký JWT và ghi vào `.env` (chỉ chạy một lần):

```powershell
$b = New-Object byte[] 48; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [IO.File]::AppendAllText("$PWD\.env", "`r`nJWT_SECRET=" + [Convert]::ToBase64String($b) + "`r`n")
```

Mở `.env` và điền các giá trị còn lại:

| Biến | Bắt buộc | Ý nghĩa |
| :--- | :---: | :--- |
| `MINIBANK_DB_USERNAME`, `MINIBANK_DB_PASSWORD` | Có | Tài khoản PostgreSQL |
| `JWT_SECRET` | Có | Khóa ký token, ít nhất 32 ký tự |
| `MINIBANK_ADMIN_USERNAME`, `MINIBANK_ADMIN_PASSWORD` | Lần chạy đầu | Tài khoản `ADMIN` đầu tiên. Thiếu thì ứng dụng vẫn chạy nhưng không ai đăng nhập được |
| `MINIBANK_TELLER_USERNAME`, `MINIBANK_TELLER_PASSWORD` | Không | Tài khoản `TELLER`, chỉ tạo ở profile `dev` |
| `MINIBANK_DB_URL` | Không | Chỉ dùng khi chạy bằng Maven |

Mật khẩu nên chỉ gồm chữ và số: Docker Compose và Spring đọc ký tự đặc biệt trong `.env` (như `$`, `#`, `\`, dấu nháy) theo hai cách khác nhau. **Không commit file `.env`.**

## 3. Chạy bằng Docker

```powershell
docker compose up -d --build
```

Ứng dụng chạy ở `http://localhost:8080` với profile `prod`. Kiểm tra nhanh, kết quả đúng là `401` vì chưa đăng nhập:

```powershell
curl.exe -i http://localhost:8080/accounts/1
```

Xem log:

```powershell
docker compose logs -f minibank-app
```

Dừng hệ thống, dữ liệu vẫn được giữ:

```powershell
docker compose down
```

> `docker compose down -v` **xóa luôn toàn bộ dữ liệu** trong database.

Muốn chạy với profile `dev` (log chi tiết, có tài khoản `TELLER`), thêm dòng `SPRING_PROFILES_ACTIVE=dev` vào `.env` rồi chạy lại lệnh `up`.

## 4. Chạy bằng Maven khi lập trình

Chỉ chạy database trong Docker và mở cổng 5432 cho máy bạn:

```powershell
docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d minibank-db
```

Chạy ứng dụng với profile `dev`:

```powershell
$env:SPRING_PROFILES_ACTIVE='dev'; ./mvnw spring-boot:run
```

Nếu `minibank-app` đang chạy trong Docker, dừng nó trước (`docker compose stop minibank-app`) vì cả hai cùng dùng cổng 8080.

## 5. Bắt đầu sử dụng

1. Đăng nhập bằng tài khoản `ADMIN`: `POST /auth/login`.
2. Đổi mật khẩu khởi tạo: `POST /auth/change-password`. Trước bước này, mọi API khác trả `403 PASSWORD_CHANGE_REQUIRED`.
3. Dùng token mới để đăng ký khách hàng (`POST /customers`), mở tài khoản (`POST /accounts`) và nạp tiền (`POST /accounts/{id}/deposits`).
4. Khách hàng đăng nhập bằng email và mật khẩu tạm, đổi mật khẩu, rồi chuyển tiền: trên giao diện web, hoặc qua API (`POST /transfers`).

Payload của từng API: [docs/api-design.md](docs/api-design.md).

### Giao diện web

Mở `http://localhost:8080` bằng trình duyệt. Mỗi vai trò thấy màn hình của mình:

| Vai trò | Dùng được |
| :--- | :--- |
| Khách hàng | Xem tài khoản, lịch sử giao dịch, chuyển tiền có hiện tên người nhận, danh bạ người nhận |
| Giao dịch viên | Tìm và đăng ký khách, mở tài khoản, nạp, rút tiền, cấp lại mật khẩu tạm cho khách |
| `ADMIN` | Như giao dịch viên, thêm trang tổng quan, nhật ký tài khoản, khóa, mở khóa, đóng tài khoản và quản lý giao dịch viên |

Khách mới đăng nhập bằng email, giao dịch viên bằng tên đăng nhập, cùng mật khẩu tạm được cấp, rồi đặt mật khẩu của mình.

Mật khẩu tạm chỉ hiện một lần, hãy lưu trước khi đóng hộp thoại. Tìm khách bằng số tài khoản, CCCD (nhập đủ chữ số) hoặc họ tên (không cần gõ dấu).

### Quên mật khẩu ADMIN

Chạy lệnh này trên máy đang chạy MiniBank. Hệ thống không cần dừng:

```powershell
docker compose run --rm minibank-app --reset-admin-password
```

Mật khẩu tạm hiện **một lần** ở cuối màn hình và có hạn 24 giờ. Đăng nhập bằng mật khẩu đó rồi đổi mật khẩu (`POST /auth/change-password`). Quá hạn thì chạy lại lệnh. Token `ADMIN` đã cấp trước đó còn dùng được tối đa 30 phút.

Nếu image được build từ bản 1.0.0 thì build lại trước: `docker compose up -d --build`. Bản cũ không có lệnh này và sẽ chạy thành một ứng dụng bình thường; nhấn `Ctrl+C` để thoát.

Nếu chạy bằng Maven, database phải đang chạy như ở mục 4:

```powershell
./mvnw spring-boot:run "-Dspring-boot.run.arguments=--reset-admin-password"
```

### Tạo giao dịch viên

`ADMIN` đã đổi mật khẩu thì tạo được tài khoản `TELLER` trên giao diện web (mục **Giao dịch viên**) hoặc bằng `POST /staff`, ở mọi profile. Response có mật khẩu tạm, hiện một lần, hạn 24 giờ. Khóa người nghỉ việc bằng `PATCH /staff/{id}`. Chi tiết ở [api-design.md](docs/api-design.md).

### Gọi thử bằng Postman

1. Trong Postman, bấm **Import** và chọn file `docs/postman/MiniBank.postman_collection.json`.
2. Mở tab **Variables** của collection MiniBank, điền `adminPassword` bằng mật khẩu `ADMIN` hiện tại.
3. Gửi các request lần lượt từ trên xuống. Token, mã khách hàng và mã tài khoản được lưu tự động.

`ADMIN` phải đổi mật khẩu khởi tạo trước (bước 2 ở trên). Không export hay chia sẻ collection khi đã điền mật khẩu.

## 6. Chạy test

```powershell
./mvnw verify
```

Lệnh này chạy toàn bộ test trên PostgreSQL thật (Testcontainers, cần Docker đang chạy) và báo lỗi nếu độ phủ dòng code của tầng `service` dưới 70%. Báo cáo nằm ở `target/site/jacoco/index.html`.

GitHub Actions chạy cùng lệnh này và build thử image cho mỗi Pull Request.

## 7. Lỗi hay gặp

| Hiện tượng | Cách xử lý |
| :--- | :--- |
| Compose báo `Hay tao file .env` hoặc `Hay dat JWT_SECRET` | Điền biến còn thiếu trong `.env` (mục 2) |
| Log báo `password authentication failed` | Mật khẩu database chỉ được đặt khi tạo volume lần đầu. Dùng lại mật khẩu cũ, hoặc xóa volume nếu không cần dữ liệu |
| Quên mật khẩu `ADMIN` | Cấp lại mật khẩu tạm (mục 5) |
| Log báo `Chua co tai khoan ADMIN` | Điền `MINIBANK_ADMIN_*` rồi chạy lại ứng dụng |
| Chạy bằng Maven báo không kết nối được `localhost:5432` | Chạy database kèm `docker-compose.dev.yml` (mục 4) |
| Cổng 8080 đang bị dùng | Dừng ứng dụng đang chạy bằng cách còn lại (Docker hoặc Maven) |
