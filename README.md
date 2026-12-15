<div align="center">

# CeLeHub — Hệ thống Quản lý Trung tâm Đào tạo

Nền tảng quản lý lớp học, điểm danh QR, học phí VietQR và thi trắc nghiệm chuẩn THPT 2025 cho **Quản trị viên · Giảng viên · Học viên**.

![Java](https://img.shields.io/badge/Java-21-ED8B00?style=flat-square&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.4.5-6DB33F?style=flat-square&logo=springboot&logoColor=white)
![React](https://img.shields.io/badge/React-18_TypeScript-61DAFB?style=flat-square&logo=react&logoColor=white)
![Android](https://img.shields.io/badge/Android-Java_Native-3DDC84?style=flat-square&logo=android&logoColor=white)
![Firebase](https://img.shields.io/badge/Firebase-FCM-FFCA28?style=flat-square&logo=firebase&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-Supabase-3ECF8E?style=flat-square&logo=supabase&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?style=flat-square&logo=docker&logoColor=white)

</div>

---

## Kiến trúc hệ thống

<p align="center">
  <img src="assets/architecture.png" alt="Kiến trúc hệ thống CeLeHub" width="90%" />
</p>

- **Backend (`backend/`):** Spring Boot 3.4.5 (Java 21), Spring Security + JWT, Flyway (`V1`–`V14`), Apache POI, TeX Live + Poppler (render TikZ), Firebase Admin SDK.
- **Web Portal (`web-admin/`):** React 18 + TypeScript + Vite + Tailwind CSS v4 + shadcn/ui + KaTeX + Recharts, phục vụ **2 cổng riêng** (`Admin` & `Giảng viên`) qua Nginx.
- **Mobile (`android/celehub/`):** Android Java Native (`minSdk 24`), Retrofit, Glide, `SubsamplingScaleImageView`, ZXing quét QR, Firebase Cloud Messaging.

---

## Cấu trúc thư mục

```text
celehub/
├── backend/                 # Spring Boot API, Flyway migrations (V1–V14), Dockerfile
├── web-admin/               # Web Portal Admin & Teacher (React + Vite + Nginx)
├── android/celehub/         # Ứng dụng Android (Học viên & Giảng viên)
├── secrets/                 # [Không commit] Chứa firebase-service-account.json
├── assets/                  # Ảnh giao diện hiển thị trong README
├── docker-compose.yml       # Chạy backend (:8080) & web-admin (:80)
└── .env                     # [Không commit] Biến môi trường hệ thống
```

---

## Tính năng trọng tâm

- **Hệ thống Quiz chuẩn THPT 2025 (3 dạng câu hỏi):** Hỗ trợ Trắc nghiệm 4 lựa chọn (`MCQ`), Đúng/Sai 4 ý (`TRUE_FALSE`) và Trả lời ngắn (`SHORT_ANSWER`); hiển thị công thức toán **KaTeX**, chấm điểm tự động, thống kê độ khó và **Kho Quiz** chia sẻ/nhân bản giữa giảng viên.
- **Soạn & Import Quiz đa định dạng:** Giảng viên có thể tạo thủ công hoặc import hàng loạt từ **Excel (`.xlsx`)**, **Word (`.docx`)** và **LaTeX `ex_test` (`.tex`, tự render hình TikZ)** kèm upload nhiều ảnh hoặc file `.zip` tự khớp theo tên tệp.
- **Điểm danh QR động & Xin nghỉ phép:** Tạo phiên QR theo buổi học, học viên quét trực tiếp trên Android; quản lý đơn xin nghỉ và sắp xếp học bù tránh trùng lịch.
- **Học phí VietQR & Đối soát ngân hàng:** Tự động sinh mã VietQR theo hóa đơn, nhận webhook đối soát giao dịch khớp/chưa khớp và xuất biên lai PDF.
- **Vận hành trung tâm toàn diện:** Quản lý khóa học, lịch dạy, tài liệu theo cây chuyên đề, giao/chấm bài tập, bảng điểm, tính lương giảng viên, email OTP và thông báo đẩy FCM.

---

## Giao diện hệ thống

### 1. Ứng dụng Android (Học viên & Giảng viên)

**Luồng Học viên:** Trang chủ · Lịch học · Điểm danh mã PIN · Lịch sử điểm danh · Chi tiết môn học · Xem tài liệu · Thông báo · Tạo đơn xin nghỉ · Danh sách & Chi tiết bài tập · Quiz Trắc nghiệm / Đúng-Sai (KaTeX) · Kết quả Quiz · Kết quả học tập · Thanh toán VietQR · Trang cá nhân.

<p align="center">
  <img src="assets/android-hs.png" alt="CeLeHub Android - Giao diện Học viên" width="100%" />
</p>

**Luồng Giảng viên:** Trang chủ · Lịch dạy · Điểm danh QR/PIN · Thống kê chuyên cần tháng · Khóa học · Chi tiết lớp · Tài liệu · Duyệt đơn nghỉ · Tạo & Chấm bài tập · Tạo đề & Soạn Quiz thủ công · Phổ điểm & Phân tích theo học sinh / câu hỏi · Bảng điểm lớp học.

<p align="center">
  <img src="assets/android-gv.png" alt="CeLeHub Android - Giao diện Giảng viên" width="100%" />
</p>

### 2. Web Portal (Quản trị viên & Giảng viên)

**Cổng Quản trị (`Admin`):** Tổng quan trung tâm · Quản lý Học viên & Giảng viên (Import Excel) · Lớp học · Khung chương trình · Thời khóa biểu · Kho Quiz · Truyền thông & Thông báo.  
**Cổng Giảng viên (`Teacher`):** Trang chủ · Buổi học & Tài liệu · Quiz & Kho đề · Soạn đề 3 dạng THPT + Preview KaTeX · Import Quiz (`.xlsx` · `.tex` · `.docx` + ảnh `.zip`) · Kho Quiz dùng chung.

<p align="center">
  <img src="assets/web.png" alt="CeLeHub Web Portal - Admin & Giảng viên" width="100%" />
</p>

---

## Hướng dẫn tái lập & Triển khai trên VPS

### Bước 1: Chuẩn bị VPS & Pull mã nguồn
```bash
# Cài Docker & Docker Compose (Ubuntu/Debian)
curl -fsSL https://get.docker.com | sh

# Pull repo về VPS
git clone https://github.com/<tai-khoan>/<ten-repo>.git
cd <ten-repo>
```

### Bước 2: Tạo Database & Storage trên Supabase
1. Đăng ký/đăng nhập [Supabase](https://supabase.com) → **New Project** → lưu lại **Database Password** (nếu quên, vào *Project Settings → Database → Reset database password*).
2. Vào nút **Connect** (trên thanh topbar) → chọn tab **Session pooler** (khuyên dùng cho VPS chỉ có IPv4) để lấy thông tin chuyển thành JDBC URL:
   - `DB_URL=jdbc:postgresql://aws-0-<region>.pooler.supabase.com:5432/postgres?sslmode=require`
   - `DB_USER=postgres.<project-ref>`
3. Vào **Project Settings → API** copy `Project URL` (`SUPABASE_URL`) và `service_role` secret (`SUPABASE_SERVICE_KEY`).
4. Vào **Storage** → tạo bucket mới tên `celehub` (hoặc chọn `STORAGE_TYPE=local` nếu lưu file trực tiếp trên VPS).

### Bước 3: Lấy Firebase Secret (Push Notification)
1. Vào [Firebase Console](https://console.firebase.google.com) → tạo project.
2. Vào **Project Settings → Service accounts → Generate new private key** để tải file `.json`.
3. Đưa file lên VPS đúng đường dẫn sau (được mount vào container trong `docker-compose.yml`):
   ```bash
   mkdir -p secrets
   # Đặt file JSON vừa tải vào:
   # secrets/firebase-service-account.json
   ```
4. *(Nếu build app Android)* Trong Firebase Console thêm Android app package `com.example.celehub`, tải `google-services.json` đặt vào `android/celehub/app/google-services.json`.

### Bước 4: Tạo file `.env`
Tạo file `.env` tại thư mục gốc (cùng cấp `docker-compose.yml`):

```env
# Database (Supabase PostgreSQL)
DB_URL=jdbc:postgresql://aws-0-ap-southeast-1.pooler.supabase.com:5432/postgres?sslmode=require
DB_USER=postgres.<project-ref>
DB_PASSWORD=<mat-khau-db-supabase>
DB_POOL=5

# Bảo mật & Tài khoản Admin khởi tạo (admin@celehub.edu.vn)
JWT_SECRET=<chuoi-bi-mat-toi-thieu-32-ky-tu>
ADMIN_PASSWORD=<mat-khau-admin-mac-dinh>

# Lưu trữ file (supabase | local)
STORAGE_TYPE=supabase
SUPABASE_URL=https://<project-ref>.supabase.co
SUPABASE_SERVICE_KEY=<supabase-service-role-key>
SUPABASE_BUCKET=celehub

# Firebase (giữ nguyên đường dẫn trong container)
FIREBASE_ENABLED=true
FIREBASE_CREDENTIALS_PATH=/app/firebase/service-account.json

# Email OTP (tùy chọn - đặt MAIL_ENABLED=false nếu chưa dùng SMTP)
MAIL_ENABLED=false
MAIL_HOST=smtp.gmail.com
MAIL_PORT=587
MAIL_USERNAME=
MAIL_PASSWORD=

# VietQR & Webhook ngân hàng (tùy chọn)
BANK_ID=MB
BANK_NAME=MBBank
BANK_ACCOUNT_NUMBER=
BANK_ACCOUNT_NAME=
BANK_WEBHOOK_SECRET=
```

### Bước 5: Build & Chạy Docker
```bash
docker compose up -d --build
```
- **Web Admin & Teacher:** `http://<IP-VPS>` (port `80`) — đăng nhập Admin mặc định bằng `admin@celehub.edu.vn` và `ADMIN_PASSWORD`.
- **Backend API & Swagger:** `http://<IP-VPS>:8080/swagger-ui.html` (Flyway tự động chạy migration tạo toàn bộ bảng ở lần đầu khởi động).

### Bước 6: Kết nối ứng dụng Android (tùy chọn)
1. Tạo/cập nhật `android/celehub/local.properties`:
   ```properties
   api.base.url=http://<IP-VPS>:8080/
   ```
2. Nếu dùng HTTP (không HTTPS), thêm `<IP-VPS>` vào `android/celehub/app/src/main/res/xml/network_security_config.xml`.
3. Mở `android/celehub/` bằng Android Studio hoặc chạy `./gradlew assembleDebug`.