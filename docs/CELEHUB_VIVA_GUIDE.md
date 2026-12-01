# CeLeHub — Đặc Tả Kiến Trúc Hệ Thống, Luồng Dữ Liệu & Cẩm Nang Ôn Vấn Đáp Đồ Án

Tài liệu này hệ thống hóa toàn bộ kiến trúc kỹ thuật, luồng code từ Giao diện (Android/Web Admin) qua Mạng (Retrofit/Axios) đến Backend (Spring Boot 3) và Database (PostgreSQL 16), phân tích bảo mật, giải thích các công nghệ cùng bảng tra cứu file nguồn để tự tin trả lời và chỉ code chính xác khi Hội đồng vấn đáp yêu cầu.

---

## 1. Kiến Trúc Tổng Thể & Mô Hình Triển Khai (System Architecture)

### 1.1. Mô hình kiến trúc 3 tầng (3-Tier Monorepo)

Hệ thống được xây dựng theo mô hình Client - Server tách biệt hoàn toàn (Loose Coupling), tổ chức trong 1 Monorepo gồm 3 phân hệ độc lập:

```
┌─────────────────────────────────┐       ┌─────────────────────────────────┐
│     Web Admin (React + Vite)    │       │     Android App (Java Native)   │
│  - Dành riêng cho ROLE_ADMIN    │       │  - Dành cho STUDENT & TEACHER   │
│  - Axios Client + Interceptor   │       │  - Retrofit2 + OkHttp + Gson    │
└────────────────┬────────────────┘       └────────────────┬────────────────┘
                 │                                         │
                 │   HTTPS / JSON / JWT (Bearer Token)     │
                 └──────────────────┬──────────────────────┘
                                    │
                                    ▼
                 ┌─────────────────────────────────────────┐
                 │       Backend: Spring Boot 3 (Java 21)  │
                 │  - Cổng 8080 (RESTful API Stateless)    │
                 │  - Spring Security + OncePerRequest     │
                 │  - Phân quyền RBAC: ADMIN/TEACHER/STUDENT│
                 │  - Spring Data JPA (Hibernate)          │
                 │  - Flyway Migration (V1 -> V6)          │
                 └────────────┬──────────────┬─────────────┘
                              │              │
             ┌────────────────┘              └────────────────┐
             ▼                                                ▼
  ┌───────────────────────┐                        ┌──────────────────────┐
  │   PostgreSQL 16 DB    │                        │ Dịch vụ bên ngoài:   │
  │   (Lưu trữ dữ liệu)   │                        │ - Supabase Storage   │
  │                       │                        │ - Firebase FCM Push  │
  │                       │                        │ - VietQR / Bank Hook │
  └───────────────────────┘                        └──────────────────────┘
```

### 1.2. Ba nguyên tắc kiến trúc then chốt (Trả lời khi thầy hỏi về kiến trúc)
1. **Web Admin và Android không bao giờ kết nối trực tiếp vào Database**:
   - Nếu Client kết nối thẳng vào Database, kẻ tấn công có thể dịch ngược app hoặc bắt gói tin để lấy chuỗi kết nối (Database Credentials), làm lộ toàn bộ dữ liệu.
   - Spring Boot là thành phần duy nhất giữ kết nối JDBC Connection Pool (HikariCP). Mọi yêu cầu đọc/ghi dữ liệu đều bắt buộc phải đi qua các REST API endpoint và chịu sự kiểm tra nghiêm ngặt của tầng Filter & Service.
2. **Kiến trúc phi trạng thái (Stateless Authentication với JWT)**:
   - Server hoàn toàn không duy trì HTTP Session trong bộ nhớ RAM (`SessionCreationPolicy.STATELESS`).
   - Sau khi người dùng đăng nhập thành công, Server ký và cấp một chuỗi JSON Web Token (JWT). Client (Android lưu trong `SessionManager`, Web Admin lưu trong `localStorage`) có trách nhiệm đính kèm token này vào HTTP Header `Authorization: Bearer <token>` ở mỗi request tiếp theo.
   - Ưu điểm: Tiết kiệm tài nguyên server, dễ dàng mở rộng theo chiều ngang (Horizontal Scaling) khi triển khai nhiều container backend phía sau Load Balancer mà không lo lệch session.
