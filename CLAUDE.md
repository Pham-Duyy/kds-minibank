# CLAUDE.md — Quy ước kỹ thuật & Quy trình phát triển MiniBank

> **Nguồn sự thật duy nhất (Single Source of Truth):**
> - Nghiệp vụ, Use Case (`UC-01`–`UC-23`), Quy tắc (`BR-01`–`BR-20`), Mô hình dữ liệu & Mã lỗi: đọc **[docs/srs.md](docs/srs.md)** (SRS v3.7).
> - Chi tiết payload API bổ sung: xem **[docs/api-design.md](docs/api-design.md)**.
> - Không tự đoán nghiệp vụ ngoài SRS; nếu có điểm chưa rõ, dừng lại hỏi user.

---

## 1. Tech Stack & Cấu trúc package

- **Stack:** Java 21 (LTS), Spring Boot, Spring Data JPA, Hibernate, PostgreSQL 17, Flyway, Spring Security + JWT + BCrypt, Bean Validation, Maven Wrapper (`./mvnw` / `mvnw.cmd`).
- **Package gốc:** `com.kds.minibank` (`controller/`, `service/`, `repository/`, `entity/`, `dto/`, `exception/`, `config/`).

---

## 2. Kiến trúc phân lớp (Strict Layering)

- **`Controller`**: Chỉ nhận JSON, validate DTO (`@Valid`), gọi `Service`, trả DTO + HTTP status. **Cấm** chứa logic nghiệp vụ hoặc gọi thẳng `Repository`.
- **`Service`**: Áp dụng `BR-01`–`BR-20`, quản lý `@Transactional` và khóa bản ghi. **Cấm** biết về HTTP (`HttpStatus`, `HttpServletRequest`).
- **`Repository`**: Chỉ đọc/ghi qua Spring Data JPA & Pessimistic Lock. **Cấm** quyết định nghiệp vụ.
- **`GlobalExceptionHandler`**: Chuyển mọi lỗi thành `{ status, errorCode, message, timestamp }`. **Cấm** trả stack trace. Phải bắt `DataIntegrityViolationException` (lỗi `UNIQUE` đồng thời) và đổi sang HTTP `409` tương ứng, không bao giờ để ra `500`.

---

## 3. Quy chuẩn kỹ thuật BẮT BUỘC

1. **Tiền tệ:** Dùng `long` (Java) / `BIGINT` (PostgreSQL), đơn vị VND. **Cấm** `double` / `float`.
2. **Thời gian:** DB dùng `TIMESTAMPTZ`, Java dùng `Instant`, cấu hình `spring.jpa.properties.hibernate.jdbc.time_zone=UTC`. Ngày/tháng nghiệp vụ (`BR-07`, `UC-09`) tính theo **`Asia/Ho_Chi_Minh`**.
3. **Khóa bản ghi (`BR-16`):**
   - Mọi thao tác ghi lên `account` (nạp, rút, chuyển, khóa/mở/đóng) phải `SELECT ... FOR UPDATE` (`@Lock(LockModeType.PESSIMISTIC_WRITE)`) **trước**, rồi mới kiểm tra điều kiện trên dữ liệu đã khóa (tránh *check-then-act*).
   - Khóa nhiều tài khoản theo **`id` tăng dần** (tránh *deadlock*).
   - Mở tài khoản (`UC-04`): khóa bản ghi `customer` trước khi đếm số tài khoản chưa đóng.
   - Đổi, cấp lại mật khẩu, khóa nhân viên (`UC-13`, `UC-14`, `UC-17`, `UC-18`): khóa bản ghi `app_user` trước khi kiểm tra mật khẩu hiện tại.
   - Đổi trạng thái (`UC-11`, `UC-12`) chỉ qua `AccountStatusService`, để luôn có nhật ký `account_status_log` (`BR-13`). Field nhận từ JSON không dùng kiểu enum trực tiếp, vì Jackson đọc số `2` thành giá trị thứ ba.
   - Bổ sung `@Version` trên `Account` làm lớp bảo vệ thứ hai chống *lost update*.
4. **Sổ cái & Sao kê:** Mọi giao dịch ghi vào `account_transaction` + `account_entry` (`balance_after`). Sao kê (`UC-09`) đọc từ `account_entry` và sắp xếp theo **`id DESC`**.
5. **Idempotency (`BR-08`):** Bắt buộc header `Idempotency-Key` cho nạp, rút, chuyển. `request_hash` băm SHA-256 trên **loại giao dịch + DTO đã parse + id tài khoản trên URL**. Tra key trước khi khóa **và tra lại ngay sau khi khóa** tài khoản, trước khi kiểm tra trạng thái, số dư. Nếu 2 request trùng key đến đồng thời bị DB chặn `UNIQUE(created_by, idempotency_key)`, đọc lại kết quả của request đầu trong **transaction mới** (`Propagation.REQUIRES_NEW`).
6. **Xác thực & phân quyền:**
   - Vai trò (SRS 2.3) khai báo ở `SecurityConfig`; thêm API mới phải thêm vai trò ở đó **và** ở bảng trong `AuthorizationTest`.
   - Quyền sở hữu kiểm tra ở `Service`: xem dữ liệu dùng `AccountAccessGuard`, chuyển tiền dùng `TransferService`. Không tồn tại và không phải của mình phải trả cùng một lỗi.
   - Tên khách trả cho khách khác (`UC-22`, `UC-23`) phải qua `NameMasker`; **cấm** kèm trạng thái tài khoản, email hay số dư.
   - `Service` lấy người gọi qua `CurrentUserProvider` (đọc từ JWT), không đụng tới `SecurityContext`.
   - Nhân viên bị khóa (`BR-20`) bị chặn ở `SecurityConfig`: mỗi request của `TELLER` hỏi lại trạng thái trong database. Chỉ tạo và khóa được `TELLER`; **cấm** tạo thêm `ADMIN` qua API.
   - `JWT_SECRET` đọc từ biến môi trường, ít nhất 32 byte; thiếu thì ứng dụng không khởi động.
