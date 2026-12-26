# MiniBank – Thiết kế API

Phiên bản: 0.2 · Người viết: Phạm Khương Duy · Ngày: 22/12/2026

> Tài liệu này bổ sung chi tiết payload cho [SRS v3.7](srs.md). Phân quyền, quy tắc nghiệp vụ và **bảng mã lỗi đầy đủ** nằm ở SRS (mục 2.3, 6, 8.4). Nếu có điểm khác nhau, SRS đúng.

## 1. Quy ước chung

- Định dạng dữ liệu: JSON (`Content-Type: application/json`), tên field kiểu `camelCase`
- Xác thực: header `Authorization: Bearer <token>` (trừ `POST /auth/login`)
- Nạp, rút, chuyển tiền: bắt buộc header `Idempotency-Key` (nên là UUID do client sinh, tối đa 64 ký tự)
- Mọi API (trừ đăng nhập) còn có thể trả: `UNAUTHENTICATED` (401), `PASSWORD_CHANGE_REQUIRED`, `ACCESS_DENIED` (403). Vai trò của từng API: SRS mục 8.2
- Số tiền: số nguyên, đơn vị VND (không dùng số thập phân)
- Thời gian: ISO-8601 có múi giờ, ví dụ `2026-12-18T09:00:00+07:00`
- `{id}` trong URL là số định danh, ví dụ `/accounts/{id}` → `/accounts/1`

## 2. Danh sách API

| # | Chức năng | Use case | Method | URL | Thành công |
|---|---|---|---|---|---|
| 1 | Đăng nhập | UC-01 | POST | /auth/login | 200 |
| 2 | Đổi mật khẩu | UC-13 | POST | /auth/change-password | 200 |
| 3 | Đăng ký khách hàng | UC-02 | POST | /customers | 201 |
| 4 | Xem, tìm khách hàng theo tên | UC-03 | GET | /customers?name=&page=0&size=20 | 200 |
| 5 | Xem các tài khoản của khách hàng | UC-03 | GET | /customers/{id}/accounts?page=0&size=20 | 200 |
| 6 | Cấp lại mật khẩu tạm | UC-14 | POST | /customers/{id}/reset-password | 200 |
| 7 | Mở tài khoản | UC-04 | POST | /accounts | 201 |
| 8 | Xem một tài khoản | UC-05 | GET | /accounts/{id} | 200 |
| 9 | Khóa, mở khóa, đóng tài khoản | UC-11, 12 | PATCH | /accounts/{id} | 200 |
| 10 | Nạp tiền | UC-06 | POST | /accounts/{id}/deposits | 201 |
| 11 | Rút tiền | UC-07 | POST | /accounts/{id}/withdrawals | 201 |
| 12 | Chuyển tiền | UC-08 | POST | /transfers | 201 |
| 13 | Xem lịch sử giao dịch theo tháng | UC-09 | GET | /accounts/{id}/transactions?month=2026-12&page=0&size=20 | 200 |
| 14 | Xem chi tiết một giao dịch | UC-10 | GET | /transactions/{id} | 200 |
| 15 | Tạo giao dịch viên | UC-15 | POST | /staff | 201 |
| 16 | Xem danh sách giao dịch viên | UC-16 | GET | /staff?page=0&size=20 | 200 |
| 17 | Khóa, mở khóa giao dịch viên | UC-17 | PATCH | /staff/{id} | 200 |
| 18 | Cấp lại mật khẩu tạm cho giao dịch viên | UC-18 | POST | /staff/{id}/reset-password | 200 |
| 19 | Xem các tài khoản của tôi | UC-19 | GET | /accounts?page=0&size=20 | 200 |
| 20 | Xem một khách hàng | UC-03 | GET | /customers/{id} | 200 |
| 21 | Tìm khách hàng theo số tài khoản, CCCD | UC-03 | POST | /customers/search | 200 |
| 22 | Xem số liệu tổng quan | UC-20 | GET | /reports/overview?days=7 | 200 |
| 23 | Xem nhật ký tài khoản | UC-21 | GET | /account-status-logs?month=2026-12&page=0&size=20 | 200 |
| 24 | Tra tên người nhận | UC-22 | GET | /recipients/lookup?accountNumber=1000000002 | 200 |
| 25 | Xem danh bạ người nhận | UC-23 | GET | /recipients?page=0&size=20 | 200 |
| 26 | Lưu người nhận | UC-23 | POST | /recipients | 201 |
| 27 | Xóa người nhận | UC-23 | DELETE | /recipients/{id} | 204 |