3. **Phân quyền dựa trên vai trò (Role-Based Access Control - RBAC)**:
   - **ROLE_ADMIN**: Dùng Web Admin. Toàn quyền quản trị trường học: tạo tài khoản, mở khóa học, xếp lịch học, phân công giảng viên, duyệt đơn xin nghỉ, cấu hình học phí, tính lương giảng viên, gửi thông báo toàn trường.
   - **ROLE_TEACHER**: Dùng App Android. Xem ca dạy, điểm danh học viên qua QR động/mã PIN, giao bài tập tự luận/trắc nghiệm, chấm bài, phản hồi đơn nghỉ học, xem bảng lương cá nhân.
   - **ROLE_STUDENT**: Dùng App Android. Xem ca học, quét mã QR điểm danh, nộp bài tập kèm file, làm quiz trắc nghiệm, xem điểm số, làm đơn xin nghỉ và xin học bù, lấy mã VietQR nộp học phí.

---

## 2. Cây Thư Mục & Bản Đồ "Chức Năng → File Code"

### 2.1. Cấu trúc thư mục Monorepo
```
celehub/
├── backend/              Spring Boot 3, Java 21, Maven (Toàn bộ API & nghiệp vụ)
├── android/celehub/      Android Studio Project (Ứng dụng cho Giảng viên & Học viên)
├── web-admin/            React + Vite + Tailwind CSS (Cổng quản trị trung tâm)
├── docs/                 Tài liệu đặc tả API, Patch notes, Postman/HTTP requests
├── docker-compose.yml    Cấu hình chạy Backend + Web Admin + PostgreSQL trên VPS
├── .env                  (Không commit) Chứa DB_URL, JWT_SECRET, Supabase, Firebase...
└── .gitignore            Chặn lộ bí mật (.env, keystore, service-account.json)
```

### 2.2. Chi tiết Backend (`backend/src/main/java/com/celehub/backend/`)
* **`config/`**:
  * `SecurityConfig.java`: Cấu hình Spring Security Filter Chain, CORS, PasswordEncoder, phân chia URL công khai (`/api/auth/**`, `/files/**`) và URL bảo vệ (`/api/admin/**`).
  * `AppProperties.java`: Ánh xạ an toàn các biến môi trường từ `application.yml` (JWT secret, thời gian sống token, cấu hình VietQR, Firebase, Supabase).
  * `DataInitializer.java`: Tự động khởi tạo tài khoản quản trị tối cao (`admin@celehub.edu.vn`) khi chạy lần đầu nếu DB chưa có tài khoản nào.
* **`security/`**:
  * `JwtAuthFilter.java`: Filter chặn mọi request (`OncePerRequestFilter`), bóc tách token Bearer, giải mã lấy `userId`, nạp User từ DB, chặn user bị khóa (`LOCKED`), chặn truy cập nếu chưa đổi mật khẩu lần đầu (`mustChangePassword == true`).
  * `JwtService.java`: Tạo chuỗi token với thuật toán HMAC-SHA256, hạn dùng 7 ngày, giải mã và xác thực chữ ký số.
  * `AuthUser.java`: Record cài đặt `UserDetails`, lưu `id`, `email`, `role` của người dùng hiện tại trong Security Context.
  * `JsonErrorWriter.java`: Xuất trực tiếp lỗi 401/403 dưới dạng JSON chuẩn về client mà không qua DispatcherServlet.
* **`common/`**:
  * `ApiResponse.java`: Record bọc dữ liệu chuẩn `{ status, message, data }`.
  * `GlobalExceptionHandler.java`: Bắt mọi ngoại lệ (`AppException`, validation lỗi `@Valid`, 404, 403, 401) để trả về JSON đồng nhất.
