# Employee Management System - Authentication & Security Module

## Tổng Quan
Đây là module xác thực và bảo mật cho hệ thống Quản lý Nhân sự (Employee Management System) sử dụng Spring Boot, Spring Security, và JWT (JSON Web Token).

---

## 1. Phân Tích Sự Khác Biệt Giữa Access Token và Refresh Token

### 1.1 Access Token

**Mục Đích:**
- Cấp quyền truy cập tức thời vào các tài nguyên API
- Xác thực danh tính người dùng trong từng request
- Chứa thông tin quyền (roles) để phân quyền

**Vòng Đời:**
- Thời gian sống **ngắn** (thường 15 phút)
- Được gửi trong header Authorization của mỗi request: `Authorization: Bearer <access_token>`
- Tự động hết hiệu lực khi hết hạn

**Phương Án Lưu Trữ An Toàn:**
- **Phía Client:** Lưu trong **Memory** hoặc **SessionStorage** (KHÔNG nên lưu LocalStorage để tránh XSS)
- **Phía Server:** Lưu trong bảng `tokens` với các trường:
  - `token_value`: Giá trị token (mã hóa nếu cần)
  - `token_type`: "ACCESS_TOKEN"
  - `revoked`: Cờ thu hồi (mặc định false)
  - `expired`: Cờ hết hạn (mặc định false)
  - `employee_id`: Liên kết với nhân viên
  - `created_at`: Thời điểm tạo
  - `expires_at`: Thời điểm hết hạn

**Payload Ví Dụ:**
```json
{
  "sub": "username",
  "roles": ["ROLE_ADMIN", "ROLE_USER"],
  "type": "ACCESS_TOKEN",
  "iat": 1718000000,
  "exp": 1718000900
}
```

### 1.2 Refresh Token

**Mục Đích:**
- Cấp lại Access Token mới mà không yêu cầu người dùng đăng nhập lại
- Duy trì phiên làm việc không bị gián đoạn

**Vòng Đời:**
- Thời gian sống **dài** (thường 7 ngày)
- Chỉ được sử dụng để yêu cầu cấp Access Token mới tại endpoint `/api/auth/refresh`
- Không được gửi trong mỗi request

**Phương Án Lưu Trữ An Toàn:**
- **Phía Client:** Lưu trong **Secure HttpOnly Cookie** (bảo vệ khỏi XSS)
  - Attributes: `HttpOnly`, `Secure`, `SameSite=Strict`
  - Tự động gửi kèm request mà không cần JavaScript truy cập
- **Phía Server:** Lưu trong bảng `tokens` giống Access Token, nhưng với:
  - `token_type`: "REFRESH_TOKEN"
  - Thời gian hết hạn dài hơn

**Payload Ví Dụ:**
```json
{
  "sub": "username",
  "type": "REFRESH_TOKEN",
  "iat": 1718000000,
  "exp": 1718604800
}
```

### 1.3 Bảng So Sánh

| Tiêu Chí | Access Token | Refresh Token |
|----------|--------------|---------------|
| **Mục đích** | Xác thực & phân quyền | Cấp lại Access Token |
| **Thời gian sống** | Ngắn (15 phút) | Dài (7 ngày) |
| **Nơi gửi** | Header Authorization mỗi request | Endpoint /refresh |
| **Lưu trữ Client** | Memory/SessionStorage | HttpOnly Secure Cookie |
| **Chứa thông tin** | Roles, permissions | Username, minimal claims |
| **Rủi ro nếu bị lộ** | Cao (truy cập ngay lập tức) | Trung bình (phạm vi limited) |

---

## 2. Rủi Ro Khi Bị Lộ Token và Cách Phòng Ngự

### 2.1 Rủi Ro Khi Bị Lộ Access Token

**Tác Hại:**
- Attacker có thể giả mạo người dùng và truy cập toàn bộ API
- Thực hiện các hành động với quyền của nạn nhân (đọc/ghi/xóa dữ liệu)
- Tấn công xảy ra ngay lập tức trong vòng 15 phút

**Cách Phòng Ngự Trong Hệ Thống:**
1. **Kiểm Tra Cơ Sở Dữ Liệu:**
   - Ngoài việc xác minh chữ ký JWT và thời hạn trên chính chuỗi token, hệ thống **bắt buộc** truy vấn bảng `tokens` để kiểm tra cờ `revoked` và `expired`
   - Nếu token bị đánh dấu `revoked = true`, lập tức từ chối request với lỗi 401

2. **Thời Gian Sống Ngắn:**
   - Cửa sổ tấn công chỉ là 15 phút
   - Sau đó token tự động hết hiệu lực

3. **Token Blacklist/Revocation:**
   - Khi user đăng xuất, hệ thống cập nhật `revoked = true` cho token
   - Mọi request sử dụng token đó sẽ bị từ chối dù JWT còn hợp lệ

