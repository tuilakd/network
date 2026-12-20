# HƯỚNG DẪN CHẠY CHATWAVE (MINI MESSENGER)

**Đề 11: Ứng dụng RESTful API cho dịch vụ mạng (Java Spring Boot)**
Ứng dụng nhắn tin: chat 1-1, chat nhóm, kết bạn, gửi ảnh, ghi âm, quên mật khẩu bằng OTP.

Ứng dụng gồm 2 phần cần chạy:

| Phần | Là gì | Cần gì để chạy |
|------|-------|----------------|
| **Server (backend)** | Spring Boot, cung cấp API, lưu dữ liệu vào MySQL | JDK 17 + MySQL |
| **Client (ChatWave)** | Ứng dụng desktop Java Swing, là giao diện để người dùng nhắn tin | Java 11 trở lên (hoặc dùng bản `.exe`) |

> **Thứ tự luôn là: MySQL → Server → Client.** Server phải chạy trước thì Client mới đăng nhập được.

---

## A. CHẠY NHANH (làm theo 5 bước)

### Bước 1. Cài JDK 17
Kiểm tra máy đã có chưa: mở CMD, gõ `java -version`.

- Đã thấy `17` (hoặc cao hơn): sang Bước 2.
- Chưa có: tải **Temurin JDK 17** tại https://adoptium.net rồi cài (bấm Next đến hết).

> Nếu máy không cài JDK 17 nhưng có internet, Gradle sẽ tự tải JDK 17 ở lần chạy đầu (mất vài phút). Cài sẵn thì nhanh hơn.

### Bước 2. Chuẩn bị MySQL (chọn 1 trong 2 cách)

**Cách 1: Máy đã cài MySQL (hoặc XAMPP, Laragon)**
1. Bật MySQL.
2. Mở MySQL (Workbench hoặc dòng lệnh) và chạy lệnh tạo database:
   ```sql
   CREATE DATABASE networkdb CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
   ```
3. Nhớ mật khẩu của tài khoản `root` để điền vào Bước 3. (XAMPP mặc định root không có mật khẩu, để trống.)

**Cách 2: Dùng Docker (không cần cài MySQL)**
1. Mở Docker Desktop, chờ nó chạy xong.
2. Mở CMD tại thư mục project, gõ:
   ```
   docker compose up -d mysql phpmyadmin
   ```
   Docker tự tạo sẵn database `networkdb`.

### Bước 3. Tạo file cấu hình `.env`
1. Trong thư mục project, copy file `.env.example` rồi đổi tên bản copy thành `.env`.
   Hoặc gõ trong CMD: `copy .env.example .env`
2. Mở `.env` bằng Notepad, điền:

| Biến | Điền gì |
|------|---------|
| `DB_PASSWORD` | Mật khẩu MySQL (Cách 1: mật khẩu root của bạn. Cách 2: đặt tùy ý, Docker sẽ dùng đúng mật khẩu này) |
| `JWT_SECRET` | Một chuỗi dài bất kỳ, ví dụ `chuoi-bi-mat-rat-dai-abc123xyz789-minimessenger` |
| `ADMIN_PASSWORD` | Điền **`admin123`** (đây là mật khẩu của tài khoản quản trị `admin`) |
| `MAIL_USERNAME`, `MAIL_PASSWORD` | **Có thể để trống.** Khi để trống, mã OTP quên mật khẩu sẽ hiện trong cửa sổ server thay vì gửi email |

### Bước 4. Chạy server (backend)

Chọn **một trong hai** cách. Cả hai đều chạy cùng một server.

**Cách 1: Chạy bằng file `.bat` (dễ nhất)**
1. Mở thư mục `scripts`.
2. Bấm đúp **`start-backend.bat`**.
3. Một cửa sổ đen hiện ra và bắt đầu chạy server. **Giữ nguyên cửa sổ này, không tắt** (tắt là server dừng).