* **Các Package Nghiệp vụ (Domain Packages)**:
  * `auth/`: `AuthController`, `AuthService`, `PasswordResetService` (Xác thực đăng nhập, đổi mật khẩu bắt buộc, quên mật khẩu gửi OTP email).
  * `user/`: `UserController` (thông tin cá nhân `/api/users/me`), `AdminUserController` (quản trị tài khoản), `UserService`, `UserImportService` (đọc file Excel import học viên bằng Apache POI).
  * `course/`: `CourseController`, `AdminCourseController`, `CourseService` (CRUD khóa học, kiểm tra quyền truy cập `requireAccess`), `LessonService` (sinh lịch học lặp, kiểm tra trùng lịch `findTeacherOverlaps`), `MaterialService` (upload/xóa tài liệu bài giảng).
  * `home/`: `HomeController`, `HomeService` (tổng hợp ca học kế tiếp, bài tập cần làm cho trang chủ).
  * `assignment/`: `AssignmentController`, `AssignmentService` (giao bài tập, nộp bài multipart, chấm điểm, gửi thông báo).
  * `quiz/`: `QuizController`, `QuizService`, `QuizExcelService` (import đề trắc nghiệm), `QuizAutoSubmitJob` (lập lịch tự động thu bài khi hết giờ).
  * `attendance/`: `AttendanceController`, `AttendanceService` (sinh mã QR động 30s + PIN, học viên check-in, tính tỷ lệ chuyên cần).
  * `leave/`: `LeaveController`, `LeaveService` (lập đơn xin nghỉ, thuật toán gợi ý buổi học bù cùng tiến độ, giảng viên duyệt).
  * `tuition/`: `TuitionController`, `BankWebhookController`, `TuitionService` (tạo hóa đơn học phí, sinh ảnh VietQR động, nhận Webhook ngân hàng tự động gạch nợ).
  * `payroll/`: `PayrollController`, `PayrollService` (tính giờ dạy thực tế của giảng viên qua các buổi có điểm danh và tính tiền lương).
  * `notification/` & `push/`: Quản lý thông báo bảng tin và gửi Firebase Cloud Messaging (FCM).

### 2.3. Chi tiết Android Client (`android/celehub/app/src/main/`)
* **`Activity/`**:
  * `LoginActivity.java`: Nhập email/password, gọi API đăng nhập, lưu token, kiểm tra cờ bắt buộc đổi mật khẩu.
  * `SplashActivity.java`: Khởi động app, kiểm tra phiên còn hạn không để chuyển vào Main hay Login.
  * `ForgotPasswordActivity.java` -> `OtpActivity.java` -> `ResetPasswordActivity.java`: Quy trình 3 bước khôi phục mật khẩu qua email OTP.
  * `MainActivity.java`: Khung chứa chính (Shell) gồm `BottomNavigationView` và `FragmentContainerView`.
* **`Fragment/`**:
  * `HomeFragment.java`: Màn hình trang chủ dùng chung cho Học viên và Giảng viên, tự động đổi nhãn (Ca học -> Ca dạy) qua `applyRoleLabels`.
  * `CoursesFragment.java`, `CourseDetailFragment.java`: Danh sách khóa học, thành viên lớp, danh mục tài liệu.
  * `AssignmentsFragment.java`, `AssignmentDetailFragment.java`, `AssignmentSubmitFragment.java`: Xem danh sách bài tập, nộp file bài làm kèm mô tả.
  * `TeacherAssignmentsFragment.java`, `TeacherAssignmentDetailFragment.java`, `CreateAssignmentFragment.java`, `GradeSubmissionFragment.java`: Giảng viên xem bài cần chấm, tạo bài tập mới, chấm điểm và viết lời nhận xét.
  * `ScheduleFragment.java`: Thời khóa biểu cá nhân theo tuần.
  * `ProfileFragment.java`, `EditProfileFragment.java`, `ChangePasswordFragment.java`: Quản lý tài khoản cá nhân.
  * `NotificationFragment.java`: Bảng tin thông báo phân trang.