4. **HTTPS Bắt Buộc:**
   - Truyền token qua HTTPS giảm nguy cơ bị đánh cắp giữa đường

### 2.2 Rủi Ro Khi Bị Lộ Refresh Token

**Tác Hại:**
- Attacker có thể cấp Access Token mới liên tục trong 7 ngày
- Có thể duy trì truy cập dài hạn mà không cần mật khẩu

**Cách Phòng Ngự Trong Hệ Thống:**
1. **HttpOnly Cookie:**
   - Refresh token lưu trong HttpOnly cookie không thể bị truy cập từ JavaScript (chống XSS)
   - Chỉ tự động gửi kèm request tới domain của server

2. **SameSite Policy:**
   - Áp dụng `SameSite=Strict` để ngăn CSRF attacks
   - Ngăn chặn cookie được gửi trong cross-origin requests

3. **Secure Flag:**
   - Cookie chỉ được truyền qua HTTPS

4. **Token Rotation:**
   - Khi cấp Access Token mới, hệ thống có thể cấp Refresh Token mới
   - Token cũ sẽ hết hiệu lực

5. **Kiểm Tra Cơ Sở Dữ Liệu:**
   - Trước khi cấp Access Token từ Refresh Token, kiểm tra:
     - Token có tồn tại trong database không?
     - Cờ `revoked = false` và `expired = false`?
   - Nếu không hợp lệ, từ chối yêu cầu

### 2.3 Kịch Bản Tấn Công và Giải Pháp

**Kịch Bản 1: Attacker Có Access Token**
```
1. Attacker intercepts Access Token (theft/XSS)
2. Attacker sends request with stolen token
3. Server kiểm tra JWT signature ✓ (valid)
4. Server kiểm tra expiration ✓ (not expired)
5. Server truy vấn bảng tokens → Không tìm thấy hoặc revoked=true
6. Request bị từ chối → Hacker không thể truy cập
```

**Kịch Bản 2: User Phát Hiện Access Token Bị Lộ**
```
1. User phát hiện và yêu cầu immediate revocation
2. Admin/System đánh dấu token revoked = true trong DB
3. Mọi request sử dụng token đó sẽ bị từ chối
4. Dù attacker có token, nhưng đã vô dụng
```

**Kịch Bản 3: User Đăng Xuất**
```
1. User click logout button
2. Hệ thống tìm toàn bộ tokens của user
3. Cập nhật revoked = true, expired = true cho tất cả
4. Dù Access Token còn valid, nhưng bị revoked trong DB
5. Mọi request cũ sẽ bị từ chối
```

---

## 3. Kiến Trúc Triển Khai

### 3.1 Entities

```
Employee
├── id (PK)
├── username (unique)
├── password (hashed)
├── fullName
├── active
├── created_at
├── updated_at
└── roles (ManyToMany) ↔ Role
                       └── tokens (OneToMany) ↔ Token

Role
├── id (PK)
├── roleName (unique)
├── description
└── employees (ManyToMany)

Token
├── id (PK)
├── tokenValue (unique, TEXT)
├── tokenType (ACCESS_TOKEN/REFRESH_TOKEN)
├── revoked (default: false)
├── expired (default: false)
├── created_at
├── expires_at
└── employee_id (FK) → Employee
```

### 3.2 Flow Đăng Nhập

```
POST /api/auth/login
├── Validate credentials
├── Generate Access Token (15 min) với roles extracted via Stream API
├── Generate Refresh Token (7 days)
├── Lưu cả 2 tokens vào bảng tokens
└── Return { accessToken, refreshToken, tokenType, expiresIn }
```

### 3.3 Flow Xác Thực Request

```
GET /api/employees/me (với Authorization: Bearer <access_token>)
├── JwtAuthenticationFilter intercepts
├── Extract token từ header
├── Verify JWT signature (chữ ký)
├── Check expiration on JWT
├── Query tokens table: Check revoked=false && expired=false
├── Extract roles từ token via Stream API
├── Set SecurityContext
└── Allow request to proceed
```

### 3.4 Flow Refresh Token

```
POST /api/auth/refresh
├── Extract refresh token từ request
├── Verify JWT signature
├── Check expiration on JWT
├── Query tokens table: Check revoked=false && expired=false && tokenType=REFRESH_TOKEN
├── Generate new Access Token với roles từ Employee
├── Lưu new Access Token vào bảng tokens
└── Return new Access Token (Refresh Token không đổi)
```

### 3.5 Flow Đăng Xuất

```
POST /api/auth/logout
├── Get username từ SecurityContext
├── Query tokens table: Find all tokens of this employee
├── Iterate via Stream API:
│   └── Set revoked = true, expired = true for each token
├── Clear SecurityContext
└── All old tokens immediately become invalid
```

---

