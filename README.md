# Mini Messenger & ChatWave – RESTful API cho dịch vụ mạng (Đề 11)

> **Đề tài 11**: Xây dựng ứng dụng RESTful API cho dịch vụ mạng.
> **Mô hình**: Client – Server.
> **Server**: Java 17, Spring Boot, Spring Security (JWT), Spring Data JPA, MySQL 8.x.
> **Client minh họa**: Java Swing (ChatWave), gọi các REST API của server.

---

## Chạy nhanh (Windows)

Yêu cầu: **JDK 17** và **Docker Desktop** đã cài. Chạy ở thư mục gốc project:

```powershell
# 1. Tạo file cấu hình, rồi mở .env điền DB_PASSWORD, JWT_SECRET, ADMIN_PASSWORD
Copy-Item .env.example .env

# 2. Chạy toàn bộ: MySQL (Docker) + Backend + Client ChatWave
scripts\start-all.bat
```

Chờ khoảng 12 giây, Client ChatWave tự mở. Đăng nhập bằng tài khoản `admin` và mật khẩu `ADMIN_PASSWORD` đã điền trong `.env`.

| Dịch vụ | Địa chỉ |
|---|---|
| Backend API | http://localhost:8080 |
| Web chat demo | http://localhost:8080/index.html |
| Web quản trị | http://localhost:8080/admin.html |
| phpMyAdmin | http://localhost:8081 |