* **`API/`**:
  * `ApiClient.java`: Khởi tạo Retrofit Singleton với cấu hình OkHttpClient timeout 15s và Logging.
  * `ApiService.java`: Giao diện chứa danh sách các method gọi API (GET, POST, PUT, PATCH, DELETE, Multipart).
  * `AuthInterceptor.java`: Tự động gài Bearer token vào HTTP Header, bắt mã 401 để xóa phiên và văng về Login.
  * `ApiErrors.java`: Tiện ích trích xuất thông điệp lỗi tiếng Việt từ response của server.
* **`Data/`**:
  * `SessionManager.java`: Wrapper bao quanh `SharedPreferences` để lưu trữ token, role, user info.
* **`Adapter/`**:
  * `CourseAdapter.java`: Hiển thị danh sách thẻ khóa học.
  * `AssignmentAdapter.java`: Hiển thị danh sách bài tập (có 2 chế độ: học viên và giảng viên).
  * `SubmissionAdapter.java`: Hiển thị danh sách bài nộp của học viên cho giảng viên chấm.
* **`Util/`**:
  * `HomeFormat.java`: Format thời gian, đếm ngược hạn nộp bài.
  * `FileUtils.java`: Chuyển đổi file từ bộ nhớ máy sang `MultipartBody.Part`.
  * `StatusChip.java`: Tô màu nhãn trạng thái (Đã nộp, Chờ chấm, Quá hạn, Đã chấm).
  * `PasswordRules.java`: Regex kiểm tra mật khẩu hợp lệ (tối thiểu 8 ký tự, có hoa, thường).

### 2.4. Bản đồ tra cứu nhanh "Chức năng → File Code" khi trả lời Giảng viên

| Chức năng cần kiểm tra | Phía Android (Màn hình/Adapter) | Phía Backend (Controller & Service) | Bảng Database (PostgreSQL) | Phía Web Admin (Trang quản trị) |
|---|---|---|---|---|
| **Đăng nhập** | `LoginActivity.java` | `AuthController.java` -> `AuthService.java` | `users` | `LoginPage.jsx` |
| **Bắt buộc đổi MK lần đầu** | `ResetPasswordActivity.java` | `AuthService.forceChangePassword` + `JwtAuthFilter` | `users` (`must_change_password`) | — |
| **Quên MK bằng OTP** | `ForgotPasswordActivity` -> `OtpActivity` | `PasswordResetService.java` | `password_reset_otps` | — |
| **Trang chủ (Home)** | `HomeFragment.java` | `HomeController.java` -> `HomeService.java` | `lessons`, `assignments` | `DashboardPage.jsx` |
| **Danh sách lớp học** | `CoursesFragment.java` + `CourseAdapter.java` | `CourseController.java` -> `CourseService.java` | `courses`, `enrollments` | `CoursesPage.jsx` |
| **Tài liệu bài giảng** | `CourseDetailFragment.java` | `MaterialController.java` -> `MaterialService.java` | `materials` | `CourseDetailPage.jsx` |
| **Giao bài tập mới** | `CreateAssignmentFragment.java` | `AssignmentController.create` -> `AssignmentService.java` | `assignments` | `AssignmentsPage.jsx` |
| **Nộp bài tập (Upload file)** | `AssignmentSubmitFragment.java` | `AssignmentController.submit` -> `StorageService.java` | `submissions` | — |
| **Chấm điểm & Nhận xét** | `GradeSubmissionFragment.java` | `AssignmentController.grade` -> `NotificationService` | `submissions` | `SubmissionsModal.jsx` |
| **Lịch học / Lịch dạy** | `ScheduleFragment.java` | `LessonController.java` -> `LessonService.java` | `lessons` | `TimetablePage.jsx` |
| **Thông báo & Đánh dấu đọc** | `NotificationFragment.java` | `NotificationController` -> `NotificationService` | `notifications` | `BroadcastPage.jsx` |
| **Điểm danh QR động & PIN** | *(API sẵn sàng)* | `AttendanceController` -> `AttendanceService` | `attendance_sessions`, `records` | `AttendancePage.jsx` |
| **Xin nghỉ & Học bù** | *(API sẵn sàng)* | `LeaveController` -> `LeaveService` | `leave_requests` | `LeavePage.jsx` |
| **Học phí VietQR & Webhook** | *(API sẵn sàng)* | `TuitionController` -> `BankWebhookController` | `tuition_bills`, `payments` | `FinancePage.jsx` |
| **Tính lương Giảng viên** | *(API sẵn sàng)* | `PayrollController` -> `PayrollService` | `teacher_payrolls` | `PayrollPage.jsx` |
| **Quản lý User & Import Excel**| — | `AdminUserController` -> `UserImportService` | `users` | `UserListPage.jsx` |