## 4. Công Nghệ & Tiêu Chuẩn Sử Dụng

- **Framework:** Spring Boot 4.0.6
- **Security:** Spring Security + JWT (JJWT 0.12.3)
- **Database:** H2 (development) / PostgreSQL (production)
- **ORM:** Spring Data JPA + Hibernate
- **Hashing:** BCrypt (password)
- **Xử lý Dữ Liệu:** Java Stream API (bắt buộc, không dùng array)
- **Annotations:** Lombok

---

## 5. Hướng Dẫn Sử Dụng

### 5.1 Tài Khoản Mặc Định

```
Admin:
- username: admin
- password: admin123
- roles: ROLE_ADMIN

User:
- username: user
- password: user123
- roles: ROLE_USER

Manager:
- username: manager
- password: manager123
- roles: ROLE_MANAGER, ROLE_USER
```

### 5.2 Endpoints

#### 1. Đăng Nhập
```http
POST /api/auth/login
Content-Type: application/json

{
  "username": "admin",
  "password": "admin123"
}

Response:
{
  "accessToken": "eyJhbGc...",
  "refreshToken": "eyJhbGc...",
  "tokenType": "Bearer",
  "expiresIn": 900
}
```

#### 2. Refresh Token
```http
POST /api/auth/refresh
Content-Type: application/json

{
  "refreshToken": "eyJhbGc..."
}

Response:
{
  "accessToken": "eyJhbGc...",
  "refreshToken": "eyJhbGc...",
  "tokenType": "Bearer",
  "expiresIn": 900
}
```

#### 3. Lấy Thông Tin Người Dùng Hiện Tại
```http
GET /api/employees/me
Authorization: Bearer <access_token>

Response:
{
  "username": "admin",
  "roles": ["ROLE_ADMIN"]
}
```

#### 4. Endpoint Yêu Cầu ROLE_ADMIN
```http
GET /api/employees/all
Authorization: Bearer <access_token>

Response:
"This is restricted to ADMIN role"
```

#### 5. Endpoint Yêu Cầu Xác Thực
```http
GET /api/employees/info
Authorization: Bearer <access_token>

Response:
"Employee information for authenticated users"
```

#### 6. Đăng Xuất
```http
POST /api/auth/logout
Authorization: Bearer <access_token>

Response:
"Logged out successfully"
```

---

## 6. Bảo Mật & Best Practices

✅ **Đã Triển Khai:**
1. JWT với HS512 algorithm và secret key đủ dài (256+ bits)
2. Access Token short-lived (15 phút)
3. Refresh Token long-lived (7 ngày)
4. Token blacklist/revocation qua cơ sở dữ liệu
5. Database validation trên mỗi request (không chỉ JWT validation)
6. Stateless authentication
7. BCrypt password hashing
8. Stream API cho tất cả thao tác collection
9. Role-based authorization (@PreAuthorize)
10. CSRF protection
11. Session stateless (SessionCreationPolicy.STATELESS)

⚠️ **Lưu Ý Khi Deploy:**
1. Thay đổi `jwt.secret.key` bằng key bí mật thực tế (tối thiểu 256 bits)
2. Kích hoạt HTTPS/TLS trên production
3. Lưu Refresh Token trong HttpOnly Secure Cookie
4. Sử dụng PostgreSQL thay H2 trên production
5. Implement token rotation strategy
6. Thêm rate limiting để chống brute force
7. Log tất cả authentication events
8. Implement automatic token cleanup (expired tokens)

---

## 7. Testing

### Compile và Build
```bash
./gradlew clean build
```

### Run Application
```bash
./gradlew bootRun
```

### Test Endpoints (sử dụng curl hoặc Postman)

**1. Đăng nhập**
```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"admin123"}'
```

**2. Sử dụng Access Token**
```bash
curl -X GET http://localhost:8080/api/employees/me \
  -H "Authorization: Bearer YOUR_ACCESS_TOKEN"
```

**3. Refresh Token**
```bash
curl -X POST http://localhost:8080/api/auth/refresh \
  -H "Content-Type: application/json" \
  -d '{"refreshToken":"YOUR_REFRESH_TOKEN"}'
```

---

## 8. Kết Luận

Hệ thống xác thực này cung cấp:
- ✅ Xác thực stateless với JWT
- ✅ Phân quyền dựa trên roles
- ✅ Token revocation mechanism
- ✅ Refresh token mechanism
- ✅ Database validation layer (khác biệt quan trọng)
- ✅ Stream API cho tất cả thao tác dữ liệu
- ✅ Bảo mật theo best practices

Đặc biệt, việc lưu trữ token trong database và kiểm tra `revoked` flag trên mỗi request là **not stateless từ góc độ storage** nhưng **stateless từ góc độ session management** - không cần session object phức tạp, vẫn có thể thu hồi token ngay lập tức.

"# SS20_Ex1" 
