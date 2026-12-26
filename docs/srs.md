# MiniBank — Tài liệu đặc tả yêu cầu phần mềm (SRS)

**KDS – KHƯƠNG DUY SOFTWARE**

| Thuộc tính | Giá trị |
| :--- | :--- |
| **Dự án** | MiniBank – hệ thống ngân hàng lõi thu nhỏ (REST API) |
| **Phiên bản** | 3.7 (đặc tả cho bản phát hành 1.0 và phần bổ sung sau đó) |
| **Ngày** | 23/12/2026 |
| **Người soạn** | Phạm Khương Duy |
| **Trạng thái** | Bản nháp chờ duyệt |
| **Mã nguồn** | `github.com/Pham-Duyy/kds-minibank` |

> *Ghi chú: MiniBank là dự án cá nhân, xây dựng trong chương trình tự đào tạo Java Backend (mô hình "công ty giả lập" KDS). Tài liệu được viết theo cấu trúc SRS của dự án phần mềm thực tế.*

---

## Lịch sử phiên bản

| Phiên bản | Ngày | Người thực hiện | Nội dung thay đổi |
| :--- | :--- | :--- | :--- |
| 0.1 | 26/11/2026 | Phạm Khương Duy | Thiết kế API ban đầu (`docs/api-design.md`) |
| 1.0 | 18/12/2026 | Phạm Khương Duy | Bản SRS đầy đủ: kiến trúc, use case, quy tắc nghiệp vụ, mô hình dữ liệu, kế hoạch sprint |
| 1.1 | 21/12/2026 | Phạm Khương Duy | Sửa theo kết quả review: thống nhất phân quyền; thêm sổ cái `ACCOUNT_ENTRY`; idempotency đầy đủ; khóa bản ghi trước khi kiểm tra; múi giờ; đổi tên bảng; mật khẩu tạm và UC-13 Đổi mật khẩu. Chi tiết ở mục 12.1 |
| 1.2 | 21/12/2026 | Phạm Khương Duy | Sửa theo review vòng 2: chuyển tiền theo số tài khoản; khóa khách hàng khi mở tài khoản; token sau đổi mật khẩu; tài khoản khởi tạo; UC-14 Cấp lại mật khẩu; bảng chuyển trạng thái; làm rõ hạn mức, `request_hash`, thứ tự 403/404, sắp xếp bút toán. Chi tiết ở mục 12.2 |
| 1.3 | 21/12/2026 | Phạm Khương Duy | Sửa theo review vòng 3: chuyển kiểm tra nguồn ≠ đích xuống sau khi tìm tài khoản đích; `request_hash` băm trên DTO; ghi rõ nhân viên ở prod và các hạn chế đã biết; sửa ERD. Chi tiết ở mục 12.3 |
| 1.4 | 22/12/2026 | Phạm Khương Duy | Sửa theo review trước Sprint 1: tạo `app_user` từ Sprint 1; Flyway chỉ tạo bảng và index; làm rõ 403/404 của UC-05; đồng bộ `api-design.md`. Chi tiết ở mục 12.4 |
| 1.5 | 22/12/2026 | Phạm Khương Duy | Làm rõ định dạng dữ liệu nhập của UC-02. Chi tiết ở mục 12.5 |
| 1.6 | 22/12/2026 | Phạm Khương Duy | Chốt cách sinh số tài khoản của UC-04; Flyway được tạo sequence. Chi tiết ở mục 12.6 |
| 1.7 | 22/12/2026 | Phạm Khương Duy | Thêm đặc tả UC-03 (tìm kiếm, phân trang) và index `account(customer_id)`. Chi tiết ở mục 12.7 |
| 1.8 | 22/12/2026 | Phạm Khương Duy | Tra lại idempotency key sau khi khóa; làm rõ định dạng key, số tiền, tài khoản nhân viên khởi tạo. Chi tiết ở mục 12.8 |
| 1.9 | 22/12/2026 | Phạm Khương Duy | Chốt Q2 (không có số dư tối thiểu); mã băm tính cả loại giao dịch; lỗi thiếu tiền không ghi số dư. Chi tiết ở mục 12.9 |
| 2.0 | 22/12/2026 | Phạm Khương Duy | Làm rõ UC-09, UC-10: response, định dạng `month`, số dư nhân viên thấy; thêm mã `TRANSACTION_NOT_FOUND`. Chi tiết ở mục 12.10 |
| 2.1 | 23/12/2026 | Phạm Khương Duy | Chốt Q1 (hạn mức chung), Q3 (miễn phí chuyển tiền); làm rõ định dạng số tài khoản đích và thông báo lỗi của UC-08. Chi tiết ở mục 12.11 |
| 2.2 | 23/12/2026 | Phạm Khương Duy | Chốt Q4 (chỉ đăng ký tại quầy), Q5 (khách vẫn xem được tài khoản bị khóa); làm rõ UC-01, khóa ký JWT, thứ tự lỗi 401/403. Chi tiết ở mục 12.12 |
| 2.3 | 23/12/2026 | Phạm Khương Duy | Làm rõ UC-13 (độ dài tối đa, ký tự được dùng, thứ tự lỗi, khóa bản ghi) và response của UC-14. Chi tiết ở mục 12.13 |
| 2.4 | 23/12/2026 | Phạm Khương Duy | Làm rõ UC-11, UC-12: giá trị `status`, giới hạn lý do, tài khoản không tồn tại, gửi lại yêu cầu. Chi tiết ở mục 12.14 |
| 2.5 | 23/12/2026 | Phạm Khương Duy | Làm rõ nhật ký request và mức log của từng môi trường. Chi tiết ở mục 12.15 |
| 2.6 | 23/12/2026 | Phạm Khương Duy | Làm rõ cách đóng gói, mở cổng, CI và cách đo độ phủ; thêm câu hỏi mở Q9. Chi tiết ở mục 12.16 |
| 2.7 | 23/12/2026 | Phạm Khương Duy | Chốt Q9 (bản 1.0 không deploy lên máy chủ); ghi rõ ràng buộc `UNIQUE` của `app_user.customer_id`. Chi tiết ở mục 12.17 |
| 2.8 | 23/12/2026 | Phạm Khương Duy | Chốt Q8: cấp lại mật khẩu `ADMIN` bằng lệnh trên máy chủ. Chi tiết ở mục 12.18 |
| 2.9 | 23/12/2026 | Phạm Khương Duy | Thêm quản lý nhân viên: UC-15 đến UC-18, `BR-20`. Chi tiết ở mục 12.19 |
| 3.0 | 24/12/2026 | Phạm Khương Duy | Thêm giao diện web cho khách hàng và UC-19. Chi tiết ở mục 12.20 |
| 3.1 | 24/12/2026 | Phạm Khương Duy | Thêm giao diện web cho nhân viên và API xem một khách hàng. Chi tiết ở mục 12.21 |
| 3.2 | 24/12/2026 | Phạm Khương Duy | UC-03: tìm khách theo số tài khoản hoặc CCCD. Chi tiết ở mục 12.22 |
| 3.3 | 24/12/2026 | Phạm Khương Duy | Chốt Q6: lưu lịch sử giao dịch vô thời hạn. Chi tiết ở mục 12.23 |
| 3.4 | 25/12/2026 | Phạm Khương Duy | UC-03: tìm khách theo tên không cần gõ dấu. Chi tiết ở mục 12.24 |
| 3.5 | 25/12/2026 | Phạm Khương Duy | Nâng cấp giao diện web: thẻ tài khoản, giao dịch gần đây, ẩn số dư. Chi tiết ở mục 12.25 |
| 3.6 | 25/12/2026 | Phạm Khương Duy | Thêm trang tổng quan (UC-20) và nhật ký tài khoản (UC-21) cho `ADMIN`. Chi tiết ở mục 12.26 |
| 3.7 | 26/12/2026 | Phạm Khương Duy | Hiện tên người nhận khi chuyển tiền (UC-22), danh bạ người nhận (UC-23). Chi tiết ở mục 12.27 |

---

## Mục lục