---

## 3. Phân Tích Chuyên Sâu Các Luồng Dữ Liệu (End-to-End Tracing)

### 3.1. Luồng 1: Xác thực & Đổi mật khẩu bắt buộc
* **Bước 1**: Người dùng nhập email và mật khẩu tại `LoginActivity.java`.
* **Bước 2**: Gọi `ApiService.login()` qua Retrofit. Request đi qua `AuthInterceptor` (bỏ qua không gắn token vì là API đăng nhập).
* **Bước 3**: Server nhận request tại `AuthController.login()`, chuyển sang `AuthService.login()`:
  - Tìm user theo email trong `UserRepository`.
  - Dùng `passwordEncoder.matches(password, user.getPasswordHash())` để đối soát hash BCrypt.
  - Kiểm tra trạng thái tài khoản `user.getStatus() == UserStatus.ACTIVE`.
  - Sinh token bằng `jwtService.generateToken(user)`.
  - Trả về JSON: `{ token, role, mustChangePassword, user }`.
* **Bước 4**: Phía Android nhận phản hồi trong callback `onResponse()`:
  - Lưu token, role, `mustChangePassword` vào `SessionManager`.
  - Nếu `mustChangePassword == true`: Mở `ResetPasswordActivity(MODE_FIRST_LOGIN)`.
  - Nếu `mustChangePassword == false`: Mở thẳng `MainActivity`.
* **Bảo mật tầng sâu**: Nếu Client cố tình gọi các API chức năng khi chưa đổi mật khẩu, `JwtAuthFilter` trên Backend sẽ kiểm tra trường `user.isMustChangePassword()` và chặn lại bằng mã lỗi `403 Forbidden` ngay tại tầng Filter.

### 3.2. Luồng 2: Quản lý Bài tập (Giảng viên lọc bài chưa chấm & Chấm điểm)
* **Bước 1**: Giảng viên vào `TeacherAssignmentsFragment.java`. Màn hình chia 3 tab: Chờ chấm (`TAB_PENDING`), Đã chấm (`TAB_GRADED`) và Quản lý (`TAB_MANAGE`).
* **Bước 2**: Fragment gọi `ApiClient.get(context).getMyCourses()` để lấy danh sách các lớp giảng viên phụ trách, sau đó gọi `getCourseAssignments(courseId)` và `getSubmissions(assignmentId)`.
* **Bước 3**: Phân loại hiển thị:
  - Những bài có `submission.getGrade() == null` đưa vào danh sách Chờ chấm (`TAB_PENDING`).
  - Những bài có `submission.getGrade() != null` đưa vào danh sách Đã chấm (`TAB_GRADED`).