## 3. Chi tiết API

### 3.1. Chuyển tiền

`POST /transfers` (bắt buộc header `Idempotency-Key`)

Request body:

```json
{
  "fromAccountId": 1,
  "toAccountNumber": "1000000002",
  "amount": 500000,
  "description": "Tra tien an trua"
}
```

Response thành công (201), `balanceAfter` là số dư của tài khoản nguồn:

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

`toAccountNumber` phải đúng 10 chữ số, nếu không trả `VALIDATION_ERROR`. Không trả số dư của bên nhận. Gửi lại cùng key, cùng nội dung thì nhận đúng response lần đầu, không chuyển lần hai.

Lỗi nghiệp vụ: `IDEMPOTENCY_KEY_REQUIRED`, `INVALID_AMOUNT`, `SAME_ACCOUNT_TRANSFER`, `ACCOUNT_ACCESS_DENIED`, `DESTINATION_ACCOUNT_NOT_FOUND`, `IDEMPOTENCY_KEY_REUSED`, `ACCOUNT_NOT_ACTIVE`, `INSUFFICIENT_BALANCE`, `DAILY_LIMIT_EXCEEDED`

### 3.2. Rút tiền

`POST /accounts/{id}/withdrawals` (bắt buộc header `Idempotency-Key`)

Request body:

```json
{
  "amount": 300000,
  "description": "Rut tien mat"
}
```

Response thành công (201):

```json
{
  "transactionId": 1002,
  "accountId": 1,
  "type": "WITHDRAWAL",
  "amount": 300000,
  "balanceAfter": 1200000,
  "createdAt": "2026-12-18T09:05:00+07:00"
}
```

Lỗi nghiệp vụ: `IDEMPOTENCY_KEY_REQUIRED`, `INVALID_AMOUNT`, `ACCOUNT_NOT_FOUND`, `IDEMPOTENCY_KEY_REUSED`, `ACCOUNT_NOT_ACTIVE`, `INSUFFICIENT_BALANCE`

Được rút tới khi còn 0 đồng. `amount` trong response luôn là số dương. Lỗi `INSUFFICIENT_BALANCE` không ghi số dư hiện tại. Dùng lại key của một lần nạp cho lần rút trả `IDEMPOTENCY_KEY_REUSED`.

### 3.3. Nạp tiền

`POST /accounts/{id}/deposits` (bắt buộc header `Idempotency-Key`)

Request body:

```json
{
  "amount": 2000000,
  "description": "Nop tien mat"
}
```

Response thành công (201):

```json
{
  "transactionId": 1003,
  "accountId": 1,
  "type": "DEPOSIT",
  "amount": 2000000,
  "balanceAfter": 3200000,
  "createdAt": "2026-12-18T09:10:00+07:00"
}
```

Lỗi nghiệp vụ: như rút tiền, trừ `INSUFFICIENT_BALANCE`

### 3.4. Khóa, mở khóa, đóng tài khoản

`PATCH /accounts/{id}`

Request body (`status`: đúng một trong ba chữ `LOCKED`, `ACTIVE`, `CLOSED`; `reason` bắt buộc, tối đa 255 ký tự):

```json
{
  "status": "LOCKED",
  "reason": "Khach bao mat giay to"
}
```

Response thành công (200): thông tin tài khoản sau khi cập nhật.