1. [Giới thiệu](#1-giới-thiệu)
2. [Tổng quan hệ thống](#2-tổng-quan-hệ-thống)
3. [Kiến trúc hệ thống](#3-kiến-trúc-hệ-thống)
4. [Danh sách chức năng](#4-danh-sách-chức-năng)
5. [Đặc tả use case](#5-đặc-tả-use-case)
6. [Quy tắc nghiệp vụ](#6-quy-tắc-nghiệp-vụ)
7. [Mô hình dữ liệu](#7-mô-hình-dữ-liệu)
8. [Thiết kế API](#8-thiết-kế-api)
9. [Yêu cầu phi chức năng](#9-yêu-cầu-phi-chức-năng)
10. [Quy trình phát triển và kế hoạch phát hành](#10-quy-trình-phát-triển-và-kế-hoạch-phát-hành)
11. [Câu hỏi còn mở](#11-câu-hỏi-còn-mở)
12. [Lịch sử thay đổi sau review](#12-lịch-sử-thay-đổi-sau-review)

---

## 1. Giới thiệu

### 1.1. Mục đích
Tài liệu mô tả hệ thống MiniBank **phải làm gì**, không mô tả **làm thế nào**. Đây là căn cứ chung cho mọi người tham gia dự án: khi có tranh luận về nghiệp vụ, câu trả lời nằm trong tài liệu này.

### 1.2. Đối tượng đọc

| Người đọc | Dùng tài liệu để |
| :--- | :--- |
| Developer | Biết cần xây dựng chức năng nào, theo quy tắc nào, trả về lỗi gì |
| Tester | Viết test case cho từng luồng chính, ngoại lệ và quy tắc nghiệp vụ |
| BA / Khách hàng | Xác nhận hệ thống hiểu đúng yêu cầu, chốt các câu hỏi còn mở |
| Nhà tuyển dụng / Reviewer | Hiểu phạm vi, kiến trúc và chất lượng tư duy của dự án |

### 1.3. Phạm vi

| Trong phạm vi (làm) | Ngoài phạm vi (không làm ở bản phát hành 1.0) |
| :--- | :--- |
| Quản lý khách hàng | Ứng dụng mobile; giao diện web (thêm **sau** bản 1.0, xem mục 5.15) |
| Mở, khóa, mở khóa, đóng tài khoản thanh toán | Chuyển tiền liên ngân hàng |
| Nạp tiền, rút tiền tại quầy | Thẻ ATM, thẻ tín dụng |
| Chuyển tiền nội bộ giữa các tài khoản MiniBank | Cho vay, tiết kiệm có kỳ hạn, tính lãi |
| Tra cứu số dư, lịch sử giao dịch | Nhiều loại tiền tệ (chỉ hỗ trợ VND) |
| Đăng nhập, phân quyền theo vai trò | Xác thực OTP qua SMS |

> **Hai loại phiên bản:** "bản phát hành 1.0" là phiên bản **phần mềm** đầu tiên; "3.7" là phiên bản của **tài liệu** đặc tả này, gồm cả phần bổ sung sau bản 1.0.

### 1.4. Thuật ngữ

| Thuật ngữ | Ý nghĩa |
| :--- | :--- |
| Khách hàng (Customer) | Người có tài khoản tại MiniBank |
| Tài khoản (Account) | Tài khoản thanh toán chứa tiền của khách, có số tài khoản và số dư |
| Giao dịch (Transaction) | Một nghiệp vụ tiền: nạp, rút hoặc chuyển tiền. Lưu ở bảng `ACCOUNT_TRANSACTION` |
| Bút toán (Entry) | Một dòng biến động số dư của MỘT tài khoản (+ hoặc −) kèm số dư sau giao dịch. Chuyển tiền tạo 2 bút toán, nạp/rút tạo 1. Lưu ở bảng `ACCOUNT_ENTRY` (sổ cái) |
| Tài khoản nguồn / đích | Tài khoản bị trừ tiền / được cộng tiền khi chuyển |
| Use case (UC) | Một chức năng nhìn từ phía người dùng, ví dụ "Chuyển tiền" |
| Quy tắc nghiệp vụ (BR) | Điều hệ thống luôn phải tuân theo, bất kể ai gọi API nào |
| JWT | Chuỗi token chứng minh người dùng đã đăng nhập, gửi kèm mỗi request |
| Idempotency key | Mã duy nhất gửi kèm yêu cầu giao dịch, giúp hệ thống không xử lý một yêu cầu hai lần |
| Transaction database | Nhóm thao tác ghi dữ liệu "được cả hoặc không có gì": cùng thành công hoặc cùng hoàn tác |
| Khóa bản ghi | Câu lệnh `SELECT ... FOR UPDATE`: giữ một dòng dữ liệu, các thao tác ghi khác lên dòng đó phải chờ đến khi transaction hiện tại kết thúc |
| Ngày nghiệp vụ | Một ngày tính từ 00:00 đến 23:59:59 theo giờ Việt Nam (`Asia/Ho_Chi_Minh`) |

### 1.5. Tài liệu liên quan
- `docs/api-design.md`: thiết kế API chi tiết, trong repo `kds-minibank`
- `README.md`: hướng dẫn cài đặt và chạy dự án

---

## 2. Tổng quan hệ thống

### 2.1. Mô tả
MiniBank là hệ thống ngân hàng lõi thu nhỏ. Hệ thống quản lý khách hàng và tài khoản thanh toán, xử lý nạp, rút, chuyển tiền nội bộ, lưu lịch sử giao dịch đầy đủ. Mọi chức năng được cung cấp qua REST API, để bất kỳ ứng dụng nào (web, mobile, công cụ nội bộ) cũng có thể kết nối. Giao diện web đi kèm ứng dụng cũng gọi đúng các API này.

Điểm cốt lõi của hệ thống là **tính đúng đắn của tiền**: số dư không bao giờ sai, không âm, không bị trừ hai lần, và mọi biến động đều truy vết được.

### 2.2. Tác nhân

| Vai trò | Là ai | Công việc chính |
| :--- | :--- | :--- |
| **CUSTOMER** (Khách hàng) | Người có tài khoản tại MiniBank | Xem tài khoản, lịch sử của chính mình; chuyển tiền từ tài khoản của mình |
| **TELLER** (Giao dịch viên) | Nhân viên tại quầy | Đăng ký khách hàng, mở tài khoản, nạp và rút tiền cho khách |
| **ADMIN** (Quản trị viên) | Nhân viên quản lý | Mọi việc của TELLER; thêm khóa, mở khóa, đóng tài khoản; quản lý giao dịch viên; xem toàn bộ dữ liệu |

### 2.3. Bảng phân quyền

| Chức năng | CUSTOMER | TELLER | ADMIN |
| :--- | :---: | :---: | :---: |
| Đăng ký, xem danh sách khách hàng | ✗ | ✓ | ✓ |
| Mở tài khoản | ✗ | ✓ | ✓ |
| Xem danh sách tài khoản của chính mình | ✓ | ✗ | ✗ |
| Xem tài khoản, số dư | Chỉ của mình | ✓ | ✓ |
| Nạp tiền, rút tiền | ✗ | ✓ | ✓ |
| Chuyển tiền | Từ tài khoản của mình | ✗ | ✗ |
| Xem lịch sử giao dịch | Chỉ của mình | ✓ | ✓ |
| Khóa, mở khóa, đóng tài khoản | ✗ | ✗ | ✓ |
| Đổi mật khẩu của chính mình | ✓ | ✓ | ✓ |
| Cấp lại mật khẩu tạm cho khách | ✗ | ✓ | ✓ |
| Quản lý giao dịch viên (tạo, xem, khóa, mở khóa, cấp lại mật khẩu) | ✗ | ✗ | ✓ |
| Xem số liệu tổng quan, nhật ký khóa, mở khóa, đóng tài khoản | ✗ | ✗ | ✓ |
| Tra tên người nhận, quản lý danh bạ người nhận của mình | ✓ | ✗ | ✗ |

Bảng này là **nguồn duy nhất** về phân quyền. Cột "Tác nhân" ở mục 4, mục 5 và cột "Vai trò" ở mục 8.2 phải khớp với bảng này.

> **Quy ước:** chưa đăng nhập → `401 UNAUTHENTICATED`; đã đăng nhập nhưng không có quyền → `403 ACCESS_DENIED`; còn dùng mật khẩu tạm → `403 PASSWORD_CHANGE_REQUIRED` với mọi API trừ đăng nhập và đổi mật khẩu.
>
> Kiểm tra theo thứ tự: `UNAUTHENTICATED` → `PASSWORD_CHANGE_REQUIRED` → `ACCESS_DENIED` (vai trò) → `ACCOUNT_ACCESS_DENIED` (quyền sở hữu). Dừng ở lỗi đầu tiên.

---

## 3. Kiến trúc hệ thống

### 3.1. Kiến trúc tổng thể
MiniBank theo kiến trúc **phân lớp (layered architecture)** trên nền Spring Boot. Một request đi qua lần lượt các lớp từ ngoài vào trong; mỗi lớp chỉ làm một việc và chỉ gọi lớp ngay dưới nó.

Luồng tổng quát:
`Client (HTTPS/JSON + Bearer token)` → `Spring Security Filter (xác thực JWT, kiểm tra quyền theo vai trò)` → `Controller (@RestController: nhận request, validate DTO, trả JSON)` → `Service (@Service: quy tắc nghiệp vụ BR-xx, @Transactional)` → `Repository (Spring Data JPA / Hibernate)` → `PostgreSQL 17`.

Nếu có lỗi ở bất kỳ đâu, `GlobalExceptionHandler (@ControllerAdvice)` đổi lỗi thành response chuẩn (`status` + `errorCode`), không để lộ thông tin bên trong. `Logging (SLF4J)` ghi nhật ký request.

### 3.2. Trách nhiệm từng lớp

| Lớp | Làm gì | Không được làm |
| :--- | :--- | :--- |
| Security Filter | Đọc JWT, xác định người gọi và vai trò, chặn request không hợp lệ | Xử lý nghiệp vụ |
| Controller | Nhận request, kiểm tra định dạng dữ liệu (DTO + `@Valid`), gọi Service, trả JSON và status | Chứa logic nghiệp vụ, gọi thẳng Repository |
| Service | Áp dụng quy tắc nghiệp vụ `BR-xx`, quản lý transaction database (`@Transactional`) | Biết về HTTP (status code, request) |
| Repository | Đọc, ghi dữ liệu qua Spring Data JPA | Quyết định nghiệp vụ |
| Exception Handler | Đổi mọi lỗi thành response chuẩn | Trả stack trace cho client |

### 3.3. Cấu trúc mã nguồn
Mã nguồn chia theo lớp, tất cả nằm dưới package gốc `com.kds.minibank` để Spring quét được.

```text
kds-minibank/
├── docs/                         tài liệu thiết kế
├── src/main/java/com/kds/minibank/
│   ├── MinibankApplication.java  điểm khởi động
│   ├── controller/               nhận request (AccountController, TransferController, ...)
│   ├── service/                  nghiệp vụ (AccountService, TransferService, ...)
│   ├── repository/               truy cập dữ liệu (AccountRepository, ...)
│   ├── entity/                   ánh xạ bảng (Account, AccountTransaction, AccountEntry, ...)
│   ├── dto/                      dữ liệu vào/ra API (TransferRequest, ...)
│   ├── exception/                lỗi nghiệp vụ + GlobalExceptionHandler
│   └── config/                   cấu hình Security, JWT, ...
├── src/main/resources/application.yml
├── src/main/resources/static/    giao diện web: index.html, ui/ (HTML, CSS, JavaScript thuần)
├── src/test/java/...             unit test, integration test
├── .github/workflows/ci.yml      CI: test, độ phủ, build image
├── Dockerfile, docker-compose.yml, docker-compose.dev.yml
└── pom.xml
```

### 3.4. Công nghệ sử dụng

| Thành phần | Công nghệ | Vai trò | Lý do chọn |
| :--- | :--- | :--- | :--- |
| Ngôn ngữ | Java 21 (LTS) | Ngôn ngữ chính | Bản hỗ trợ dài hạn, có record, pattern matching |
| Framework | Spring Boot | Khung ứng dụng, IoC/DI, web server nhúng | Tiêu chuẩn phổ biến cho Java backend |
| Truy cập dữ liệu | Spring Data JPA, Hibernate | Ánh xạ bảng sang đối tượng Java | Viết ít SQL lặp lại, quản lý transaction dễ |
| Cơ sở dữ liệu | PostgreSQL 17 | Lưu dữ liệu | Ổn định, hỗ trợ transaction và khóa bản ghi tốt |
| Quản lý schema | Flyway | Tạo, sửa bảng bằng file migration có đánh số; chỉ tạo cấu trúc (bảng, index, sequence), không tạo dữ liệu người dùng (mục 5.10) | Mọi máy có cùng cấu trúc database, có lịch sử thay đổi |
| Bảo mật | Spring Security, JWT, BCrypt | Đăng nhập, phân quyền, băm mật khẩu | Giải pháp chuẩn của hệ sinh thái Spring |
| Kiểm tra dữ liệu | Bean Validation | Kiểm tra request (`@NotNull`, `@Positive`, ...) | Khai báo ngắn gọn ngay trên DTO |
| Kiểm thử | JUnit 5, Mockito | Unit test tầng Service | Bộ công cụ test chuẩn của Java |
| Build | Maven (Maven Wrapper) | Quản lý thư viện, đóng gói | Ai cũng build được, không cần cài Maven |
| Đóng gói, triển khai | Docker, Docker Compose | Chạy ứng dụng và database đồng nhất mọi máy | Môi trường dev giống môi trường thật |
| CI/CD | GitHub Actions | Tự build, test mỗi Pull Request | Tích hợp sẵn với GitHub |
| Kiểm thử API | Postman | Gọi thử API trong quá trình phát triển | Trực quan, dễ chia sẻ bộ request |
| Quản lý mã nguồn | Git, GitHub | Nhánh, Pull Request, review | Quy trình làm việc nhóm chuẩn |

### 3.5. Kiến trúc triển khai
Hệ thống chạy bằng Docker Compose gồm 2 container: `minibank-app` (ứng dụng Spring Boot, cổng 8080) và `minibank-db` (PostgreSQL, cổng 5432, chỉ cho `minibank-app` kết nối). Dữ liệu PostgreSQL lưu trên volume để không mất khi khởi động lại.

- Cổng 8080 chỉ mở cho chính máy chạy Docker (`127.0.0.1`). Bản phát hành 1.0 không deploy lên máy chủ (Q9). Nếu sau này deploy, HTTPS do reverse proxy đặt phía trước đảm nhận.
- Cổng 5432 không mở ra ngoài. Khi lập trình và chạy ứng dụng bằng Maven, dùng thêm `docker-compose.dev.yml` để mở cổng này cho máy lập trình viên.
- Container chạy profile `prod` nếu không đặt `SPRING_PROFILES_ACTIVE`, và không chạy bằng user root.

| Môi trường | Mục đích | Cấu hình |
| :--- | :--- | :--- |
| `dev` | Máy lập trình viên | Profile `dev`, log chi tiết (mức DEBUG cho code của MiniBank và câu SQL), dữ liệu mẫu |
| `prod` | Máy chủ triển khai | Profile `prod`, log mức INFO, thông tin nhạy cảm đọc từ biến môi trường |

Không chọn profile thì log ở mức INFO như `prod`. Không môi trường nào bật log tham số SQL, vì tham số gồm mã băm mật khẩu và thông tin khách hàng.

> **Bảo mật cấu hình:** mật khẩu database và khóa ký JWT **không bao giờ** ghi trong mã nguồn hay đưa lên GitHub; chỉ đọc từ biến môi trường. Khóa ký JWT (`JWT_SECRET`) dài ít nhất 32 byte; thiếu hoặc ngắn hơn thì ứng dụng không khởi động.

---

## 4. Danh sách chức năng

Mức ưu tiên: **Must** = bắt buộc trong bản phát hành 1.0; **Should** = nên có; **Could** = làm nếu còn thời gian.

| Mã | Chức năng | Tác nhân | Ưu tiên | API |
| :--- | :--- | :--- | :--- | :--- |
| UC-01 | Đăng nhập | Tất cả | Must | `POST /auth/login` |
| UC-02 | Đăng ký khách hàng | TELLER, ADMIN | Must | `POST /customers` |
| UC-03 | Xem, tìm kiếm khách hàng và tài khoản của khách | TELLER, ADMIN | Should | `GET /customers`, `POST /customers/search`, `GET /customers/{id}`, `GET /customers/{id}/accounts` |
| UC-04 | Mở tài khoản thanh toán | TELLER, ADMIN | Must | `POST /accounts` |
| UC-05 | Xem thông tin, số dư tài khoản | Tất cả | Must | `GET /accounts/{id}` |
| UC-06 | Nạp tiền | TELLER, ADMIN | Must | `POST /accounts/{id}/deposits` |
| UC-07 | Rút tiền | TELLER, ADMIN | Must | `POST /accounts/{id}/withdrawals` |
| UC-08 | Chuyển tiền nội bộ | CUSTOMER | Must | `POST /transfers` |
| UC-09 | Xem lịch sử giao dịch | Tất cả | Must | `GET /accounts/{id}/transactions` |
| UC-10 | Xem chi tiết giao dịch | Tất cả | Should | `GET /transactions/{id}` |
| UC-11 | Khóa, mở khóa tài khoản | ADMIN | Must | `PATCH /accounts/{id}` |
| UC-12 | Đóng tài khoản | ADMIN | Could | `PATCH /accounts/{id}` |
| UC-13 | Đổi mật khẩu | Tất cả | Must | `POST /auth/change-password` |
| UC-14 | Cấp lại mật khẩu tạm cho khách | TELLER, ADMIN | Must | `POST /customers/{id}/reset-password` |
| UC-15 | Tạo giao dịch viên | ADMIN | Sau 1.0 | `POST /staff` |
| UC-16 | Xem danh sách giao dịch viên | ADMIN | Sau 1.0 | `GET /staff` |
| UC-17 | Khóa, mở khóa giao dịch viên | ADMIN | Sau 1.0 | `PATCH /staff/{id}` |
| UC-18 | Cấp lại mật khẩu tạm cho giao dịch viên | ADMIN | Sau 1.0 | `POST /staff/{id}/reset-password` |
| UC-19 | Xem các tài khoản của tôi | CUSTOMER | Sau 1.0 | `GET /accounts` |
| UC-20 | Xem số liệu tổng quan | ADMIN | Sau 1.0 | `GET /reports/overview` |
| UC-21 | Xem nhật ký tài khoản | ADMIN | Sau 1.0 | `GET /account-status-logs` |
| UC-22 | Tra tên người nhận | CUSTOMER | Sau 1.0 | `GET /recipients/lookup` |
| UC-23 | Xem, lưu, xóa người nhận trong danh bạ | CUSTOMER | Sau 1.0 | `GET`, `POST /recipients`, `DELETE /recipients/{id}` |

---

## 5. Đặc tả use case

Mỗi use case gồm: tác nhân, điều kiện trước, luồng chính, ngoại lệ và kết quả. Mã `BR-xx` tham chiếu mục 6; mã lỗi tham chiếu mục 8.4.

### 5.1. UC-08 · Chuyển tiền nội bộ

| Thuộc tính | Nội dung |
| :--- | :--- |
| **Tác nhân** | CUSTOMER |
| **Mục đích** | Chuyển tiền từ tài khoản của mình sang một tài khoản MiniBank khác |
| **Điều kiện trước** | Khách đã đăng nhập; tài khoản nguồn thuộc về khách |
| **Kết quả thành công** | Nguồn bị trừ, đích được cộng đúng cùng số tiền; tạo 1 giao dịch `TRANSFER` và 2 bút toán; trả `201` |
| **Quy tắc áp dụng** | BR-01 đến BR-08, BR-16, BR-17, BR-18 |

**Luồng chính (8 bước):**
1. Khách gửi id tài khoản nguồn (tài khoản của mình), **số tài khoản đích** (10 chữ số, vì khách không biết id nội bộ của người khác), số tiền, nội dung; header bắt buộc `Idempotency-Key`.
2. Hệ thống kiểm tra dữ liệu đầu vào: có header (`400 IDEMPOTENCY_KEY_REQUIRED`), số tài khoản đích đúng 10 chữ số (`400 VALIDATION_ERROR`), số tiền hợp lệ (`BR-01` → `400 INVALID_AMOUNT`).
3. Hệ thống tra `Idempotency-Key` của người dùng này (`BR-08`): chưa có → đi tiếp; đã có và cùng nội dung → trả kết quả cũ (`201`); đã có nhưng khác nội dung → báo lỗi (`409 IDEMPOTENCY_KEY_REUSED`).
4. Hệ thống kiểm tra tài khoản nguồn tồn tại và thuộc về khách. Không tồn tại cũng trả `403 ACCOUNT_ACCESS_DENIED`, để người ngoài không dò được tài khoản nào tồn tại. Bước này đặt trước bước khóa được, vì chủ tài khoản không bao giờ thay đổi.
5. Hệ thống tìm tài khoản đích theo `toAccountNumber`. Không thấy → `404 DESTINATION_ACCOUNT_NOT_FOUND`. Có id rồi mới so được với tài khoản nguồn: trùng (`id đích == id nguồn`) → `400 SAME_ACCOUNT_TRANSFER` (`BR-04`). Sau đó hệ thống **khóa** hai bản ghi bằng `SELECT ... FOR UPDATE`, theo thứ tự `id` tăng dần (`BR-16`).
6. **Trên dữ liệu vừa khóa**, hệ thống tra lại `Idempotency-Key` như bước 3 (yêu cầu trùng có thể vừa hoàn tất trong lúc chờ khóa), rồi kiểm tra: cả hai đang `ACTIVE` (`BR-02` → `409 ACCOUNT_NOT_ACTIVE`), số dư đủ (`BR-03` → `409 INSUFFICIENT_BALANCE`), chưa vượt hạn mức ngày (`BR-07` → `409 DAILY_LIMIT_EXCEEDED`).
7. Trong cùng transaction database: trừ nguồn, cộng đích, ghi 1 `ACCOUNT_TRANSACTION` và 2 `ACCOUNT_ENTRY` có `balance_after` (`BR-05`, `BR-06`, `BR-17`).
8. Hệ thống trả thông tin giao dịch, status `201`.

**Ngoại lệ:**

| Bước | Tình huống | Kết quả |
| :--- | :--- | :--- |
| 2 | Thiếu header `Idempotency-Key` | `400 IDEMPOTENCY_KEY_REQUIRED` |
| 2 | Số tiền ≤ 0 hoặc vượt mức tối đa | `400 INVALID_AMOUNT` |
| 2 | Số tài khoản đích thiếu hoặc không phải 10 chữ số | `400 VALIDATION_ERROR` |
| 3 | Gửi lại cùng key, cùng nội dung | Không chuyển lần hai; trả kết quả lần đầu, status `201` |
| 3 | Gửi lại cùng key, khác nội dung | `409 IDEMPOTENCY_KEY_REUSED` |
| 3 | Lần trước bị lỗi (ví dụ số dư không đủ) | Lần trước không ghi gì, nên xử lý lại từ đầu như yêu cầu mới |
| 4 | Tài khoản nguồn không tồn tại hoặc không thuộc về khách | `403 ACCOUNT_ACCESS_DENIED` |
| 5 | Không có tài khoản đích với số tài khoản đã gửi | `404 DESTINATION_ACCOUNT_NOT_FOUND` |
| 5 | Số tài khoản đích chính là tài khoản nguồn | `400 SAME_ACCOUNT_TRANSFER` |
| 6 | Một trong hai tài khoản bị khóa hoặc đã đóng | `409 ACCOUNT_NOT_ACTIVE` |
| 6 | Số dư không đủ | `409 INSUFFICIENT_BALANCE` |
| 6 | Vượt hạn mức chuyển trong ngày | `409 DAILY_LIMIT_EXCEEDED` |
| 7 | Hai yêu cầu cùng key đến cùng lúc | Ràng buộc `UNIQUE` chặn yêu cầu thứ hai. Hệ thống bắt lỗi trùng khóa, đọc lại giao dịch của yêu cầu đầu trong **transaction mới**: cùng nội dung thì trả kết quả đó, khác nội dung thì `409 IDEMPOTENCY_KEY_REUSED`, không trả 500 |
| 7 | Lỗi giữa chừng (ví dụ mất kết nối database) | Hoàn tác toàn bộ, không tài khoản nào thay đổi |

> **Vì sao phải khóa TRƯỚC rồi mới kiểm tra?** Nếu kiểm tra trước rồi mới khóa, giữa hai bước đó admin có thể khóa tài khoản, hoặc một giao dịch khác có thể trừ tiền. Giao dịch vẫn chạy tiếp vì nó đã "kiểm tra xong". Lỗi này gọi là *check-then-act*. Khóa trước thì mọi thao tác ghi khác lên hai tài khoản phải chờ, nên điều kiện đã kiểm tra vẫn đúng đến lúc ghi. Khóa theo thứ tự `id` tăng dần để hai giao dịch ngược chiều (`A→B` và `B→A`) không chờ nhau mãi (*deadlock*).

> **Lưu ý khi bắt lỗi trùng khóa:** trong PostgreSQL, khi một câu lệnh lỗi thì cả transaction hiện tại bị hủy, không chạy thêm câu lệnh nào được nữa. Vì vậy việc đọc lại kết quả của yêu cầu đầu phải làm trong một transaction mới.

**Thông báo lỗi:** `ACCOUNT_NOT_ACTIVE` không nói bên nào bị khóa, để người gửi không biết trạng thái tài khoản của người khác. `INSUFFICIENT_BALANCE` không ghi số dư. `DAILY_LIMIT_EXCEEDED` chỉ ghi hạn mức, không ghi số tiền còn được chuyển.

Nhân viên gọi UC-08 nhận `403 ACCESS_DENIED` theo mục 2.3.

### 5.2. UC-07 · Rút tiền

| Thuộc tính | Nội dung |
| :--- | :--- |
| **Tác nhân** | TELLER, ADMIN (khách đến quầy) |
| **Điều kiện trước** | Người thao tác đã đăng nhập, đã xác minh giấy tờ của khách |
| **Kết quả thành công** | Số dư giảm đúng số tiền rút; tạo 1 giao dịch `WITHDRAWAL` và 1 bút toán; trả `201` |

**Luồng chính:**
1. Giao dịch viên nhập tài khoản, số tiền, nội dung; header bắt buộc `Idempotency-Key` (`BR-08`).
2. Hệ thống kiểm tra số tiền hợp lệ (`BR-01`) và key như bước 3 của UC-08.
3. Hệ thống khóa bản ghi tài khoản (`BR-16`), rồi tra lại key như bước 6 của UC-08.
4. Trên dữ liệu đã khóa: kiểm tra tài khoản tồn tại, đang `ACTIVE` (`BR-02`), số dư đủ (`BR-03`).
5. Trừ tiền, ghi 1 giao dịch và 1 bút toán trong cùng một transaction database; trả `201`.

**Ngoại lệ:** `IDEMPOTENCY_KEY_REQUIRED`, `INVALID_AMOUNT` (400); `ACCOUNT_NOT_FOUND` (404); `IDEMPOTENCY_KEY_REUSED`, `ACCOUNT_NOT_ACTIVE`, `INSUFFICIENT_BALANCE` (409).

Thông báo lỗi `INSUFFICIENT_BALANCE` không ghi số dư hiện tại; ai được xem số dư thì dùng UC-05.

### 5.3. UC-06 · Nạp tiền
Tác nhân: `TELLER`, `ADMIN`. Giống UC-07 nhưng cộng tiền, tạo giao dịch `DEPOSIT` và 1 bút toán, không kiểm tra số dư. Cũng bắt buộc `Idempotency-Key`. Ngoại lệ: như UC-07, trừ `INSUFFICIENT_BALANCE`.

### 5.4. UC-02 · Đăng ký khách hàng

| Thuộc tính | Nội dung |
| :--- | :--- |
| **Tác nhân** | TELLER, ADMIN |
| **Dữ liệu nhập** | Họ tên, ngày sinh, số giấy tờ tùy thân, số điện thoại, email |
| **Định dạng** | Số giấy tờ: CCCD 12 chữ số <br>Số điện thoại: 10 chữ số, bắt đầu bằng `0` <br>Email: không phân biệt hoa thường, lưu dạng chữ thường |
| **Kết quả thành công** | Tạo khách hàng và tài khoản đăng nhập vai trò `CUSTOMER`; trả `201` <br>• Tên đăng nhập = `email` của khách <br>• Hệ thống sinh mật khẩu tạm ngẫu nhiên, chỉ hiển thị **một lần** trong response cho người tạo để đưa khách <br>• Mật khẩu tạm có hiệu lực **24 giờ**; `must_change_password = true` (`BR-19`) |
| **Ngoại lệ** | Thiếu trường hoặc sai định dạng → `400 VALIDATION_ERROR` <br>Chưa đủ 18 tuổi → `400 CUSTOMER_UNDERAGE` (`BR-10`) <br>Trùng email / số giấy tờ → `409 EMAIL_ALREADY_EXISTS` / `ID_NUMBER_ALREADY_EXISTS` (`BR-09`). Hai yêu cầu trùng đến cùng lúc thì ràng buộc `UNIQUE` chặn yêu cầu sau, cũng trả 409 này |

### 5.5. UC-04 · Mở tài khoản thanh toán

| Thuộc tính | Nội dung |
| :--- | :--- |
| **Tác nhân** | TELLER, ADMIN |
| **Dữ liệu nhập** | Mã khách hàng |
| **Cách xử lý** | **Khóa bản ghi `CUSTOMER` (`SELECT ... FOR UPDATE`)** trước khi đếm số tài khoản chưa đóng. Nếu không khóa, hai yêu cầu đồng thời cùng đếm thấy 2 rồi cùng tạo mới, khách có 4 tài khoản (`BR-12`, `BR-16`) |
| **Kết quả thành công** | Tài khoản mới: số tài khoản 10 chữ số do hệ thống sinh, tăng dần từ `1000000001` bằng sequence của PostgreSQL, có thể nhảy cách (`BR-11`), số dư `0`, trạng thái `ACTIVE`; trả `201` |
| **Ngoại lệ** | Khách hàng không tồn tại → `404 CUSTOMER_NOT_FOUND` <br>Thiếu mã khách hàng hoặc sai định dạng → `400 VALIDATION_ERROR` <br>Khách đã có đủ 3 tài khoản chưa đóng (tính cả `LOCKED`) → `409 ACCOUNT_LIMIT_REACHED` (`BR-12`) |

### 5.6. UC-11, UC-12 · Khóa, mở khóa, đóng tài khoản

| Thuộc tính | Nội dung |
| :--- | :--- |
| **Tác nhân** | ADMIN |
| **Dữ liệu nhập** | Trạng thái mới, đúng một trong ba chữ `LOCKED`, `ACTIVE`, `CLOSED` <br>Lý do: bắt buộc, không chỉ có khoảng trắng, tối đa 255 ký tự |
| **Cách xử lý** | Khóa bản ghi tài khoản trước (`BR-16`), kiểm tra trạng thái hiện tại trên dữ liệu đã khóa, rồi chỉ cập nhật cột `status` (và `version`) |
| **Kết quả thành công** | Đổi trạng thái; ghi nhật ký người đổi, thời điểm, lý do (`BR-13`); trả `200` |
| **Ngoại lệ** | Trạng thái hoặc lý do sai → `400 VALIDATION_ERROR` <br>Tài khoản không tồn tại → `404 ACCOUNT_NOT_FOUND` <br>Chuyển trạng thái không hợp lệ → `409 INVALID_STATUS_TRANSITION` <br>Đóng tài khoản còn tiền → `409 ACCOUNT_BALANCE_NOT_ZERO` (`BR-14`) |

**Bảng chuyển trạng thái hợp lệ:**
Mọi cặp trạng thái không có trong bảng (kể cả giữ nguyên trạng thái, ví dụ `ACTIVE → ACTIVE`) đều trả `409 INVALID_STATUS_TRANSITION`. Vì vậy gửi lại một yêu cầu đã thành công cũng nhận lỗi này, và không ghi nhật ký lần hai.

| Từ | Sang | Cho phép | Điều kiện |
| :--- | :--- | :---: | :--- |
| `ACTIVE` | `LOCKED` | ✓ | Có lý do |
| `LOCKED` | `ACTIVE` | ✓ | Có lý do |
| `ACTIVE` | `CLOSED` | ✓ | Số dư = 0 (`BR-14`) |
| `LOCKED` | `CLOSED` | ✓ | Số dư = 0 (`BR-14`). Cho phép đóng tài khoản đang bị khóa |
| `CLOSED` | bất kỳ | ✗ | `CLOSED` là trạng thái cuối, không mở lại được |

> **Vì sao admin cũng phải khóa bản ghi?** Giả sử admin đọc tài khoản lúc số dư 1.000.000. Cùng lúc, khách chuyển đi 500.000 và commit. Sau đó admin lưu trạng thái `LOCKED`. Mặc định Hibernate ghi lại **mọi cột**, nên số dư bị trả về 1.000.000. Lỗi này gọi là *lost update* (mất cập nhật). Vì vậy mọi thao tác ghi lên `ACCOUNT` đều phải khóa bản ghi trước; cột `version` (`@Version`) là lớp bảo vệ thứ hai.

### 5.7. UC-09 · Xem lịch sử giao dịch & UC-10 · Xem chi tiết giao dịch
- **UC-09 · Xem lịch sử giao dịch:** Đọc từ bảng `ACCOUNT_ENTRY` của tài khoản, **mới nhất trước**, sắp xếp theo `id` giảm dần (không theo thời gian, vì hai bút toán của cùng một lần chuyển tiền có cùng `created_at`). Mỗi dòng gồm: `transactionId` (để xem tiếp chi tiết ở UC-10), thời điểm, loại giao dịch, số tiền (+ hoặc −), nội dung, `balanceAfter` của **chính tài khoản này**. Lọc theo tháng (`?month=2026-12`, tính theo giờ `Asia/Ho_Chi_Minh`), phân trang (`?page=0&size=20`, tối đa 100 dòng mỗi trang). Không gửi `month` thì trả toàn bộ lịch sử. `month` phải đúng dạng `YYYY-MM`, sai hoặc rỗng → `400 VALIDATION_ERROR`; tháng không có giao dịch → danh sách rỗng. Nhân viên vẫn xem được lịch sử của tài khoản đang khóa hoặc đã đóng; `CUSTOMER` cũng vậy với tài khoản của mình (Q5). Tài khoản không tồn tại → `404 ACCOUNT_NOT_FOUND` với nhân viên. `CUSTOMER` chỉ xem được tài khoản của mình; tài khoản của người khác hoặc không tồn tại đều trả `403 ACCOUNT_ACCESS_DENIED` (giống UC-05).
- **UC-10 · Xem chi tiết giao dịch:** `CUSTOMER` chỉ xem được giao dịch có ít nhất một bút toán thuộc tài khoản của mình, dù là bên gửi hay bên nhận. Response gồm hai phía `from` (`null` khi nạp) và `to` (`null` khi rút), mỗi phía có số tài khoản và số dư sau giao dịch. `TELLER`, `ADMIN` thấy số dư của cả hai phía. `CUSTOMER` chỉ thấy số dư của tài khoản thuộc về mình (cả hai phía nếu cả hai đều là của mình), không bao giờ lộ số dư của người khác: phía bên kia vẫn có số tài khoản nhưng `balanceAfter` là `null`. Giao dịch không tồn tại: nhân viên nhận `404 TRANSACTION_NOT_FOUND`; `CUSTOMER` nhận `403 ACCOUNT_ACCESS_DENIED`, giống giao dịch không phải của mình.

### 5.8. UC-01 · Đăng nhập
Người dùng gửi tên đăng nhập và mật khẩu. Đúng thông tin → trả `accessToken` (JWT, hiệu lực 30 phút), vai trò và cờ `mustChangePassword`. Sai thông tin → `401 INVALID_CREDENTIALS`, thông báo chung, **không** nói rõ sai tên đăng nhập hay sai mật khẩu. Mật khẩu tạm quá 24 giờ → `401 TEMP_PASSWORD_EXPIRED`; chỉ báo lỗi này khi mật khẩu đúng, nếu không thì vẫn là `INVALID_CREDENTIALS`, để không lộ tài khoản nào tồn tại.

Khách đăng nhập bằng email, không phân biệt chữ hoa, chữ thường. Tên đăng nhập của nhân viên phải gõ đúng như lúc tạo.

Nhân viên đã bị khóa (UC-17) đăng nhập đúng mật khẩu → `401 STAFF_DISABLED`, ưu tiên hơn `TEMP_PASSWORD_EXPIRED`. Sai mật khẩu vẫn là `INVALID_CREDENTIALS`.

Khi `mustChangePassword = true`, token chỉ dùng được cho `POST /auth/change-password`; mọi API khác trả `403 PASSWORD_CHANGE_REQUIRED`. Đổi mật khẩu xong, hệ thống trả **token mới** không còn cờ này; token cũ vẫn chỉ gọi được đổi mật khẩu và tự hết hạn sau tối đa 30 phút.

### 5.9. UC-13 · Đổi mật khẩu

| Thuộc tính | Nội dung |
| :--- | :--- |
| **Tác nhân** | Tất cả (đã đăng nhập) |
| **Dữ liệu nhập** | Mật khẩu hiện tại, mật khẩu mới |
| **Quy tắc** | Mật khẩu mới tối thiểu 8 ký tự, có cả chữ và số, khác mật khẩu hiện tại <br>Tối đa 72 byte (giới hạn của BCrypt; chữ có dấu chiếm 2–3 byte) <br>Được dùng chữ có dấu, khoảng trắng, ký tự đặc biệt; lưu đúng như người dùng gõ |
| **Kết quả thành công** | Lưu mật khẩu mới (BCrypt); `must_change_password = false`; xóa hạn mật khẩu tạm; trả `200` kèm `accessToken` mới |
| **Ngoại lệ** | Sai mật khẩu hiện tại → `400 WRONG_CURRENT_PASSWORD` <br>Mật khẩu tạm đã quá 24 giờ, kể cả khi token còn hạn → `401 TEMP_PASSWORD_EXPIRED` <br>Mật khẩu mới không đạt quy tắc → `400 WEAK_PASSWORD` <br>Kiểm tra theo đúng thứ tự trên, dừng ở lỗi đầu tiên |
| **Đồng thời** | Khóa bản ghi `APP_USER` trước khi kiểm tra mật khẩu hiện tại, để người biết mật khẩu cũ không ghi đè được mật khẩu tạm vừa cấp lại (UC-14) |

### 5.10. Tài khoản nhân viên
`ADMIN` tạo giao dịch viên qua API (mục 5.14, có từ sau bản phát hành 1.0). Các tài khoản sau được tạo **lúc ứng dụng khởi động**:
- Nếu chưa có `ADMIN` nào, ứng dụng tạo `ADMIN` từ biến môi trường `MINIBANK_ADMIN_USERNAME` và `MINIBANK_ADMIN_PASSWORD`, băm mật khẩu bằng BCrypt.
- Tài khoản `TELLER` cho môi trường `dev` được tạo cùng cách, từ biến môi trường `MINIBANK_TELLER_USERNAME` và `MINIBANK_TELLER_PASSWORD`.
- Tài khoản khởi tạo có `must_change_password = true` nhưng `temp_password_expires_at = NULL`, để `ADMIN` không bị khóa ngoài nếu chưa kịp đăng nhập trong 24 giờ sau lần deploy đầu.

> **Vì sao không đặt trong file migration?** File migration nằm trong repo GitHub, nên mật khẩu ghi trong đó sẽ bị lộ (vi phạm mục 3.5). SQL thuần cũng không băm được BCrypt. Flyway chỉ tạo cấu trúc; việc tạo tài khoản do code Java làm lúc khởi động.

Nếu thiếu biến môi trường, ứng dụng vẫn khởi động và ghi cảnh báo vào log.

Ở môi trường `prod` chỉ có tài khoản `ADMIN` khởi tạo, không có `TELLER`. Điều này không thiếu: `ADMIN` làm được mọi việc của `TELLER` (mục 2.3), và tạo được `TELLER` khi cần (UC-15).

**ADMIN quên mật khẩu** (có từ sau bản phát hành 1.0): người quản trị máy chủ chạy ứng dụng với tham số `--reset-admin-password`. Lệnh này không phải API, vì chưa có cách nào xác minh một `ADMIN` chưa đăng nhập; người vào được máy chủ vốn đã có quyền với database.
- Sinh mật khẩu tạm ngẫu nhiên, hạn 24 giờ, `must_change_password = true` (`BR-19`). Mật khẩu cũ hết hiệu lực ngay.
- Mật khẩu tạm in ra màn hình **một lần**, không ghi vào log. Log chỉ ghi `id` của `ADMIN`, mức WARN.
- Khóa bản ghi `APP_USER` trước khi đổi, như `UC-13`, `UC-14`.
- Chỉ chạy khi có đúng một `ADMIN`. Không có hoặc có nhiều hơn thì báo lỗi, không đổi và không tạo gì.
- Lệnh chạy xong thì thoát, không mở cổng HTTP, nên ứng dụng đang phục vụ không phải dừng. Không áp dụng cho `TELLER`: dùng UC-18.

### 5.11. UC-14 · Cấp lại mật khẩu tạm

| Thuộc tính | Nội dung |
| :--- | :--- |
| **Tác nhân** | TELLER, ADMIN (khách đến quầy, đã xác minh giấy tờ) |
| **Dữ liệu nhập** | Mã khách hàng |
| **Kết quả thành công** | Sinh mật khẩu tạm mới, chỉ hiển thị **một lần** cho người thao tác; mật khẩu cũ hết hiệu lực; hạn 24 giờ; `must_change_password = true`; trả `200` kèm tên đăng nhập, mật khẩu tạm và hạn của nó |
| **Ngoại lệ** | Khách hàng không tồn tại → `404 CUSTOMER_NOT_FOUND` |
| **Dùng khi** | Mật khẩu tạm hết hạn (`401 TEMP_PASSWORD_EXPIRED`) hoặc khách quên mật khẩu |

### 5.12. UC-05 · Xem thông tin, số dư tài khoản

| Thuộc tính | Nội dung |
| :--- | :--- |
| **Tác nhân** | Tất cả (`CUSTOMER` chỉ xem được tài khoản của mình) |
| **Dữ liệu nhập** | Mã tài khoản trên URL |
| **Kết quả thành công** | Trả thông tin và số dư tài khoản, status `200` |
| **Ngoại lệ** | `CUSTOMER`: tài khoản không tồn tại hoặc không phải của mình → đều trả `403 ACCOUNT_ACCESS_DENIED`, để không dò được tài khoản nào tồn tại (giống bước 4 của UC-08) <br>`TELLER`, `ADMIN`: tài khoản không tồn tại → `404 ACCOUNT_NOT_FOUND` |

`CUSTOMER` vẫn xem được tài khoản của mình khi đang khóa hoặc đã đóng (Q5).

### 5.13. UC-03 · Xem, tìm kiếm khách hàng và tài khoản của khách

| Thuộc tính | Nội dung |
| :--- | :--- |
| **Tác nhân** | TELLER, ADMIN |
| **Tìm khách hàng** | Theo tên: khớp một phần, không phân biệt hoa thường và dấu, `đ` coi như `d` (`nguyen`, `Nguyễn` đều khớp cả `Nguyễn` và `Nguyen`). Không gửi tên thì trả toàn bộ khách hàng |
| **Tìm theo số** | Theo số tài khoản (10 chữ số) hoặc CCCD (12 chữ số), gửi **đúng một** trong hai. Khớp chính xác, có 0 hoặc 1 khách; tài khoản đã khóa, đã đóng vẫn tìm được. Số gửi trong body để CCCD không nằm trên URL |
| **Xem một khách hàng** | Theo mã khách hàng; trả thông tin đăng ký, không có thông tin mật khẩu |
| **Tài khoản của khách** | Gồm cả tài khoản đã đóng, kèm trạng thái |
| **Phân trang** | Cả hai danh sách: `page` từ 0 (tối đa 1.000.000), `size` mặc định 20, tối đa 100; sắp xếp theo `id` tăng dần |
| **Kết quả thành công** | Trả `200` kèm `items`, `page`, `size`, `totalItems`, `totalPages`; không có kết quả thì `items` rỗng |
| **Ngoại lệ** | `page`, `size` không hợp lệ hoặc tên dài quá 100 ký tự → `400 VALIDATION_ERROR` <br>Tìm theo số: thiếu cả hai, gửi cả hai hoặc sai số chữ số → `400 VALIDATION_ERROR`; thông báo không lặp lại giá trị đã gửi <br>Xem khách hàng, hoặc tài khoản của khách hàng, không tồn tại → `404 CUSTOMER_NOT_FOUND` |

### 5.14. UC-15 đến UC-18 · Quản lý giao dịch viên
Chỉ `ADMIN` dùng được, và chỉ quản lý vai trò `TELLER`. Mã của `ADMIN`, của khách hàng, hoặc mã không tồn tại đều trả `404 STAFF_NOT_FOUND`.

| Use case | Dữ liệu nhập | Kết quả thành công | Ngoại lệ |
| :--- | :--- | :--- | :--- |
| **UC-15 · Tạo** | Tên đăng nhập, họ tên | Tạo `TELLER` ở trạng thái `ACTIVE`; sinh mật khẩu tạm (`BR-19`), hiển thị **một lần**; trả `201` | Tên đã dùng → `409 USERNAME_ALREADY_EXISTS` |
| **UC-16 · Xem danh sách** | Phân trang | Mọi `TELLER`, kể cả đang bị khóa, sắp xếp theo `id`; trả `200` | |
| **UC-17 · Khóa, mở khóa** | `status`: `ACTIVE` hoặc `DISABLED` | Đổi trạng thái (`BR-20`); trả `200` | Đang ở đúng trạng thái đó → `409 INVALID_STATUS_TRANSITION` |
| **UC-18 · Cấp lại mật khẩu** | Mã giao dịch viên | Như UC-14. Không tự mở khóa người đang bị khóa; trả `200` | |

- **Tên đăng nhập:** 3–50 ký tự, gồm chữ thường không dấu, chữ số, `.`, `_`, `-`. Không có `@`, nên không bao giờ trùng email của khách. **Họ tên:** bắt buộc, tối đa 100 ký tự; nhân viên tạo từ biến môi trường có họ tên là `null`.
- **Không tạo thêm `ADMIN`:** lệnh cấp lại mật khẩu ở mục 5.10 chỉ chạy khi có đúng một `ADMIN`.
- **Không xóa nhân viên:** giao dịch cũ vẫn phải truy ra người thực hiện. Nghỉ việc thì khóa.
- **Đồng thời:** UC-17, UC-18 khóa bản ghi `APP_USER` trước khi đổi, như UC-13. Hai yêu cầu tạo cùng tên thì chỉ một yêu cầu thành công.
- **Dấu vết:** log mức INFO ghi `id` của `ADMIN` và `id` của giao dịch viên bị tác động, không ghi mật khẩu.

### 5.15. UC-19 · Xem các tài khoản của tôi, và giao diện web

**UC-19.** Khách xem danh sách tài khoản của chính mình, phân trang, sắp xếp theo `id`, gồm cả tài khoản đang khóa và đã đóng (Q5). Khách được xác định từ token; không có tham số nào để chọn khách khác. Chưa có tài khoản thì trả danh sách rỗng. Nhân viên gọi thì `403 ACCESS_DENIED`; họ dùng UC-03.

**Giao diện web** mở ở địa chỉ gốc của ứng dụng (`/`). Mọi vai trò có đăng nhập, đổi mật khẩu, lịch sử theo tháng, chi tiết giao dịch; ngoài ra:

| Vai trò | Màn hình |
| :--- | :--- |
| `CUSTOMER` | Trang chính gồm tổng số dư, thẻ tài khoản, chuyển tiền nhanh, giao dịch gần đây; màn hình chuyển tiền; danh bạ người nhận |
| `TELLER`, `ADMIN` | Tìm, đăng ký khách hàng; chi tiết khách; mở tài khoản; nạp, rút tiền; cấp lại mật khẩu tạm cho khách |
| Chỉ `ADMIN` | Trang chính là Tổng quan (UC-20) và nhật ký tài khoản (UC-21); khóa, mở khóa, đóng tài khoản; quản lý giao dịch viên |

Giao diện chỉ ẩn chức năng không dùng được; quyền luôn do API kiểm tra.

- **Mở không cần đăng nhập:** chỉ các file tĩnh `/`, `/index.html`, `/ui/**`, không chứa dữ liệu. Mọi API vẫn cần token như mục 2.3.
- **Phiên đăng nhập:** token nằm trong `sessionStorage`, mất khi đóng tab. Hết hạn thì phải đăng nhập lại. Đăng xuất chỉ xóa token ở trình duyệt; máy chủ không thu hồi token (mục 9).
- **Giao dịch gần đây:** 5 giao dịch mới nhất, trộn từ các tài khoản chưa đóng của khách. Phần này lỗi thì số dư vẫn hiện.
- **Ẩn số dư** (chỉ `CUSTOMER`): mặc định hiện. Nút ở tổng số dư áp dụng cho mọi số dư; nút trên thẻ chỉ đổi tạm thẻ đó. Lựa chọn nhớ trong tab, xóa khi đăng xuất. Số tiền giao dịch không bị ẩn.
- **Chọn nhanh số tiền:** nút 100.000, 500.000, 1.000.000, 5.000.000 thay số đang nhập, không cộng dồn.
- **Chuyển tiền:** tra tên người nhận khi nhập đủ 10 chữ số, hoặc chọn từ danh bạ. Có bước xác nhận tên (đã che), số tài khoản nhận và số tiền, kể cả khi chuyển nhanh từ trang chính; chưa tra được tên thì chưa sang bước xác nhận. Chuyển xong có nút lưu người nhận nếu chưa có trong danh bạ.
- **Nạp, rút tiền:** có bước xác nhận tên khách, số tài khoản và số tiền.
- **Mật khẩu tạm** (UC-02, UC-14, UC-15, UC-18): hiện một lần trong hộp thoại, chỉ đóng bằng nút xác nhận đã lưu; không lưu ở trình duyệt.
- **Tìm khách hàng:** một ô chung; 10 chữ số là số tài khoản, 12 chữ số là CCCD, còn lại là họ tên. Tìm theo số thì mở thẳng trang của khách; số đã nhập không được lưu lại.
- **Tổng quan đầu trang Khách hàng:** số khách (hoặc số khách tìm thấy), giờ hết phiên, nút đăng ký khách; `ADMIN` có thêm số giao dịch viên. Số giao dịch viên lỗi thì phần còn lại vẫn dùng được.
- **Danh sách khách hàng:** chỉ hiện 4 số cuối CCCD; trang chi tiết hiện đủ.
- **Mất kết nối khi nạp, rút, chuyển tiền:** giao diện báo chưa rõ kết quả và chặn tạo lệnh mới. Thử lại dùng đúng `Idempotency-Key` cũ nên tiền chỉ được tính một lần (`BR-08`). Lệnh còn được giữ khi tải lại trang hoặc khi phải đăng nhập lại.
- **Mất kết nối khi đăng ký khách, mở tài khoản, tạo giao dịch viên, lưu người nhận:** các API này không có `Idempotency-Key`, nên giao diện không tự gửi lại mà hướng dẫn kiểm tra danh sách trước.
- **Chống chèn mã:** dữ liệu luôn hiện dưới dạng chữ; `Content-Security-Policy` chỉ cho dùng script, CSS và font của chính ứng dụng.

### 5.16. UC-20, UC-21 · Tổng quan và nhật ký tài khoản
Chỉ `ADMIN` dùng được; vai trò khác nhận `403 ACCESS_DENIED`. Cả hai chỉ đọc dữ liệu.

**UC-20 · Xem số liệu tổng quan.** Tham số `days` là `7` (mặc định) hoặc `30`; giá trị khác → `400 VALIDATION_ERROR`. Trả `200` gồm:

- Số khách hàng; số tài khoản đang hoạt động, bị khóa, đã đóng.
- **Tổng số dư** của mọi tài khoản, gồm cả tài khoản bị khóa, vì tiền vẫn là của khách.
- **Theo từng ngày:** số giao dịch và tổng số tiền nạp, rút, chuyển. Ngày tính theo giờ Việt Nam (`BR-18`), xếp từ cũ tới hôm nay; ngày không có giao dịch vẫn có với giá trị 0. Một lần chuyển tiền tính một lần, dù có hai bút toán.
- Mọi số liệu trong một response lấy tại cùng một thời điểm.

**UC-21 · Xem nhật ký tài khoản.** Trả các lần khóa, mở khóa, đóng tài khoản đã ghi theo `BR-13`: thời điểm, số tài khoản, tên khách, trạng thái cũ và mới, lý do, tên đăng nhập của người thực hiện. Mới nhất ở trên (theo `id`), phân trang; lọc theo tháng bằng `month` như UC-09. Không có việc khóa giao dịch viên, vì hệ thống chưa lưu nhật ký cho việc đó.

**Trên giao diện:** trang Tổng quan có thẻ số liệu, biểu đồ cột theo ngày kèm bảng số liệu, và 5 dòng nhật ký mới nhất. Phần nào tải lỗi thì chỉ phần đó báo lỗi. Số liệu không tự làm mới.

### 5.17. UC-22, UC-23 · Tra tên và danh bạ người nhận
Chỉ `CUSTOMER` dùng được; nhân viên nhận `403 ACCESS_DENIED`.

**UC-22 · Tra tên người nhận.** Khách gửi số tài khoản (10 chữ số), hệ thống trả số tài khoản và **tên đã che** của chủ tài khoản.

- **Che tên:** giữ nguyên từ cuối, các từ trước chỉ còn chữ cái đầu: `Nguyễn Văn An` thành `N. V. An`. Số tài khoản tăng dần nên dễ đoán; trả tên đầy đủ thì ai có tài khoản cũng lấy được danh sách khách hàng.
- **Không báo trạng thái:** tài khoản bị khóa hoặc đã đóng vẫn trả kết quả như bình thường, cùng lý do với `ACCOUNT_NOT_ACTIVE` ở mục 5.1.
- **Ngoại lệ:** sai định dạng → `400 VALIDATION_ERROR`; không có tài khoản → `404 DESTINATION_ACCOUNT_NOT_FOUND`.

UC-22 chỉ để khách kiểm tra. UC-08 không đổi và không yêu cầu đã tra tên.

**UC-23 · Danh bạ người nhận.** Mỗi khách có một danh bạ riêng, xác định từ token.

- **Xem:** phân trang, xếp theo tên gợi nhớ. Mỗi người gồm số tài khoản, tên đã che, tên gợi nhớ.
- **Lưu:** gửi số tài khoản và tên gợi nhớ (1 đến 50 ký tự, bỏ khoảng trắng hai đầu). Không có tài khoản → `404 DESTINATION_ACCOUNT_NOT_FOUND`; đã có trong danh bạ → `409 RECIPIENT_EXISTS`, kể cả khi hai yêu cầu đến cùng lúc.
- **Xóa:** xóa hẳn, vì đây không phải dữ liệu sổ cái; trả `204`. Không tồn tại hoặc thuộc danh bạ của khách khác → `404 RECIPIENT_NOT_FOUND`.
- Chưa có chức năng sửa tên gợi nhớ: xóa rồi lưu lại.

---

## 6. Quy tắc nghiệp vụ

Quy tắc là điều hệ thống **luôn phải đúng**. Mỗi quy tắc cần ít nhất một test case.

> *Lưu ý: các con số ở BR-01, BR-07, BR-12, BR-19 là giả định của bản 1.0, cần khách hàng xác nhận (mục 11). BR-17 nên có một test tự động kiểm tra sau mỗi test giao dịch.*

| Mã | Quy tắc | Áp dụng |
| :--- | :--- | :--- |
| BR-01 | Số tiền giao dịch là số nguyên dương, đơn vị VND, tối đa 1.000.000.000 mỗi giao dịch | UC-06, 07, 08 |
| BR-02 | Chỉ tài khoản ACTIVE mới được nạp, rút, chuyển, nhận tiền. Trạng thái phải được kiểm tra sau khi đã khóa bản ghi | UC-06, 07, 08 |
| BR-03 | Không cho phép số dư âm (không thấu chi). Không có số dư tối thiểu: được rút, chuyển tới khi còn 0 đồng | UC-07, 08 |
| BR-04 | Không chuyển tiền cho chính tài khoản nguồn. So sánh theo `id`, sau khi đã tìm ra tài khoản đích từ số tài khoản | UC-08 |
| BR-05 | Chuyển tiền là "được cả hoặc không có gì": trừ, cộng, ghi giao dịch cùng thành công hoặc cùng hoàn tác | UC-08 |
| BR-06 | Mọi thay đổi số dư đều tạo 1 giao dịch và bút toán tương ứng. Giao dịch và bút toán không bao giờ bị sửa hay xóa | UC-06, 07, 08 |
| BR-07 | Tổng tiền chuyển đi từ một tài khoản không quá 50.000.000 VND trong một ngày nghiệp vụ, áp dụng chung cho mọi tài khoản. Chỉ tính giao dịch `type = TRANSFER`; tiền rút tại quầy không tính vào hạn mức | UC-08 |
| BR-08 | Nạp, rút, chuyển tiền bắt buộc có `Idempotency-Key`. Key duy nhất **theo người tạo**. Lưu kèm mã băm tính trên **dữ liệu đã parse** (loại giao dịch, DTO, id tài khoản trên URL), không băm chuỗi body gốc, để thứ tự field hay khoảng trắng khác nhau không làm đổi mã băm. Chỉ yêu cầu **thành công** mới được lưu; yêu cầu lỗi được phép thử lại với cùng key. Phải tra key **lại lần nữa sau khi khóa** tài khoản, trước khi kiểm tra trạng thái và số dư | UC-06, 07, 08 |
| BR-09 | Email và số giấy tờ tùy thân của khách hàng là duy nhất | UC-02 |
| BR-10 | Khách hàng phải từ đủ 18 tuổi | UC-02 |
| BR-11 | Số tài khoản gồm 10 chữ số, do hệ thống sinh, duy nhất, không đổi | UC-04 |
| BR-12 | Mỗi khách hàng có tối đa 3 tài khoản chưa đóng. Phải khóa bản ghi `CUSTOMER` trước khi đếm (BR-16) | UC-04 |
| BR-13 | Mọi thay đổi trạng thái tài khoản phải ghi nhật ký: người làm, thời điểm, lý do | UC-11, 12 |
| BR-14 | Chỉ đóng được tài khoản có số dư bằng 0 | UC-12 |
| BR-15 | Chuyển tiền nội bộ miễn phí trong bản 1.0 | UC-08 |
| BR-16 | Mọi thao tác ghi lên `ACCOUNT` (đổi số dư, đổi trạng thái) phải khóa bản ghi trước; khi khóa nhiều tài khoản thì khóa theo `id` tăng dần. Thao tác ghi phụ thuộc vào kết quả đếm thì khóa bản ghi cha trước khi đếm (ví dụ khóa `CUSTOMER` khi mở tài khoản) | UC-04, 06, 07, 08, 11, 12 |
| BR-17 | Số dư `ACCOUNT.balance` luôn bằng tổng `amount` các bút toán của tài khoản đó; `balance_after` của bút toán có `id` lớn nhất bằng `ACCOUNT.balance` | UC-06, 07, 08 |
| BR-18 | Thời gian lưu theo UTC; ngày, tháng nghiệp vụ tính theo giờ `Asia/Ho_Chi_Minh` | UC-08, 09 |
| BR-19 | Mật khẩu tạm có hiệu lực 24 giờ (riêng tài khoản nhân viên khởi tạo không có hạn); còn mật khẩu tạm thì phải đổi trước khi dùng chức năng khác | UC-01, 02, 13, 14, 15, 18 |
| BR-20 | Giao dịch viên bị khóa không đăng nhập được, và mọi token đã cấp cho người đó mất hiệu lực ngay ở request tiếp theo. Chỉ khóa được `TELLER` | UC-01, 17 |

---

## 7. Mô hình dữ liệu

### 7.1. Sơ đồ quan hệ
Mô hình theo kiểu **sổ cái**: `ACCOUNT_TRANSACTION` ghi một nghiệp vụ (ai làm, loại gì, bao nhiêu); `ACCOUNT_ENTRY` ghi từng biến động số dư của từng tài khoản. Chuyển tiền tạo 2 bút toán (`−amount` cho nguồn, `+amount` cho đích); nạp, rút tạo 1 bút toán. Sao kê đọc từ `ACCOUNT_ENTRY` nên tự nhiên đúng theo từng tài khoản, không lộ số dư của người khác.

Lịch sử giao dịch được **lưu vô thời hạn** (Q6): không xóa `ACCOUNT_TRANSACTION`, `ACCOUNT_ENTRY`, kể cả của tài khoản đã đóng, vì `BR-17` đối chiếu số dư với toàn bộ bút toán.

Quan hệ giữa các bảng:
- `CUSTOMER` (1) — (0..1) `APP_USER` (`customer_id`, NULL với nhân viên)
- `CUSTOMER` (1) — (0..n) `ACCOUNT`
- `CUSTOMER` (1) — (0..n) `SAVED_RECIPIENT` (chủ danh bạ)
- `ACCOUNT` (1) — (0..n) `SAVED_RECIPIENT` (tài khoản nhận)
- `ACCOUNT` (1) — (n) `ACCOUNT_STATUS_LOG`
- `ACCOUNT` (1) — (n) `ACCOUNT_ENTRY`
- `ACCOUNT` — `ACCOUNT_TRANSACTION` (`from_account_id` nguồn, `to_account_id` đích)
- `ACCOUNT_TRANSACTION` (1) — (1..2) `ACCOUNT_ENTRY`
- `APP_USER` (1) — (n) `ACCOUNT_TRANSACTION` (`created_by`)
- `APP_USER` (1) — (n) `ACCOUNT_STATUS_LOG` (`changed_by`)

> **Quy ước đặt tên:** tên bảng `user` và `transaction` trùng từ khóa SQL, nên dùng `app_user` và `account_transaction`. Mọi cột thời gian dùng kiểu `TIMESTAMPTZ`, lưu theo UTC (`BR-18`).

### 7.2. Từ điển dữ liệu

#### Bảng `CUSTOMER`
| Cột | Kiểu | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | PK, tự tăng | Mã khách hàng |
| `full_name` | `VARCHAR(100)` | NOT NULL | Họ tên |
| `full_name_search` | `TEXT` | NOT NULL, tự tính | Họ tên không dấu, chữ thường; PostgreSQL tính từ `full_name`, chỉ dùng để tìm kiếm (UC-03) |
| `date_of_birth` | `DATE` | NOT NULL | Ngày sinh (đủ 18 tuổi, BR-10) |
| `id_number` | `VARCHAR(20)` | NOT NULL, UNIQUE | Số giấy tờ tùy thân (BR-09) |
| `email` | `VARCHAR(100)` | NOT NULL, UNIQUE | Email (BR-09) |
| `phone` | `VARCHAR(15)` | NOT NULL | Số điện thoại |
| `created_at` | `TIMESTAMPTZ` | NOT NULL | Thời điểm tạo |

#### Bảng `ACCOUNT`
| Cột | Kiểu | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | PK, tự tăng | Mã tài khoản |
| `account_number` | `CHAR(10)` | NOT NULL, UNIQUE | Số tài khoản (BR-11) |
| `customer_id` | `BIGINT` | FK → CUSTOMER, NOT NULL | Chủ tài khoản |
| `balance` | `BIGINT` | NOT NULL, ≥ 0 | Số dư, đơn vị VND (BR-03) |
| `status` | `VARCHAR(10)` | `ACTIVE` / `LOCKED` / `CLOSED` | Trạng thái |
| `version` | `BIGINT` | NOT NULL | Khóa lạc quan (`@Version`), lớp bảo vệ thứ hai (BR-16) |
| `created_at` | `TIMESTAMPTZ` | NOT NULL | Thời điểm mở |

#### Bảng `ACCOUNT_TRANSACTION`
| Cột | Kiểu | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | PK, tự tăng | Mã giao dịch |
| `type` | `VARCHAR(12)` | `DEPOSIT` / `WITHDRAWAL` / `TRANSFER` | Loại giao dịch |
| `from_account_id` | `BIGINT` | FK → ACCOUNT, NULL khi nạp | Tài khoản bị trừ |
| `to_account_id` | `BIGINT` | FK → ACCOUNT, NULL khi rút | Tài khoản được cộng |
| `amount` | `BIGINT` | NOT NULL, > 0 | Số tiền (BR-01) |
| `description` | `VARCHAR(255)` | | Nội dung giao dịch |
| `created_by` | `BIGINT` | FK → APP_USER, NOT NULL | Người tạo giao dịch |
| `idempotency_key` | `VARCHAR(64)` | NOT NULL | Chống xử lý trùng (BR-08) |
| `request_hash` | `CHAR(64)` | NOT NULL | Mã băm SHA-256 của dữ liệu đã parse (loại giao dịch + DTO + id tài khoản trên URL), để phát hiện cùng key khác nội dung (BR-08) |
| `created_at` | `TIMESTAMPTZ` | NOT NULL | Thời điểm giao dịch, không sửa được |

Ràng buộc: `UNIQUE (created_by, idempotency_key)`; `from_account_id`, `to_account_id` phải khớp với `type`.

#### Bảng `ACCOUNT_ENTRY` (sổ cái)
| Cột | Kiểu | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | PK, tự tăng | Mã bút toán |
| `transaction_id` | `BIGINT` | FK → ACCOUNT_TRANSACTION, NOT NULL | Thuộc giao dịch nào |
| `account_id` | `BIGINT` | FK → ACCOUNT, NOT NULL | Tài khoản bị thay đổi số dư |
| `amount` | `BIGINT` | NOT NULL, ≠ 0 | Dương: tiền vào; âm: tiền ra |
| `balance_after` | `BIGINT` | NOT NULL, ≥ 0 | Số dư của tài khoản này ngay sau bút toán (BR-17) |
| `created_at` | `TIMESTAMPTZ` | NOT NULL | Thời điểm ghi |

Ràng buộc: `UNIQUE (transaction_id, account_id)`, đồng thời là index để tìm bút toán theo giao dịch.

#### Bảng `APP_USER`
| Cột | Kiểu | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | PK, tự tăng | Mã người dùng |
| `username` | `VARCHAR(100)` | NOT NULL, UNIQUE | Tên đăng nhập; với khách là email |
| `password_hash` | `VARCHAR(100)` | NOT NULL | Mật khẩu đã băm BCrypt |
| `role` | `VARCHAR(10)` | `CUSTOMER` / `TELLER` / `ADMIN` | Vai trò |
| `customer_id` | `BIGINT` | FK → CUSTOMER, UNIQUE, NULL được | NULL với nhân viên |
| `must_change_password` | `BOOLEAN` | NOT NULL | Phải đổi mật khẩu trước khi dùng (BR-19) |
| `temp_password_expires_at` | `TIMESTAMPTZ` | NULL được | Hạn của mật khẩu tạm; NULL với tài khoản nhân viên khởi tạo |
| `full_name` | `VARCHAR(100)` | NULL được | Họ tên giao dịch viên; NULL với khách (tên ở bảng `CUSTOMER`) và nhân viên khởi tạo |
| `status` | `VARCHAR(10)` | NOT NULL, `ACTIVE` / `DISABLED`, mặc định `ACTIVE` | Trạng thái (BR-20); database chỉ cho `DISABLED` khi `role = TELLER` |

#### Bảng `ACCOUNT_STATUS_LOG`
| Cột | Kiểu | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | PK, tự tăng | Mã nhật ký |
| `account_id` | `BIGINT` | FK → ACCOUNT, NOT NULL | Tài khoản bị đổi trạng thái |
| `old_status`, `new_status` | `VARCHAR(10)` | NOT NULL | Trạng thái trước, sau |
| `reason` | `VARCHAR(255)` | NOT NULL | Lý do (BR-13) |
| `changed_by` | `BIGINT` | FK → APP_USER, NOT NULL | Người đổi |
| `changed_at` | `TIMESTAMPTZ` | NOT NULL | Thời điểm đổi |

#### Bảng `SAVED_RECIPIENT`
| Cột | Kiểu | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | PK, tự tăng | Mã người nhận |
| `customer_id` | `BIGINT` | FK → CUSTOMER, NOT NULL | Chủ danh bạ |
| `account_id` | `BIGINT` | FK → ACCOUNT, NOT NULL | Tài khoản nhận |
| `nickname` | `VARCHAR(50)` | NOT NULL | Tên gợi nhớ do chủ danh bạ đặt |
| `created_at` | `TIMESTAMPTZ` | NOT NULL | Thời điểm lưu |

Ràng buộc: `UNIQUE (customer_id, account_id)`, đồng thời là index để lấy danh bạ của một khách.

### 7.3. Index

| Bảng | Index | Phục vụ |
| :--- | :--- | :--- |
| `ACCOUNT` | `(customer_id)` | Tài khoản của khách (UC-03), đếm tài khoản chưa đóng (UC-04, BR-12) |
| `ACCOUNT_ENTRY` | `(account_id, created_at, id)` | Sao kê theo tài khoản, lọc theo tháng, sắp xếp theo `id` (UC-09) |
| `ACCOUNT_TRANSACTION` | `(from_account_id, created_at)` | Tính tổng tiền chuyển trong ngày, lọc `type = TRANSFER` (BR-07) |
| `ACCOUNT_TRANSACTION` | `(created_at)` | Thống kê giao dịch theo ngày trên toàn hệ thống (UC-20) |
| `ACCOUNT_TRANSACTION` | `UNIQUE (created_by, idempotency_key)` | Chống xử lý trùng (BR-08) |

---

## 8. Thiết kế API

### 8.1. Quy ước chung
- Dữ liệu dạng JSON, `Content-Type: application/json`; tên field kiểu `camelCase`.
- Xác thực bằng header `Authorization: Bearer <token>` (trừ `POST /auth/login`).
- Số tiền là số nguyên, đơn vị VND. Thời gian dạng ISO-8601 có múi giờ, ví dụ `2026-12-18T09:00:00+07:00`.
- Nạp, rút, chuyển tiền bắt buộc header `Idempotency-Key` (nên là UUID do client sinh; hệ thống chỉ yêu cầu không rỗng và tối đa 64 ký tự). Số tiền có phần lẻ bị từ chối với `400 VALIDATION_ERROR`.
- URL dùng danh từ số nhiều; hành động thể hiện bằng HTTP method.

### 8.2. Danh sách endpoint

| Method | URL | Vai trò | Thành công |
| :--- | :--- | :--- | :---: |
| `POST` | `/auth/login` | Tất cả | `200` |
| `POST` | `/auth/change-password` | Tất cả (đã đăng nhập) | `200` |
| `POST` | `/customers` | TELLER, ADMIN | `201` |
| `POST` | `/customers/{id}/reset-password` | TELLER, ADMIN | `200` |
| `GET` | `/customers?name=&page=&size=` | TELLER, ADMIN | `200` |
| `POST` | `/customers/search` | TELLER, ADMIN | `200` |
| `GET` | `/customers/{id}` | TELLER, ADMIN | `200` |
| `GET` | `/customers/{id}/accounts?page=&size=` | TELLER, ADMIN | `200` |
| `POST` | `/accounts` | TELLER, ADMIN | `201` |
| `GET` | `/accounts?page=&size=` | CUSTOMER (của mình) | `200` |
| `GET` | `/accounts/{id}` | Tất cả (CUSTOMER: của mình) | `200` |
| `PATCH` | `/accounts/{id}` | ADMIN | `200` |
| `POST` | `/accounts/{id}/deposits` | TELLER, ADMIN | `201` |
| `POST` | `/accounts/{id}/withdrawals` | TELLER, ADMIN | `201` |
| `POST` | `/transfers` | CUSTOMER | `201` |
| `GET` | `/accounts/{id}/transactions?month=&page=&size=` | Tất cả (CUSTOMER: của mình) | `200` |
| `GET` | `/transactions/{id}` | Tất cả (CUSTOMER: của mình) | `200` |
| `POST` | `/staff` | ADMIN | `201` |
| `GET` | `/staff?page=&size=` | ADMIN | `200` |
| `PATCH` | `/staff/{id}` | ADMIN | `200` |
| `POST` | `/staff/{id}/reset-password` | ADMIN | `200` |
| `GET` | `/reports/overview?days=` | ADMIN | `200` |
| `GET` | `/account-status-logs?month=&page=&size=` | ADMIN | `200` |
| `GET` | `/recipients/lookup?accountNumber=` | CUSTOMER | `200` |
| `GET` | `/recipients?page=&size=` | CUSTOMER (của mình) | `200` |
| `POST` | `/recipients` | CUSTOMER | `201` |
| `DELETE` | `/recipients/{id}` | CUSTOMER (của mình) | `204` |

### 8.3. Ví dụ: chuyển tiền

**Request:**
```http
POST /transfers
Authorization: Bearer eyJhbGciOi...
Idempotency-Key: 7f3c2a1e-0b8d-4c5e-9a21-6d4f1e2b3c90
Content-Type: application/json

{
  "fromAccountId": 1,
  "toAccountNumber": "1000000002",
  "amount": 500000,
  "description": "Tra tien an trua"
}
```

**Response thành công (`201`).** `balanceAfter` là số dư của tài khoản nguồn, tức tài khoản của người gửi request:
```json
{
  "transactionId": 1001,
  "type": "TRANSFER",
  "fromAccountId": 1,
  "toAccountNumber": "1000000002",
  "amount": 500000,
  "balanceAfter": 1500000,
  "createdAt": "2026-12-18T09:00:00+07:00"
}
```

### 8.4. Định dạng lỗi và bảng mã lỗi
Mọi lỗi trả về cùng một cấu trúc. Frontend dựa vào `errorCode` để hiển thị thông báo phù hợp.

```json
{
  "status": 409,
  "errorCode": "INSUFFICIENT_BALANCE",
  "message": "So du tai khoan khong du de thuc hien giao dich",
  "timestamp": "2026-12-18T09:00:00+07:00"
}
```

Cách chọn status: lỗi do **người gọi gửi sai** (sai định dạng, sai mật khẩu, thiếu header) → `400`; **xung đột với trạng thái hiện tại của dữ liệu** → `409`.

| errorCode | Status | Khi nào xảy ra |
| :--- | :---: | :--- |
| `INVALID_JSON` | 400 | Body không phải JSON hợp lệ |
| `VALIDATION_ERROR` | 400 | Thiếu trường bắt buộc, sai định dạng |
| `INVALID_AMOUNT` | 400 | Số tiền ≤ 0 hoặc vượt mức tối đa |
| `SAME_ACCOUNT_TRANSFER` | 400 | Tài khoản nguồn trùng tài khoản đích |
| `CUSTOMER_UNDERAGE` | 400 | Khách hàng chưa đủ 18 tuổi |
| `IDEMPOTENCY_KEY_REQUIRED` | 400 | Thiếu header `Idempotency-Key` |
| `WRONG_CURRENT_PASSWORD` | 400 | Sai mật khẩu hiện tại khi đổi mật khẩu |
| `WEAK_PASSWORD` | 400 | Mật khẩu mới không đạt quy tắc |
| `UNAUTHENTICATED` | 401 | Chưa đăng nhập, token hết hạn, hoặc token của giao dịch viên đã bị khóa (`BR-20`) |
| `INVALID_CREDENTIALS` | 401 | Sai tên đăng nhập hoặc mật khẩu |
| `TEMP_PASSWORD_EXPIRED` | 401 | Mật khẩu tạm đã quá 24 giờ |
| `STAFF_DISABLED` | 401 | Giao dịch viên bị khóa đăng nhập với mật khẩu đúng |
| `ACCESS_DENIED` | 403 | Vai trò không có quyền dùng chức năng |
| `PASSWORD_CHANGE_REQUIRED` | 403 | Phải đổi mật khẩu tạm trước |
| `ACCOUNT_ACCESS_DENIED` | 403 | Không có quyền với tài khoản này; với `CUSTOMER` ở UC-05, UC-09 và UC-08 (tài khoản nguồn), gồm cả tài khoản không tồn tại; ở UC-10, gồm cả giao dịch không tồn tại |
| `CUSTOMER_NOT_FOUND` | 404 | Khách hàng không tồn tại |
| `STAFF_NOT_FOUND` | 404 | Giao dịch viên không tồn tại, hoặc mã là của `ADMIN` hay khách hàng |
| `ACCOUNT_NOT_FOUND` | 404 | Tài khoản không tồn tại (UC-05, UC-09: chỉ trả cho `TELLER`, `ADMIN`) |
| `TRANSACTION_NOT_FOUND` | 404 | Giao dịch không tồn tại (UC-10, chỉ trả cho `TELLER`, `ADMIN`) |
| `DESTINATION_ACCOUNT_NOT_FOUND` | 404 | Không có tài khoản đích với số tài khoản đã gửi. Tài khoản nguồn không tồn tại trả 403, không trả 404 |
| `RECIPIENT_NOT_FOUND` | 404 | Người nhận không có trong danh bạ của khách, gồm cả người nhận của khách khác |
| `RESOURCE_NOT_FOUND` | 404 | Đường dẫn (URL) không tồn tại |
| `METHOD_NOT_ALLOWED` | 405 | Đường dẫn có tồn tại nhưng không hỗ trợ HTTP method này |
| `NOT_ACCEPTABLE` | 406 | Server không trả được định dạng mà client yêu cầu qua header `Accept` |
| `EMAIL_ALREADY_EXISTS` | 409 | Email đã được dùng |
| `USERNAME_ALREADY_EXISTS` | 409 | Tên đăng nhập của giao dịch viên đã được dùng |
| `ID_NUMBER_ALREADY_EXISTS` | 409 | Số giấy tờ đã được dùng |
| `IDEMPOTENCY_KEY_REUSED` | 409 | Cùng key nhưng nội dung request khác lần trước |
| `ACCOUNT_NOT_ACTIVE` | 409 | Tài khoản đang bị khóa hoặc đã đóng |
| `INSUFFICIENT_BALANCE` | 409 | Số dư không đủ |
| `DAILY_LIMIT_EXCEEDED` | 409 | Vượt hạn mức chuyển trong ngày |
| `ACCOUNT_LIMIT_REACHED` | 409 | Khách đã có đủ 3 tài khoản |
| `INVALID_STATUS_TRANSITION` | 409 | Chuyển trạng thái tài khoản hoặc giao dịch viên không hợp lệ |
| `ACCOUNT_BALANCE_NOT_ZERO` | 409 | Đóng tài khoản khi còn tiền |
| `RECIPIENT_EXISTS` | 409 | Tài khoản đã có trong danh bạ của khách |
| `UNSUPPORTED_MEDIA_TYPE` | 415 | Client gửi `Content-Type` mà server không hỗ trợ (không phải `application/json`) |
| `INTERNAL_ERROR` | 500 | Lỗi không lường trước; chỉ trả thông báo chung, ghi chi tiết vào log |

> **Lỗi trùng do yêu cầu đồng thời:** khi ràng buộc `UNIQUE` trong database chặn một yêu cầu (email, số giấy tờ, người nhận trong danh bạ, idempotency key), `GlobalExceptionHandler` đổi lỗi đó thành mã 409 tương ứng. Không bao giờ để thành 500.

---

## 9. Yêu cầu phi chức năng

| Nhóm | Yêu cầu |
| :--- | :--- |
| Bảo mật | JWT hết hạn sau 30 phút. Mật khẩu băm BCrypt, không lưu hay ghi log mật khẩu gốc. Response lỗi không lộ stack trace. |
| Toàn vẹn dữ liệu | Mọi giao dịch tiền chạy trong transaction database. Mọi thao tác ghi lên `ACCOUNT` khóa bản ghi trước (`BR-16`). Yêu cầu đồng thời trên cùng tài khoản không làm sai số dư: có test chạy song song nhiều luồng để chứng minh. Tiền lưu kiểu số nguyên (`long` / `BIGINT`), không dùng `double`. |
| Thời gian | Cột thời gian kiểu `TIMESTAMPTZ`, Java dùng `Instant`. Đặt `spring.jpa.properties.hibernate.jdbc.time_zone=UTC`. Ngày, tháng nghiệp vụ tính theo `Asia/Ho_Chi_Minh` (`BR-18`). |
| Hiệu năng | 95% request đọc dữ liệu trả về dưới 300 ms với 100.000 giao dịch trong database. Danh sách luôn phân trang. |
| Nhật ký | Ghi log mỗi request: thời điểm, người gọi, API, status, thời gian xử lý. Không ghi mật khẩu, token. <br>• Thời điểm: lúc xử lý xong, theo UTC <br>• Người gọi: `userId` trong token; `anonymous` nếu chưa đăng nhập, token không hợp lệ hoặc đang gọi API đăng nhập <br>• API: HTTP method và đường dẫn, không ghi query string (có thể chứa tên khách) <br>• Ghi cả request bị chặn với `401`, `403`; mỗi request một dòng, mức INFO |
| Kiểm thử | Mỗi quy tắc BR có ít nhất một unit test. Tầng Service đạt tối thiểu 70% độ bao phủ code: đo theo dòng code bằng JaCoCo, tính gộp cả package `service`; thấp hơn thì build lỗi. |
| Vận hành | Chạy bằng Docker. Có profile `dev` và `prod`. Thông tin nhạy cảm đọc từ biến môi trường. |
| Hạn chế đã biết | • JWT không thu hồi được: sau khi cấp lại mật khẩu (`UC-14`), token cũ vẫn dùng được thêm tối đa 30 phút. Chấp nhận ở bản phát hành 1.0. Áp dụng cả khi cấp lại mật khẩu `ADMIN` (mục 5.10) và giao dịch viên (UC-18); cần chặn ngay thì khóa giao dịch viên (`BR-20`).<br>• ADMIN quên mật khẩu chỉ cấp lại được trên máy chủ, không qua API (mục 5.10). Bản phát hành 1.0 chưa có lệnh này. |
| Khả năng bảo trì | Tuân thủ kiến trúc phân lớp ở mục 3. Mỗi thay đổi đi qua Pull Request và review. |

---

## 10. Quy trình phát triển và kế hoạch phát hành

### 10.1. Quy trình làm việc
Mỗi đầu việc là một ticket, làm trên một nhánh riêng và chỉ vào `main` qua Pull Request đã được review. Nhánh `main` luôn ở trạng thái chạy được.

Luồng: `1. Nhận ticket` → `2. Tạo nhánh` → `3. Code + test` → `4. Push + PR` → `5. CI: build, test` → `6. Review` (nếu cần sửa quay lại bước 3) → `7. Merge main` → `8. CD: deploy` (chưa áp dụng ở bản phát hành 1.0, xem Q9).

**Định nghĩa "Hoàn thành" (Definition of Done):**
- Code đúng đặc tả use case và quy tắc BR liên quan
- Có unit test cho luồng chính và các ngoại lệ; toàn bộ test chạy qua
- Đã gọi thử bằng Postman; kết quả có ảnh chụp hoặc log đi kèm
- Pull Request được review, CI chạy xanh, merge vào `main`
- Tài liệu (`api-design.md`, SRS) cập nhật nếu có thay đổi

### 10.2. Kế hoạch sprint

| Sprint | Mục tiêu | Use case | Kiến thức chính |
| :---: | :--- | :--- | :--- |
| 0 | Khung dự án, API đầu tiên với dữ liệu tạm trong bộ nhớ | UC-05 | IoC/DI, REST Controller |
| 1 | Kết nối PostgreSQL, quản lý khách hàng và tài khoản; tạo bảng `app_user` và mật khẩu tạm băm BCrypt cho UC-02 (đăng nhập bằng JWT vẫn ở Sprint 4) | UC-02, 03, 04, 05 | JPA, Entity, Validation, Flyway, BCrypt |
| 2 | Nạp, rút, sổ cái, lịch sử giao dịch, xử lý lỗi chuẩn | UC-06, 07, 09, 10 | `@Transactional`, khóa bản ghi, phân trang, `@ControllerAdvice` |
| 3 | Chuyển tiền an toàn | UC-08 | Idempotency, deadlock, test đồng thời |
| 4 | Đăng nhập, phân quyền, mật khẩu, khóa tài khoản | UC-01, 11, 12, 13, 14 | Spring Security, JWT, lost update |
| 5 | Đóng gói và triển khai | Toàn bộ | Docker, GitHub Actions |

---

## 11. Câu hỏi còn mở

Những điểm chưa chốt được ghi lại để không ai tự đoán khi code. Khi chốt xong, câu hỏi chuyển thành quy tắc BR. Đến bản 3.3, mọi câu hỏi dưới đây đã được chốt.

| # | Câu hỏi | Ảnh hưởng | Trạng thái |
| :--- | :--- | :--- | :--- |
| Q1 | Hạn mức 50.000.000 VND/ngày áp dụng chung, hay theo hạng khách hàng? | BR-07, UC-08 | **Đã chốt (23/12/2026):** áp dụng chung cho mọi tài khoản, vì bản 1.0 chưa có hạng khách hàng. Đã đưa vào `BR-07` |
| Q2 | Có bắt buộc số dư tối thiểu phải giữ lại trong tài khoản không? | BR-03, UC-07, 08 | **Đã chốt (22/12/2026):** không. Được rút tới 0 đồng, khớp với `BR-14`. Đã đưa vào `BR-03` |
| Q3 | Sau này chuyển tiền nội bộ có thu phí không? Ai chịu phí? | BR-15, UC-08 | **Đã chốt (23/12/2026):** miễn phí ở bản phát hành 1.0, khớp với `BR-15` |
| Q4 | Khách hàng có được tự đăng ký online, hay chỉ tại quầy? | UC-02 | **Đã chốt (23/12/2026):** không tự đăng ký online; chỉ đăng ký tại quầy qua `TELLER`, `ADMIN` (UC-02) |
| Q5 | Tài khoản bị khóa có cho khách xem số dư, lịch sử không? | UC-05, 09, 10, 11 | **Đã chốt (23/12/2026):** có. Khách vẫn xem được số dư, lịch sử, chi tiết giao dịch của tài khoản `LOCKED`; khóa chỉ chặn giao dịch. Tài khoản `CLOSED` cũng vậy |
| Q6 | Lịch sử giao dịch cần lưu trữ bao lâu? | Dung lượng database | **Đã chốt (24/12/2026):** vô thời hạn trong phạm vi dự án này, để luôn đối chiếu được sổ cái (`BR-17`). Đã đưa vào mục 7 |
| Q7 | Mật khẩu tạm hết hạn hoặc khách quên mật khẩu: ai cấp lại, qua chức năng nào? | UC-01, UC-13 | Đã chốt ở 1.2: UC-14 |
| Q8 | ADMIN quên mật khẩu thì cấp lại bằng cách nào? | Vận hành | **Đã chốt (23/12/2026):** bằng lệnh `--reset-admin-password` trên máy chủ, không có API. Đã đưa vào mục 5.10 |
| Q9 | Deploy lên đâu, và HTTPS đặt ở đâu? | Bước CD (10.1), Sprint 5 | **Đã chốt (23/12/2026):** bản phát hành 1.0 không deploy lên máy chủ, chạy bằng Docker Compose trên máy cá nhân. Vì vậy chưa cần HTTPS |

---

## 12. Lịch sử thay đổi sau review

### 12.1. Phiên bản 1.1 (review vòng 1)

| # | Vấn đề ở bản 1.0 | Đã chốt ở bản 1.1 | Mục |
| :---: | :--- | :--- | :--- |
| 1 | Quyền nạp, rút, đăng ký, mở tài khoản lệch giữa các mục | TELLER và ADMIN đều làm được; bảng 2.3 là nguồn duy nhất | 2.3, 4, 5, 8.2 |
| 2 | Response có `status` nhưng bảng không có; thiếu số dư sau giao dịch | Bỏ `status`; thêm sổ cái `ACCOUNT_ENTRY` có `balance_after` | 5.7, 7, 8.3 |
| 3 | Idempotency chưa đủ | Header bắt buộc; key theo người tạo; lưu `request_hash`; chỉ lưu kết quả thành công; xử lý yêu cầu trùng đồng thời; áp dụng cả nạp, rút | 5.1–5.3, BR-08 |
| 4 | Kiểm tra trạng thái trước khi khóa (*check-then-act*); admin ghi đè số dư (*lost update*) | Khóa trước, kiểm tra sau; mọi thao tác ghi lên `ACCOUNT` đều khóa; thêm `@Version` | 5.1, 5.6, BR-16 |
| 5 | Chưa chốt múi giờ | Lưu UTC bằng `TIMESTAMPTZ`; ngày nghiệp vụ theo `Asia/Ho_Chi_Minh`; thêm index | 7, 9, BR-18 |
| 6 | `USER`, `TRANSACTION` trùng từ khóa; thiếu cột `id` | Đổi thành `app_user`, `account_transaction`; bổ sung từ điển dữ liệu | 7 |
| 7 | Chưa rõ tài khoản đăng nhập của khách và nhân viên | Username = email; mật khẩu tạm 24 giờ; UC-13 Đổi mật khẩu; nhân viên tạo bằng migration | 5.4, 5.8–5.10, BR-19 |
| 8 | Endpoint không gắn use case; "giao dịch của mình" chưa rõ | Gộp vào UC-03; "của mình" = có bút toán thuộc tài khoản của khách | 4, 5.7 |

### 12.2. Phiên bản 1.2 (review vòng 2)

| # | Vấn đề ở bản 1.1 | Đã chốt ở bản 1.2 | Mục |
| :---: | :--- | :--- | :--- |
| 1 | Chuyển tiền dùng id nội bộ của tài khoản đích | Dùng `toAccountNumber` (10 chữ số) | 5.1, 8.3 |
| 2 | Hai yêu cầu mở tài khoản đồng thời vượt BR-12 | Khóa bản ghi `CUSTOMER` trước khi đếm | 5.5, BR-12, BR-16 |
| 3 | Token cũ còn cờ phải đổi mật khẩu | Đổi mật khẩu trả token mới | 5.8, 5.9 |
| 4 | Mật khẩu nhân viên khởi tạo; ADMIN có thể bị khóa ngoài | Tạo lúc khởi động từ biến môi trường; không đặt hạn 24 giờ | 5.10, BR-19 |
| 5 | Không có cách cấp lại mật khẩu tạm | UC-14 Cấp lại mật khẩu tạm | 4, 5.11, 8.2 |
| 6 | Chuyển trạng thái chỉ có trong hình | Thêm bảng chuyển trạng thái; cho phép `LOCKED → CLOSED` | 5.6 |
| 7 | Hạn mức có thể tính cả tiền rút | Chỉ tính `type = TRANSFER` | BR-07, 7.3 |
| 8 | `request_hash` không có id tài khoản trên URL | Băm method + đường dẫn + body | BR-08, 7.2 |
| 9 | `SOURCE_ACCOUNT_NOT_FOUND` không bao giờ xảy ra | Nguồn không tồn tại trả 403; bỏ mã `SOURCE_` | 5.1, 8.4 |
| 10 | Bút toán cùng thời điểm, sắp xếp không ổn định | Sắp xếp theo `id`; index `(account_id, created_at, id)` | 5.7, 7.3, BR-17 |
| 11 | Lỗi UNIQUE đồng thời có thể thành 500 | Đổi thành 409 tương ứng | 5.4, 8.4 |
| 12 | Các chỗ nhỏ chưa khớp | Tên entity ở 3.3; câu quy tắc 400/409; vai trò ADMIN ở 2.2; phân biệt phiên bản phần mềm và phiên bản tài liệu | 1.3, 2.2, 3.3, 4, 8.4 |

### 12.3. Phiên bản 1.3 (review vòng 3)

| # | Vấn đề ở bản 1.2 | Đã chốt ở bản 1.3 | Mục |
| :---: | :--- | :--- | :--- |
| 1 | Bước 2 so id nguồn với số tài khoản đích, không bao giờ bằng nhau: chuyển cho chính mình lọt qua, ghi −X và +X lên cùng một tài khoản | Kiểm tra BR-04 sau khi tìm ra id tài khoản đích, trước khi khóa | 5.1, BR-04 |
| 2 | `request_hash` băm body gốc: đổi thứ tự field làm báo lỗi nhầm | Băm trên DTO đã parse (gồm id trên URL) | BR-08, 7.2 |
| 3 | Prod không có TELLER; ADMIN quên mật khẩu | Ghi rõ ADMIN thay được TELLER; thêm hạn chế đã biết và Q8 | 5.10, 9, 11 |
| 4 | Token cũ còn dùng được sau khi cấp lại mật khẩu | Ghi vào hạn chế đã biết | 9 |
| 5 | ERD: 1 : 0..3; username = email; thiếu liên kết `created_by`, `changed_by` | Đổi thành 1 : 0..n; "khách: email"; thêm 2 liên kết sang `APP_USER` | 7.1 |

### 12.4. Phiên bản 1.4 (review trước Sprint 1)

| # | Vấn đề ở bản 1.3 | Đã chốt ở bản 1.4 | Mục |
| :---: | :--- | :--- | :--- |
| 1 | UC-02 (Sprint 1) và `created_by` (Sprint 2) cần `app_user`, nhưng phần đăng nhập đặt ở Sprint 4 | Tạo `app_user` và băm BCrypt từ Sprint 1; JWT, phân quyền vẫn ở Sprint 4 | 10.2 |
| 2 | Mục 3.4 ghi Flyway tạo dữ liệu khởi tạo, trái với mục 5.10 | Flyway chỉ tạo bảng và index | 3.4 |
| 3 | `api-design.md` còn theo thiết kế ban đầu, lệch với SRS | Đồng bộ `api-design.md` lên bản 0.2 | 8 |
| 4 | UC-05 chưa nói trả 403 hay 404 khi tài khoản không tồn tại | `CUSTOMER`: 403; `TELLER`, `ADMIN`: 404 | 5.12, 8.4 |

### 12.5. Phiên bản 1.5 (khi làm UC-02)

| # | Vấn đề ở bản 1.4 | Đã chốt ở bản 1.5 | Mục |
| :---: | :--- | :--- | :--- |
| 1 | UC-02 ghi "sai định dạng" nhưng chưa nêu định dạng | CCCD 12 chữ số; điện thoại 10 chữ số, bắt đầu bằng `0` | 5.4 |
| 2 | Chưa rõ email có phân biệt hoa thường khi xét trùng (BR-09) | Không phân biệt; lưu dạng chữ thường | 5.4 |

### 12.6. Phiên bản 1.6 (khi làm UC-04)

| # | Vấn đề ở bản 1.5 | Đã chốt ở bản 1.6 | Mục |
| :---: | :--- | :--- | :--- |
| 1 | BR-11 chưa nói sinh số tài khoản theo cách nào | Tăng dần từ `1000000001` bằng sequence; chấp nhận việc đoán được số tài khoản | 5.5 |
| 2 | Flyway "chỉ tạo bảng và index" nên chưa cho phép sequence | Flyway chỉ tạo cấu trúc: bảng, index, sequence | 3.4, 5.10 |

### 12.7. Phiên bản 1.7 (khi làm UC-03)

| # | Vấn đề ở bản 1.6 | Đã chốt ở bản 1.7 | Mục |
| :---: | :--- | :--- | :--- |
| 1 | UC-03 chỉ có tên và URL, chưa có đặc tả | Thêm mục 5.13: cách tìm tên, phân trang, dạng danh sách, tài khoản đã đóng | 5.13, 8.2 |
| 2 | Tra cứu và đếm tài khoản theo khách chưa có index | Thêm index `account(customer_id)` | 7.3 |

### 12.8. Phiên bản 1.8 (khi làm UC-06)

| # | Vấn đề ở bản 1.7 | Đã chốt ở bản 1.8 | Mục |
| :---: | :--- | :--- | :--- |
| 1 | Chỉ tra key trước khi khóa: yêu cầu gửi lại đang chờ khóa có thể báo lỗi dù lần đầu đã thành công | Tra lại key sau khi khóa, trước các điều kiện khác | 5.1, 5.2, BR-08 |
| 2 | Chưa rõ `Idempotency-Key` có bắt buộc đúng dạng UUID không | Không rỗng, tối đa 64 ký tự | 8.1 |
| 3 | Chưa nói xử lý số tiền có phần lẻ | Từ chối, không làm tròn | 8.1 |
| 4 | Chưa nói khi thiếu biến môi trường của nhân viên | Vẫn khởi động, ghi cảnh báo | 5.10 |

### 12.9. Phiên bản 1.9 (khi làm UC-07)

| # | Vấn đề ở bản 1.8 | Đã chốt ở bản 1.9 | Mục |
| :---: | :--- | :--- | :--- |
| 1 | Q2 còn mở: có số dư tối thiểu không | Không, được rút tới 0 đồng | BR-03, 11 |
| 2 | Mã băm không nhắc tới loại giao dịch: nạp rồi rút cùng số tiền, cùng key có thể bị coi là một yêu cầu | Tính cả loại giao dịch; trường hợp này trả `409 IDEMPOTENCY_KEY_REUSED` | BR-08, 7.2 |
| 3 | Chưa nói thông báo lỗi thiếu tiền có ghi số dư không | Không ghi | 5.2 |

### 12.10. Phiên bản 2.0 (khi làm UC-09, UC-10)

| # | Vấn đề ở bản 1.9 | Đã chốt ở bản 2.0 | Mục |
| :---: | :--- | :--- | :--- |
| 1 | Dòng lịch sử không có mã giao dịch | Thêm `transactionId` | 5.7 |
| 2 | Chưa rõ khi không gửi `month` hoặc gửi sai | Không gửi: toàn bộ lịch sử; sai hoặc rỗng: `400 VALIDATION_ERROR` | 5.7 |
| 3 | UC-10 chưa có mẫu response, chưa nói nhân viên thấy số dư nào | Hai phía `from`, `to`; nhân viên thấy cả hai, khách chỉ thấy tài khoản của mình | 5.7 |
| 4 | Chưa có mã lỗi khi giao dịch không tồn tại | Nhân viên: `404 TRANSACTION_NOT_FOUND`; khách: `403 ACCOUNT_ACCESS_DENIED` | 5.7, 8.4 |
| 5 | UC-09 chưa nói lỗi khi tài khoản không tồn tại | Giống UC-05 | 5.7, 8.4 |

### 12.11. Phiên bản 2.1 (khi làm UC-08)

| # | Vấn đề ở bản 2.0 | Đã chốt ở bản 2.1 | Mục |
| :---: | :--- | :--- | :--- |
| 1 | Q1 còn mở: hạn mức chung hay theo hạng khách | Áp dụng chung cho mọi tài khoản | BR-07, 11 |
| 2 | Q3 còn mở: chuyển tiền nội bộ có thu phí không | Miễn phí ở bản phát hành 1.0 | BR-15, 11 |
| 3 | Chưa nói nhân viên gọi UC-08 trước Sprint 4 thì trả gì | `403 ACCOUNT_ACCESS_DENIED` | 5.1 |
| 4 | Chưa nói số tài khoản đích sai định dạng thì trả gì | `400 VALIDATION_ERROR`; đúng định dạng mà không có mới trả 404 | 5.1 |
| 5 | Chưa nói thông báo lỗi được ghi gì | Không nói bên nào bị khóa; không ghi số dư, số tiền còn được chuyển | 5.1 |

### 12.12. Phiên bản 2.2 (khi làm UC-01 và phân quyền)

| # | Vấn đề ở bản 2.1 | Đã chốt ở bản 2.2 | Mục |
| :---: | :--- | :--- | :--- |
| 1 | Q4 còn mở: khách có tự đăng ký online không | Không, chỉ tại quầy | 11 |
| 2 | Q5 còn mở: khách có xem được tài khoản bị khóa không | Có, cả tài khoản đã đóng | 5.7, 5.12, 11 |
| 3 | Chưa nói khi thiếu khóa ký JWT | Ứng dụng không khởi động; khóa ít nhất 32 byte | 3.5 |
| 4 | Mật khẩu tạm hết hạn nhưng nhập sai mật khẩu thì báo lỗi nào | `INVALID_CREDENTIALS` | 5.8 |
| 5 | Chưa nói tên đăng nhập có phân biệt chữ hoa, chữ thường không | Khách: không; nhân viên: có | 5.8 |
| 6 | Vừa còn mật khẩu tạm vừa sai vai trò thì trả lỗi nào | `PASSWORD_CHANGE_REQUIRED` | 2.3 |
| 7 | Chưa nói ẩn số dư bên kia ở UC-10 bằng cách nào | `balanceAfter` là `null` | 5.7 |
| 8 | Nhân viên gọi UC-08 tạm nhận `ACCOUNT_ACCESS_DENIED` | `ACCESS_DENIED` theo vai trò | 5.1 |

### 12.13. Phiên bản 2.3 (khi làm UC-13 và UC-14)

| # | Vấn đề ở bản 2.2 | Đã chốt ở bản 2.3 | Mục |
| :---: | :--- | :--- | :--- |
| 1 | Chưa nói độ dài tối đa của mật khẩu; BCrypt chỉ nhận 72 byte | Dài hơn 72 byte → `400 WEAK_PASSWORD` | 5.9 |
| 2 | Chưa nói mật khẩu được dùng những ký tự nào | Mọi ký tự, lưu đúng như gõ; cần ít nhất một chữ và một số | 5.9 |
| 3 | Vừa sai mật khẩu hiện tại vừa có mật khẩu mới yếu thì báo lỗi nào | `WRONG_CURRENT_PASSWORD` | 5.9 |
| 4 | Đăng nhập khi mật khẩu tạm còn hạn, tới lúc đổi thì đã hết hạn | `401 TEMP_PASSWORD_EXPIRED` | 5.9 |
| 5 | Đổi và cấp lại mật khẩu cùng lúc | Khóa bản ghi `APP_USER` trước khi kiểm tra | 5.9 |
| 6 | Chưa nói response của UC-14 | Tên đăng nhập, mật khẩu tạm, hạn | 5.11 |

### 12.14. Phiên bản 2.4 (khi làm UC-11 và UC-12)

| # | Vấn đề ở bản 2.3 | Đã chốt ở bản 2.4 | Mục |
| :---: | :--- | :--- | :--- |
| 1 | Thư viện JSON mặc định hiểu `"status": 2` là `CLOSED`, dễ đóng nhầm tài khoản | Chỉ nhận đúng ba chữ; còn lại `400 VALIDATION_ERROR` | 5.6 |
| 2 | Chưa nói lý do rỗng hoặc quá dài thì sao | `400 VALIDATION_ERROR`; tối đa 255 ký tự | 5.6 |
| 3 | Chưa nói khi tài khoản không tồn tại | `404 ACCOUNT_NOT_FOUND` | 5.6 |
| 4 | Hibernate mặc định ghi lại mọi cột khi đổi trạng thái | Chỉ ghi `status` và `version` | 5.6 |
| 5 | Gửi lại yêu cầu đã thành công thì trả gì | `409 INVALID_STATUS_TRANSITION`, không ghi nhật ký lần hai | 5.6 |

### 12.15. Phiên bản 2.5 (khi làm nhật ký request)

| # | Vấn đề ở bản 2.4 | Đã chốt ở bản 2.5 | Mục |
| :---: | :--- | :--- | :--- |
| 1 | "API" có gồm query string không | Không, chỉ method và đường dẫn | 9 |
| 2 | Đăng nhập sai thì ghi người gọi là gì | `anonymous`; không ghi tên đăng nhập, vì người dùng hay gõ nhầm mật khẩu vào đó | 9 |
| 3 | "Người gọi" là gì | `userId`; token không hợp lệ thì `anonymous` | 9 |
| 4 | "Thời điểm" là lúc nhận hay lúc xong | Lúc xong, theo UTC | 9 |
| 5 | "Log chi tiết" ở `dev` là gì | DEBUG cho code của MiniBank và câu SQL, không gồm tham số SQL | 3.5 |
| 6 | Không chọn profile thì log mức nào | INFO như `prod` | 3.5 |

### 12.16. Phiên bản 2.6 (khi làm Docker, CI)

| # | Vấn đề ở bản 2.5 | Đã chốt ở bản 2.6 | Mục |
| :---: | :--- | :--- | :--- |
| 1 | Cổng database chỉ cho `minibank-app`, nhưng khi lập trình cần nối từ máy ngoài | Mặc định đóng; mở bằng `docker-compose.dev.yml` | 3.5 |
| 2 | Chưa nói deploy lên đâu | Chỉ làm CI; deploy để ở Q9 | 11 |
| 3 | Client dùng HTTPS, ứng dụng chạy HTTP | Chỉ mở cổng 8080 cho máy chạy Docker; HTTPS do reverse proxy | 3.5 |
| 4 | Container chạy profile nào | `prod`, đổi bằng `SPRING_PROFILES_ACTIVE` | 3.5 |
| 5 | "70% độ bao phủ" đo theo gì | Theo dòng code, gộp cả package `service` | 9 |

### 12.17. Phiên bản 2.7 (rà soát trước khi phát hành 1.0)

| # | Vấn đề ở bản 2.6 | Đã chốt ở bản 2.7 | Mục |
| :---: | :--- | :--- | :--- |
| 1 | Q9 còn mở: deploy lên đâu | Bản 1.0 không deploy, chạy bằng Docker Compose trên máy cá nhân | 3.5, 10, 11 |
| 2 | Sơ đồ ghi mỗi khách có tối đa một tài khoản đăng nhập, nhưng bảng cột `APP_USER` chưa ghi ràng buộc | Ghi rõ `UNIQUE` cho `customer_id`, đúng như database | 7.2 |

### 12.18. Phiên bản 2.8 (khi làm cấp lại mật khẩu ADMIN)

| # | Vấn đề ở bản 2.7 | Đã chốt ở bản 2.8 | Mục |
| :---: | :--- | :--- | :--- |
| 1 | Q8 còn mở: ADMIN quên mật khẩu | Lệnh `--reset-admin-password` trên máy chủ, không có API | 5.10, 9, 11 |
| 2 | Ai đặt mật khẩu mới, có hạn không | Hệ thống sinh ngẫu nhiên, hạn 24 giờ như `BR-19` | 5.10 |
| 3 | Không có hoặc có nhiều `ADMIN` | Báo lỗi, không đổi và không tạo gì | 5.10 |
| 4 | Có áp dụng cho `TELLER` không | Không, để cho chức năng quản lý nhân viên | 5.10 |

### 12.19. Phiên bản 2.9 (khi làm quản lý nhân viên)

| # | Vấn đề ở bản 2.8 | Đã chốt ở bản 2.9 | Mục |
| :---: | :--- | :--- | :--- |
| 1 | Chưa có cách tạo `TELLER` ở `prod` | UC-15 đến UC-18, chỉ cho `ADMIN` | 2.3, 4, 5.14, 8.2 |
| 2 | Tạo được vai trò nào | Chỉ `TELLER` | 5.14 |
| 3 | Khóa người còn token thì sao | Token mất hiệu lực ngay ở request tiếp theo (`BR-20`) | 5.8, 6, 8.4 |
| 4 | Nhân viên nghỉ việc: xóa hay khóa | Chỉ khóa, để còn truy ra người thực hiện giao dịch | 5.14 |
| 5 | Tên đăng nhập có thể trùng email của khách | Không cho dùng `@` | 5.14 |
| 6 | Lưu dấu vết ở đâu | Trong log, không có bảng riêng | 5.14 |

### 12.20. Phiên bản 3.0 (khi làm giao diện web cho khách hàng)

| # | Vấn đề ở bản 2.9 | Đã chốt ở bản 3.0 | Mục |
| :---: | :--- | :--- | :--- |
| 1 | Giao diện web nằm ngoài phạm vi | Thêm sau bản 1.0, trước mắt cho `CUSTOMER` | 1.3, 5.15 |
| 2 | Khách không có cách biết mã tài khoản của mình | UC-19 | 2.3, 4, 5.15, 8.2 |
| 3 | Đặt giao diện ở đâu | Trong chính ứng dụng, HTML/CSS/JavaScript thuần, không thêm dịch vụ | 3.3 |
| 4 | Lưu token ở đâu | `sessionStorage`, kèm `Content-Security-Policy` | 5.15 |
| 5 | Mất mạng khi đang chuyển tiền | Thử lại với `Idempotency-Key` cũ | 5.15 |
| 6 | Có hiện tên người nhận không | Không | 5.15 |
| 7 | Mục 1.3 còn ghi tài liệu phiên bản "2.8" | Sửa lại cho khớp | 1.3 |

### 12.21. Phiên bản 3.1 (khi làm giao diện web cho nhân viên)

| # | Vấn đề ở bản 3.0 | Đã chốt ở bản 3.1 | Mục |
| :---: | :--- | :--- | :--- |
| 1 | Nhân viên chưa có màn hình | Màn hình cho `TELLER` và `ADMIN` | 5.15 |
| 2 | Không có cách xem một khách hàng theo mã | Thêm `GET /customers/{id}` vào UC-03 | 5.13, 8.2 |
| 3 | Tìm khách theo số tài khoản, CCCD, số điện thoại | Chưa làm; vẫn chỉ tìm theo tên | 5.13 |
| 4 | Danh sách khách hiện CCCD thế nào | Chỉ 4 số cuối trên giao diện | 5.15 |
| 5 | Nạp, rút có bước xác nhận không | Có | 5.15 |
| 6 | Mất mạng khi gọi API tạo mới không có `Idempotency-Key` | Không tự gửi lại, hướng dẫn kiểm tra | 5.15 |
| 7 | Hiện mật khẩu tạm thế nào | Hộp thoại một lần, không lưu | 5.15 |

### 12.22. Phiên bản 3.2 (khi làm tìm khách theo số)

| # | Vấn đề ở bản 3.1 | Đã chốt ở bản 3.2 | Mục |
| :---: | :--- | :--- | :--- |
| 1 | Chỉ tìm được khách theo tên | Thêm `POST /customers/search`: theo số tài khoản hoặc CCCD | 5.13, 8.2 |
| 2 | CCCD là thông tin nhạy cảm | Gửi trong body, không nằm trên URL, log hay thông báo lỗi | 5.13 |
| 3 | Khớp một phần hay chính xác | Chính xác, để không dò được từ vài chữ số | 5.13 |
| 4 | Tài khoản đã đóng | Vẫn tìm ra chủ tài khoản | 5.13 |
| 5 | Tìm theo số điện thoại | Chưa làm: có thể trùng giữa các khách và cũng dài 10 chữ số | 5.13 |
| 6 | Tìm tên không cần gõ dấu | Chưa làm: vẫn phân biệt dấu | 5.13 |

### 12.23. Phiên bản 3.3 (chốt Q6)

| # | Vấn đề ở bản 3.2 | Đã chốt ở bản 3.3 | Mục |
| :---: | :--- | :--- | :--- |
| 1 | Q6 còn mở: lịch sử giao dịch lưu bao lâu | Vô thời hạn trong phạm vi dự án này, để bảo toàn khả năng đối chiếu sổ cái (`BR-17`) | 7, 11 |

### 12.24. Phiên bản 3.4 (khi làm tìm tên không cần gõ dấu)

| # | Vấn đề ở bản 3.3 | Đã chốt ở bản 3.4 | Mục |
| :---: | :--- | :--- | :--- |
| 1 | Tìm tên phải gõ đúng dấu | Không phân biệt dấu; `đ` và `d` như nhau | 5.13 |
| 2 | Từ khóa có dấu thì khớp thế nào | Cũng bỏ dấu, nên `Hoà` khớp `Hòa`; đổi lại `Hà` khớp cả `Hạ` | 5.13 |
| 3 | Bỏ dấu lúc nào | Khi lưu, ở cột `full_name_search` do PostgreSQL tự tính | 7.2 |

### 12.25. Phiên bản 3.5 (khi nâng cấp giao diện web)

| # | Vấn đề ở bản 3.4 | Đã chốt ở bản 3.5 | Mục |
| :---: | :--- | :--- | :--- |
| 1 | Không có API lịch sử chung cho mọi tài khoản | Giao diện trộn lịch sử của các tài khoản chưa đóng; không thêm API | 5.15 |
| 2 | Chuyển tiền nhanh có bỏ bước xác nhận không | Không | 5.15 |
| 3 | Ẩn số dư áp dụng cho ai, nhớ bao lâu | Chỉ khách hàng; nhớ trong tab, xóa khi đăng xuất | 5.15 |
| 4 | Chọn nhanh số tiền thay hay cộng dồn | Thay số đang nhập | 5.15 |
| 5 | Số liệu tổng quan lấy từ đâu | `totalItems` của API danh sách sẵn có; không thêm API | 5.15 |
| 6 | Dùng font Inter từ đâu | File đặt trong `/ui/fonts`, thêm `font-src 'self'` vào `Content-Security-Policy` | 5.15 |

### 12.26. Phiên bản 3.6 (khi làm trang tổng quan cho ADMIN)

| # | Vấn đề ở bản 3.5 | Đã chốt ở bản 3.6 | Mục |
| :---: | :--- | :--- | :--- |
| 1 | Ai xem được số liệu toàn hệ thống và nhật ký tài khoản | Chỉ `ADMIN` | 2.3, 5.16 |
| 2 | "Hôm nay" tính thế nào | Từ 00:00 giờ Việt Nam (`BR-18`) | 5.16 |
| 3 | Thống kê bao nhiêu ngày | 7 hoặc 30 ngày, tính cả hôm nay; ngày trống có giá trị 0 | 5.16 |
| 4 | Tổng số dư có tính tài khoản bị khóa không | Có | 5.16 |
| 5 | Nhật ký gồm những gì | Khóa, mở khóa, đóng tài khoản; không có khóa giao dịch viên | 5.16 |
| 6 | Trang chính của `ADMIN` | Tổng quan; `TELLER` vẫn vào danh sách khách hàng | 5.15 |
| 7 | Thống kê theo ngày phải đọc cả bảng giao dịch | Thêm index `(created_at)` (migration V8) | 7.3 |

### 12.27. Phiên bản 3.7 (khi làm tên và danh bạ người nhận)

| # | Vấn đề ở bản 3.6 | Đã chốt ở bản 3.7 | Mục |
| :---: | :--- | :--- | :--- |
| 1 | Khách không biết đang chuyển cho ai | Hiện tên người nhận đã che, thay cho quyết định số 6 ở mục 12.20 | 5.15, 5.17 |
| 2 | Tài khoản nhận bị khóa hoặc đã đóng | Vẫn trả tên, không báo trạng thái | 5.17 |
| 3 | Chưa tra được tên thì có chuyển được không | Giao diện không cho sang bước xác nhận; API chuyển tiền không đổi | 5.15, 5.17 |
| 4 | Danh bạ lưu gì | Tài khoản nhận và tên gợi nhớ, riêng từng khách (migration V9) | 5.17, 7.2 |
| 5 | Lưu trùng một tài khoản | `409 RECIPIENT_EXISTS`, có `UNIQUE` trong database | 5.17, 8.4 |
| 6 | Sửa tên gợi nhớ | Chưa làm; xóa rồi lưu lại | 5.17 |
| 7 | Xóa người nhận | Xóa hẳn; của khách khác thì trả `404` như không tồn tại | 5.17, 8.4 |