* **Bước 4**: Giảng viên nhấn vào một bài nộp để sang `GradeSubmissionFragment.java`, nhập điểm số và lời nhận xét, rồi bấm Chấm điểm.
* **Bước 5**: Retrofit gửi request `PATCH /api/submissions/{id}/grade` kèm body `{ score, feedback }`.
* **Bước 6**: Tại Backend, `AssignmentService.grade()` thực hiện:
  - Gọi `courseService.requireTeacherOf(me, courseId)` để đảm bảo chỉ chính giảng viên dạy lớp đó mới được chấm bài (chống lỗ hổng IDOR).
  - Kiểm tra tính hợp lệ của điểm: `0 <= score <= maxScore`.
  - Cập nhật điểm, nhận xét và thời gian chấm (`gradedAt`) vào bảng `submissions`.
  - Gọi `notificationService.create()` và `pushService.sendToUser()` để gửi thông báo đẩy đến điện thoại của học viên.

### 3.3. Luồng 3: Nộp bài tập kèm file từ Học viên
* **Bước 1**: Học viên mở `AssignmentSubmitFragment.java`, bấm nút "Chọn tệp".
* **Bước 2**: Sử dụng Android `ActivityResultLauncher` mở Intent `ACTION_GET_CONTENT` cho phép chọn file từ thiết bị.
* **Bước 3**: Class `FileUtils.java` đọc Uri, trích xuất tên file, mở `InputStream` và đóng gói thành `MultipartBody.Part`.
* **Bước 4**: Gửi HTTP POST lên endpoint `/api/assignments/{id}/submit` với `Content-Type: multipart/form-data`.
* **Bước 5**: Backend kiểm tra file qua `UploadValidator.java` (kích thước tối đa 20MB, đuôi file an toàn), sau đó lưu file thông qua `StorageService` (Supabase Storage hoặc Local Storage) và lưu thông tin bài nộp vào database.

---

## 4. Các Công Nghệ & Từ Khóa Cốt Lõi Phía Android

Khi Hội đồng hỏi về kỹ thuật lập trình Android, dưới đây là các câu hỏi trọng tâm và cách trả lời:

### Q1: App đang sử dụng loại ViewGroup / Layout nào? Vì sao không dùng ConstraintLayout?
* **Trả lời**: App sử dụng chủ đạo là **`LinearLayout`**, **`ScrollView`** và **`MaterialCardView`** (Google Material 3):
  - Giao diện của CeLeHub chủ yếu là các luồng nhập liệu và danh sách cuộn dọc từ trên xuống (Vertical Flow), nên việc dùng `LinearLayout` kết hợp `MaterialCardView` giúp code XML cực kỳ phẳng, trực quan, dễ bảo trì và tốc độ render nhanh.
  - `ConstraintLayout` đã được nhóm khai báo sẵn trong `build.gradle`, tuy nhiên chỉ cần thiết khi màn hình có các thành phần ràng buộc vị trí chéo nhau phức tạp. Với các màn hình dạng thẻ bài (card-based layout) thì `MaterialCardView` bo góc (`app:cardCornerRadius="20dp"`) và đổ bóng (`app:cardElevation="3dp"`) đem lại giao diện chuyên nghiệp và tối ưu nhất.

### Q2: Làm sao để màn hình cuộn mượt mà giữa Banner cố định và Danh sách nhiều item?
* **Trả lời**: 
  - Gốc của màn hình sử dụng `ScrollView` với `android:fillViewport="true"`.
  - Đối với các danh sách động có số lượng phần tử lớn (như danh sách bài tập, khóa học), app sử dụng **`RecyclerView`** kết hợp với **`Adapter`** và **`ViewHolder Pattern`**.
  - **Cơ chế ViewHolder**: Không tạo mới View khi cuộn, mà tái sử dụng các View đã trôi khỏi màn hình từ Recycle Pool và chỉ bind lại dữ liệu mới (`onBindViewHolder`). Nhờ đó, tiết kiệm bộ nhớ RAM tối đa và tránh hiện tượng giật lag khung hình (Jank/Drop FPS).