**Cách 2: Chạy bằng lệnh Gradle**
1. Mở thư mục project, bấm vào thanh địa chỉ của File Explorer, gõ `cmd` rồi Enter (CMD sẽ mở đúng thư mục project).
2. Gõ lệnh:
   ```
   .\gradlew :network-backend:bootRun
   ```
   (Nếu dùng PowerShell thì giữ nguyên `.\gradlew`. Nếu dùng CMD mà báo không nhận lệnh thì gõ `gradlew.bat :network-backend:bootRun`.)
3. Giữ nguyên cửa sổ này, không tắt.

> Lần chạy đầu sẽ lâu (vài phút) vì Gradle tải thư viện, **cần có internet**. Các lần sau nhanh hơn nhiều.

**Server đã chạy thành công khi** cửa sổ hiện dòng có chữ `Started ... Application in ... seconds`. Chờ thấy dòng này rồi mới sang Bước 5.

### Bước 5. Chạy client (ChatWave.exe)
1. Mở thư mục **`dist\ChatWave`**.
2. Bấm đúp **`ChatWave.exe`**. File này đã kèm sẵn Java nên không cần cài gì thêm.
3. Ở màn hình đăng nhập, chọn **Server nội bộ (localhost)** rồi đăng nhập hoặc đăng ký.

> Nếu chưa có thư mục `dist\ChatWave` (hoặc bài nộp không kèm file `.exe`): bấm đúp `scripts\package-exe.bat`, chờ đến khi hiện dòng `[THANH CONG]`, lúc đó file sẽ xuất hiện ở `dist\ChatWave\ChatWave.exe`. Bước này cần JDK 17 trở lên.
>
> Hoặc dùng tạm `ChatWave.jar` (bấm đúp) / `Chay_ChatWave.bat` ở thư mục gốc, cần máy có Java 11 trở lên.

> **Muốn chạy tất cả bằng 1 cú bấm:** bấm đúp `scripts\start-all.bat`. Nó tự bật MySQL (nếu có Docker), mở server, đợi khoảng 12 giây rồi mở client.

> Lần chạy đầu sẽ lâu (vài phút) vì Gradle tải thư viện, **cần có internet**. Các lần sau nhanh hơn nhiều.

---

## B. CHẠY TỪNG PHẦN (nếu không dùng start-all.bat)

| Muốn chạy | Cách chạy |
|-----------|-----------|
| Chỉ server | Bấm đúp `scripts\start-backend.bat`, hoặc gõ `.\gradlew :network-backend:bootRun` |
| Client dạng `.exe` (kèm sẵn Java) | Bấm đúp `dist\ChatWave\ChatWave.exe`. Chưa có thì chạy `scripts\package-exe.bat` một lần để tạo |
| Client dạng file `.jar` | Bấm đúp `ChatWave.jar`, hoặc `Chay_ChatWave.bat` nếu máy chặn file `.jar` |
| Client chạy từ mã nguồn | Bấm đúp `scripts\start-client.bat` (server phải đang chạy) |

Địa chỉ khi server đang chạy:
- Web demo: http://localhost:8080/index.html
- Web quản trị: http://localhost:8080/admin.html
- phpMyAdmin (nếu dùng Docker): http://localhost:8081

---

## C. CÁCH DÙNG THỬ (kịch bản kiểm tra)