Lỗi: `VALIDATION_ERROR`, `ACCOUNT_NOT_FOUND`, `INVALID_STATUS_TRANSITION`, `ACCOUNT_BALANCE_NOT_ZERO`

Gửi lại một yêu cầu đã thành công sẽ nhận `INVALID_STATUS_TRANSITION`; gọi `GET /accounts/{id}` để biết trạng thái hiện tại.

### 3.5. Xem một tài khoản

`GET /accounts/{id}`

Response thành công (200):

```json
{
  "id": 1,
  "accountNumber": "1000000001",
  "customerId": 1,
  "balance": 2000000,
  "status": "ACTIVE",
  "createdAt": "2026-12-18T09:00:00+07:00"
}
```

Khi tài khoản không tồn tại: `CUSTOMER` nhận `403 ACCOUNT_ACCESS_DENIED`; `TELLER`, `ADMIN` nhận `404 ACCOUNT_NOT_FOUND` (SRS mục 5.12).

### 3.6. Đăng ký khách hàng

`POST /customers`

Request body:

```json
{
  "fullName": "Nguyen Van A",
  "dateOfBirth": "2000-01-01",
  "idNumber": "001200000001",
  "email": "a@example.com",
  "phone": "0900000001"
}
```

Response thành công (201). `temporaryPassword` chỉ xuất hiện **một lần** trong response này và hết hạn sau 24 giờ:

```json
{
  "id": 1,
  "fullName": "Nguyen Van A",
  "dateOfBirth": "2000-01-01",
  "idNumber": "001200000001",
  "email": "a@example.com",
  "phone": "0900000001",
  "createdAt": "2026-12-22T09:00:00+07:00",
  "username": "a@example.com",
  "temporaryPassword": "<mat khau tam>",
  "temporaryPasswordExpiresAt": "2026-12-23T09:00:00+07:00"
}
```

Lỗi nghiệp vụ: `VALIDATION_ERROR`, `CUSTOMER_UNDERAGE`, `EMAIL_ALREADY_EXISTS`, `ID_NUMBER_ALREADY_EXISTS`

### 3.7. Mở tài khoản

`POST /accounts`

Request body:

```json
{
  "customerId": 1
}
```

Response thành công (201): cùng cấu trúc với mục 3.5, `balance` là `0`, `status` là `ACTIVE`.

Lỗi nghiệp vụ: `VALIDATION_ERROR`, `CUSTOMER_NOT_FOUND`, `ACCOUNT_LIMIT_REACHED`

### 3.8. Tìm khách hàng

`GET /customers?name=&page=0&size=20` (mọi tham số đều không bắt buộc)

`name` khớp một phần, không phân biệt hoa thường và dấu: `nguyen` khớp `Nguyễn`.

Response thành công (200):

```json
{
  "items": [
    {
      "id": 1,
      "fullName": "Nguyen Van A",
      "dateOfBirth": "2000-01-01",
      "idNumber": "001200000001",
      "email": "a@example.com",
      "phone": "0900000001",
      "createdAt": "2026-12-22T09:00:00+07:00"
    }
  ],
  "page": 0,
  "size": 20,
  "totalItems": 1,
  "totalPages": 1
}
```

Lỗi nghiệp vụ: `VALIDATION_ERROR`

### 3.9. Xem các tài khoản của khách hàng

`GET /customers/{id}/accounts?page=0&size=20`

Response thành công (200): cùng khung phân trang với mục 3.8, mỗi phần tử trong `items` có cấu trúc như mục 3.5.

Lỗi nghiệp vụ: `VALIDATION_ERROR`, `CUSTOMER_NOT_FOUND`

### 3.10. Lịch sử giao dịch

`GET /accounts/{id}/transactions?month=2026-12&page=0&size=20`

`month` (`YYYY-MM`, theo giờ Việt Nam) không bắt buộc; `page` từ 0, `size` từ 1 đến 100. Mới nhất trước.

Response thành công (200), `amount` dương là tiền vào, âm là tiền ra:

```json
{
  "items": [
    {
      "transactionId": 1002,
      "type": "WITHDRAWAL",
      "amount": -300000,
      "description": "Rut tien mat",
      "balanceAfter": 1200000,
      "createdAt": "2026-12-18T09:05:00+07:00"
    }
  ],
  "page": 0,
  "size": 20,
  "totalItems": 1,
  "totalPages": 1
}
```

Lỗi: `VALIDATION_ERROR`; nhân viên: `ACCOUNT_NOT_FOUND`; `CUSTOMER`: `ACCOUNT_ACCESS_DENIED`

### 3.11. Chi tiết giao dịch

`GET /transactions/{id}`

Response thành công (200), `amount` luôn dương; `from` là `null` khi nạp, `to` là `null` khi rút:

```json
{
  "transactionId": 1001,
  "type": "TRANSFER",
  "amount": 500000,
  "description": "Tra tien an trua",
  "from": { "accountNumber": "1000000001", "balanceAfter": 1500000 },
  "to": { "accountNumber": "1000000002", "balanceAfter": 700000 },
  "createdAt": "2026-12-18T09:00:00+07:00"
}
```

Với `CUSTOMER`, `balanceAfter` của tài khoản không phải của mình là `null`.

Lỗi: `VALIDATION_ERROR`; nhân viên: `TRANSACTION_NOT_FOUND`; `CUSTOMER`: `ACCOUNT_ACCESS_DENIED`

### 3.12. Đăng nhập

`POST /auth/login` (không cần token; token gửi kèm bị bỏ qua)

Request body:

```json
{
  "username": "an@example.com",
  "password": "<mat khau>"
}
```

Response thành công (200):

```json
{
  "accessToken": "<JWT>",
  "role": "CUSTOMER",
  "mustChangePassword": true
}
```

Token có hiệu lực 30 phút. Khi `mustChangePassword` là `true`, token chỉ gọi được `POST /auth/change-password`.

Lỗi: `VALIDATION_ERROR`, `INVALID_CREDENTIALS`, `TEMP_PASSWORD_EXPIRED`

Khóa ký JWT đọc từ biến môi trường `JWT_SECRET`, ít nhất 32 ký tự. Lệnh PowerShell sinh khóa ngẫu nhiên và ghi thẳng vào `.env`, không hiện ra màn hình:

```powershell
$b = New-Object byte[] 48; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [IO.File]::AppendAllText("$PWD\.env", "`r`nJWT_SECRET=" + [Convert]::ToBase64String($b) + "`r`n")
```

### 3.13. Đổi mật khẩu

`POST /auth/change-password` (gọi được cả khi còn mật khẩu tạm)

Request body:

```json
{
  "currentPassword": "<mat khau hien tai>",
  "newPassword": "<mat khau moi>"
}
```

Mật khẩu mới: ít nhất 8 ký tự, có cả chữ và số, tối đa 72 byte, khác mật khẩu hiện tại.

Response thành công (200), dùng token này thay cho token cũ:

```json
{
  "accessToken": "<JWT>"
}
```

Lỗi: `VALIDATION_ERROR`, `WRONG_CURRENT_PASSWORD`, `TEMP_PASSWORD_EXPIRED`, `WEAK_PASSWORD`

### 3.14. Cấp lại mật khẩu tạm

`POST /customers/{id}/reset-password` (không có body). Chỉ dùng cho khách hàng; `ADMIN` quên mật khẩu thì cấp lại bằng dòng lệnh, không có API (SRS mục 5.10).

Response thành công (200), mật khẩu tạm chỉ hiện một lần:

```json
{
  "username": "an@example.com",
  "temporaryPassword": "<mat khau tam>",
  "temporaryPasswordExpiresAt": "2026-12-19T09:00:00+07:00"
}
```

Lỗi: `VALIDATION_ERROR`, `CUSTOMER_NOT_FOUND`

### 3.15. Quản lý giao dịch viên

Chỉ `ADMIN` gọi được. Quy tắc: SRS mục 5.14.