7. **Flyway & Khởi tạo nhân viên:**
   - Flyway chỉ tạo cấu trúc (bảng, index, sequence). **Cấm** đưa mật khẩu hoặc seed user vào file SQL migration.
   - Cột `customer.full_name_search` (migration V7) và `SearchText` phải bỏ dấu giống nhau; sửa một bên thì sửa cả hai (`CustomerNameSearchMigrationTest` kiểm tra).
   - Tài khoản `ADMIN` (và `TELLER` ở profile `dev`) khởi tạo bằng code Java lúc app start từ biến môi trường (`MINIBANK_ADMIN_*`, `MINIBANK_TELLER_*`), `temp_password_expires_at = NULL`.
   - `ADMIN` quên mật khẩu: cấp lại bằng lệnh `--reset-admin-password` trên máy chủ (`AdminPasswordResetRunner`, SRS 5.10). **Cấm** thêm API cho việc này; mật khẩu tạm in thẳng ra màn hình, không qua log.
8. **Giao diện web** (`src/main/resources/static/`, SRS 5.15): HTML/CSS/JavaScript thuần, không có bước build.
   - Module trong `ui/`: `app.js` (phiên, chọn màn hình), `view.js` (khung trang, điều hướng), `dom.js` (`h()`, form, hộp thoại), `icons.js` (icon SVG bằng `createElementNS`), `account-card.js` (thẻ tài khoản, ẩn số dư, sao chép số tài khoản), `money-order.js` (gửi và thử lại lệnh tiền), `history.js`, `customer.js`, `recipients.js` (tra tên, danh bạ người nhận), `staff.js`, `report.js` (Tổng quan, Nhật ký của `ADMIN`), `chart.js` (biểu đồ cột SVG). Thêm file mới thì thêm vào `WebUiTest`.
   - Dữ liệu chỉ hiển thị qua hàm `h()` (text node). **Cấm** `innerHTML`, script hay style viết thẳng trong HTML, và tài nguyên từ trang khác (font Inter nằm trong `ui/fonts/`): CSP trong `SecurityConfig` sẽ chặn.
   - Số dư trên màn hình của khách phải hiện qua `balanceText()` hoặc `withBalance()`, để nút ẩn số dư có tác dụng.
   - Chỉ `/`, `/index.html`, `/ui/**` mở không cần đăng nhập. **Cấm** đặt API dưới `/ui`.
   - Nạp, rút, chuyển tiền phải đi qua `money-order.js`: gửi lại dùng `Idempotency-Key` cũ; chỉ tạo key mới cho lệnh mới. API tạo mới không có key thì **cấm** tự gửi lại.
   - Mật khẩu tạm chỉ hiện qua `passwordDialog()`; **cấm** lưu vào `sessionStorage` hay URL.
   - Thêm `errorCode` mới thì thêm thông báo tiếng Việt vào `ui/messages.js` (`WebUiTest` kiểm tra).

---

## 4. Quy tắc kiểm thử (Testing Rules)

- **Cấm dùng H2:** Integration test và concurrency test **bắt buộc dùng Testcontainers PostgreSQL** (PostgreSQL thật), tuyệt đối không dùng H2 in-memory vì H2 không mô phỏng đúng `SELECT ... FOR UPDATE` và transaction abort.
- **Bảo vệ tính trung thực của test:** **TUYỆT ĐỐI KHÔNG** sửa hoặc xóa test chỉ để chạy cho pass. Nếu nghi ngờ test case sai hoặc mâu thuẫn với đặc tả, dừng lại và báo user.
- **Coverage & Tiêu chuẩn:** Mỗi `BR-xx` phải có ít nhất 1 unit test. **JaCoCo** trong `pom.xml` đo độ phủ dòng code tầng `service`, tối thiểu **70%**; `./mvnw verify` báo lỗi nếu thấp hơn.

---

## 5. Quy trình làm việc & Bảo mật

- **Làm theo Ticket:** Mỗi ticket làm trên một nhánh riêng dạng `feature/KDS-0xx-<mo-ta-ngan>`, **không commit trực tiếp lên `main`**.
- **CI:** `.github/workflows/ci.yml` chạy `./mvnw verify` và build image cho mỗi PR. Không đưa secret vào CI.
- **Docker:** `docker-compose.yml` không mở cổng database; khi chạy bằng Maven dùng thêm `docker-compose.dev.yml` (xem `README.md`). Biến môi trường mới phải khai báo ở cả `.env.example` và `docker-compose.yml`.
- **Bảo mật cấu hình:** Tuyệt đối không commit mật khẩu DB, `JWT_SECRET`, hoặc mật khẩu nhân viên vào code, `application.yml` hay Git. Mọi secret đọc từ biến môi trường.
- **Logging:** Dùng SLF4J log mọi request (thời điểm, người gọi, API, status, thời gian xử lý). **Cấm** log mật khẩu và token.
  - `RequestLoggingFilter` lo việc này, nằm ngay ngoài Security Filter; không ghi query, header, body.
  - DTO có mật khẩu hoặc token phải ghi đè `toString()` để che. **Cấm** bật `org.hibernate.orm.jdbc.bind` (in tham số SQL) ở mọi profile.