1. Mở ChatWave. Ở màn hình đăng nhập, chọn **Server nội bộ (localhost)**.
2. Bấm **Đăng ký**, tạo 2 tài khoản, ví dụ `user1` và `user2`.
3. Đăng nhập `user1`, bấm dấu **+** → thêm bạn → tìm `user2` → gửi lời mời.
4. Mở thêm một ChatWave nữa (bấm đúp `ChatWave.jar` lần hai), đăng nhập `user2`, vào tab **Lời mời** và chấp nhận.
5. Hai bên nhắn tin cho nhau. Tin nhắn đến **ngay lập tức** (WebSocket). Thử gửi ảnh, ghi âm, emoji.
6. Bấm dấu **+** → **Tạo nhóm**, chọn bạn bè và thử chat nhóm.
7. Thử **Quên mật khẩu**: nhập email, lấy mã OTP (trong email, hoặc trong cửa sổ server nếu chưa cấu hình mail), đặt mật khẩu mới.
8. Đăng nhập tài khoản quản trị để quản lý người dùng và xem log request (trong ChatWave hoặc tại http://localhost:8080/admin.html):

   | Tài khoản | Mật khẩu |
   |-----------|----------|
   | `admin` | `admin123` |

   > Mật khẩu này lấy từ biến `ADMIN_PASSWORD` trong `.env` (đã điền `admin123` ở Bước 3). Nếu database đã có tài khoản `admin` từ lần chạy trước với mật khẩu khác thì mật khẩu cũ vẫn được giữ, lúc đó xóa database `networkdb` rồi tạo lại để áp dụng mật khẩu mới.

---

## D. CHẠY TRÊN NHIỀU MÁY (mạng LAN)

1. Máy làm server: chuột phải `scripts\start-lan.bat` → **Run as administrator**. Script mở firewall, hiện địa chỉ IP của máy và khởi động server.
2. Các máy khác: mở ChatWave. Client tự dò server trong mạng LAN. Nếu không tự thấy thì chọn kiểu kết nối server khác và nhập `http://<IP máy server>:8080`.

---

## E. LỖI THƯỜNG GẶP

| Thấy lỗi | Nghĩa là | Cách xử lý |
|----------|----------|------------|
| `Cannot find a Java installation ... languageVersion=17` | Máy chưa có JDK 17 | Cài Temurin JDK 17 (Bước 1), đóng CMD cũ rồi chạy lại |
| `JAVA_HOME is set to an invalid directory` | Biến `JAVA_HOME` trỏ sai chỗ | Gõ `set JAVA_HOME=` rồi chạy lại. Muốn sửa vĩnh viễn: xóa hoặc sửa biến `JAVA_HOME` trong Environment Variables |
| `Communications link failure` hoặc `Connection refused` | MySQL chưa bật | Bật MySQL (hoặc Docker), chạy lại server |
| `Access denied for user` | Sai mật khẩu MySQL | Sửa `DB_PASSWORD` trong `.env` cho đúng |
| `Unknown database 'networkdb'` | Chưa tạo database | Làm lại Bước 2 |
| `Port 8080 was already in use` | Cổng 8080 đang bị chương trình khác dùng (thường là server cũ chưa tắt) | Tắt cửa sổ server cũ rồi chạy lại |
| Client báo không kết nối được server | Server chưa chạy xong hoặc chọn sai kiểu kết nối | Đợi thấy dòng `Started ...` ở cửa sổ server, kiểm tra lại lựa chọn ở màn hình đăng nhập |
| Script báo đã tạo `.env` rồi dừng | Chưa có file `.env` | Mở `.env`, điền như Bước 3, chạy lại |
| Không nhận được email OTP | Chưa cấu hình mail | Xem mã OTP trong cửa sổ server, hoặc dùng Gmail App Password |
| Máy khác trong LAN không vào được | Firewall chặn cổng 8080 | Chạy `scripts\start-lan.bat` bằng quyền Administrator |

---

## F. CẤU TRÚC THƯ MỤC

```
network/
├── network-backend/          # Server Spring Boot (controller, service, repository, security...)
├── clientswing/clientswing/  # Client desktop ChatWave (Java Swing)
├── scripts/                  # Các file .bat để chạy, build, đóng gói
├── .env.example              # File cấu hình mẫu (copy thành .env)
├── docker-compose.yml        # Chạy MySQL + phpMyAdmin bằng Docker
├── ChatWave.jar              # Client dạng jar để chạy nhanh
├── Chay_ChatWave.bat         # Mở ChatWave.jar nếu máy chặn file .jar
└── gradlew, settings.gradle  # Gradle Wrapper (không cần cài Gradle riêng)
```

**Luồng hoạt động:** Client gửi request kèm JWT trong header `Authorization: Bearer <token>` → Controller → Service → Repository → MySQL. Tin nhắn thời gian thực đi qua WebSocket (STOMP) có xác thực JWT.