### Q3: Cơ chế hoạt động của `AuthInterceptor` trong OkHttp là gì?
* **Trả lời**: 
  - `AuthInterceptor` là một lớp chặn trung gian (Interceptor) chạy tự động trên mọi request mà Retrofit gửi đi.
  - Nhiệm vụ 1: Lấy Token từ `SessionManager`. Nếu tồn tại token, tự động gắn Header `Authorization: Bearer <token>`.
  - Nhiệm vụ 2: Bắt phản hồi từ máy chủ. Nếu nhận mã lỗi **`401 Unauthorized`** (token hết hạn hoặc tài khoản vừa bị Admin khóa), Interceptor sẽ tự động xóa sạch dữ liệu phiên (`session.clear()`) và khởi chạy Intent cờ `FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TASK` đưa người dùng về thẳng `LoginActivity` kèm cảnh báo hết phiên đăng nhập.

### Q4: Xoay màn hình (Configuration Changes) thì app xử lý như thế nào?
* **Trả lời**: 
  - Hiện tại app chưa tách tầng `ViewModel` của Android Jetpack để giữ State qua vòng đời, nên khi xoay màn hình Fragment sẽ bị tạo lại và tải lại dữ liệu từ API.
  - **Cơ chế chống vỡ/crash app**: Trong tất cả các callback bất đồng bộ của Retrofit (`onResponse`, `onFailure`), nhóm luôn đặt câu lệnh kiểm tra an toàn:
    ```java
    if (!isAdded() || getView() == null) return;
    ```
    Nếu người dùng thoát màn hình hoặc xoay màn hình khiến Fragment không còn gắn với Activity cha, callback sẽ lập tức ngắt, không thực hiện gán View, ngăn chặn hoàn toàn lỗi sập app `NullPointerException` hoặc `IllegalStateException`.

### Q5: Ý nghĩa các class tiện ích trong package `Util/` là gì?
* **`HomeFormat`**: Định dạng ngày giờ chuẩn Việt Nam, tính toán chuỗi đếm ngược thời gian còn lại đến hạn nộp bài.
* **`FileUtils`**: Đọc ContentResolver từ Android Uri để lấy dung lượng, tên file thực và chuyển stream thành `MultipartBody.Part`.
* **`StatusChip`**: Gán màu sắc và background tương ứng với trạng thái nghiệp vụ (Xanh: Đã nộp/Đã chấm; Đỏ: Quá hạn; Cam: Chờ chấm).
* **`PasswordRules`**: Kiểm tra độ an toàn của mật khẩu theo tiêu chuẩn (tối thiểu 8 ký tự, có ký tự hoa và ký tự thường).
* **`SimpleTextWatcher`**: Rút gọn lắng nghe sự kiện gõ phím của `EditText`, tự động ẩn thông báo lỗi khi người dùng sửa nội dung.
* **`ChildHeader`**: Khởi tạo thanh tiêu đề chuẩn của màn hình con (nút Back quay lại và tiêu đề trang).

---

## 5. Các Công Nghệ & Từ Khóa Cốt Lõi Phía Backend & Bảo Mật

### Q1: Cơ chế bảo mật JWT hoạt động như thế nào? Token được lưu và kiểm tra ở đâu?
* **Trả lời**:
  - Khi người dùng đăng nhập thành công, `JwtService` dùng thuật toán **HMAC-SHA256** kết hợp với khóa bí mật (`JWT_SECRET`) để ký ra chuỗi token.
  - Token chứa Claims: `sub` (chứa `userId`), `role` (`ADMIN`, `TEACHER`, `STUDENT`), `iat` (thời điểm cấp) và `exp` (thời gian hết hạn: 7 ngày).
  - Khi request gửi đến, `JwtAuthFilter` giải mã chữ ký. Nếu hợp lệ, hệ thống trích xuất `userId`, kiểm tra trạng thái tài khoản trong DB, và nạp đối tượng `UsernamePasswordAuthenticationToken` chứa quyền `ROLE_<role>` vào `SecurityContextHolder`.