`POST /staff`:

```json
{
  "username": "lan.nguyen",
  "fullName": "Nguyễn Thị Lan"
}
```

Response thành công (201), mật khẩu tạm chỉ hiện một lần:

```json
{
  "id": 7,
  "username": "lan.nguyen",
  "fullName": "Nguyễn Thị Lan",
  "status": "ACTIVE",
  "temporaryPassword": "<mat khau tam>",
  "temporaryPasswordExpiresAt": "2026-12-24T09:00:00+07:00"
}
```

`PATCH /staff/{id}`, body `{"status": "DISABLED"}` để khóa, `{"status": "ACTIVE"}` để mở khóa. Response (200); mỗi phần tử trong `items` của `GET /staff` cũng có dạng này. `fullName` là `null` với nhân viên tạo từ biến môi trường:

```json
{
  "id": 7,
  "username": "lan.nguyen",
  "fullName": "Nguyễn Thị Lan",
  "status": "DISABLED"
}
```

`POST /staff/{id}/reset-password` (không có body): response giống khi cấp lại mật khẩu cho khách.

Lỗi: `VALIDATION_ERROR`, `USERNAME_ALREADY_EXISTS` (tạo), `STAFF_NOT_FOUND`, `INVALID_STATUS_TRANSITION` (khóa, mở khóa)

### 3.16. Xem các tài khoản của tôi

`GET /accounts?page=0&size=20` – chỉ `CUSTOMER`. Khách lấy từ token, không có tham số chọn khách.

Response thành công (200): cùng khung phân trang với mục 3.8, mỗi phần tử trong `items` có cấu trúc như mục 3.5. Gồm cả tài khoản `LOCKED` và `CLOSED`; khách chưa có tài khoản thì `items` rỗng.

Lỗi: `VALIDATION_ERROR`; nhân viên gọi thì `ACCESS_DENIED`

### 3.17. Xem một khách hàng

`GET /customers/{id}` – `TELLER`, `ADMIN`

Response thành công (200): cấu trúc như một phần tử trong `items` ở mục 3.8.

Lỗi nghiệp vụ: `CUSTOMER_NOT_FOUND`

### 3.18. Tìm khách hàng theo số tài khoản, CCCD

`POST /customers/search` – `TELLER`, `ADMIN`. Chỉ đọc; dùng `POST` để CCCD không nằm trên URL.

Request, gửi đúng một trong hai trường:

| Trường | Kiểu | Định dạng |
|---|---|---|
| accountNumber | string | 10 chữ số, khớp chính xác |
| idNumber | string | 12 chữ số, khớp chính xác |

```json
{
  "accountNumber": "1000000001"
}
```

Response thành công (200): cấu trúc như mục 3.8, với `size` là 1. Không tìm thấy thì `items` rỗng.

Lỗi nghiệp vụ: `VALIDATION_ERROR`

### 3.19. Xem số liệu tổng quan

`GET /reports/overview?days=7` – chỉ `ADMIN`. `days` là `7` (mặc định) hoặc `30`, tính cả hôm nay.

Response thành công (200):

```json
{
  "customerCount": 4,
  "totalBalance": 15750000,
  "accounts": { "active": 5, "locked": 1, "closed": 1 },
  "daily": [
    {
      "date": "2026-12-25",
      "deposits": { "count": 3, "amount": 16250000 },
      "withdrawals": { "count": 1, "amount": 500000 },
      "transfers": { "count": 0, "amount": 0 }
    }
  ]
}
```

- `totalBalance`: gồm cả tài khoản bị khóa.
- `daily`: đủ 7 hoặc 30 phần tử, từ ngày cũ tới hôm nay (ví dụ trên chỉ ghi phần tử cuối). `date` theo giờ Việt Nam.

Lỗi nghiệp vụ: `VALIDATION_ERROR`

### 3.20. Xem nhật ký tài khoản