Muốn chạy từng phần, chạy qua mạng LAN, hoặc đóng gói `.exe` thì xem [mục 7](#7-hướng-dẫn-cài-đặt-và-chạy).

---

## Mục lục

0. [Chạy nhanh](#chạy-nhanh-windows)
1. [Giới thiệu tổng quan](#1-giới-thiệu-tổng-quan)
2. [Đối chiếu yêu cầu đề tài](#2-đối-chiếu-yêu-cầu-đề-tài)
3. [Kiến trúc Client - Server](#3-kiến-trúc-client---server)
4. [Công nghệ sử dụng](#4-công-nghệ-sử-dụng)
5. [Tính năng hệ thống](#5-tính-năng-hệ-thống)
6. [Cấu trúc thư mục](#6-cấu-trúc-thư-mục)
7. [Hướng dẫn cài đặt và chạy](#7-hướng-dẫn-cài-đặt-và-chạy)
8. [Danh mục RESTful API](#8-danh-mục-restful-api)
9. [Cơ chế bảo mật JWT và giám sát log request](#9-cơ-chế-bảo-mật-jwt-và-giám-sát-log-request)
10. [Cơ sở dữ liệu](#10-cơ-sở-dữ-liệu)
11. [Tính năng mở rộng ngoài đề: WebSocket và UDP](#11-tính-năng-mở-rộng-ngoài-đề-websocket-và-udp)
12. [Biến môi trường](#12-biến-môi-trường)
13. [Cấu hình gửi email OTP](#13-cấu-hình-gửi-email-otp)
14. [Lỗi thường gặp](#14-lỗi-thường-gặp)
15. [Nhóm thực hiện](#15-nhóm-thực-hiện)
16. [Giấy phép tài nguyên bên thứ ba](#16-giấy-phép-tài-nguyên-bên-thứ-ba)

---

## 1. Giới thiệu tổng quan

Hệ thống **Mini Messenger** gồm hai phần:

- **Server (`network-backend`)**: xây dựng bằng **Spring Boot (Java 17)**, cung cấp hệ thống **RESTful API** chuẩn hóa cho client (đăng nhập, gửi/nhận dữ liệu). Server dùng **JWT** để xác thực, **Spring Data JPA** làm việc với **MySQL**, tự động **ghi log request** và xử lý nghiệp vụ tin nhắn, bạn bè, phòng chat, tệp đính kèm.
- **Client (`clientswing`, ChatWave)**: ứng dụng Desktop Java Swing đóng vai trò client minh họa, gọi REST API của server để đăng nhập, nhắn tin, quản lý bạn bè, hồ sơ và quản trị hệ thống. Ngoài ra còn có giao diện web tĩnh (legacy) để kiểm thử nhanh trên trình duyệt.

Ngoài yêu cầu của đề, dự án bổ sung kênh WebSocket STOMP để báo tin mới theo thời gian thực và cơ chế UDP tự tìm server trong mạng LAN (xem [mục 11](#11-tính-năng-mở-rộng-ngoài-đề-websocket-và-udp)).

---

## 2. Đối chiếu yêu cầu đề tài

| Yêu cầu của đề | Đáp ứng trong project |
|---|---|
| Server cung cấp API cho client | Module `network-backend`, các REST Controller dưới tiền tố `/api` |
| Đăng nhập | `POST /api/auth/login`; kèm đăng ký, quên mật khẩu bằng OTP qua email |
| Gửi/nhận dữ liệu | API tin nhắn 1-1, phòng chat nhóm, tệp đính kèm, CRUD dữ liệu cá nhân (`/api/data`) |
| Công nghệ Java Spring Boot REST | Spring Boot 4.1.2 (Web, Security, Data JPA, Validation, Mail) |
| Mở rộng: JWT authentication | `JwtAuthFilter`, `JwtUtil`, `SecurityConfig`; token hiệu lực 24 giờ |
| Mở rộng: cơ sở dữ liệu | MySQL 8.x qua JPA (`entity`, `repository`) |
| Mở rộng: log request | `RequestLoggingFilter` ghi bảng `request_logs`; `GlobalExceptionHandler` ghi bảng `error_logs`; xem log qua `GET /api/logs` |
| Phần bổ sung ngoài đề | WebSocket STOMP, UDP discovery, client Swing, đóng gói `.exe` |

---

## 3. Kiến trúc Client - Server

```text
+--------------------+    HTTP/REST + JWT (cổng 8080)    +-----------------------+
|                    | <-------------------------------> |                       |
|   Client Desktop   |                                   |  Server Spring Boot   |
|   (Java Swing,     |    WebSocket STOMP /ws            |  (network-backend)    |
|    ChatWave)       | <-------------------------------> |                       |
|                    |    (tín hiệu "có tin mới")        |                       |
+--------------------+                                   +-----------------------+
         |                                                  |               |
         |  UDP broadcast cổng 8888                         | JDBC          | SMTP
         |  (tìm server trong LAN)                          v               v
         +------------------------------------------>   +-------+   +--------------+
                                                         | MySQL |   | Email (OTP)  |
                                                         +-------+   +--------------+
```

**Luồng hoạt động chính:**

1. **Tìm server**: client gửi UDP Broadcast tới cổng 8888 để dò server trong mạng LAN (hoặc nhập địa chỉ thủ công).
2. **Xác thực**: client gọi `POST /api/auth/login`, nhận JWT và lưu lại, sau đó đính kèm header `Authorization: Bearer <token>` vào các request tiếp theo.
3. **Giao tiếp REST**: client gửi request HTTP (JSON) cho các thao tác nhắn tin, bạn bè, hồ sơ, tải tệp.
4. **Ghi log**: mỗi request đi qua `RequestLoggingFilter` và được lưu vào bảng `request_logs`.
5. **Realtime (mở rộng)**: server báo tín hiệu "có tin mới" qua WebSocket STOMP để client cập nhật giao diện.

---

## 4. Công nghệ sử dụng

### Server
| Loại | Công nghệ |
|---|---|
| Ngôn ngữ, build | Java 17, Gradle |
| Framework | Spring Boot 4.1.2 (Web, Security, Data JPA, Validation, Mail, WebSocket) |
| Xác thực, mã hóa | JJWT `0.12.6`, BCrypt |
| Cơ sở dữ liệu | MySQL 8.x (hỗ trợ H2 in-memory để thử nghiệm) |
| Giao thức | HTTP/1.1 RESTful, WebSocket STOMP, UDP (discovery) |
| Tiện ích | Lombok, Slf4j |

### Client (ChatWave)
| Loại | Công nghệ |
|---|---|
| Giao diện | Java Swing thuần, Java 2D, Flat UI tự dựng, Dark/Light theme |
| Giao tiếp | `HttpURLConnection` gọi REST API, xử lý bất đồng bộ bằng worker thread |
| Đóng gói | `jpackage` (file `.exe` kèm Java runtime) |

---

## 5. Tính năng hệ thống

| Phân hệ | Tính năng chi tiết |
|---|---|
| **Xác thực và bảo mật** | Đăng ký (kiểm tra trùng email/username); đăng nhập cấp JWT Bearer (hiệu lực 24 giờ); chống dò mật khẩu bằng `LoginRateLimiter`; quên mật khẩu bằng OTP 6 số qua email (hiệu lực 10 phút) |
| **Hồ sơ cá nhân** | Xem và cập nhật họ tên, bio, ngày sinh, số điện thoại, avatar; xem hồ sơ công khai của người khác |
| **Bạn bè** | Tìm người dùng, gửi/chấp nhận/từ chối lời mời, xem danh sách, hủy kết bạn |
| **Tin nhắn 1-1** | Nhắn tin trực tiếp, danh sách hội thoại gần nhất, trạng thái đã đọc, thu hồi tin, xóa tin phía tôi |
| **Chat nhóm** | Tạo phòng, thêm/xóa thành viên, đổi tên phòng, phân quyền trưởng nhóm (tự chuyển quyền khi rời phòng), lịch sử phân trang, thu hồi tin |
| **Tệp đính kèm** | Tải lên ảnh và ghi âm (tối đa 50MB), xem ảnh và phát âm thanh trên client |
| **Dữ liệu cá nhân** | CRUD bản ghi dữ liệu theo người dùng sở hữu |
| **Quản trị** | Danh sách người dùng, đổi vai trò (`ROLE_USER`/`ROLE_ADMIN`), xóa tài khoản, xem nhật ký request và nhật ký lỗi |
| **Giám sát và log** | Ghi mọi HTTP request (IP, URL, method, username, thời gian phản hồi); tự dọn log quá hạn (mặc định 30 ngày) |

---

## 6. Cấu trúc thư mục

```text
network/
├── network-backend/                # Server (Spring Boot REST API)
│   ├── build.gradle                # Phụ thuộc Gradle của backend
│   └── src/
│       ├── main/
│       │   ├── java/com/example/network/
│       │   │   ├── config/         # Security, CORS, WebSocket, Async, UDP discovery
│       │   │   ├── controller/     # REST Controller và WebSocket STOMP Controller
│       │   │   ├── entity/         # JPA Entity, DTO request/response
│       │   │   ├── exception/      # GlobalExceptionHandler, DomainCode
│       │   │   ├── logging/        # RequestLoggingFilter, dọn log định kỳ
│       │   │   ├── repository/     # Spring Data JPA Repository
│       │   │   ├── security/       # JwtAuthFilter, JwtUtil, LoginRateLimiter
│       │   │   ├── service/        # Nghiệp vụ
│       │   │   └── util/           # Hằng số, hàm tiện ích
│       │   └── resources/
│       │       ├── application.properties   # Cấu hình DB, mail, jwt, upload
│       │       └── static/                  # Web client demo (legacy)
│       └── test/                   # Unit test, integration test
│
├── clientswing/                    # Client Desktop (Java Swing - ChatWave)
│   └── clientswing/
│       └── src/chatwave/
│           ├── Main.java           # Điểm khởi chạy
│           ├── AppFrame.java       # Cửa sổ chính, chuyển màn hình
│           ├── core/               # Session, RemoteBackend, tìm server LAN, STOMP client, Models
│           ├── screens/            # Đăng nhập/Đăng ký, Chat chính, Quản trị
│           └── ui/                 # Thư viện UI tự dựng (Theme, Button, Table, Card, Dialog)
│
├── scripts/                        # Các file .bat khởi chạy và đóng gói
├── docker-compose.yml              # MySQL và phpMyAdmin
├── .env.example                    # Mẫu biến môi trường
├── gradlew, gradlew.bat            # Gradle Wrapper
├── settings.gradle
└── README.md
```

---

## 7. Hướng dẫn cài đặt và chạy

### 7.1. Yêu cầu môi trường
- **JDK 17** trở lên. Kiểm tra: `java -version` và `javac -version`.
- **Docker Desktop** (khuyến nghị) hoặc **MySQL Server 8.0** cài sẵn.
- Biến môi trường `JAVA_HOME` trỏ tới thư mục JDK 17.

### 7.2. Tạo cơ sở dữ liệu MySQL

**Cách 1 (khuyến nghị): Docker Compose.** Chạy ở thư mục gốc:
```powershell
docker compose up -d
```
Lệnh này khởi động MySQL 8.0 ở cổng `3306` (tự tạo database `networkdb`) và phpMyAdmin ở [http://localhost:8081](http://localhost:8081). Dừng bằng `docker compose down`.

**Cách 2: MySQL cài sẵn trên máy.**
```sql
CREATE DATABASE networkdb CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

### 7.3. Cấu hình file `.env`
Tại thư mục gốc:
```powershell
Copy-Item .env.example .env
```
Mở `.env` và điền các biến bắt buộc `DB_PASSWORD`, `JWT_SECRET`, `ADMIN_PASSWORD`; cấu hình mail nếu muốn gửi OTP thật. Chi tiết từng biến ở [mục 12](#12-biến-môi-trường).

### 7.4. Chạy nhanh bằng script (Windows)

| Script | Chức năng |
|---|---|
| `scripts\start-all.bat` | Bật MySQL (Docker), mở Backend ở cửa sổ riêng, rồi tự mở Client ChatWave |
| `scripts\start-backend.bat` | Kiểm tra Java, bật MySQL và chạy riêng Backend |
| `scripts\start-client.bat` | Biên dịch mã nguồn và mở Client ChatWave |
| `scripts\start-lan.bat` | Mở firewall (TCP 8080, UDP 8888) và chạy Backend cho mạng LAN (cần quyền Administrator) |
| `scripts\package-client.bat` | Build `ChatWave.jar` |
| `scripts\package-exe.bat` | Đóng gói `dist\ChatWave\ChatWave.exe` kèm Java runtime |

Cách nhanh nhất:
```powershell
scripts\start-all.bat
```
Chờ khoảng 12 giây để backend khởi động xong, client sẽ tự mở. Các địa chỉ sau khi chạy:

| Dịch vụ | Địa chỉ |
|---|---|
| Backend API | http://localhost:8080 |
| Web chat demo | http://localhost:8080/index.html |
| Web quản trị | http://localhost:8080/admin.html |
| phpMyAdmin | http://localhost:8081 |

### 7.5. Chạy Backend thủ công
```powershell
.\gradlew.bat :network-backend:bootRun
```
Trên Linux/macOS: `./gradlew :network-backend:bootRun`.

Hoặc chạy từ IntelliJ IDEA: mở thư mục gốc, chờ Gradle sync, mở `network-backend/src/main/java/com/example/network/NetworkApplication.java` rồi bấm **Run**. Server chạy tại `http://localhost:8080`.

### 7.6. Chạy Client (ChatWave) thủ công

**Dòng lệnh (PowerShell):**
```powershell
cd clientswing\clientswing
New-Item -ItemType Directory -Force -Path "build\classes"
$files = (Get-ChildItem -Recurse -Filter "*.java" src).FullName
javac -encoding UTF-8 -d "build\classes" $files
java -cp "build\classes" chatwave.Main
```

**IntelliJ IDEA:** đánh dấu `clientswing/clientswing/src` là *Sources Root*, mở `src/chatwave/Main.java` rồi chọn **Run 'Main.main()'**.

**NetBeans:** `File > Open Project` chọn `clientswing/clientswing`, bấm **Clean and Build**, rồi **Run** (`F6`).

### 7.7. Chạy qua mạng LAN
1. Trên máy server, chạy `scripts\start-lan.bat` bằng **Run as administrator** (script mở TCP 8080 và UDP 8888, rồi hiện IP LAN).
2. Trên máy client (cùng mạng Wi-Fi/LAN, tắt VPN), mở ChatWave. Client tự tìm server qua UDP, hoặc nhập thủ công địa chỉ `http://<IP máy server>:8080`.

### 7.8. Đóng gói client thành `.exe` để gửi cho người khác
1. Chạy `scripts\package-client.bat` để tạo `ChatWave.jar`.
2. Chạy `scripts\package-exe.bat` để tạo `dist\ChatWave\ChatWave.exe`.
3. Nén **cả thư mục** `dist\ChatWave` thành file `.zip` rồi gửi. Người nhận giải nén toàn bộ và chạy `ChatWave.exe`, không cần cài Java.

> Không gửi riêng file `.exe`, vì nó cần thư mục `app\` và `runtime\` đi kèm.

### 7.9. Tài khoản mặc định
Lần khởi động đầu tiên, nếu database chưa có, hệ thống tự tạo tài khoản quản trị:

| Tên đăng nhập | Mật khẩu | Vai trò |
|---|---|---|
| `admin` | Theo biến `ADMIN_PASSWORD` trong `.env` | `ROLE_ADMIN` |

Để thử chat, đăng ký hai tài khoản thường, kết bạn với nhau rồi mở hai cửa sổ client (hoặc hai máy) để nhắn tin.

### 7.10. Dừng hệ thống
- Backend: nhấn `Ctrl+C` ở cửa sổ backend.
- Database: `docker compose down`.

### 7.11. Triển khai lên Cloud (Render, Railway, VPS, Docker)
Không cần tạo file `.env` trên server. Khai báo trực tiếp các biến môi trường trong bảng điều khiển của dịch vụ, `application.properties` sẽ tự đọc.

---

## 8. Danh mục RESTful API

Mọi API nghiệp vụ có tiền tố `/api`. Trừ các endpoint công khai (đăng ký, đăng nhập, quên mật khẩu), mọi request phải kèm header:

```text
Authorization: Bearer <token_jwt>
```

### 8.1. Xác thực – `/api/auth` (công khai)

| Method | Endpoint | Mô tả | JWT |
|---|---|---|---|
| POST | `/api/auth/register` | Đăng ký tài khoản mới | Không |
| POST | `/api/auth/login` | Đăng nhập, nhận JWT và thông tin user | Không |
| POST | `/api/auth/forgot-password` | Yêu cầu mã OTP qua email | Không |
| POST | `/api/auth/reset-password` | Đặt lại mật khẩu bằng OTP | Không |

### 8.2. Hồ sơ cá nhân – `/api/profile`

| Method | Endpoint | Mô tả | JWT |
|---|---|---|---|
| GET | `/api/profile/me` | Lấy hồ sơ của tài khoản đang đăng nhập | Có |
| PUT | `/api/profile/me` | Cập nhật hồ sơ của mình | Có |
| GET | `/api/profile/{username}` | Xem thông tin công khai của người khác | Có |

### 8.3. Bạn bè – `/api/friends`

| Method | Endpoint | Mô tả | JWT |
|---|---|---|---|
| GET | `/api/friends` | Danh sách bạn bè | Có |
| POST | `/api/friends/request` | Gửi lời mời kết bạn | Có |
| GET | `/api/friends/requests/pending` | Lời mời đang chờ phản hồi | Có |
| POST | `/api/friends/requests/{id}/accept` | Chấp nhận lời mời | Có |
| POST | `/api/friends/requests/{id}/decline` | Từ chối lời mời | Có |
| DELETE | `/api/friends/{friendUsername}` | Hủy kết bạn | Có |

### 8.4. Tin nhắn riêng 1-1 – `/api/direct-messages`

| Method | Endpoint | Mô tả | JWT |
|---|---|---|---|
| GET | `/api/direct-messages/conversations` | Danh sách cuộc trò chuyện gần nhất | Có |
| GET | `/api/direct-messages/{friendUsername}` | Lịch sử chat 1-1 (phân trang `page`, `size`) | Có |
| POST | `/api/direct-messages` | Gửi tin nhắn | Có |
| PUT | `/api/direct-messages/{id}/read` | Đánh dấu đã đọc | Có |
| PUT | `/api/direct-messages/{id}/recall` | Thu hồi tin (chỉ người gửi) | Có |
| DELETE | `/api/direct-messages/{id}/for-me` | Xóa tin ở phía tôi | Có |

### 8.5. Phòng chat nhóm – `/api/rooms`

| Method | Endpoint | Mô tả | JWT |
|---|---|---|---|
| GET | `/api/rooms` | Các phòng đang tham gia | Có |
| POST | `/api/rooms` | Tạo phòng mới | Có |
| GET | `/api/rooms/{id}/members` | Danh sách thành viên | Có |
| POST | `/api/rooms/{id}/members` | Thêm bạn bè vào phòng | Có |
| PUT | `/api/rooms/{id}/name` | Đổi tên phòng | Có |
| POST | `/api/rooms/{id}/leave` | Rời phòng (tự chuyển quyền nếu là trưởng nhóm) | Có |
| DELETE | `/api/rooms/{id}/members/{username}` | Trưởng nhóm xóa thành viên | Có |
| GET | `/api/rooms/{roomId}/messages` | Lịch sử tin nhắn phòng (phân trang) | Có |
| POST | `/api/rooms/{roomId}/messages` | Gửi tin vào phòng | Có |
| PUT | `/api/rooms/{roomId}/messages/{messageId}/recall` | Thu hồi tin nhắn phòng | Có |
| DELETE | `/api/rooms/{roomId}/messages/{messageId}/for-me` | Xóa tin phòng ở phía tôi | Có |

### 8.6. Tệp đính kèm – `/api/files`

| Method | Endpoint | Mô tả | JWT |
|---|---|---|---|
| POST | `/api/files/upload` | Tải lên ảnh/ghi âm (multipart, tham số `file`) | Có |
| GET | `/api/files/{fileName}` | Xem/tải tệp đã lưu | Có |

### 8.7. Dữ liệu cá nhân – `/api/data`

| Method | Endpoint | Mô tả | JWT |
|---|---|---|---|
| GET | `/api/data` | Danh sách bản ghi của tôi | Có |
| GET | `/api/data/{id}` | Chi tiết một bản ghi | Có |
| POST | `/api/data` | Tạo bản ghi | Có |
| PUT | `/api/data/{id}` | Sửa bản ghi | Có |
| DELETE | `/api/data/{id}` | Xóa bản ghi | Có |

### 8.8. Quản trị và giám sát (chỉ `ROLE_ADMIN`)

| Method | Endpoint | Mô tả |
|---|---|---|
| GET | `/api/admin/users` | Danh sách người dùng |
| PUT | `/api/admin/users/{id}/role` | Đổi vai trò (`USER`/`ADMIN`) |
| DELETE | `/api/admin/users/{id}` | Xóa tài khoản |
| GET | `/api/admin/error-logs` | Nhật ký lỗi hệ thống (`ErrorLog`) |
| GET | `/api/logs` | Nhật ký truy vết HTTP request (`RequestLog`) |

### 8.9. Ví dụ request/response

**Đăng nhập** – `POST /api/auth/login`

Request:
```json
{ "username": "admin", "password": "••••••••" }
```

Response 200:
```json
{ "token": "eyJhbGciOi...", "user": { "...": "..." } }
```

**Quên mật khẩu** – `POST /api/auth/forgot-password`
```json
{ "email": "ten@gmail.com" }
```

**Đặt lại mật khẩu** – `POST /api/auth/reset-password`
```json
{ "email": "ten@gmail.com", "code": "123456", "newPassword": "MatKhauMoi@123" }
```

**Gửi tin nhắn 1-1** – `POST /api/direct-messages`

Request (kèm header `Authorization: Bearer <token>`):
```json
{ "receiverUsername": "user1", "content": "Xin chào" }
```

Response:
```json
{ "id": 1, "...": "..." }
```

**Tạo phòng chat** – `POST /api/rooms`
```json
{ "name": "Nhóm đồ án", "initialMembers": ["user1", "user2"] }
```

**Gọi API cần JWT bằng curl**
```bash
curl http://localhost:8080/api/profile/me -H "Authorization: Bearer <token>"
```

---

## 9. Cơ chế bảo mật JWT và giám sát log request

### 9.1. Xác thực JWT (Spring Security)
1. Client gọi `POST /api/auth/login`. Server kiểm tra mật khẩu (băm bằng BCrypt) và trả về JWT (hiệu lực 24 giờ), ký bằng khóa `JWT_SECRET`.
2. Với mỗi request sau, client gửi header `Authorization: Bearer <token>`.
3. `JwtAuthFilter` giải mã và kiểm tra token bằng `JwtUtil`, rồi nạp thông tin người dùng vào `SecurityContextHolder`.
4. `SecurityConfig` khai báo danh sách endpoint công khai (đăng ký, đăng nhập, quên mật khẩu) và phân quyền: các endpoint `/api/admin/**` và `/api/logs` chỉ cho `ROLE_ADMIN`.

### 9.2. Chống dò mật khẩu
`LoginRateLimiter` giới hạn số lần đăng nhập sai: quá 5 lần trong 15 phút thì tạm khóa yêu cầu đăng nhập trong 5 phút.

### 9.3. Log request và log lỗi
- `RequestLoggingFilter` chặn mọi request và ghi vào bảng `request_logs`: IP, URI, method, mã trạng thái HTTP, username, thời gian phản hồi (ms).
- `GlobalExceptionHandler` bắt tập trung các lỗi nghiệp vụ và lỗi hệ thống, ghi vào bảng `error_logs`.
- `RequestLogCleanup` chạy định kỳ, xóa log cũ hơn 30 ngày.
- Quản trị viên xem log qua `GET /api/logs` và `GET /api/admin/error-logs`, hoặc trên trang `admin.html` và màn hình Quản trị của ChatWave.

---

## 10. Cơ sở dữ liệu

Dự án dùng **MySQL 8.x**, ánh xạ bằng **Spring Data JPA** (các lớp trong `entity/`, truy vấn qua `repository/`). Bảng được Hibernate tạo/cập nhật theo cấu hình trong `application.properties`.

Các bảng chính:

| Bảng | Nội dung |
|---|---|
| `users` | Tài khoản đăng nhập, vai trò |
| `user_profiles` | Thông tin chi tiết (họ tên, bio, avatar...) |
| `chat_messages` | Tin nhắn (nội dung, người gửi, loại tệp) |
| `chat_rooms` | Thông tin phòng chat nhóm |
| `request_logs` | Nhật ký HTTP request |
| `error_logs` | Nhật ký lỗi hệ thống |

(Bổ sung: các bảng bạn bè, thành viên phòng, dữ liệu cá nhân, OTP... nếu có trong `entity/`.)

```text
                         1 ----- 0..1
  +-----------+  "có"                  +----------------+
  |   users   |------------------------| user_profiles  |
  +-----------+                        +----------------+
     |      |
     |      | 1 ----- 0..*  "phát sinh"
     |      +-------------------------> +--------------+
     |                                  | request_logs |
     | 1 ----- 0..*  "gửi"              +--------------+
     v
  +---------------+   0..* ----- 1   +-------------+
  | chat_messages |------------------|  chat_rooms |
  +---------------+     "chứa"       +-------------+

  Ký hiệu: 1 = đúng một, 0..1 = không hoặc một, 0..* = không hoặc nhiều
```

---

## 11. Tính năng mở rộng ngoài đề: WebSocket và UDP

### 11.1. WebSocket STOMP
- **Endpoint kết nối**: `/ws` (cùng cổng 8080).
- **Xác thực**: header `Authorization: Bearer <token>` trong frame STOMP `CONNECT`.
- **Gửi tin vào phòng**: `/app/chat.send/{roomId}`, payload `{"content": "..."}`.
- **Nhận tin phòng**: subscribe `/topic/room.{roomId}` (kiểm tra quyền thành viên).
- **Nhận tin riêng**: subscribe `/topic/direct.{username}`.
- **Kênh báo lỗi**: `/user/queue/errors`.

Trong client ChatWave, kênh WebSocket được dùng chủ yếu để nhận **tín hiệu "có tin mới"** (không chứa nội dung tin). Khi nhận tín hiệu, client gọi lại REST API để lấy tin nhắn, nên mọi dữ liệu vẫn đi qua REST và được xác thực bằng JWT.

### 11.2. UDP Discovery (tự tìm server trong LAN)
- Cổng: **UDP 8888**.
- Client gửi broadcast thông điệp `CHATWAVE_DISCOVER`.
- Server trả lời `CHATWAVE_SERVER|<httpPort>`; client ghép với IP nguồn để có địa chỉ server.
- Cần mở firewall UDP 8888 và TCP 8080 trên máy server (`scripts\start-lan.bat` làm việc này).

---

## 12. Biến môi trường

Hệ thống nạp biến từ file `.env` ở thư mục gốc (hoặc từ biến môi trường hệ điều hành khi deploy).

| Biến | Mô tả | Mặc định |
|---|---|---|
| `DB_HOST`, `DB_PORT`, `DB_NAME` | Địa chỉ, cổng, tên database MySQL | `localhost`, `3306`, `networkdb` |
| `DB_USERNAME` | Tài khoản MySQL | `root` |
| `DB_PASSWORD` | Mật khẩu MySQL *(bắt buộc)* | Không có |
| `JWT_SECRET` | Khóa ký JWT, tối thiểu 32 ký tự *(bắt buộc)* | Không có |
| `ADMIN_PASSWORD` | Mật khẩu tài khoản `admin` khởi tạo *(bắt buộc)* | Không có |
| `MAIL_USERNAME`, `MAIL_PASSWORD` | Gmail và App Password 16 ký tự (không dấu cách) | Trống = in OTP ra console |
| `CORS_ALLOWED_ORIGINS`, `WS_ALLOWED_ORIGINS` | Origin được phép cho CORS và WebSocket | `http://localhost:*,http://127.0.0.1:*` |
| `JPA_SHOW_SQL` | In câu SQL ra log | `false` |

---

## 13. Cấu hình gửi email OTP

Hệ thống gửi mã OTP 6 số qua Gmail SMTP:

1. Đăng nhập Google, vào **Quản lý Tài khoản Google**, tab **Bảo mật**.
2. Bật **Xác minh 2 bước**.
3. Tạo **Mật khẩu ứng dụng (App Password)** cho ứng dụng `Mini Messenger`.
4. Điền vào `.env`:
   ```text
   MAIL_USERNAME=email_cua_ban@gmail.com
   MAIL_PASSWORD=mat_khau_16_ky_tu
   ```

> **Chế độ dev:** nếu không cấu hình email, server in mã OTP ra console log để tiện kiểm thử.

---

## 14. Lỗi thường gặp

| Lỗi | Cách sửa |
|---|---|
| Không tìm thấy Java / JAVA_HOME sai | Cài JDK 17, đặt `JAVA_HOME` trỏ tới thư mục JDK (script backend có đường dẫn dự phòng, nhưng nên đặt biến chuẩn) |
| Không tìm thấy `.env` | Chạy script một lần để tự tạo từ `.env.example`, điền các biến rồi chạy lại |
| Cổng 8080 hoặc 3306 bị chiếm | Tắt ứng dụng đang dùng cổng, hoặc đổi `server.port` trong `application.properties` |
| Không kết nối được database | Kiểm tra Docker đang chạy (`docker ps`) và `DB_PASSWORD` trong `.env` |
| Client không thấy server trong LAN | Cùng mạng Wi-Fi, tắt VPN, chạy `start-lan.bat` bằng Administrator, kiểm tra firewall UDP 8888 và TCP 8080 |
| Bạn bè không kết nối được qua LAN | Dùng IP LAN thật của máy server (không dùng `localhost`), kiểm tra IP không phải card mạng ảo |
| Không nhận được email OTP | Kiểm tra `MAIL_USERNAME`, App Password 16 ký tự; hoặc để trống để xem OTP trong console |
| File `.exe` mở không được | Phải giải nén toàn bộ thư mục `dist\ChatWave`, không chạy riêng file `.exe` |

---

## 15. Nhóm thực hiện

| STT | Họ và tên | MSSV | Phân công |
|---|---|---|---|
| 1 | (Bổ sung) | (Bổ sung) | (Bổ sung) |

---

## 16. Giấy phép tài nguyên bên thứ ba

Bộ ảnh emoji màu sử dụng **Twemoji** (PNG 72x72) của Twitter ([github.com/twitter/twemoji](https://github.com/twitter/twemoji)), phát hành theo giấy phép **CC-BY 4.0** ([creativecommons.org/licenses/by/4.0](https://creativecommons.org/licenses/by/4.0/)).