### Q2: Tại sao dự án dùng Flyway Migration thay vì để Hibernate tự sinh bảng (`ddl-auto: update`)?
* **Trả lời**:
  - `ddl-auto: update` của Hibernate rất nguy hiểm trên môi trường thực tế (production) vì có thể vô tình làm khóa bảng, thay đổi kiểu dữ liệu hoặc làm mất mát dữ liệu khi chạy nhiều instance.
  - Dự án cấu hình `ddl-auto: validate` và quản lý phiên bản Database bằng **Flyway Migration** qua các file SQL có phiên bản từ `V1` đến `V6`. Flyway đảm bảo toàn bộ cấu trúc bảng, chỉ mục (index), khóa ngoại (foreign key) được đồng bộ tuyệt đối giữa máy lập trình cá nhân và máy chủ VPS triển khai.

### Q3: Tại sao các lớp DTO lại sử dụng Java `record`?
* **Trả lời**:
  - DTO sử dụng Java `record` giúp dữ liệu có tính bất biến (**Immutable**), thread-safe và cú pháp cực kỳ ngắn gọn, không cần viết getter/setter.
  - **Bảo mật**: Không bao giờ trả trực tiếp JPA Entity ra ngoài Controller. Ví dụ Entity `User` chứa trường nhạy cảm `passwordHash`, nhưng `UserDto` dạng record chỉ chọn lọc các trường an toàn (`id`, `email`, `fullName`, `role`) để gửi về cho client, triệt tiêu nguy cơ rò rỉ thông tin người dùng.

### Q4: Cơ chế chống gian lận trong tính năng Quiz trắc nghiệm?
* **Trả lời**:
  - Giới hạn thời gian làm bài chặt chẽ trên máy chủ: `endsAt = min(startTime + duration, quiz.endTime)`. Thời gian kết thúc do server tính toán và quản lý, client không thể gian lận bằng cách chỉnh đồng hồ điện thoại.
  - Phát hiện thoát ứng dụng: Mỗi lần học viên vào lại màn hình làm bài, hệ thống ghi nhận `exitCount = exitCount + 1`. Nếu thoát quá 2 lần, lần thứ 3 server sẽ tự động khóa bài và thu bài.
  - Tiến trình chạy nền **`QuizAutoSubmitJob`** sử dụng `@Scheduled(cron = "0 * * * * *")` quét mỗi phút một lần. Bất kỳ bài thi nào quá giờ mà học viên chưa bấm nộp (do mất mạng, tắt máy), server sẽ tự động chấm điểm và đánh dấu `autoSubmitted = true`.

---

## 6. Chiến Lược & Mẹo Trình Bày Khi Vấn Đáp

1. **Khẳng định tính thực tiễn và tách bạch của kiến trúc**:
   - Nhấn mạnh hệ thống được thiết kế theo chuẩn doanh nghiệp: Backend là trung tâm dữ liệu độc lập, Web Admin phục vụ nghiệp vụ quản trị, App Android phục vụ trải nghiệm di động của người dùng cuối. Cả hai client dùng chung một bộ API duy nhất.
2. **Quy trình 4 bước khi Giảng viên bảo "Show code chức năng X"**:
   - **Bước 1**: Mở màn hình giao diện (Fragment/Activity trên Android Studio hoặc Page trên React).
   - **Bước 2**: Chỉ vào hàm gọi API trong `ApiService.java` (Android) hoặc `client.js` (Web Admin).
   - **Bước 3**: Chuyển sang Backend, mở Controller tương ứng để chỉ URL Endpoint, sau đó mở Service để trình bày logic nghiệp vụ và các bước kiểm tra quyền (`requireAccess`).
   - **Bước 4**: Mở file migration SQL (`V1`..`V6`) hoặc Repository để chỉ ra dữ liệu được lưu vào bảng nào trong cơ sở dữ liệu PostgreSQL.
3. Luôn giữ phong thái tự tin, trình bày gãy gọn theo đúng các thuật ngữ chuyên môn đã nêu trong tài liệu này để đạt kết quả xuất sắc nhất!