`GET /account-status-logs?month=2026-12&page=0&size=20` – chỉ `ADMIN`. Bỏ `month` để xem toàn bộ. Mới nhất ở trên, phân trang như mục 3.8.

Mỗi phần tử trong `items`:

```json
{
  "id": 5,
  "changedAt": "2026-12-25T08:15:00Z",
  "accountId": 5,
  "accountNumber": "1000000005",
  "customerName": "Nguyễn Văn An",
  "oldStatus": "ACTIVE",
  "newStatus": "LOCKED",
  "reason": "Khách yêu cầu",
  "changedBy": "admin"
}
```

`changedBy` là tên đăng nhập của người thực hiện.

Lỗi nghiệp vụ: `VALIDATION_ERROR`

### 3.21. Tra tên người nhận

`GET /recipients/lookup?accountNumber=1000000002` – chỉ `CUSTOMER`.

Response thành công (200):

```json
{
  "accountNumber": "1000000002",
  "maskedName": "N. V. An"
}
```

Tài khoản bị khóa hoặc đã đóng trả kết quả giống tài khoản thường.

Lỗi nghiệp vụ: `VALIDATION_ERROR`, `DESTINATION_ACCOUNT_NOT_FOUND`

### 3.22. Danh bạ người nhận

Chỉ `CUSTOMER`, chỉ danh bạ của chính mình.

**Lưu:** `POST /recipients`

```json
{
  "accountNumber": "1000000002",
  "nickname": "Anh An"
}
```

Response thành công (201):

```json
{
  "id": 1,
  "accountNumber": "1000000002",
  "maskedName": "N. V. An",
  "nickname": "Anh An"
}
```

Lỗi nghiệp vụ: `VALIDATION_ERROR`, `DESTINATION_ACCOUNT_NOT_FOUND`, `RECIPIENT_EXISTS`

**Xem:** `GET /recipients?page=0&size=20` trả các phần tử như trên, xếp theo `nickname`, phân trang như mục 3.8.

**Xóa:** `DELETE /recipients/{id}` trả `204`, không có body. Lỗi nghiệp vụ: `RECIPIENT_NOT_FOUND`

## 4. Định dạng lỗi

Bảng mã lỗi đầy đủ: SRS mục 8.4. Mẫu response lỗi:

```json
{
  "status": 409,
  "errorCode": "INSUFFICIENT_BALANCE",
  "message": "So du tai khoan khong du de thuc hien giao dich",
  "timestamp": "2026-12-18T09:00:00+07:00"
}
```

Quy tắc: không bao giờ trả stack trace hoặc thông tin bên trong server cho client.

## 5. Quyết định đã chốt

### 5.1. Chuyển tiền cho chính tài khoản nguồn

- Không cho phép; trả `400 SAME_ACCOUNT_TRANSFER` (`BR-04`).
- Client gửi id tài khoản nguồn nhưng gửi **số tài khoản** đích, nên chỉ so sánh được sau khi đã tìm ra id tài khoản đích trong database, trước khi khóa bản ghi.
- Bản 0.1 so sánh ngay từ request vì khi đó cả hai đều là id; cách đó không còn dùng được.

## 6. Thay đổi so với bản 0.1

- Chuyển tiền dùng `toAccountNumber` thay cho `toAccountId`; bỏ mã `SOURCE_ACCOUNT_NOT_FOUND`.
- Thêm header `Idempotency-Key`, field `balanceAfter`; bỏ field `status` trong response giao dịch.
- Thêm API đăng nhập, đổi mật khẩu, cấp lại mật khẩu tạm; `PATCH /accounts/{id}` thêm `reason` và `CLOSED`.
- Bỏ các API không có trong SRS: `GET /customers/{id}` (có lại từ SRS 3.1), `DELETE /customers/{id}`, `GET /accounts` (có lại từ SRS 3.0, chỉ cho khách xem tài khoản của mình), `PUT /accounts/{id}`, `DELETE /accounts/{id}`.
- `status` trong response lỗi là mã HTTP dạng số, không phải chuỗi `"ERROR"`.
