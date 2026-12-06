# CeLeHub — Báo cáo Kiểm toán Toàn hệ thống, Thiết kế Kỹ thuật & Kế hoạch Phát triển

> **Cập nhật lần cuối:** 02/12/2026 (đã hoàn thành P1–P7 cho Backend, Web Dual-Role Portal và nền tảng scale ảnh Android; đồng bộ tài liệu bàn giao cuối P6)  
> **Phạm vi tài liệu:** Tổng hợp hiện trạng thực tế 3 tầng (Đã làm / Đang làm / Dự định làm), các quyết định kiến trúc mới nhất của nhóm, thiết kế kỹ thuật (Quiz v2 + Upload đa định dạng Excel/LaTeX/Word + Kho Quiz, Thông báo 2 tab qua chuông Home, SePay + Web Admin CRUD + Teacher Portal), lộ trình 7 Milestone, **Bản đồ Luồng Code & Các File Ảnh hưởng nhau (Phần 7)** và **Nhật ký Bàn giao Theo Phase (Phần 8)**.

---

## 0. Tổng quan Tiến độ & Quyết định Kiến trúc cho Team

### 0.1 Các quyết định mới đã chốt (cập nhật 02/12/2026)
1. **App Android là nền tảng ưu tiên chính — Đầy đủ tính năng cho cả Học viên & Giảng viên:** Dù Giảng viên có Web Teacher Portal để soạn đề nhanh trên màn hình lớn, **app Android vẫn phải có đầy đủ 100% tính năng của Giảng viên** (gồm cả Tạo/Sửa Quiz 3 dạng thủ công, Upload ảnh lẻ `POST /api/quizzes/{id}/image`, Import file `.xlsx`/`.tex`/`.docx` từ điện thoại qua `ACTION_OPEN_DOCUMENT` + Upload ảnh/ZIP 2 bước `POST /api/quizzes/{id}/images`, Preview KaTeX, Xuất bản, Kho Quiz clone-on-assign và Kết quả Quiz) dùng chung hoàn toàn API Backend với Web.
2. **Navigation Android giữ 4 tab đáy:** `[Trang chủ | Khóa học | Bài tập | Cá nhân]`, **bỏ tab Thông báo** khỏi thanh đáy (`bottom_nav_menu.xml`). Khi bấm **biểu tượng chuông ở tab Trang chủ** (và chuông ở các tab Khóa học / Bài tập) sẽ mở màn hình `NotificationFragment` (dạng child fragment có nút Back).
3. **Upload đề Quiz triển khai 3 định dạng chính; PDF đưa vào Mở rộng sau:** Đã triển khai hoàn chỉnh **Excel (`.xlsx` 14 cột)**, **LaTeX (`.tex` chuẩn `ex_test`)**, và **Word (`.docx` POI XWPF)** qua một pipeline parser thống nhất (`QuizFileParser`) + màn Preview/Edit câu hỏi trước khi lưu/xuất bản. **Upload đề PDF (`.pdf`) chuyển sang Hướng mở rộng sau** khi có thời gian (tạm thời chưa làm).
4. **Web Dual-Role (`ADMIN` vs `TEACHER`) tách biệt giao diện:** Đã rebuild `web-admin` sang **TypeScript + Vite 6 + Tailwind CSS v4 + shadcn/ui + React Router v7 + TanStack Query v5**, phân tách hoàn toàn giao diện & điều hướng giữa **Admin (*Editorial Mono*: `#FAFAFA` / `#18181B`, Sidebar trái 248px)** và **Giảng viên (*Warm Studio*: `#F7F5F0` / `#0F5F57`, TopNav ngang)**.
5. **Đánh số Flyway & Quy ước tài liệu team:** Các migration mới đã chốt cố định là `V7__bank_reconciliation.sql` (SePay unmatched), `V8__media_and_broadcast_logs.sql` (kích thước ảnh thông báo + lịch sử broadcast), `V9__quiz_v2.sql` (Quiz 3 dạng THPT + `quiz_shares`). Tài liệu sử dụng đường dẫn tương đối chuẩn của repo (`backend/`, `web-admin/`, `android/celehub/`, `docs/`); mọi file/cấu hình riêng cho AI không đưa vào repo chính.

### 0.2 Bức tranh tổng thể 3 tầng hiện tại (02/12/2026)
| Tầng | Mức độ hoàn thiện | Hiện trạng thực tế (sau P1–P7) | Phần còn lại / Hướng phát triển |
|---|---|---|---|
| **Backend (`backend/`)** | **~100% MVP + Tests** | Đầy đủ module GĐ 1–7 + **P1, P4, P6**: Flyway **`V1`–`V9`**, vá 4 lỗi SePay + `bank_unmatched_transactions` + 3 API `/unmatched`, `PUT /api/admin/users/{id}`, `DELETE /api/admin/courses/{id}` (guard 8 bảng con), `ImageProcessor` (25MP, EXIF, không phóng to ảnh nhỏ, PNG/JPEG theo profile), `broadcast_logs` + `image_width`/`image_height`, **Quiz v2** (3 dạng THPT, `QuizScoring`, `ShortAnswerNormalizer`, `/image` + `/images` ZIP tuần tự, `QuizExcelParser` 14 cột, `QuizLatexParser` `.tex`, `QuizWordParser` `.docx`, Kho Quiz `QuizBankController` + `QuizShare`), SpringDoc `/v3/api-docs` OK, **40/40 JUnit5+Mockito tests PASS** across 12 classes. | 1. Cấu hình biến môi trường production HTTPS (`CORS_ORIGINS`, `BANK_WEBHOOK_SECRET`) khi deploy VPS.<br>2. Mở rộng sau: Upload đề PDF AI (Gemini 2.5 Flash + PDFBox). |
| **Web Portal (`web-admin/`)** | **~100% Admin + Teacher** | Đã rebuild hoàn toàn sang **React 18 + TypeScript + Tailwind v4 + shadcn/ui + TanStack Query** (xóa `src_legacy/`). Đủ **11 module Admin** (`Dashboard` fix highlight chart, `Users` sửa + giữ modal `tempPassword`, `Courses` xóa 409 + Đổi GV, `Timetable`, `Attendance`, `Leave`, `Assessments` + `Kho Quiz` share/revoke + `QuizResultsModal` 3 dạng THPT, `Finance` 3 tab + `Unmatched` SePay + `Receipt`, `Payroll`, `Broadcasts` + `PhoneImagePreview` 360px + lịch sử) và **toàn bộ Teacher Portal** (`TeacherHome`, `TeacherCourses` + `ProjectorAttendanceDialog` QR/PIN 3s, `TeacherGrading` 2 cột, `QuizBuilder` Live KaTeX `Máy tính\|Điện thoại 360px` + upload `/image`, `QuizImportWizard` `.xlsx/.tex/.docx` + `/images` + `warnings`, `TeacherQuizBankPage` clone-on-assign, `TeacherLeave`, `TeacherSchedulePayroll`). `npm run build` xanh 0 lỗi. | 1. Kiểm thử E2E trên trình duyệt live khi nối PostgreSQL + Supabase.<br>2. Mở rộng sau: PDF Crop UI. |
| **Android (`android/celehub/`)** | **~50% (Đã xong P7 Fix Scale Ảnh)** | Đã nối **36/36** hàm trong `ApiService.java`, hoàn thiện FCM client (`CeLeHubMessagingService`, `POST/DELETE /api/devices`), và hoàn thành **P7 (Fix Scale Ảnh & Zoom)**: `NotificationItem` thêm `imageWidth`/`imageHeight`, `ImageDisplay.java` (`bindFit` ngưỡng `1.0x * density` + `PREFER_ARGB_8888` + fallback `wrap_content`, quy chuẩn CSS KaTeX), `fragment_notification_detail.xml` (`fitCenter` + maxHeight 70%), `ImageViewerDialogFragment` (Glide `downloadOnly` + `SubsamplingScaleImageView`). Build `assembleDebug` PASS. | 1. **3 Model thiếu field** (`AssignmentItem`, `HomeStudentResponse`, `HomeTeacherResponse`) + `AuthInterceptor` `403` + `NotificationFragment` 2 tab & `NotificationRouter` + fix `popBackStack` 4 tab.<br>2. **Màn hình chưa có UI (cho 2 TV Android):** Điểm danh QR/PIN, Học phí VietQR, Lương GV, **Quiz Player (HV) & Quiz Builder/Import/Bank (GV)**, Xin nghỉ/Học bù, Bảng điểm, Upload Avatar.<br>3. Tắt `usesCleartextTraffic` khi lên HTTPS release. |

### 0.3 Tổng hợp Chức năng: Đã làm · Đang làm (Dở dang) · Dự định làm

| Trạng thái | Nhóm chức năng | Backend (`backend/`) | Web (`web-admin/`) | Android (`android/celehub/`) |
|---|---|---|---|---|
| **ĐÃ LÀM (BE+Web)** | **Auth, OTP & Đổi MK** | JWT, BCrypt, Login, Force change pw (`403` guard), Change pw, 3 bước OTP quên MK | Login `ADMIN` + `TEACHER`, chặn `STUDENT`, ép đổi MK lần đầu, Quên MK 3 bước | Splash, Login, Quên MK + OTP, Ép đổi MK lần đầu, Đổi MK chủ động, 401 auto-logout *(cần thêm bắt 403 ở `AuthInterceptor`)* |
| **ĐÃ LÀM (BE+Web)** | **Quản trị User, Hồ sơ & Lớp học** | Đủ CRUD User (`PUT /api/admin/users/{id}`), `DELETE /api/admin/courses/{id}` guard 8 bảng, avatar qua `ImageProcessor.AVATAR`, lịch học, tài liệu | Đủ `UsersManagementPage` (tạo/sửa/giữ `tempPassword`/import/khóa/xóa), `Courses` + `CourseDetail` 5 tab + `ChangeTeacherDialog`, `Timetable`, Teacher Courses read-only + Tài liệu | Tab Khóa học, Chi tiết lớp (tài liệu, DS HV), Đăng/Xóa tài liệu, Lịch cá nhân; **còn thiếu** Upload Avatar, Bảng điểm `/api/me/grades`, Tab Lịch trình |
| **ĐÃ LÀM (BE+Web)** | **Bài tập tự luận (Essay)** | Giao bài (kèm `graded`), sửa/xóa, nộp/chấm điểm, nhắc nhở, feed gộp `/assignments/mine` & `/teacher/tasks` | Admin xem tiến độ & `SubmissionsModal`; **Teacher** giao/sửa/xóa/nhắc + màn **Chấm bài 2 cột** (`Lưu & Chuyển tiếp`) | Luồng HV & GV cơ bản đã có; cần đồng bộ field `graded`, `maxScore` và `/api/teacher/tasks` |
| **ĐÃ LÀM (BE+Web+P7)** | **Thông báo, Ảnh & FCM + Lịch sử Broadcast** | `PushService`, `DeviceController`, `V8` (`image_width`, `image_height`, `broadcast_logs`), `ImageProcessor.NOTIFICATION`, `GET /api/admin/notifications/broadcasts` | Admin `BroadcastsPage` có **`PhoneImagePreview` 360px** + tab Lịch sử; Teacher TopNav popover thông báo cá nhân; Admin header popover cảnh báo thật | Đã có FCM + **P7 hoàn thiện scale ảnh `fitCenter` + `ImageDisplay.bindFit` + `ImageViewerDialogFragment` zoom**; còn tách 2 tab `Chung\|Lớp học`, badge & `NotificationRouter` |
| **ĐÃ LÀM (BE+Web)** | **Tài chính, SePay VietQR & Lương GV** | Vá 4 lỗi SePay + `V7` (`bank_unmatched_transactions`) + 3 API `/unmatched` + `overpaid` alert + Payroll | Admin `FinancePage` (3 tab + `Unmatched` đối soát + `ReceiptModal`), `PayrollPage`; **Teacher** xem phiếu lương cá nhân (`TeacherSchedulePayrollPage`) | Chưa có UI (`TuitionFragment`, `VietQrBottomSheet`, `PayrollFragment`) |
| **ĐÃ LÀM (BE+Web)** | **Điểm danh QR/PIN & Xin nghỉ / Học bù** | Đủ phiên QR xoay 30s + PIN 6 số, live polling, sửa tay, ma trận >20% vắng, gợi ý bù & duyệt nghỉ | Admin xem ma trận & đơn nghỉ; **Teacher** có **Projector Mode QR/PIN (poll 3s)**, sửa tay, duyệt/từ chối đơn xin nghỉ | Chưa có UI (HV quét QR/PIN, GV chiếu QR live, Xin nghỉ/Duyệt) |
| **ĐÃ LÀM (BE+Web)** | **Quiz v2 (3 dạng THPT), Import (`.xlsx`/`.tex`/`.docx`) & Kho Quiz** | `V9__quiz_v2.sql`, 3 dạng (`MCQ`, `TRUE_FALSE`, `SHORT_ANSWER`), `QuizScoring`, `/image` + `/images` ZIP tuần tự, `QuizExcelParser` (14 cột), `QuizLatexParser` (`.tex`), `QuizWordParser` (`.docx`), `QuizBankController` + `QuizShare` | **Teacher Portal:** `QuizBuilderPage` (2 cột + Live KaTeX `Máy tính\|360px` + upload `/image`), `QuizImportWizard` (`.xlsx/.tex/.docx` + `warnings` + `/images`), `TeacherQuizBankPage` (clone-on-assign), `QuizResultsDialog`; **Admin:** `QuizResultsModal` 3 dạng & tab `Kho Quiz` share/revoke | **Chưa làm (Android team tiếp nhận):** **HV:** `QuizLobby`, `QuizPlayer` (KaTeX offline + 3 dạng + 4 ô Phần III), `QuizReview`. **GV:** `CreateEditQuizFragment` (tạo/sửa 3 dạng + `/image`), Import `.xlsx`/`.tex`/`.docx` + `/images` qua `OpenDocument`, Preview KaTeX, `QuizBankFragment` (clone), `QuizResultsFragment` |
| **MỞ RỘNG SAU** | **Upload đề PDF AI & Crop hình** | `[Tạm chưa làm]` PDF AI Parser (Gemini 2.5 Flash) + `PDFBox` crop ảnh | `[Tạm chưa làm]` Upload `.pdf` + khoanh vùng crop hình vẽ trên Preview | `(Tùy chọn)` `BigPictureStyle` trên push FCM khi có ảnh |

---

## Phần 1 — Kết quả Đối chiếu Toàn diện Repo CeLeHub (Audit)

> Quy tắc đối chiếu: Mọi dòng dưới đây bám sát 100% mã nguồn trong `backend/`, `web-admin/`, `android/celehub/` (cập nhật 01/12/2026). Mục nào không tồn tại trong code ghi rõ **`KHÔNG THẤY`**.

### 1.1 Tổng quan số lượng
- **Backend:** 22 Controller classes, **117 endpoint mappings** (tổng 115 handler methods; `AttendanceController.stats` map 2 path và `LeaveController.list` map 2 path; `AdminNotificationController.broadcast` có 2 overloaded consumes JSON/Multipart trên cùng path).
- **Android `ApiService.java`:** **36 hàm** (36/36 đều có chỗ gọi trong `Activity`/`Fragment`/`Service`).
- **Web Admin `client.js`:** **44 hàm** (43/44 được gọi trong `pages/` và `components/`; riêng `authApi.getMe` tại `client.js:40` có khai báo nhưng `KHÔNG THẤY` caller).

### 1.2 Bảng đối chiếu Backend vs Android vs Web (117 Endpoints)

| Tính năng | Endpoint BE | Android đã gọi? | Web đã gọi? | Màn hình / Fragment / Page dùng | Bằng chứng (đường dẫn:dòng) |
|---|---|---|---|---|---|
| Giao bài tập mới | `POST /api/courses/{courseId}/assignments` | Có | KHÔNG THẤY | AND: `CreateAssignmentFragment` | BE: `AssignmentController.java:47` \| AND: `ApiService.java:109`; `CreateAssignmentFragment.java:230` |
| Sửa bài tập | `PUT /api/assignments/{id}` | Có | KHÔNG THẤY | AND: `EditAssignmentFragment` | BE: `AssignmentController.java:62` \| AND: `ApiService.java:137`; `EditAssignmentFragment.java:309` |
| Thay tệp đề bài | `POST /api/assignments/{id}/attachment` | Có | KHÔNG THẤY | AND: `EditAssignmentFragment` | BE: `AssignmentController.java:69` \| AND: `ApiService.java:149`; `EditAssignmentFragment.java:340` |
| Xóa tệp đề bài | `DELETE /api/assignments/{id}/attachment` | Có | KHÔNG THẤY | AND: `EditAssignmentFragment` | BE: `AssignmentController.java:76` \| AND: `ApiService.java:154`; `EditAssignmentFragment.java:342` |
| Xóa bài tập | `DELETE /api/assignments/{id}` | Có | KHÔNG THẤY | AND: `TeacherAssignmentDetailFragment` | BE: `AssignmentController.java:82` \| AND: `ApiService.java:141`; `TeacherAssignmentDetailFragment.java:307` |
| DS bài tập của lớp | `GET /api/courses/{courseId}/assignments` | Có | Có | AND: `TeacherAssignmentsFragment` \| WEB: `AssignmentsPage`, `CourseDetailPage` | BE: `AssignmentController.java:91` \| AND: `ApiService.java:104`; `TeacherAssignmentsFragment.java:169` \| WEB: `client.js:78`; `AssignmentsPage.jsx:32`; `CourseDetailPage.jsx:79` |
| Bài tập của tôi (HV) | `GET /api/assignments/mine` | Có | KHÔNG THẤY | AND: `AssignmentsFragment` | BE: `AssignmentController.java:99` \| AND: `ApiService.java:92`; `AssignmentsFragment.java:91` |
| Chi tiết 1 bài tập | `GET /api/assignments/{id}` | Có | KHÔNG THẤY | AND: `AssignmentDetailFragment`, `AssignmentSubmitFragment`, `EditAssignmentFragment` | BE: `AssignmentController.java:108` \| AND: `ApiService.java:95`; `AssignmentDetailFragment.java:56`; `AssignmentSubmitFragment.java:171`; `EditAssignmentFragment.java:97` |
| Nộp bài tập (HV) | `POST /api/assignments/{id}/submit` | Có | KHÔNG THẤY | AND: `AssignmentSubmitFragment` | BE: `AssignmentController.java:117` \| AND: `ApiService.java:100`; `AssignmentSubmitFragment.java:326` |
| Xóa bài đã nộp (HV) | `DELETE /api/assignments/{id}/submission` | Có | KHÔNG THẤY | AND: `AssignmentSubmitFragment` | BE: `AssignmentController.java:125` \| AND: `ApiService.java:134`; `AssignmentSubmitFragment.java:371` |
| DS đã nộp / chưa nộp | `GET /api/assignments/{id}/submissions` | Có | Có | AND: `TeacherAssignmentDetailFragment`, `TeacherAssignmentsFragment` \| WEB: `SubmissionsModal` | BE: `AssignmentController.java:134` \| AND: `ApiService.java:116`; `TeacherAssignmentDetailFragment.java:88`; `TeacherAssignmentsFragment.java:218` \| WEB: `client.js:82`; `SubmissionsModal.jsx:21` |
| Chi tiết 1 bài nộp | `GET /api/submissions/{id}` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `AssignmentController.java:140` |
| Chấm điểm bài nộp | `PATCH /api/submissions/{id}/grade` | Có | KHÔNG THẤY | AND: `GradeSubmissionFragment` | BE: `AssignmentController.java:146` \| AND: `ApiService.java:120`; `GradeSubmissionFragment.java:167` |
| Nhắc HV chưa nộp | `POST /api/assignments/{id}/remind-all` | Có | KHÔNG THẤY | AND: `TeacherAssignmentDetailFragment` | BE: `AssignmentController.java:153` \| AND: `ApiService.java:145`; `TeacherAssignmentDetailFragment.java:259` |
| Tạo phiên điểm danh (GV) | `POST /api/attendance/sessions` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `AttendanceController.java:36` |
| Điểm danh realtime | `GET /api/attendance/sessions/{id}/live` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `AttendanceController.java:43` |
| Đóng phiên điểm danh | `POST /api/attendance/sessions/{id}/close` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `AttendanceController.java:49` |
| Sửa trạng thái điểm danh | `PATCH /api/attendance/records` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `AttendanceController.java:56` |
| DS phiên điểm danh | `GET /api/attendance/sessions` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `AttendanceController.java:63` |
| Ma trận chuyên cần (GV) | `GET /api/attendance/stats` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `AttendanceController.java:70` |
| Ma trận chuyên cần (Admin) | `GET /api/admin/attendance` | KHÔNG THẤY | Có | WEB: `AttendancePage` | BE: `AttendanceController.java:70` \| WEB: `client.js:101`; `AttendancePage.jsx:32` |
| HV check-in QR / PIN | `POST /api/attendance/check-in` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `AttendanceController.java:79` |
| Lịch sử điểm danh HV | `GET /api/attendance/mine` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `AttendanceController.java:85` |
| Đăng nhập | `POST /api/auth/login` | Có | Có | AND: `LoginActivity` \| WEB: `AuthContext` (`LoginPage`) | BE: `AuthController.java:33` \| AND: `ApiService.java:48`; `LoginActivity.java:83` \| WEB: `client.js:39`; `AuthContext.jsx:21` |
| Ép đổi MK lần đầu | `POST /api/auth/force-change-password` | Có | KHÔNG THẤY | AND: `ResetPasswordActivity` | BE: `AuthController.java:38` \| AND: `ApiService.java:51`; `ResetPasswordActivity.java:140` |
| Đổi MK chủ động | `POST /api/auth/change-password` | Có | KHÔNG THẤY | AND: `ChangePasswordFragment` | BE: `AuthController.java:45` \| AND: `ApiService.java:54`; `ChangePasswordFragment.java:187` |
| Đăng xuất | `POST /api/auth/logout` | Có | KHÔNG THẤY | AND: `ProfileFragment` | BE: `AuthController.java:53` \| AND: `ApiService.java:65`; `ProfileFragment.java:203` |
| Quên MK - Gửi OTP | `POST /api/auth/forgot-password/request` | Có | KHÔNG THẤY | AND: `ForgotPasswordActivity` | BE: `AuthController.java:60` \| AND: `ApiService.java:68`; `ForgotPasswordActivity.java:59` |
| Quên MK - Verify OTP | `POST /api/auth/forgot-password/verify` | Có | KHÔNG THẤY | AND: `OtpActivity` | BE: `AuthController.java:66` \| AND: `ApiService.java:71`; `OtpActivity.java:88` |
| Quên MK - Đặt lại MK | `POST /api/auth/forgot-password/reset` | Có | KHÔNG THẤY | AND: `ResetPasswordActivity` | BE: `AuthController.java:72` \| AND: `ApiService.java:74`; `ResetPasswordActivity.java:107` |
| DS lớp (Admin) | `GET /api/admin/courses` | KHÔNG THẤY | Có | WEB: `CoursesPage`, `DashboardPage`, `AssignmentsPage`, `AttendancePage`, `BroadcastPage`, `FinancePage` | BE: `AdminCourseController.java:49` \| WEB: `client.js:57`; `CoursesPage.jsx:36`; `DashboardPage.jsx:55`; `AssignmentsPage.jsx:22`; `AttendancePage.jsx:26`; `BroadcastPage.jsx:27`; `FinancePage.jsx:66` |
| Tạo lớp mới (Admin) | `POST /api/admin/courses` | KHÔNG THẤY | Có | WEB: `CourseFormModal` | BE: `AdminCourseController.java:56` \| WEB: `client.js:59`; `CourseFormModal.jsx:50` |
| Chi tiết lớp (Admin) | `GET /api/admin/courses/{id}` | KHÔNG THẤY | Có | WEB: `CourseDetailPage` | BE: `AdminCourseController.java:61` \| WEB: `client.js:58`; `CourseDetailPage.jsx:66` |
| Cập nhật lớp (Admin) | `PUT /api/admin/courses/{id}` | KHÔNG THẤY | Có | WEB: `CourseFormModal` | BE: `AdminCourseController.java:66` \| WEB: `client.js:60`; `CourseFormModal.jsx:48` |
| DS buổi học của lớp (Admin) | `GET /api/admin/courses/{id}/lessons` | KHÔNG THẤY | Có | WEB: `CourseDetailPage` | BE: `AdminCourseController.java:72` \| WEB: `client.js:62`; `CourseDetailPage.jsx:77` |
| Thêm buổi học (Admin) | `POST /api/admin/courses/{id}/lessons` | KHÔNG THẤY | Có | WEB: `LessonFormModal` | BE: `AdminCourseController.java:77` \| WEB: `client.js:63`; `LessonFormModal.jsx:45` |
| Sinh lịch lặp (Admin) | `POST /api/admin/courses/{id}/lessons/generate` | KHÔNG THẤY | Có | WEB: `GenerateLessonsModal` | BE: `AdminCourseController.java:82` \| WEB: `client.js:64`; `GenerateLessonsModal.jsx:38` |
| Thời khóa biểu trung tâm | `GET /api/admin/lessons` | KHÔNG THẤY | Có | WEB: `TimetablePage` | BE: `AdminCourseController.java:89` \| WEB: `client.js:67`; `TimetablePage.jsx:47` |
| Sửa buổi học (Admin) | `PUT /api/admin/lessons/{lessonId}` | KHÔNG THẤY | Có | WEB: `LessonFormModal` | BE: `AdminCourseController.java:96` \| WEB: `client.js:65`; `LessonFormModal.jsx:43` |
| Hủy buổi học (Admin) | `DELETE /api/admin/lessons/{lessonId}` | KHÔNG THẤY | Có | WEB: `CourseDetailPage` | BE: `AdminCourseController.java:102` \| WEB: `client.js:66`; `CourseDetailPage.jsx:97` |
| DS HV trong lớp (Admin) | `GET /api/admin/courses/{id}/enrollments` | KHÔNG THẤY | Có | WEB: `CourseDetailPage` | BE: `AdminCourseController.java:109` \| WEB: `client.js:73`; `CourseDetailPage.jsx:78` |
| Xếp HV vào lớp (Admin) | `POST /api/admin/courses/{id}/enrollments` | KHÔNG THẤY | Có | WEB: `EnrollStudentsModal` | BE: `AdminCourseController.java:114` \| WEB: `client.js:74`; `EnrollStudentsModal.jsx:44` |
| Rút HV khỏi lớp (Admin) | `DELETE /api/admin/courses/{id}/enrollments/{studentId}` | KHÔNG THẤY | Có | WEB: `CourseDetailPage` | BE: `AdminCourseController.java:119` \| WEB: `client.js:75`; `CourseDetailPage.jsx:111` |
| Lớp học của tôi (HV/GV) | `GET /api/courses/mine` | Có | KHÔNG THẤY | AND: `CoursesFragment`, `AssignmentsFragment`, `TeacherAssignmentsFragment` | BE: `CourseController.java:34` \| AND: `ApiService.java:80`; `CoursesFragment.java:114`; `AssignmentsFragment.java:127`; `TeacherAssignmentsFragment.java:114` |
| Chi tiết lớp học | `GET /api/courses/{id}` | Có | KHÔNG THẤY | AND: `CourseDetailFragment` | BE: `CourseController.java:40` \| AND: `ApiService.java:82`; `CourseDetailFragment.java:101` |
| Lịch trình buổi học lớp | `GET /api/courses/{id}/lessons` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `CourseController.java:46` |
| DS học viên lớp (GV) | `GET /api/courses/{id}/students` | Có | KHÔNG THẤY | AND: `CourseDetailFragment` | BE: `CourseController.java:52` \| AND: `ApiService.java:89`; `CourseDetailFragment.java:135` |
| Lịch học / dạy cá nhân | `GET /api/lessons` | Có | KHÔNG THẤY | AND: `ScheduleFragment` | BE: `LessonController.java:36` \| AND: `ApiService.java:166`; `ScheduleFragment.java:153` |
| DS tài liệu lớp | `GET /api/courses/{courseId}/materials` | Có | Có | AND: `CourseDetailFragment` \| WEB: `CourseDetailPage` | BE: `MaterialController.java:29` \| AND: `ApiService.java:85`; `CourseDetailFragment.java:118` \| WEB: `client.js:69`; `CourseDetailPage.jsx:80` |
| Đăng tài liệu lớp | `POST /api/courses/{courseId}/materials` | Có | Có | AND: `CreateMaterialFragment` \| WEB: `MaterialFormModal` | BE: `MaterialController.java:36` \| AND: `ApiService.java:125`; `CreateMaterialFragment.java:140` \| WEB: `client.js:70`; `MaterialFormModal.jsx:29` |
| Xóa tài liệu lớp | `DELETE /api/materials/{id}` | Có | Có | AND: `CourseDetailFragment` \| WEB: `CourseDetailPage` | BE: `MaterialController.java:45` \| AND: `ApiService.java:131`; `CourseDetailFragment.java:246` \| WEB: `client.js:71`; `CourseDetailPage.jsx:124` |
| Bảng điểm tổng hợp HV | `GET /api/me/grades` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `GradesController.java:26` |
| Trang chủ Học viên | `GET /api/home/student` | Có | KHÔNG THẤY | AND: `HomeFragment` | BE: `HomeController.java:24` \| AND: `ApiService.java:60`; `HomeFragment.java:106` |
| Trang chủ Giảng viên | `GET /api/home/teacher` | Có | KHÔNG THẤY | AND: `HomeFragment`, `CoursesFragment` | BE: `HomeController.java:30` \| AND: `ApiService.java:63`; `HomeFragment.java:89`; `CoursesFragment.java:149` |
| Gợi ý buổi học bù | `GET /api/leave-requests/suggestions` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `LeaveController.java:32` |
| Gửi đơn xin nghỉ | `POST /api/leave-requests` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `LeaveController.java:38` |
| Đơn nghỉ của tôi (HV) | `GET /api/leave-requests/mine` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `LeaveController.java:44` |
| DS đơn nghỉ (GV) | `GET /api/teacher/leave-requests` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `LeaveController.java:51` |
| DS đơn nghỉ (Admin) | `GET /api/admin/leave-requests` | KHÔNG THẤY | Có | WEB: `LeavePage`, `DashboardPage` | BE: `LeaveController.java:51` \| WEB: `client.js:105`; `LeavePage.jsx:22`; `DashboardPage.jsx:57` |
| Duyệt đơn xin nghỉ | `PATCH /api/leave-requests/{id}/approve` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `LeaveController.java:58` |
| Từ chối đơn xin nghỉ | `PATCH /api/leave-requests/{id}/reject` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `LeaveController.java:64` |
| Broadcast thông báo (JSON/ảnh) | `POST /api/admin/notifications/broadcast` | KHÔNG THẤY | Có | WEB: `BroadcastPage` | BE: `AdminNotificationController.java:37,44` \| WEB: `client.js:93-96`; `BroadcastPage.jsx:58` |
| Đăng ký FCM token | `POST /api/devices` | Có | KHÔNG THẤY | AND: `CeLeHubMessagingService`, `MainActivity` | BE: `DeviceController.java:32` \| AND: `ApiService.java:169`; `CeLeHubMessagingService.java:114` |
| Hủy FCM token | `DELETE /api/devices` | Có | KHÔNG THẤY | AND: `ProfileFragment` (`logout`) | BE: `DeviceController.java:46` \| AND: `ApiService.java:173`; `CeLeHubMessagingService.java:136` |
| DS thông báo của tôi | `GET /api/notifications` | Có | KHÔNG THẤY | AND: `NotificationFragment` | BE: `NotificationController.java:29` \| AND: `ApiService.java:157`; `NotificationFragment.java:72` |
| Số thông báo chưa đọc | `GET /api/notifications/unread-count` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `NotificationController.java:38` |
| Đánh dấu 1 TB đã đọc | `PATCH /api/notifications/{id}/read` | Có | KHÔNG THẤY | AND: `NotificationFragment` | BE: `NotificationController.java:43` \| AND: `ApiService.java:160`; `NotificationFragment.java:172` |
| Đọc tất cả thông báo | `PATCH /api/notifications/read-all` | Có | KHÔNG THẤY | AND: `NotificationFragment` | BE: `NotificationController.java:49` \| AND: `ApiService.java:163`; `NotificationFragment.java:199` |
| Xóa thông báo | `DELETE /api/notifications/{id}` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `NotificationController.java:56` |
| DS đơn giá lương (Admin) | `GET /api/admin/payroll/rates` | KHÔNG THẤY | Có | WEB: `PayrollPage` | BE: `PayrollController.java:40` \| WEB: `client.js:122`; `PayrollPage.jsx:25` |
| Đặt đơn giá lương GV | `PUT /api/admin/teachers/{id}/rate` | KHÔNG THẤY | Có | WEB: `PayrollPage` | BE: `PayrollController.java:45` \| WEB: `client.js:123`; `PayrollPage.jsx:33` |
| Sinh bảng lương tháng | `POST /api/admin/payroll/generate` | KHÔNG THẤY | Có | WEB: `PayrollPage` | BE: `PayrollController.java:51` \| WEB: `client.js:124`; `PayrollPage.jsx:39` |
| Xem kỳ lương tháng (Admin) | `GET /api/admin/payroll` | KHÔNG THẤY | Có | WEB: `PayrollPage` | BE: `PayrollController.java:57` \| WEB: `client.js:125`; `PayrollPage.jsx:25` |
| Chi tiết ca dạy lương (Admin) | `GET /api/admin/payroll/items` | KHÔNG THẤY | Có | WEB: `PayrollPage` | BE: `PayrollController.java:62` \| WEB: `client.js:126`; `PayrollPage.jsx:49` |
| Duyệt bảng lương tháng | `PATCH /api/admin/payroll/{periodId}/approve` | KHÔNG THẤY | Có | WEB: `PayrollPage` | BE: `PayrollController.java:68` \| WEB: `client.js:127`; `PayrollPage.jsx:45` |
| Bảng lương của tôi (GV) | `GET /api/payroll` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `PayrollController.java:75` |
| Tải Excel mẫu Quiz | `GET /api/quizzes/template` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `QuizController.java:41` |
| Tạo Quiz thủ công | `POST /api/courses/{courseId}/quizzes` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `QuizController.java:51` |
| Import Quiz từ Excel | `POST /api/courses/{courseId}/quizzes/import` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `QuizController.java:59` |
| DS Quiz theo lớp | `GET /api/courses/{courseId}/quizzes` | KHÔNG THẤY | Có | WEB: `AssignmentsPage` | BE: `QuizController.java:73` \| WEB: `client.js:86`; `AssignmentsPage.jsx:32` |
| Xem trước Quiz | `GET /api/quizzes/{id}/preview` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `QuizController.java:80` |
| Sửa thông tin Quiz | `PUT /api/quizzes/{id}` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `QuizController.java:86` |
| Thay câu hỏi Quiz | `PUT /api/quizzes/{id}/questions` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `QuizController.java:93` |
| Xuất bản Quiz | `POST /api/quizzes/{id}/publish` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `QuizController.java:100` |
| Xóa Quiz | `DELETE /api/quizzes/{id}` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `QuizController.java:106` |
| Kết quả & Thống kê Quiz | `GET /api/quizzes/{id}/results` | KHÔNG THẤY | Có | WEB: `QuizResultsModal` | BE: `QuizController.java:114` \| WEB: `client.js:87`; `QuizResultsModal.jsx:23` |
| Thông tin Quiz Lobby | `GET /api/quizzes/{id}/info` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `QuizController.java:122` |
| Bắt đầu / Tiếp tục Quiz | `POST /api/quizzes/{id}/start` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `QuizController.java:128` |
| Tự lưu đáp án Quiz | `PUT /api/quiz-attempts/{id}/answers` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `QuizController.java:134` |
| Nộp bài Quiz | `POST /api/quiz-attempts/{id}/submit` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `QuizController.java:142` |
| Xem lại bài Quiz | `GET /api/quiz-attempts/{id}/review` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `QuizController.java:148` |
| DS gộp bài tập + quiz (GV) | `GET /api/teacher/tasks` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `TeacherTaskController.java:25` |
| Tổng quan tài chính | `GET /api/admin/finance/overview` | KHÔNG THẤY | Có | WEB: `FinancePage`, `DashboardPage` | BE: `AdminFinanceController.java:40` \| WEB: `client.js:110`; `FinancePage.jsx:57`; `DashboardPage.jsx:56` |
| Chi tiết học phí theo lớp | `GET /api/admin/finance/courses/{courseId}` | KHÔNG THẤY | Có | WEB: `FinancePage` | BE: `AdminFinanceController.java:46` \| WEB: `client.js:111`; `FinancePage.jsx:76` |
| DS bill học phí (Admin) | `GET /api/admin/tuition/bills` | KHÔNG THẤY | Có | WEB: `FinancePage` | BE: `AdminFinanceController.java:52` \| WEB: `client.js:112`; `FinancePage.jsx:62` |
| Tạo bill học phí (Admin) | `POST /api/admin/tuition/bills` | KHÔNG THẤY | Có | WEB: `CreateBillsModal` | BE: `AdminFinanceController.java:59` \| WEB: `client.js:113`; `CreateBillsModal.jsx:32` |
| Xác nhận thu tiền mặt | `POST /api/admin/tuition/bills/{id}/confirm-cash` | KHÔNG THẤY | Có | WEB: `FinancePage` | BE: `AdminFinanceController.java:65` \| WEB: `client.js:114`; `FinancePage.jsx:226` |
| Xóa bill chưa đóng | `DELETE /api/admin/tuition/bills/{id}` | KHÔNG THẤY | Có | WEB: `FinancePage` | BE: `AdminFinanceController.java:70` \| WEB: `client.js:115`; `FinancePage.jsx:229` |
| Giả lập CK ngân hàng | `POST /api/admin/tuition/simulate-payment` | KHÔNG THẤY | Có | WEB: `FinancePage` | BE: `AdminFinanceController.java:77` \| WEB: `client.js:116`; `FinancePage.jsx:234` |
| Gửi nhắc học phí tháng | `POST /api/admin/tuition/send-monthly-reminder` | KHÔNG THẤY | Có | WEB: `FinancePage` | BE: `AdminFinanceController.java:83` \| WEB: `client.js:117`; `FinancePage.jsx:232` |
| Webhook SePay/Casso | `POST /api/webhooks/bank` | KHÔNG THẤY | KHÔNG THẤY | Server-to-server | BE: `BankWebhookController.java:34` |
| DS học phí của tôi (HV) | `GET /api/tuition/bills` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `TuitionController.java:26` |
| Lấy mã VietQR thanh toán | `GET /api/tuition/bills/{id}/vietqr` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `TuitionController.java:32` |
| Xem biên lai thanh toán | `GET /api/tuition/receipts/{paymentId}` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `TuitionController.java:38` |
| DS người dùng (Admin) | `GET /api/admin/users` | KHÔNG THẤY | Có | WEB: `UserListPage`, `CoursesPage`, `CourseDetailPage`, `DashboardPage` | BE: `AdminUserController.java:33` \| WEB: `client.js:45`; `UserListPage.jsx:79`; `CoursesPage.jsx:29`; `CourseDetailPage.jsx:61`; `DashboardPage.jsx:54` |
| Tạo user (Admin) | `POST /api/admin/users` | KHÔNG THẤY | Có | WEB: `CreateUserModal` | BE: `AdminUserController.java:41` \| WEB: `client.js:46`; `CreateUserModal.jsx:22` |
| Khóa / Mở khóa user | `PATCH /api/admin/users/{id}/status` | KHÔNG THẤY | Có | WEB: `UserListPage` | BE: `AdminUserController.java:46` \| WEB: `client.js:47`; `UserListPage.jsx:89` |
| Cấp lại MK tạm (Admin) | `POST /api/admin/users/{id}/reset-password` | KHÔNG THẤY | Có | WEB: `ResetPasswordModal` | BE: `AdminUserController.java:53` \| WEB: `client.js:48`; `ResetPasswordModal.jsx:17` |
| Xóa user chưa có dữ liệu | `DELETE /api/admin/users/{id}` | KHÔNG THẤY | Có | WEB: `UserListPage` | BE: `AdminUserController.java:60` \| WEB: `client.js:49`; `UserListPage.jsx:97` |
| Thống kê user (Admin) | `GET /api/admin/users/stats` | KHÔNG THẤY | Có | WEB: `DashboardPage` | BE: `AdminUserController.java:66` \| WEB: `client.js:50`; `DashboardPage.jsx:53` |
| Tải mẫu import user | `GET /api/admin/users/import/template` | KHÔNG THẤY | Có | WEB: `ImportUsersModal` | BE: `AdminUserImportController.java:25` \| WEB: `client.js:52`; `ImportUsersModal.jsx:20` |
| Import user từ Excel | `POST /api/admin/users/import` | KHÔNG THẤY | Có | WEB: `ImportUsersModal` | BE: `AdminUserImportController.java:34` \| WEB: `client.js:51`; `ImportUsersModal.jsx:30` |
| Thông tin cá nhân tôi | `GET /api/users/me` | Có | Khai báo chưa gọi | AND: `ProfileFragment` | BE: `UserController.java:35` \| AND: `ApiService.java:57`; `ProfileFragment.java:84` \| WEB: `client.js:40` |
| Hồ sơ + số liệu | `GET /api/users/me/profile` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `UserController.java:40` |
| Cập nhật hồ sơ | `PATCH /api/users/me` | Có | KHÔNG THẤY | AND: `EditProfileFragment` | BE: `UserController.java:45` \| AND: `ApiService.java:77`; `EditProfileFragment.java:112` |
| Upload avatar | `POST /api/users/me/avatar` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `UserController.java:52` |
| Xóa avatar | `DELETE /api/users/me/avatar` | KHÔNG THẤY | KHÔNG THẤY | KHÔNG THẤY | BE: `UserController.java:58` |

*(Xem chi tiết từng dòng và bằng chứng file:line trong Sheet `2_DoiChieu_API` của file Excel).*

### 1.3 Ba danh sách kiểm toán tách riêng

#### A. Endpoint BE chưa client nào gọi (42 endpoints)
1. **Assignment:** `GET /api/submissions/{id}` (`AssignmentController.java:140`)
2. **Attendance (8):** `POST /api/attendance/sessions` (`L36`), `GET /api/attendance/sessions/{id}/live` (`L43`), `POST /api/attendance/sessions/{id}/close` (`L49`), `PATCH /api/attendance/records` (`L56`), `GET /api/attendance/sessions` (`L63`), `GET /api/attendance/stats` (`L70`), `POST /api/attendance/check-in` (`L79`), `GET /api/attendance/mine` (`L85`)
3. **Course / Grades:** `GET /api/courses/{id}/lessons` (`CourseController.java:46`), `GET /api/me/grades` (`GradesController.java:26`)
4. **Leave (6):** `GET /api/leave-requests/suggestions` (`L32`), `POST /api/leave-requests` (`L38`), `GET /api/leave-requests/mine` (`L44`), `GET /api/teacher/leave-requests` (`L51`), `PATCH /api/leave-requests/{id}/approve` (`L58`), `PATCH /api/leave-requests/{id}/reject` (`L64`)
5. **Notification (2):** `GET /api/notifications/unread-count` (`NotificationController.java:38`), `DELETE /api/notifications/{id}` (`NotificationController.java:56`) *(2 API `/api/devices` đã được Android nối xong)*
6. **Payroll (GV):** `GET /api/payroll` (`PayrollController.java:75`)
7. **Quiz (13):** `GET /api/quizzes/template` (`L41`), `POST /api/courses/{courseId}/quizzes` (`L51`), `POST /api/courses/{courseId}/quizzes/import` (`L59`), `GET /api/quizzes/{id}/preview` (`L80`), `PUT /api/quizzes/{id}` (`L86`), `PUT /api/quizzes/{id}/questions` (`L93`), `POST /api/quizzes/{id}/publish` (`L100`), `DELETE /api/quizzes/{id}` (`L106`), `GET /api/quizzes/{id}/info` (`L122`), `POST /api/quizzes/{id}/start` (`L128`), `PUT /api/quiz-attempts/{id}/answers` (`L134`), `POST /api/quiz-attempts/{id}/submit` (`L142`), `GET /api/quiz-attempts/{id}/review` (`L148`)
8. **Teacher Task:** `GET /api/teacher/tasks` (`TeacherTaskController.java:25`)
9. **Tuition (HV) & Webhook (4):** `POST /api/webhooks/bank` (`BankWebhookController.java:34` — webhook server-to-server), `GET /api/tuition/bills` (`L26`), `GET /api/tuition/bills/{id}/vietqr` (`L32`), `GET /api/tuition/receipts/{paymentId}` (`L38`)
10. **User Profile / Avatar (3):** `GET /api/users/me/profile` (`L40`), `POST /api/users/me/avatar` (`L52`), `DELETE /api/users/me/avatar` (`L58`)

#### B. Tile / Nút Android chỉ hiện Toast hoặc `PlaceholderFragment`
- `HomeFragment.java:238` — bấm vào item `QUIZ` trong danh sách sắp đến hạn → Toast `"Quiz sẽ có ở phiên bản sau"`.
- `HomeFragment.java:302-305, 307` — 5 phím tắt lưới Home: `tileAttendance` (`"Điểm danh"`), `tileTuition` (`"Lương"`/`"Học phí"`), `tileQuiz` (`"Quiz"`), `tileGrades` (`"Hồ sơ & Bảng điểm"`), `tileDocs` (`"Tài liệu"`).
- `CoursesFragment.java:70`, `AssignmentsFragment.java:60`, `TeacherAssignmentsFragment.java:76` — nút chuông thông báo trên header chỉ hiện Toast `"Thông báo"` (chưa mở `NotificationFragment`).
- `EditProfileFragment.java:89` — `tvChangeAvatar` chỉ hiện Toast `"Đổi ảnh đại diện"`.
- `ProfileFragment.java:122` — `"Hồ sơ & Bảng điểm"` mở `PlaceholderFragment.newInstance("Hồ sơ & Bảng điểm")`.
- `ProfileFragment.java:126-142` — Switch `"Giao diện tối"` và `"Xác thực sinh trắc học"` chưa gắn listener logic; các dòng `"Ngôn ngữ"`, `"Thông báo"`, `"Hotline"`, `"Zalo"`, `"FAQ"`, `"Điều khoản & Chính sách"` chỉ hiện Toast.

#### C. Model Android thiếu field so với DTO Backend (+ thiếu ở `ApiService`, `AuthInterceptor` & Điều hướng)
1. `AssignmentItem.java` vs `AssignmentDto.java`: thiếu 6 field `graded` (`boolean`), `quizStatus` (`String`), `quizScore` (`Double`), `exitCount` (`Integer`), `durationMinutes` (`Integer`), `attemptId` (`Long`); dư field `teacherName` (`AssignmentItem.java:50`) không có trong `AssignmentDto`.
2. `HomeStudentResponse.java` vs `HomeStudentResponse.java` (BE): thiếu `attendance` (`AttendanceStatsService.Summary`: `attended`, `held`, `rate`).
3. `HomeTeacherResponse.java` vs `HomeTeacherResponse.java` (BE): thiếu 4 field `todayLessons`, `pendingLeaveCount`, `lessonsThisMonth`, `recentSubmissions`.
4. `NotificationItem.java` vs `NotificationDto.java`: **ĐÃ ĐỒNG BỘ ĐỦ** 5 field `type`, `courseId`, `imageUrl`, `refType`, `refId`.
5. `ApiService.java` thiếu tham số/hàm: `createAssignment` (`L109`) thiếu `@Part("maxScore")` và `@Part("graded")`; `getNotifications` (`L157`) thiếu `@Query("unreadOnly")` và `@Query("type")`, chưa có `getUnreadCounts()` & `deleteNotification()`; `getMyAssignments` (`L92`) thiếu `@Query("courseId")`, `@Query("status")`, `@Query("type")`.
6. `AuthInterceptor.java:49` mới xử lý HTTP `401`, chưa xử lý `403` có `message` chứa `"đổi mật khẩu"` để ép mở `ResetPasswordActivity(MODE_FIRST_LOGIN)`.
7. **Quyết định điều hướng 4 tab (`bottom_nav_menu.xml`):** Giữ **4 tab đáy** (`Trang chủ`, `Khóa học`, `Bài tập`, `Cá nhân`), mở Thông báo từ biểu tượng chuông ở Home (và các tab khác). Cần sửa thêm `MainActivity.java:70-79` để `popBackStack` khi chuyển tab tránh kẹt fragment con bên dưới, và thống nhất giữ hoặc bỏ khối `"Thông báo mới"` ở cuối `HomeFragment`.

### 1.4 Kết quả kiểm tra FCM
- **Backend (ĐÃ SẴN SÀNG):** `pom.xml:44-47` có `firebase-admin:9.4.1`; có `FirebaseConfig.java`, `PushService.java` (gửi multicast qua Android channel `"celehub_default"`), `DeviceController.java` (`POST /api/devices`, `DELETE /api/devices`).
- **Android (ĐÃ NỐI CƠ BẢN — CẬP NHẬT 01/12/2026):**
  - `app/build.gradle.kts:48-49` đã có `firebase-messaging` và `glide:4.16.0`.
  - `AndroidManifest.xml` đã khai báo `POST_NOTIFICATIONS`, `<service CeLeHubMessagingService>`, `default_notification_channel_id = "celehub_default"`.
  - `CeLeHubMessagingService.java` đã xử lý `onNewToken`, `onMessageReceived`, `registerCurrentToken`, `unregisterCurrentToken`.
  - `MainActivity.java:85,89-90,112-141` đã xin quyền `POST_NOTIFICATIONS`, đăng ký token, và xử lý `handlePushIntent` (mở thẳng `ASSIGNMENT` đúng role, loại khác mở `NotificationFragment`).
  - `ProfileFragment.java:204` đã gọi `unregisterCurrentToken` trước khi `logout`.
  - **Phần cần nâng cấp tiếp:** Mở rộng `NotificationRouter` để bấm push mở được tất cả `refType` (`QUIZ`, `MATERIAL`, `LESSON`, `LEAVE`, `TUITION`, `PAYROLL`) kèm xử lý `404`, và (tùy chọn) hỗ trợ ảnh `BigPictureStyle` khi push có `imageUrl`.

### 1.5 Top 5 việc Android cần làm tiếp (Xếp hạng theo tác động & phụ thuộc)
1. **Hoàn thiện Thông báo 2 tab qua chuông + Đồng bộ hợp đồng (`NotificationFragment` 2 tab `Chung|Lớp học`, `NotificationRouter`, nối chuông mọi màn, `unread-count`, `Model/ApiService`, `AuthInterceptor 403`, fix `popBackStack` 4 tab):** Nối trơn tru luồng thông báo từ chuông Home & push FCM (đã giữ 4 tab đáy).
2. **Màn hình Điểm danh QR + PIN (Học viên & Giảng viên):** Backend GĐ3 đã hoàn chỉnh 100%, đây là nghiệp vụ cốt lõi hàng ngày của cả 2 role trên app mobile.
3. **Màn hình Học phí & BottomSheet VietQR (Học viên):** Backend GĐ7 + SePay webhook đã sẵn sàng; mang lại giá trị trực tiếp khi demo thanh toán học phí.
4. **Quiz Player (KaTeX WebView + 3 dạng câu hỏi THPT + Review):** Cần làm song song/ngay sau khi Backend & Web Teacher Portal mở Quiz v2.
5. **Upload Avatar (`Glide` + `POST /api/users/me/avatar`) & Xin nghỉ/Học bù + Bảng điểm (`/api/me/grades`):** Xóa bỏ nốt các `PlaceholderFragment` và Toast còn lại.

---

## Phần 2 — Thiết kế Kỹ thuật Quiz v2 & Kho Quiz Dùng chung

> Các phần suy luận hoặc đề xuất mở rộng nghiệp vụ được gắn nhãn **`[GIẢ ĐỊNH]`**.

### A. SQL Migration `V7__quiz_question_types.sql` + `student_answers` + Chấm điểm

#### A.1 Thiết kế mở rộng 3 loại câu hỏi + Trọng số cấu hình + Kho Quiz
- **`[GIẢ ĐỊNH]` Kho Quiz & Tái sử dụng:** Để giải quyết đồng thời 2 nhu cầu của bạn (*Admin cấp quyền bài quiz của GV A cho GV khác* và *GV A tái sử dụng bài quiz cho lớp khác cùng khối*), dùng mô hình **Template / Bank + Clone-on-Assign**:
  - Cho phép `quizzes.course_id` có thể `NULL` nếu là đề mẫu trong kho (`is_template = TRUE`), hoặc gắn với 1 lớp cụ thể (`course_id NOT NULL`).
  - Lưu `created_by` (ai tạo), `grade_level` (khối lớp: VD `"10"`, `"11"`, `"12"`), `subject` (môn học), `is_shared` / bảng `quiz_shares(quiz_id, teacher_id, granted_by, created_at)`.
  - Khi GV A giao lại cho lớp khác cùng khối, hoặc GV B được Admin cấp quyền dùng bài của GV A: hệ thống **Clone sâu** (`quizzes` + `questions` + `question_options`, gán `source_quiz_id = original_id`) sang bản nháp của lớp đích. Cách này đảm bảo **an toàn tuyệt đối** cho điểm số & `quiz_attempts` của lớp cũ, đồng thời GV mới sửa câu hỏi/lịch mở-đóng không ảnh hưởng bản gốc.
- **`[GIẢ ĐỊNH]` Trọng số điểm 3 phần:** Lưu cấu hình JSON trong `quizzes.scoring_config` (mặc định chuẩn THPT 2025: `{"mcqPoints": 0.25, "trueFalsePoints": 1.0, "shortAnswerPoints": 0.5, "tfPartial": [0.1, 0.25, 0.5, 1.0]}`). Khi tạo/nhập tay/import Excel, nếu câu hỏi để trống `points`, hệ thống tự lấy theo `scoring_config`; giáo viên có thể sửa lại trực tiếp từng câu hoặc sửa trọng số 3 phần trên form rất đơn giản; nếu tất cả câu đều không có `points` và tắt chuẩn THPT thì mới fallback chia đều thang 10.

```sql
-- V7__quiz_question_types.sql
-- 1. Mở rộng quizzes cho cấu hình điểm & Kho Quiz dùng chung
ALTER TABLE quizzes
  ALTER COLUMN course_id DROP NOT NULL,
  ADD COLUMN created_by     BIGINT REFERENCES users(id) ON DELETE SET NULL,
  ADD COLUMN grade_level    VARCHAR(30),
  ADD COLUMN subject        VARCHAR(80),
  ADD COLUMN is_template    BOOLEAN NOT NULL DEFAULT FALSE,
  ADD COLUMN source_quiz_id BIGINT REFERENCES quizzes(id) ON DELETE SET NULL,
  ADD COLUMN scoring_config JSONB NOT NULL DEFAULT
    '{"mcqPoints":0.25,"trueFalsePoints":1.0,"shortAnswerPoints":0.5,"tfPartial":[0.1,0.25,0.5,1.0]}'::jsonb;

CREATE TABLE quiz_shares (
  id         BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
  quiz_id    BIGINT NOT NULL REFERENCES quizzes(id) ON DELETE CASCADE,
  teacher_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  granted_by BIGINT REFERENCES users(id) ON DELETE SET NULL,
  created_at TIMESTAMP NOT NULL DEFAULT NOW(),
  UNIQUE (quiz_id, teacher_id)
);

-- 2. Mở rộng questions: loại câu, điểm, ảnh, đáp án ngắn, ảnh tạm chờ upload
ALTER TABLE questions
  ADD COLUMN type              VARCHAR(20) NOT NULL DEFAULT 'MCQ'
                               CHECK (type IN ('MCQ','TRUE_FALSE','SHORT_ANSWER')),
  ADD COLUMN points            NUMERIC(5,2),
  ADD COLUMN image_url         VARCHAR(500),
  ADD COLUMN pending_image     VARCHAR(255),
  ADD COLUMN correct_answer    VARCHAR(200);

-- 3. Mở rộng question_options: cho phép rỗng nội dung nếu đáp án là ảnh; thêm label A..D / a..d
ALTER TABLE question_options
  ALTER COLUMN content DROP NOT NULL,
  ADD COLUMN label         VARCHAR(5),
  ADD COLUMN image_url     VARCHAR(500),
  ADD COLUMN pending_image VARCHAR(255);

-- 4. Mở rộng student_answers cho 3 loại câu hỏi
ALTER TABLE student_answers
  ADD COLUMN answer_text VARCHAR(20),
  ADD COLUMN bool_value  BOOLEAN;

-- Bỏ UNIQUE (attempt_id, question_id) cũ vì TRUE_FALSE có tới 4 dòng/câu
ALTER TABLE student_answers DROP CONSTRAINT IF EXISTS student_answers_attempt_id_question_id_key;
ALTER TABLE student_answers ADD COLUMN option_id BIGINT REFERENCES question_options(id) ON DELETE CASCADE;

-- QUAN TRỌNG (PostgreSQL NULL != NULL): tách 2 partial unique index thay cho UNIQUE(attempt_id, question_id, option_id)
CREATE UNIQUE INDEX uq_sa_question_single
  ON student_answers(attempt_id, question_id)
  WHERE option_id IS NULL;

CREATE UNIQUE INDEX uq_sa_question_option
  ON student_answers(attempt_id, question_id, option_id)
  WHERE option_id IS NOT NULL;
```

> **Lưu ý về `selected_option_id` vs `option_id`:** Với `MCQ`, giữ `selected_option_id` (và `option_id IS NULL` để dùng chung `uq_sa_question_single`) hoặc gộp thống nhất dùng `selected_option_id` cho MCQ, `option_id` (chỉ mục ý a–d) cho `TRUE_FALSE`, và `answer_text` cho `SHORT_ANSWER`.

#### A.2 Thay đổi DTO & Thuật toán chấm điểm
- **`AnswerRequest` mới:**
  ```java
  public record AnswerRequest(
      @NotNull Long questionId,
      Long optionId,            // MCQ: selected optionId; TRUE_FALSE: id của ý a/b/c/d
      Boolean boolValue,        // TRUE_FALSE: true (Đúng) / false (Sai) / null (bỏ chọn)
      String answerText         // SHORT_ANSWER: tối đa 4 ký tự (server trim)
  ) {}
  ```
- **`StudentQuestionDto` & `QuizSessionDto` (cam kết không rò rỉ đáp án):**
  - `PublicOptionDto(Long id, String label, String content, String imageUrl)` — **tuyệt đối không có `correct`**, kể cả ý Đúng/Sai Phần II.
  - `StudentQuestionDto(Long id, int orderIndex, String type, BigDecimal points, String content, String imageUrl, List<PublicOptionDto> options)` — **không có `correctAnswer`**.
  - `QuizSessionDto`: đổi `Map<Long, Long> selected` thành `Map<Long, SavedAnswerDto> answers` (key = `questionId`), trong đó `SavedAnswerDto(Long selectedOptionId, Map<Long, Boolean> tfChoices, String answerText)` để Android khôi phục được đáp án cả 3 dạng khi resume!
- **Thuật toán chấm điểm (`QuizService.grade`):**
  - Gọi `effectivePoints(q, quizConfig)`: nếu `q.getPoints() != null` dùng `q.getPoints()`, ngược lại lấy từ `scoring_config` theo `type` (`0.25` / `1.0` / `0.5`).
  - **MCQ:** chọn đúng `selectedOptionId` → cộng `points`; sai/bỏ → `0`.
  - **TRUE_FALSE (4 ý a–d):** đếm số ý mà học viên chọn khớp với `option.isCorrect()` (`sa.getBoolValue() != null && sa.getBoolValue().equals(opt.isCorrect())`). Lưu ý: ý bỏ trống không tính đúng!
    - Đúng 1 ý: `0.1 × points` | 2 ý: `0.25 × points` | 3 ý: `0.5 × points` | 4 ý: `1.0 × points` (đọc từ `scoring_config.tfPartial`).
  - **SHORT_ANSWER:** tách `question.getCorrectAnswer()` theo `|`, chuẩn hóa từng đáp án chuẩn và `sa.getAnswerText()`, khớp bất kỳ đáp án nào → cộng `points`.
  - **Thang điểm cuối:** Nếu tổng `maxPoints` của đề > 0:
    - Nếu `maxPoints == 10.00` (như đề chuẩn THPT 12×0.25 + 4×1.0 + 6×0.5 = 10đ): lấy thẳng `earnedPoints`.
    - Nếu giáo viên tạo đề lẻ tổng (vd 5đ hoặc 12đ): có tùy chọn quy đổi về thang 10 (`earnedPoints * 10 / maxPoints`, làm tròn 2 chữ số) hoặc giữ nguyên thang tổng điểm đề (`[GIẢ ĐỊNH]` mặc định quy đổi thang 10 nếu `normalizeToTen = true` trong `scoring_config` để đồng bộ với phổ điểm 0–10 của `QuizResultsModal`).
- **Chuẩn hóa đáp án Phần III (`normalizeShortAnswer`):**
  1. Nếu null/blank → rỗng (tính sai).
  2. Thay ký tự trừ Unicode (`−`, `–`, `—`) thành `-`; thay `,` thành `.`; xóa mọi khoảng trắng (`\s+`).
  3. Kiểm tra độ dài hợp lệ của input học viên (tối đa 4 ký tự trước chuẩn hóa, chỉ gồm `[0-9\-,]`).
  4. Thử parse cả đáp án học viên và đáp án mẫu thành `BigDecimal`: nếu cả 2 parse được thì so bằng `bd1.compareTo(bd2) == 0` (giúp `-1,5` == `-1.5` == `-1.50`); nếu không parse được số thì `equalsIgnoreCase`.

---

### B. Template Excel gộp 3 loại & API 2 bước (Excel + Ảnh)

#### B.1 Cấu trúc Template Excel (14 cột)
| type | question_text | question_image | option_a | option_a_image | option_b | option_b_image | option_c | option_c_image | option_d | option_d_image | correct_answer | points | explanation |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| `MCQ` | Cho đồ thị hàm số $y=f(x)$ như hình. Giá trị cực đại bằng? | `cau1.png` | `1` | | `2` | | `-1` | | `0` | | `B` | `0.25` | Nhìn đỉnh đồ thị tại $y=2$ |
| `TRUE_FALSE` | Cho hàm số $f(x)=x^3-3x$. Xét tính đúng sai của các mệnh đề: | | `$f'(x)=3x^2-3$` | | Hàm số đồng biến trên $(0;1)$ | | Điểm cực tiểu là $x=1$ | | Đồ thị có 2 cực trị | | `Đ,S,Đ,Đ` | `1.0` | $f'(x)=0 \Leftrightarrow x=\pm 1$ |
| `SHORT_ANSWER` | Dựa vào hình vẽ, tính giá trị $S = a + b$. | `cau3.png` | | | | | | | | | `-1,5|-1.5` | `0.5` | Thay tọa độ vào công thức |

*(Có thể gộp hoặc ẩn gọn hướng dẫn ở Sheet 2 `"Huong_dan"` trong file `.xlsx` mẫu để giáo viên tra cứu nhanh).*

#### B.2 Luồng API 2 bước & Quy tắc kiểm tra
1. **Bước 1 — Upload Excel (`POST /api/courses/{courseId}/quizzes/import`):**
   - Server parse toàn bộ dòng bằng `QuizExcelService`, validate cú pháp theo từng loại (`MCQ` bắt buộc 4 đáp án A–D nếu theo chuẩn THPT hoặc 2–4 đáp án + `correct_answer` trong `[A-D]`; `TRUE_FALSE` bắt buộc đủ 4 ý a–d và `correct_answer` đúng 4 giá trị `Đ/S` hoặc `D/S` hoặc `T/F` ngăn bởi dấu phẩy; `SHORT_ANSWER` bắt buộc có `correct_answer`, mỗi biến thể sau khi bỏ `|` tối đa 4 ký tự chuẩn hóa).
   - Lưu quiz ở trạng thái **nháp** (`is_published = false`), lưu tên file ảnh tham chiếu vào `pending_image` (vd `cau1.png`).
   - Response `QuizImportResponse` trả `{ quiz, missingImages: ["cau1.png", "cau3.png"] }`.
2. **Bước 2 — Upload ảnh khớp tên (`POST /api/quizzes/{id}/images`):**
   - Nhận `List<MultipartFile> files` hoặc 1 file `.zip` chứa ảnh.
   - Giới hạn an toàn: đuôi cho phép `png, jpg, jpeg, webp` (magic-bytes check giống `UserService`), tối đa **2MB/ảnh**, tối đa **100 ảnh/lần upload** (hoặc file zip giải nén tối đa 50MB chống Zip Bomb), **báo lỗi 400 nếu trong gói upload có 2 file trùng tên** (sau khi lowercase + lấy filename không tính đường dẫn thư mục trong zip).
   - Khớp tên **không phân biệt hoa thường** (`equalsIgnoreCase`) với các `pending_image` của quiz → đẩy lên Supabase folder `quiz/{quizId}/...` → gán vào `image_url`, xóa `pending_image = null`.
   - Trả `{ matched: [...], unmatchedUploaded: [...], stillMissing: [...] }`.
3. **Preview & Publish Guard:**
   - `GET /api/quizzes/{id}/preview` trả thêm `missingImages[]` để Web hiển thị banner cảnh báo đỏ các câu còn thiếu ảnh.
   - `POST /api/quizzes/{id}/publish` **chặn trả `409 Conflict`** nếu còn bất kỳ câu hỏi hoặc đáp án nào có `pending_image != null && image_url == null`.

---

### C. Kiến trúc Upload Đề Đa Định Dạng (Excel, LaTeX, Word — PDF để Mở rộng sau) & Tư vấn Công nghệ

#### C.1 Thiết kế Pipeline Thống nhất (Strategy Pattern)
Thay vì viết nhiều luồng xử lý rời rạc, Backend chuẩn hóa một interface **`QuizFileParser`** (tất cả trả về cùng cấu trúc `QuizParseResult(List<QuizQuestionInput> questions, List<String> warnings, List<String> missingImages)`):
1. `POST /api/courses/{courseId}/quizzes/import` nhận file (`.xlsx`, `.tex`, `.docx` — và sau này dễ dàng cắm thêm `.pdf`), tự chọn parser theo đuôi file/content-type.
2. Lưu thành **Quiz nháp** (`is_published = false`) và trả kèm `warnings` + `missingImages[]` cho Web Teacher Portal.
3. Giáo viên vào **màn Preview / Edit thống nhất** trên Web: kiểm tra công thức KaTeX live, sửa câu sai/đáp án, upload bổ sung ảnh còn thiếu rồi mới bấm **Xuất bản (`publish`)**.
4. **Tính an toàn:** Vì mọi parser đều xuất ra cùng DTO `QuizQuestionInput`, việc thêm `.tex`/`.docx` (hay `.pdf` sau này) **hoàn toàn không làm vỡ** `AssignmentService`, `HomeService`, `GradesService`, `TeacherTaskService` hay `QuizAutoSubmitJob`.

#### C.2 Đánh giá & Lựa chọn Công nghệ phù hợp cho CeLeHub (Spring Boot 3.4 / Java 17 + React + Android KaTeX)

| Định dạng | Công nghệ khuyên dùng | Chi phí & Hạ tầng | Độ chính xác & Đặc điểm kỹ thuật |
|---|---|---|---|
| **1. Excel (`.xlsx`)** | **Apache POI `poi-ooxml:5.3.0`** *(đã có sẵn trong `pom.xml`)* | **0đ**, chạy nội bộ trong JVM | **100%** với file đúng template 14 cột. Tốt nhất cho đề chuẩn, có kèm cột ảnh rời + upload ZIP 2 bước. |
| **2. LaTeX (`.tex`)** | **Java Regex / State Machine Parser** viết riêng cho chuẩn **`ex_test`** (`\begin{ex}...\end{ex}`, `\choice`, `\choiceTF`, `\shortans`) *(không cần thêm thư viện ngoài)* | **0đ**, nhẹ nhất (~vài trăm dòng Java) | **95–99%** với đề THPT chuẩn Việt Nam. Giữ nguyên `$...$` / `$$...$$` khớp thẳng với **KaTeX** trên Web & Android mà không bị thất thoát công thức. Cần xử lý map lệnh phổ biến (`\heva`, `\hoac`, `\vec`, `\dfrac`, `\loigiai`) và cắt ảnh `\includegraphics` sang `pending_image`. |
| **3. Word (`.docx`)** | **Apache POI `XWPF`** *(đã có sẵn trong `poi-ooxml:5.3.0`)* theo mẫu quy ước | **0đ**, chạy nội bộ trong JVM | POI đọc tốt văn bản, bảng 2×2 và ảnh nhúng (`getBodyElements()`), nhưng **kén OMML (`<m:oMath>`) & ảnh WMF/EMF** — dùng tốt cho file theo mẫu quy ước và cảnh báo trước trên Preview. |
| **4. PDF (`.pdf`)** `[MỞ RỘNG SAU]` | **Khuyên dùng khi mở rộng: Gemini API Multimodal (`gemini-2.5-flash`)** qua Spring `RestClient` + JSON Schema *(kèm `pdfbox` nếu cần crop ảnh)* | **Free tier** dev; **chưa triển khai ở MVP** | **85–95% kể cả PDF scan & công thức toán.** Tạm đưa vào hướng mở rộng sau khi có thời gian; giữ thiết kế tham khảo bên dưới. |

#### C.3 `[HƯỚNG MỞ RỘNG SAU — TẠM THỜI CHƯA LÀM]` Phân tích 3 hướng làm Upload Đề PDF
Đề thi PDF (nhất là Toán/Lý/Hóa THPT) là định dạng **khó nhất** nếu parse thuần code vì PDF chỉ lưu tọa độ ký tự chứ không lưu cấu trúc câu hỏi hay cây công thức. Ghi chú lại 3 hướng để nhóm tham khảo khi triển khai ở giai đoạn mở rộng sau:

1. **Hướng 1 — Thuần Java (`Apache PDFBox 3.x` + Regex):**
   - *Cách chạy:* Extract raw text rồi dùng Regex cắt `Câu 1:`, `A.`, `B.`, `C.`, `D.`.
   - *Hạn chế lớn:* **Gần như gãy hoàn toàn với công thức phân số, tích phân, căn thức** (ví dụ $\frac{a}{b}$ bị tách thành 2 dòng `a` và `b` mất dấu gạch ngang), và **bó tay 100% với PDF scan/ảnh**. Chỉ nên dùng làm tiền xử lý hoặc render trang ra ảnh.
2. **Hướng 2 — Gọi Multimodal LLM API (`Gemini 2.5 Flash`) qua Spring `RestClient` *(Khuyên dùng khi làm PDF)***:
   - *Tại sao hợp với stack hiện tại:* Backend đang là **Java 17 + Spring Boot 3.4.5** đã có sẵn `RestClient`. Chỉ cần gửi PDF (hoặc batch 5–10 trang) kèm **JSON Schema ép kiểu đầu ra** khớp thẳng `QuizQuestionInput` (`type`, `question_text` viết công thức bằng `$...$`, `options`, `correct_answer`, `explanation`, cờ `has_figure` + `page_number`).
   - *Ưu điểm:* Đọc được **cả PDF text lẫn PDF scan**, tự chuyển công thức sang LaTeX `$...$` chuẩn KaTeX, không phải dựng thêm microservice Python/GPU trên VPS Docker.
   - *Lưu ý khi làm:* Giới hạn file (`<= 15MB`), giữ `GEMINI_API_KEY` ở backend, luôn đi qua Preview/Edit để GV rà soát và gắn ảnh hình vẽ.
3. **Hướng 3 — Self-host OCR/Layout Python (`MinerU` / `Docling` / `PaddleOCR` / `Mathpix`):**
   - *Đánh giá:* `Mathpix` tốn phí cao theo trang; `MinerU`/`Docling` cần service Python + GPU/RAM lớn, không phù hợp VPS đồ án.

#### C.4 Chi tiết kỹ thuật Parser `.docx` (Apache POI XWPF)
- Duyệt theo đúng thứ tự xuất hiện qua `for (IBodyElement el : doc.getBodyElements())` (không gọi `getParagraphs()` riêng rồi `getTables()` riêng vì sẽ mất thứ tự bảng đáp án 2×2).
- State machine nhận diện `PHẦN I/II/III`, `Câu N:`, `A.-D.`, `a)-d)`, `Đáp án:` hoặc nhận diện gạch chân / tô đỏ / in đậm đáp án đúng.
- **2 bẫy của Word cần nhớ:** (1) Ảnh công thức MathType cũ dạng **WMF/EMF** không render được trên trình duyệt/WebView → cần đổi sang PNG (`ImageIO`/Batik hoặc `soffice --headless`); (2) Công thức Word hiện đại **OMML (`<m:oMath>`)** không nằm trong `paragraph.getText()` → cần trích node XML (`OMML2MML.XSL`) hoặc cảnh báo GV dùng LaTeX `$...$` / ảnh cho công thức phức tạp.

#### C.5 Lộ trình triển khai Upload Đề Quiz
- **GĐ A (Milestone 4):** Nhập tay Web + **Excel 14 cột** + Upload ảnh/ZIP 2 bước + **LaTeX `.tex` (`ex_test`)** + Kho Quiz. (Độ ổn định 100%, 0đ chi phí ngoài).
- **GĐ B (Milestone 7):** **Word `.docx` Parser (POI XWPF theo mẫu quy ước)** đưa về chung màn Preview/Edit trên Web Teacher Portal.
- **Hướng mở rộng sau khi có thời gian (Post-MVP — Tạm chưa làm):** **PDF AI Parser (Gemini 2.5 Flash + JSON Schema)** + tích hợp `PDFBox PDFRenderer` cho phép GV khoanh vùng (crop) hình vẽ trực tiếp từ trang PDF ngay trên Preview.

---

### D. Android Quiz Player (Render LaTeX + Ảnh + UI 3 loại câu hỏi)

1. **Hiển thị câu hỏi (Hybrid TextView / WebView KaTeX):**
   - Kiểm tra nhanh chuỗi nội dung: nếu `!hasLatex(text) && imageUrl == null` (`!text.contains("$")`) → hiển thị bằng **`TextView` thuần** để RecyclerView cuộn mượt, tiết kiệm RAM.
   - Nếu có `$...$` hoặc `imageUrl != null` → hiển thị bằng **`WebView` tái sử dụng template HTML nội bộ** load KaTeX offline từ `app/src/main/assets/katex/` (`katex.min.js`, `katex.min.css`, `auto-render.min.js` + fonts).
   - Bảo mật & chống giật: `webView.getSettings().setAllowFileAccess(true)` (chỉ đọc `file:///android_asset/`), escape HTML `< > &` trước khi nhúng text để tránh lỗi công thức `<` bị hiểu nhầm thành thẻ HTML (`x < 3`), khóa zoom, tự co chiều cao `wrap_content`.
2. **UI 3 loại câu hỏi:**
   - **MCQ (Phần I):** 4 thẻ MaterialCardView A/B/C/D chọn đơn (hỗ trợ hiển thị ảnh trong đáp án bằng Glide hoặc WebView mini nếu có LaTeX).
   - **TRUE_FALSE (Phần II):** Hiển thị 4 hàng `a)`, `b)`, `c)`, `d)` — mỗi hàng gồm nội dung ý (TextView/WebView) và 2 nút toggle **`Đúng` | `Sai`** (MaterialButtonToggleGroup). Chạm lại nút đang chọn để bỏ chọn.
   - **SHORT_ANSWER (Phần III):** Tái sử dụng layout 4 ô dựa trên `@drawable/bg_otp_box` và `@style/Widget.App.OtpBox` (`otp_styles.xml:5-20`). **Lưu ý sửa style mới `Widget.App.ShortAnswerBox` kế thừa `Widget.App.OtpBox`:** đổi `android:inputType="textVisiblePassword|textNoSuggestions"` và `android:digits="0123456789-,"` (vì `Widget.App.OtpBox` hiện tại đang khóa `android:inputType="number"` tại `otp_styles.xml:13` nên không nhập được dấu `-` và `,`!).

---

### E. Danh sách code hiện có cần sửa cho Quiz v2 & Thứ tự làm

| Thứ tự | File / Hàm hiện có cần sửa | Thay đổi cần làm |
|---|---|---|
| 1 | `V7__quiz_question_types.sql` (mới) | Thêm cột cho `quizzes`, `questions`, `question_options`, `student_answers`, tạo `quiz_shares`, sửa partial unique index. |
| 2 | `Question.java`, `QuestionOption.java`, `StudentAnswer.java`, `Quiz.java`, `StudentAnswerRepository.java` | Thêm `type`, `points`, `imageUrl`, `pendingImage`, `correctAnswer`, `label`, `answerText`, `boolValue`, `scoringConfig`; sửa query `StudentAnswerRepository.questionStats` (`L17-23`) để thống kê được cả 3 loại câu (thay vì join cứng `o.id = sa.selectedOptionId`). |
| 3 | `QuizDtos.java` | Mở rộng `QuizQuestionInput`, `QuizOptionInput`, `AnswerRequest`, `QuestionDto`, `OptionDto`, `PublicOptionDto`, `StudentQuestionDto`, `QuizSessionDto` (`answers` map 3 loại + `type`), `ReviewQuestionDto`. |
| 4 | `QuizService.java` | Sửa `saveQuestions` (`L415`), `running` (`L450`), `saveAnswer` (`L312`), `grade` (`L477`), `review` (`L339`), `results` (`L172`), `publish` (`L147` — chặn thiếu ảnh), `detail` (`L437`); thêm hàm share & clone kho quiz. |
| 5 | `QuizExcelService.java` & `QuizController.java` | Mở rộng `template()` & `parse()` cho 14 cột 3 loại; thêm `POST /api/quizzes/{id}/images`, API Kho Quiz (`/share`, `/clone`, `/bank`). |
| 6 | `web-admin/src/components/QuizResultsModal.jsx` | Hiển thị badge loại câu (`MCQ`, `Đúng/Sai`, `Trả lời ngắn`), chi tiết điểm từng phần và `questionStats` cho Phần II. |

---

## Phần 2B — Kế hoạch Chi tiết: Thông báo 2 loại (Chung & Lớp học) qua Chuông Home + FCM Android

> **Quyết định điều hướng (01/12/2026):** **Giữ 4 tab đáy** (`Trang chủ`, `Khóa học`, `Bài tập`, `Cá nhân`), **không thêm tab Thông báo vào BottomNav**. Màn `NotificationFragment` được mở từ **biểu tượng chuông ở Home** (và nút chuông ở các tab khác) dạng màn con có nút Back.  
> **Nguồn chuẩn:** `docs/V5_CHANGES.md`, `docs/FIREBASE_GUIDE.md` (cập nhật theo hiện trạng 01/12/2026).  
> **Ràng buộc:** Giữ camelCase, bọc `ApiResponse`, Java + XML + Material3, tím `#7B61F0`, font Inter; không đổi API backend nếu không thật cần; push lỗi không được làm hỏng nghiệp vụ.

### A. Bảng đối chiếu hiện trạng (Đường dẫn:dòng — cập nhật 01/12/2026)

| Yêu cầu | Đã có (đường dẫn:dòng) | Còn thiếu | File cần sửa / tạo |
|---|---|---|---|
| **1. Bottom bar 4 tab + Chuông ở Home có badge đỏ** (cả HV & GV) | `bottom_nav_menu.xml:3-20` giữ đúng 4 tab; `HomeFragment.java:149-151,300` đã có `btnNotification` + `tvBadge`; BE có `GET /api/notifications/unread-count` (`NotificationController.java:38-41`) | `MainActivity.java:70-79` chuyển tab chưa gọi `popBackStack` (dễ kẹt màn con khi đổi tab); `HomeFragment` chưa reload badge khi `onResume()` quay lại từ `NotificationFragment` | `Activity/MainActivity.java`, `Fragment/HomeFragment.java` |
| **2. Màn Thông báo 2 tab con (`Chung` \| `Lớp học`) + badge riêng + Đọc tất cả theo loại** | BE: `GET /api/notifications?type=&unreadOnly=` & `PATCH /read-all?type=` (`NotificationController.java:29-54`). AND: `NotificationItem.java:4-27` **đã đủ 5 field**; `NotificationFragment.java` đã đọc từng tin / đọc hết phẳng + giữ `ChildHeader` (nút Back) | `ApiService.java:157-164` thiếu `type`, `unreadOnly`, `unreadCount`, `deleteNotification`; thiếu `UnreadCounts.java`; `fragment_notification.xml:1-85` dùng `ScrollView` + `LinearLayout` phẳng (vẫn giữ `layout_child_header` vì mở từ chuông) | `Model/UnreadCounts.java` (mới), `API/ApiService.java`, `res/layout/fragment_notification.xml`, `Fragment/NotificationFragment.java` |
| **3. Tab `Chung` lưới 2 cột thẻ tin tức + ảnh (Glide) + màn chi tiết zoom** | BE: `AdminNotificationController.java:44-68` nhận ảnh ≤5MB; WEB: `BroadcastPage.jsx:20-96` upload & preview. AND: `glide:4.16.0` đã thêm (`app/build.gradle.kts:49`); `NotificationDetailFragment.java` đã hiển thị ảnh Glide + nút mở bài tập | `KHÔNG THẤY` `GridLayoutManager(ctx, 2)`, `GeneralNewsAdapter`, card tin tức 2 cột `item_notification_news.xml`, và tính năng bấm ảnh để **zoom** trong `NotificationDetailFragment` | `Adapter/GeneralNewsAdapter.java` (mới), `res/layout/item_notification_news.xml` (mới), `Fragment/NotificationDetailFragment.java`, `res/layout/fragment_notification_detail.xml` |
| **4. Tab `Lớp học` danh sách dòng + điều hướng theo `(refType, refId)`** | BE: `NotificationService.java:112-180` lưu & đẩy `type`, `courseId`, `refType`, `refId`. AND: `NotificationDetailFragment.java:82-97` & `MainActivity.java:124-133` đã rẽ nhánh `ASSIGNMENT` | `KHÔNG THẤY` `NotificationRouter` dùng chung cho mọi `refType` (`QUIZ`, `MATERIAL`, `LESSON`, `LEAVE`, `TUITION`, `PAYROLL`) và xử lý HTTP `404` | `Util/NotificationRouter.java` (mới), `Adapter/ClassNotificationAdapter.java` (mới), `Fragment/NotificationFragment.java`, `Activity/MainActivity.java` |
| **5. Nối chuông ở mọi tab & chốt khối `"Thông báo mới"` ở Home** | `HomeFragment.java:300` đã mở `NotificationFragment` | Chuông ở `CoursesFragment.java:69-70`, `AssignmentsFragment.java:59-60`, `TeacherAssignmentsFragment.java:75-76` và dòng `"Thông báo"` ở `ProfileFragment.java:130-131` vẫn Toast `"Thông báo"`. *(Cần team chốt có giữ hay bỏ khối 2 dòng `"Thông báo mới"` ở `fragment_home.xml:353-408`)* | `CoursesFragment.java`, `AssignmentsFragment.java`, `TeacherAssignmentsFragment.java`, `ProfileFragment.java`, *(tùy chọn `fragment_home.xml` & `HomeFragment.java`)* |
| **6. FCM Android + `/api/devices` + mở đúng màn khi app đóng** | **ĐÃ LÀM XONG CƠ BẢN:** `firebase-messaging`, `CeLeHubMessagingService.java`, `POST_NOTIFICATIONS` trong `AndroidManifest.xml`, `POST/DELETE /api/devices` trong `ApiService.java:169-174`, `MainActivity` (`L85,89-90,112-141`), `ProfileFragment.logout` (`L204`) | Nâng `MainActivity.handlePushIntent` dùng chung `NotificationRouter` cho mọi `refType` + (tùy chọn) ảnh `BigPictureStyle` khi push có `imageUrl` | `Activity/MainActivity.java`, `Service/CeLeHubMessagingService.java` |
| **7. Vuốt / nhấn giữ xóa thông báo** | BE: `DELETE /api/notifications/{id}` (`NotificationController.java:56-60`) | `KHÔNG THẤY` hàm `deleteNotification` trong `ApiService.java` và xử lý xóa trong `NotificationFragment.java` | `API/ApiService.java`, `Fragment/NotificationFragment.java` |

### B. Danh sách thay đổi phía Android (Phần còn lại cần làm)
1. **Dependencies (`app/build.gradle.kts`):**
   - `firebase-messaging` và `glide:4.16.0` **đã có sẵn** (`L48-49`). Nếu muốn zoom ảnh mượt ở màn chi tiết, cân nhắc thêm `PhotoView` hoặc dùng `ScaleGestureDetector` thuần.
2. **Model (`Model/`):**
   - `NotificationItem.java`: **đã cập nhật đủ** `type`, `courseId`, `imageUrl`, `refType`, `refId`.
   - Tạo `UnreadCounts.java`: `general` (`long`), `@SerializedName("class") classCount` (`long`), `total` (`long`), `count` (`long`).
   - `RegisterDeviceRequest.java`: **đã có sẵn**.
3. **`API/ApiService.java`:**
   - Sửa `getNotifications`: thêm `@Query("type") String type`, `@Query("unreadOnly") Boolean unreadOnly` (dùng `String` / `Boolean` để Retrofit bỏ qua khi `null`).
   - Thêm `@GET("api/notifications/unread-count") Call<ApiResponse<UnreadCounts>> getUnreadCounts();`
   - Sửa `markAllNotificationsRead(@Query("type") String type);`
   - Thêm `@DELETE("api/notifications/{id}") Call<ApiResponse<Void>> deleteNotification(@Path("id") long id);`
   - `registerDevice` & `unregisterDevice`: **đã có sẵn** (`L169-174`).
4. **Điều hướng 4 tab & Chuông (`bottom_nav_menu.xml`, `MainActivity.java`):**
   - **Giữ nguyên 4 tab** trong `bottom_nav_menu.xml` (`nav_home`, `nav_courses`, `nav_assignments`, `nav_profile`).
   - `MainActivity.java:70-79`: khi chọn tab đáy, gọi `getSupportFragmentManager().popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)` trước khi `replace(...)` để không bị kẹt màn con `NotificationFragment` bên dưới.
   - `MainActivity.handlePushIntent(Intent)`: thay nhánh `if ("ASSIGNMENT".equals(refType))` hiện tại bằng gọi `NotificationRouter.openFromIntent(this, intent)` để hỗ trợ mọi `refType`.
5. **Layouts, Adapters & Fragments:**
   - `fragment_notification.xml`: **giữ `layout_child_header`** (vì vào từ nút chuông, cần nút Back), bỏ `ScrollView` bọc ngoài → thêm nút `"Đọc tất cả"` + `TabLayout` (`Chung`, `Lớp học` có badge số chưa đọc trên từng tab) + `SwipeRefreshLayout` + `RecyclerView` + empty/error + nút `"Xem thêm"`.
   - `GeneralNewsAdapter.java` + `item_notification_news.xml`: dùng với `GridLayoutManager(requireContext(), 2)`, `MaterialCardView` bo góc `16dp` (`strokeWidth=1dp` khi chưa đọc, nền `color_primary_container` nhạt), ảnh cover 16:9 ở trên load bằng Glide (`centerCrop`, ẩn `ImageView` nếu `imageUrl == null`), tiêu đề 2 dòng (`inter_semibold`), nội dung rút gọn 2 dòng, thời gian, chấm `#7B61F0` chưa đọc.
   - `NotificationDetailFragment.java` + `fragment_notification_detail.xml`: **đã có bản cơ bản** (Glide `imgNotice` + nút `btnOpenRelated`); nâng cấp thêm bấm ảnh để zoom và dùng `NotificationRouter` cho nút `btnOpenRelated`.
   - `ClassNotificationAdapter.java` + `item_notification.xml`: `LinearLayoutManager`, gắn `ItemTouchHelper` (vuốt trái) hoặc `setOnLongClickListener` hiện dialog xác nhận xóa → gọi `DELETE /api/notifications/{id}`.
   - **Nối chuông mọi màn & cập nhật badge:**
     - `HomeFragment`: giữ `btnNotification` + `tvBadge` mở `NotificationFragment`; bổ sung gọi `getUnreadCounts()` trong `onResume()` để số trên chuông tự giảm ngay khi đọc xong quay về Home. *(Mục chờ chốt UI: giữ hay bỏ khối `"5. THÔNG BÁO MỚI"` 2 dòng ở `fragment_home.xml:353-408`)*.
     - `CoursesFragment`, `AssignmentsFragment`, `TeacherAssignmentsFragment`: thay `Toast("Thông báo")` trên `btnNotification` bằng mở `NotificationFragment` (và hiển thị chấm/badge nếu cần). `ProfileFragment` dòng `"Thông báo"` chuyển sang mở `NotificationFragment`.
6. **FCM Service (`Service/CeLeHubMessagingService.java`):**
   - Đã hoàn thiện `onNewToken`, `onMessageReceived`, `registerCurrentToken`, `unregisterCurrentToken`. Tùy chọn bổ sung load `BigPictureStyle` khi notification data có `imageUrl`.

### C. Thiết kế `NotificationRouter` & Xử lý đối tượng đã xóa (404)
- Tạo 1 lớp duy nhất `Util/NotificationRouter.java` dùng chung cho **bấm dòng trong tab Lớp học**, **nút `btnOpenRelated` ở `NotificationDetailFragment`** và **bấm push FCM**:
  - `openFromNotification(FragmentActivity activity, NotificationItem item)`
  - `openFromIntent(FragmentActivity activity, Intent intent)` (đọc extras `type`, `courseId`, `refType`, `refId`; xóa extras sau khi tiêu thụ để tránh mở lại khi xoay màn hình)
- **Bảng ánh xạ `(refType, refId, courseId, role)`:**

| `refType` | `STUDENT` | `TEACHER` | Ghi chú nếu màn chưa triển khai |
|---|---|---|---|
| `null` / `GENERAL` | Mở `NotificationFragment` (tab con `Chung`) hoặc `NotificationDetailFragment` | Mở `NotificationFragment` (tab con `Chung`) hoặc `NotificationDetailFragment` | Nếu bấm từ list thì mở `NotificationDetailFragment` |
| `ASSIGNMENT` | `AssignmentDetailFragment.newInstance(refId)` | `TeacherAssignmentDetailFragment.newInstance(refId)` | Nếu `refId == null` → chọn tab đáy `nav_assignments` |
| `QUIZ` | `QuizLobbyFragment` / `QuizReviewFragment` (M5) | `QuizResultsFragment` (M5) | Trước M5: chọn tab đáy `nav_assignments` + Toast nhẹ |
| `MATERIAL` | `CourseDetailFragment.newInstance(courseId, "")` | `CourseDetailFragment.newInstance(courseId, "")` | Nếu thiếu `courseId` → chọn tab đáy `nav_courses` |
| `LESSON` | `ScheduleFragment` (hoặc `CourseDetailFragment` khi có tab Lịch trình) | `ScheduleFragment` | — |
| `LEAVE` | `LeaveRequestFragment` (M6) | `TeacherLeaveFragment` (M6) | Trước M6: mở `NotificationFragment` |
| `TUITION` | `TuitionFragment` (M3) | — | Trước M3: mở `NotificationFragment` |
| `PAYROLL` | — | `PayrollFragment` (M3) | Trước M3: mở `NotificationFragment` |

- **Xử lý khi đối tượng đã bị xóa (HTTP 404):**
  - Ở bước bấm từ app: `markRead` vẫn chạy bình thường để giảm badge.
  - Tại các màn đích (`AssignmentDetailFragment`, `TeacherAssignmentDetailFragment`, `CourseDetailFragment`, v.v.): nếu API trả HTTP `404` → hiện `Toast` `"Nội dung này không còn tồn tại hoặc đã bị xóa"` rồi gọi `getParentFragmentManager().popBackStack()` quay về danh sách thông báo an toàn (không crash, không treo loading).

### D. Rà soát Backend / Web (Chỉ nêu lỗi / thiếu sót thật sự + Đề xuất)
1. **Broadcast theo 1 lớp (`target = COURSE`) nên là `GENERAL` hay `CLASS`?**
   - Hiện tại `NotificationService.java:156` lưu `NotificationType.GENERAL` kèm `courseId`.
   - **Đề xuất: GIỮ `GENERAL`** (đúng với thiết kế hiện tại). Lý do: thông báo này do Admin chủ động phát (có thể kèm ảnh banner, hiển thị dạng thẻ tin tức 2 cột ở tab `Chung`), không có `(refType, refId)` để điều hướng nghiệp vụ; còn tab `Lớp học` (`CLASS`) dành riêng cho thông báo tự sinh theo sự kiện giảng dạy/học tập.
2. **Lịch sử thông báo đã gửi trên Web Admin & Thu hồi / Ghim / Hết hạn:**
   - Hiện `KHÔNG THẤY` API/UI xem lịch sử đã gửi, thu hồi, ghim hay hết hạn (`BroadcastPage.jsx:101` ghi rõ "Thông báo đã gửi không thể thu hồi").
   - **Đánh giá chi phí:** Nếu chỉ xem *lịch sử đã gửi* rất nhẹ (thêm bảng `broadcast_logs`), nhưng *thu hồi / ghim / hết hạn* đòi hỏi sửa DB (`batch_id`, `pinned`, `expires_at`), sửa query phân trang & UI Android → **chi phí cao, không cần cho MVP**, chỉ làm ở bước mở rộng nếu thực sự cần.
3. **Vòng đời ảnh `image_url` trên Storage khi user xóa thông báo:**
   - Hiện `AdminNotificationController.java:59` upload 1 file ảnh lên `notifications/` và `NotificationService.java:164-167` tạo N dòng cùng trỏ tới 1 `imageUrl`. Khi 1 user gọi `DELETE /api/notifications/{id}` (`NotificationService.java:99-102`), code chỉ xóa dòng DB, **không xóa file ảnh trên Supabase** → an toàn cho những người nhận khác nhưng lâu dài có thể tồn tại ảnh mồ côi khi tất cả người nhận đã xóa.
   - **Đề xuất (nhẹ, không đổi API):** Sau khi `notificationRepository.delete(...)` + `flush()`, nếu `imageUrl != null && !notificationRepository.existsByImageUrl(imageUrl)` thì mới gọi `storageService.delete(imageUrl)` (kèm partial index `WHERE image_url IS NOT NULL`).
4. **Push hàng loạt (`PushService.java`):**
   - Kiểm tra thực tế trong code: `@EnableAsync` đã bật (`CeLeHubApplication.java:13`); `PushService.sendToUsers` (`PushService.java:41-81`) chạy `@Async`, chia `BATCH = 500`, bắt mọi `Exception` để lỗi push không làm hỏng nghiệp vụ DB, và đã dọn token chết (`UNREGISTERED` / `INVALID_ARGUMENT`) bằng `tokenRepository.deleteByTokens(dead)` (`DeviceTokenRepository.java:23-26` **đã có sẵn `@Transactional` + `@Modifying`**).
   - **Thiếu sót nhỏ:** `BroadcastRequest` (`AdminNotificationController.java:44-68`) khi gửi cho `ALL` đang dùng executor `@Async` mặc định của Spring (8 thread); hoàn toàn ổn cho quy mô trung tâm (vài trăm–vài nghìn token chỉ tốn 1–4 batch). Không cần sửa ở giai đoạn này.

### E. Thứ tự thực hiện (5 bước) & Danh sách test thủ công
1. **Bước 1 — `UnreadCounts`, `ApiService` & Fix `MainActivity` 4 tab:** Tạo `UnreadCounts`, nâng cấp `ApiService` (`type`, `unreadOnly`, `getUnreadCounts`, `deleteNotification`), sửa `MainActivity` `popBackStack` khi đổi 4 tab đáy. *Xong khi:* build thành công, giữ đúng 4 tab đáy, chuyển tab không kẹt back stack.
2. **Bước 2 — Tab `Chung` (lưới 2 cột) & Zoom ảnh chi tiết:** Tách `NotificationFragment` thành 2 tab `Chung | Lớp học` có badge riêng (giữ `ChildHeader`), làm `GeneralNewsAdapter` (`GridLayoutManager(ctx, 2)`), thêm zoom ảnh trong `NotificationDetailFragment`, `"Đọc tất cả"` theo loại, vuốt/nhấn giữ xóa. *Xong khi:* Admin gửi tin có ảnh → app hiện lưới 2 cột có ảnh, bấm mở chi tiết zoom được, badge `Chung` giảm 1.
3. **Bước 3 — `NotificationRouter` cho tab `Lớp học` & Push FCM:** Tạo `ClassNotificationAdapter` & `NotificationRouter` điều hướng mọi `refType` (`ASSIGNMENT`/`MATERIAL`/`LESSON`...) + xử lý `404`; nối `MainActivity.handlePushIntent` và `NotificationDetailFragment` qua `NotificationRouter`. *Xong khi:* bấm thông báo hoặc push mở đúng màn; bấm thông báo của bài đã xóa hiện Toast và quay về không crash.
4. **Bước 4 — Nối chuông mọi tab & đồng bộ badge Home:** Nối chuông ở `CoursesFragment`, `AssignmentsFragment`, `TeacherAssignmentsFragment` và mục Thông báo ở `ProfileFragment` mở `NotificationFragment`; gọi `getUnreadCounts()` khi `HomeFragment.onResume()`. *Xong khi:* bấm chuông ở bất kỳ màn nào cũng mở Thông báo, badge chuông Home tự cập nhật khi đọc xong quay lại.
5. **Bước 5 — (Mở rộng, tùy chọn):** Dọn ảnh mồ côi `existsByImageUrl` trên BE, `BigPictureStyle` trên FCM, và trang lịch sử broadcast trên Web Admin nếu còn thời gian.

**Checklist test thủ công:**
- [ ] Admin gửi broadcast kèm ảnh (≤5MB) → HV/GV bấm chuông Home thấy thẻ ảnh ở tab `Chung` (2 cột), bấm xem chi tiết & zoom được ảnh.
- [ ] GV giao bài tập mới / chấm điểm → HV nhận ở tab `Lớp học`, bấm vào mở `AssignmentDetailFragment`; HV nộp bài → GV nhận & bấm mở `TeacherAssignmentDetailFragment`.
- [ ] Bấm `"Đọc tất cả"` ở tab `Chung` → chỉ `general` về 0, badge `Lớp học` không bị mất; quay về Home badge chuông cập nhật đúng.
- [ ] Vuốt / nhấn giữ xóa 1 thông báo → mất khỏi danh sách và reload vẫn mất.
- [ ] Đóng hẳn app → nhận push FCM → bấm thông báo mở đúng màn đích.
- [ ] Xóa 1 bài tập rồi bấm vào thông báo cũ của bài đó → hiện Toast báo không tồn tại, không crash.

---

## Phần 3 — Vận hành SePay & Hoàn thiện Web Admin CRUD

### 3.1 SePay: Checklist Vận hành End-to-End
1. **Trên VPS / Docker Backend:**
   - Cấu hình biến môi trường: `BANK_ID`, `BANK_NAME`, `BANK_ACCOUNT_NUMBER`, `BANK_ACCOUNT_NAME`, và `BANK_WEBHOOK_SECRET` (chuỗi ngẫu nhiên >= 32 ký tự).
   - Bắt buộc mở **HTTPS** hợp lệ (chứng chỉ TLS không tự ký) cho domain/VPS vì SePay yêu cầu webhook URL HTTPS ổn định.
2. **Trên Dashboard SePay:**
   - Liên kết tài khoản ngân hàng nhận tiền trùng với `BANK_ACCOUNT_NUMBER`.
   - Tạo Webhook mới: URL `https://<domain>/api/webhooks/bank`, sự kiện **"Có tiền vào" (In)**, kiểu xác thực **API Key** với header `Authorization: Apikey <BANK_WEBHOOK_SECRET>` (khớp `BankWebhookController.java:39`).
3. **Kiểm tra định dạng nội dung chuyển khoản:**
   - Hiện tại `TuitionService.java:40,229` sinh mã dạng `HP{studentId}C{courseId}T{4 ký tự}` (dài ~11–14 ký tự).
   - Kiểm tra thực tế bằng giao dịch thật 2.000đ: một số ngân hàng nối thêm tiền tố/hậu tố (VD `MBVCB.12345.HP3C1TA2B9.CT tu...`) — regex `HP\d+C\d+T[A-Z0-9]{4}` bắt được bình thường miễn sao ngân hàng không cắt mất ký tự hoặc chèn dấu cách vào giữa mã.
4. **Quy trình test E2E:**
   - **Bước test 1 (Giả lập):** Tạo 1 bill trên Web Admin → lấy `transferContent` → gọi `Simulate` (`POST /api/admin/tuition/simulate-payment`) → kiểm tra bill đổi thành `PAID` và học viên nhận thông báo.
   - **Bước test 2 (Test webhook bằng curl/Postman):** Gửi POST JSON chuẩn SePay (`id`, `transferType: "in"`, `transferAmount`, `content`) tới `/api/webhooks/bank` kèm header `Authorization: Apikey ...`.
   - **Bước test 3 (Chuyển khoản thật):** Tạo bill test 2.000đ → mở QR `img.vietqr.io` quét bằng app ngân hàng → kiểm tra log webhook trả `200 {"success":true,"result":"MATCHED"}` và bill chuyển `PAID`.

### 3.2 SePay: 4 Lỗi tìm thấy trong code hiện tại & Hướng sửa

| # | Lỗi trong code (`TuitionService.java` / `BankWebhookController.java`) | Hậu quả thực tế | Hướng sửa đề xuất |
|---|---|---|---|
| **1** | **Race condition `bank_txn_id`:** `TuitionService.java:137` check `findByBankTxnId` rồi mới `save` (`L150`). Nếu SePay gửi 2 request song song, cả 2 đều qua bước check → luồng 2 ném `DataIntegrityViolationException` → HTTP `500` → SePay coi là lỗi và **retry liên tục**. | Spam retry webhook, log lỗi 500 trên production. | Bắt `DataIntegrityViolationException` (hoặc dùng `INSERT ... ON CONFLICT (bank_txn_id) DO NOTHING`) và trả về `"DUPLICATE"` (HTTP `200 {"success": true}`). |
| **2** | **Giao dịch `UNMATCHED` bị mất dấu:** `TuitionService.java:142,146` chỉ trả chuỗi `"UNMATCHED"` nếu sai nội dung CK hoặc bill đã `PAID` (không lưu DB). | Tiền đã vào tài khoản ngân hàng nhưng Admin **không biết ai chuyển nhầm** để đối soát thủ công. | Tạo bảng `bank_unmatched_transactions` (`bank_txn_id UNIQUE`, `amount`, `content`, `reason`: `NO_CODE_FOUND` / `BILL_NOT_FOUND` / `ALREADY_PAID`, `status`: `PENDING`/`RESOLVED`, `resolved_bill_id`). Lưu lại mỗi khi `UNMATCHED`. |
| **3** | **Thiếu khóa đồng thời trên Bill & Tiền thừa (`overpaid`):** `TuitionService.java:141-162` không lock `TuitionBill` (`PESSIMISTIC_WRITE`), và nếu học viên chuyển dư tiền (`total > b.getAmount()`) vẫn chỉ đánh dấu `PAID` mà không cảnh báo Admin. | 2 giao dịch vào sát nhau có thể tính sai `sumByBill`; chuyển thừa không có ghi chú hoàn tiền. | Thêm `@Lock(LockModeType.PESSIMISTIC_WRITE)` khi query bill theo `transferContent`; kiểm tra `total.compareTo(b.getAmount()) > 0` để gửi thông báo/ghi nhận số tiền dư cần đối soát. |
| **4** | **`txnId` có thể null hoặc rỗng:** `BankWebhookController.java:46` lấy `id` hoặc `referenceCode` dưới dạng `String.valueOf(...)`; nếu webhook test thiếu `id` hoặc `id` bị trùng giữa `id` số và `referenceCode` thì dễ lọt kiểm tra trùng. | Có thể ghi nhận trùng giao dịch nếu `txnId` null. | Chuẩn hóa `txnId`: ưu tiên `"SEPAY_" + id`, fallback `referenceCode`; nếu cả 2 rỗng → vẫn lưu log `bank_unmatched_transactions` thay vì bỏ qua im lặng. |

**Snippet Java minh họa sửa `TuitionService.processBank`:**
```java
@Transactional
public String processBank(String txnId, String content, BigDecimal amount) {
    String cleanTxn = (txnId == null || txnId.isBlank()) ? null : txnId.trim();
    if (cleanTxn != null && paymentRepository.findByBankTxnId(cleanTxn).isPresent()) {
        return "DUPLICATE";
    }
    if (content == null || amount == null || amount.signum() <= 0) {
        saveUnmatched(cleanTxn, content, amount, "INVALID_PAYLOAD");
        return "UNMATCHED";
    }
    Matcher m = TOKEN.matcher(content.toUpperCase());
    while (m.find()) {
        TuitionBill b = billRepository.lockByTransferContent(m.group()).orElse(null);
        if (b == null) continue;
        if (b.getStatus() == TuitionStatus.PAID) {
            saveUnmatched(cleanTxn, content, amount, "ALREADY_PAID:" + b.getId());
            return "UNMATCHED";
        }
        try {
            pay(b, amount, PaymentMethod.VIETQR, cleanTxn, null);
            return "MATCHED";
        } catch (DataIntegrityViolationException ex) {
            // Trùng bank_txn_id do webhook bắn song song -> vẫn trả 200 DUPLICATE cho SePay
            return "DUPLICATE";
        }
    }
    saveUnmatched(cleanTxn, content, amount, "NO_MATCHING_BILL");
    return "UNMATCHED";
}
```

### 3.3 Android: Thiết kế màn hình Học phí (Student)
- **Danh sách hóa đơn (`TuitionFragment`):** Gọi `GET /api/tuition/bills`, nhóm theo trạng thái `Cần đóng` (`UNPAID` / `OVERDUE` — tô badge đỏ nếu quá hạn) và `Đã thanh toán` (`PAID` — bấm xem Biên lai qua `GET /api/tuition/receipts/{paymentId}`).
- **BottomSheet VietQR (`VietQrBottomSheet`):**
  1. Gọi `GET /api/tuition/bills/{id}/vietqr` → dùng **Glide** tải ảnh `qrImageUrl` (kèm placeholder & nút Thử lại).
  2. Hiển thị thông tin ngân hàng + **3 nút Sao chép** (`ClipboardManager` + Toast xác nhận): Số tài khoản, Số tiền, Nội dung chuyển khoản (`transferContent`).
  3. Nút **"Lưu ảnh QR"**: Tải bitmap qua Glide và lưu vào `MediaStore.Images.Media` (`Pictures/CeLeHub`) — không cần xin quyền `WRITE_EXTERNAL_STORAGE` trên Android 10+.
  4. **Polling trạng thái bill:** Dùng `Handler` / `ScheduledExecutorService` gọi lại `GET /api/tuition/bills` mỗi **4–5 giây** khi BottomSheet đang mở; ngay khi thấy bill chuyển sang `PAID` → dừng polling, đóng sheet, hiện dialog chúc mừng + mở biên lai. Dừng polling trong `onDismiss()`/`onDestroyView()`.

### 3.4 Web Admin CRUD: Phản biện, TanStack Query & Checklist triển khai

#### (1) Phản biện chiến lược lai (Xóa mềm khi có dữ liệu, Xóa cứng khi trống)
| Lỗ hổng của chiến lược lai hiện tại | Phân tích rủi ro | Khuyến nghị vá |
|---|---|---|
| **1. Bẫy `ON DELETE CASCADE` ở `courses` (`V1__init_schema.sql`)** | Bảng `lessons`, `enrollments`, `materials`, `assignments`, `quizzes`, `attendance_sessions` đều gắn `ON DELETE CASCADE` vào `courses(id)`! Nếu làm `DELETE /api/admin/courses/{id}` mà quên check đếm trước ở Java, xóa nhầm 1 lớp sẽ **bay sạch toàn bộ bài tập, lịch học, điểm danh** mà DB không hề ném 409! | **Bắt buộc** kiểm tra trong `CourseService.delete(id)`: chỉ cho xóa cứng khi `lessonCount == 0 && enrollmentCount == 0 && assignmentCount == 0 && quizCount == 0 && billCount == 0 && materialCount == 0`. Ngược lại trả `409 Conflict` yêu cầu dùng trạng thái `CLOSED`. |
| **2. Chưa phân biệt `LOCKED` (tạm khóa) vs `ARCHIVED/CLOSED` (nghỉ hẳn)** | User bị khóa vẫn nằm chung bộ đếm hoặc dễ nhầm với tài khoản bị đình chỉ kỷ luật. | Giữ `LOCKED` cho user tạm ngừng, thêm filter mặc định ẩn/tách nhóm `CLOSED` ở trang Lớp học. |
| **3. Dữ liệu "rỗng nghiệp vụ" nhưng có `notifications`/`device_tokens`** | Bảng `notifications` và `device_tokens` có `ON DELETE CASCADE` vào `users(id)` (`UserService.java:106`). Điều này ổn với user mới tạo nhầm, nhưng với user đã từng nhận thông báo lớp thì log thông báo sẽ mất. | Chấp nhận cho phép xóa user chưa có lớp/bài/điểm danh/học phí; với **Giảng viên** kiểm tra thêm `courseRepository.existsByTeacherId(id)` và `payrollItemRepository.existsByTeacherId(id)`. |
| **4. Rò rỉ file rác trên Supabase Storage khi xóa** | `UserService.deleteUser` có xóa avatar (`L122`), nhưng nếu sau này xóa lớp có tài liệu/bài nộp cần nhớ xóa file Storage sau khi commit DB. | Đảm bảo chỉ xóa file Storage **sau** `flush()` thành công để tránh xóa mất file nếu transaction rollback. |

#### (2) Có nên thêm TanStack Query (`@tanstack/react-query`)?
- **Khuyến nghị: CÓ (rất nên thêm ở Milestone 2).** Code hiện tại (`UserListPage.jsx`, `CourseDetailPage.jsx`, `FinancePage.jsx`) đang tự viết `useState` + `useEffect` + `fetch...()` rời rạc; khi mở rộng thêm sửa User, xóa lớp, Teacher Portal và Quiz Builder, việc đồng bộ state giữa Dashboard, bảng danh sách và Modal sẽ rất dễ bị stale data.
- **Mẫu Query Keys & Invalidation chuẩn:**
```javascript
// src/api/queryKeys.js
export const queryKeys = {
  users: (params) => ['users', params],
  userStats: ['users', 'stats'],
  courses: (params) => ['courses', params],
  course: (id) => ['courses', String(id)],
  courseLessons: (id) => ['courses', String(id), 'lessons'],
  timetable: (from, to) => ['lessons', 'timetable', from, to],
};

// Ví dụ hook mutation trong src/api/queries.js
export function useUpdateUser() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, data }) => adminApi.updateUser(id, data),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['users'] });
    },
  });
}

export function useDeleteCourse() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id) => courseApi.remove(id),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['courses'] });
      qc.invalidateQueries({ queryKey: ['lessons'] });
    },
  });
}
```

#### (3) Checklist từng bước API → UI cho các CRUD & Bug Web-Admin cần xử lý (Milestone 2)
1. **`PUT /api/admin/users/{id}` (Sửa thông tin User):**
   - **BE:** Tạo `UpdateUserRequest(fullName, email, phone, role?)` trong `user/dto/` → thêm `UserService.updateUser(Long id, UpdateUserRequest req)` (chặn sửa tài khoản `ADMIN`, check trùng email ignore-case trừ chính mình `existsByEmailIgnoreCaseAndIdNot`) → expose `@PutMapping("/{id}")` trong `AdminUserController.java`.
   - **Web `client.js`:** Thêm `updateUser: (id, data) => apiClient.put(\`/api/admin/users/${id}\`, data)`.
   - **Web UI (`UserFormModal.jsx`):** Refactor `CreateUserModal.jsx` thành `UserFormModal.jsx` dùng chung Create (`user == null`) & Edit (`user != null`), tương tự mẫu `CourseFormModal.jsx`. Khi Edit giữ nguyên role (hoặc khóa select role nếu đã có dữ liệu) và điền sẵn `fullName`, `email`, `phone`. Thêm nút icon Bút chì ở `UserListPage.jsx`.
2. **`DELETE /api/admin/courses/{id}` (Xóa lớp học an toàn):**
   - **BE:** Trong `CourseService.delete(Long id)` kiểm tra tuần tự: tồn tại lớp (`404`) → có `lessons` / `enrollments` / `materials` / `assignments` / `quizzes` / `tuitionBills` / `attendanceSessions` (`409 Conflict` kèm thông báo cụ thể lớp đang có dữ liệu gì, hướng dẫn chuyển sang `CLOSED`) → nếu trống hoàn toàn mới `courseRepository.delete(c)`. Expose `@DeleteMapping("/courses/{id}")` trong `AdminCourseController.java`.
   - **Web `client.js` & UI:** Thêm `courseApi.remove(id)`; thêm nút Xóa (với `ConfirmModal`) ở `CoursesPage.jsx` / `CourseDetailPage.jsx`.
3. **UI Đổi giảng viên rõ ràng:**
   - Hiện tại đổi GV bị giấu trong modal `Sửa lớp` (`CourseFormModal.jsx`). Cần thêm nút **`Đổi giảng viên`** ngay trên thẻ thông tin giảng viên ở `CourseDetailPage.jsx` mở modal gọn chỉ chọn GV mới (có thông báo backend sẽ tự kiểm tra trùng lịch dạy các buổi sắp tới và gửi thông báo cho GV mới).
4. **Dọn 5 lỗi thực tế mới phát hiện trong `web-admin/`:**
   - Xóa file thừa `web-admin/src/Modal.jsx` (mọi nơi đều đang import `src/components/Modal.jsx`).
   - Sửa `CreateUserModal.jsx`: đồng bộ `role` theo `defaultRole` bằng `useEffect`, và không đóng modal ngay khi `onSuccess` ở `App.jsx:66` & `UserListPage.jsx:132` để Admin còn nhìn thấy kết quả `createdResult` (mật khẩu tạm), đồng thời reload `DashboardPage` khi tạo user từ trang chủ.
   - Sửa `DashboardPage.jsx:97`: truyền đúng format `YY/MM` vào `highlight` của `BarChart` (khớp với `FinancePage.jsx:118-119`).
   - Bổ sung token `ink` và `brand-200`..`400` vào `tailwind.config` trong `web-admin/index.html` (hoặc chuyển sang Tailwind build chuẩn).
   - Xử lý chuông tĩnh trên `web-admin/src/components/Header.jsx:26-29` (bỏ chấm đỏ giả hoặc nối dữ liệu thật).

---

## Phần 4 — Đánh giá & Phân tích Định hướng Hiện tại

| Góc độ đánh giá | Nhận xét chi tiết |
|---|---|
| **1. Điểm mạnh kiến trúc** | Backend chia package theo domain rất sạch (`auth`, `user`, `course`, `assignment`, `quiz`, `attendance`, `leave`, `tuition`, `payroll`, `notification`), dùng Flyway migration bài bản, JWT + Role guard rõ ràng, đã tích hợp Supabase Storage, FCM và SePay/VietQR thực tế. |
| **2. Lệch pha tiến độ 3 tầng (Rủi ro lớn nhất)** | Backend đang đi trước Android quá xa (**BE ~95% vs Android ~45%**). Rất nhiều API hay đã viết xong ở BE (Điểm danh QR, Học phí VietQR, Bảng lương, Xin nghỉ/học bù, Quiz v1) nhưng trên Android vẫn là nút Toast. Nếu dồn quá nhiều vào Quiz v2 trước khi nối các màn Android đã có BE, app Android sẽ trông rời rạc khi chấm đồ án. |
| **3. Giữ 4 tab đáy + Chuông Home (01/12/2026)** | Hợp lý cho giao diện gọn: 4 tab cốt lõi (`Trang chủ`, `Khóa học`, `Bài tập`, `Cá nhân`), chuông ở Home (kèm badge số chưa đọc) & các tab khác mở thẳng `NotificationFragment` có 2 tab `Chung \| Lớp học`. Cần nhớ fix `popBackStack` khi đổi tab ở `MainActivity`. |
| **4. Song song Web Giáo viên & Đầy đủ Android GV** | **Ưu tiên chính vẫn là app Android có đủ 100% tính năng cho Giảng viên** (kể cả tạo/import/sửa Quiz & Kho Quiz). Song song đó, mở thêm Teacher Portal trên cùng dự án `web-admin` (dùng chung build Vite & API Backend, tách layout riêng cho `ADMIN` vs `TEACHER`) giúp GV soạn đề dài thuận tiện trên máy tính mà không tốn thêm hạ tầng deploy. |
| **5. Ý tưởng Kho Quiz (Admin share + GV clone)** | **Rất thực tế với trung tâm dạy thêm.** Cần giữ đúng nguyên tắc **Clone-on-assign** (không share trực tiếp cùng 1 `quiz_id` cho 2 lớp) để giữ toàn vẹn lịch sử làm bài và điểm số của từng lớp. |
| **6. Lộ trình Upload 3 định dạng chính (PDF để mở rộng sau)** | Chia **GĐ A (M4: Tay + Excel 14 cột + LaTeX `ex_test` + ảnh/ZIP)** → **GĐ B (M7: Word POI `.docx` theo mẫu)** → **Mở rộng sau khi có thời gian (PDF Gemini Flash AI + crop hình)**. Cách này giúp team hoàn thành 100% đồ án đúng hạn mà không bị sa lầy vào lỗi PDF/OMML. |

---

## Phần 5 — Thiết kế Giao diện & Danh mục Đầy đủ Chức năng Web Dual-Role (`ADMIN` vs `TEACHER`)

> **Lưu ý về màu sắc & thiết kế:** Bạn đã chốt tiêu chí **chuyên nghiệp, tối ưu, dễ dùng, bảng màu dịu mắt, và giao diện Giáo viên khác biệt rõ ràng so với Admin**. Bảng màu Academic Pastel dưới đây là **phương án gợi ý ban đầu** — màu sắc và style chi tiết sẽ được tinh chỉnh lại theo skill / gợi ý thiết kế web bạn cung cấp ở bước sau. Trước mắt, **Mục 5.4 liệt kê đầy đủ toàn bộ màn hình, chức năng và nút bấm của cả 2 Role** để team chốt trước.

### 5.1 Vấn đề CSS/Màu sắc hiện tại của `web-admin`
- `web-admin/index.html:20-28` đang định nghĩa `brand` là **Xanh dương (`#3b82f6` / `#2563eb`)** trong khi `web-admin/src/index.css:3-9` dùng nền **Tím (`#F5F5FB`)**, focus tím (`#7B61F0`), chữ bảng `#5B5880`!
- `App.jsx:50`, `Sidebar.jsx:65`, `ui.js` dùng class `text-ink` và nhiều file dùng `brand-200`/`300`/`400` nhưng trong `tailwind.config` của `index.html` **chưa hề định nghĩa các token này**, khiến trình duyệt rơi về màu mặc định không kiểm soát.

### 5.2 Bảng màu Academic Pastel Gợi ý (Ôn hòa, Học thuật, Dễ nhìn — chờ chốt theo design skill)

| Token / Vai trò | Mã Hex | Áp dụng cho | Cảm giác thị giác |
|---|---|---|---|
| **Canvas nền tổng** | `#F7F8FC` | `body` background | Trắng ngà ánh lam nhẹ, giảm chói mắt khi làm việc lâu |
| **Card / Surface** | `#FFFFFF` (viền `#E6E9F2`) | Thẻ thống kê, bảng, modal | Sạch sẽ, phân tách lớp rõ không cần bóng đổ gắt |
| **Ink (Chữ chính)** | `#1E2438` | Tiêu đề, số liệu chính | Xám than đậm ánh xanh (dịu hơn đen tuyền `#000`) |
| **Ink Muted (Chữ phụ)** | `#5E6782` | Mô tả, label bảng | Độ tương phản đạt chuẩn WCAG AA |
| **Brand Admin (Pastel Indigo)** | `#5B63D3` (hover `#4C53BE`, nhạt `#EEF0FD`, chữ nhấn `#3D44A3`) | Cổng **ADMIN**: nút chính, active sidebar, focus ring | Trang nhã, học thuật, gắn kết hài hòa với màu tím `#7B61F0` trên Mobile |
| **Brand Teacher (Pastel Sage Teal)** | `#2A8C82` (hover `#22756C`, nhạt `#E6F5F3`, chữ nhấn `#1D635C`) | Cổng **TEACHER**: nhận diện phân biệt ngay với Admin, tạo cảm giác thư thái khi soạn đề Quiz | Thanh lịch, thư giãn mắt cho giáo viên soạn thảo dài |
| **Badge Success (Mint Pastel)** | Nền `#E7F6EF`, Chữ `#1E6B4B`, Viền `#BFE7D4` | Đã nộp, Đã đóng tiền, ACTIVE, Đạt | Dịu mắt thay cho xanh lá chói |
| **Badge Warning (Butter Pastel)** | Nền `#FEF4E5`, Chữ `#9A5B13`, Viền `#F9DFB5` | Chờ chấm, Đang làm, Cận hạn | Ấm áp, dễ chú ý nhưng không gây căng thẳng |
| **Badge Danger (Dusty Rose Pastel)** | Nền `#FCECEF`, Chữ `#A3324B`, Viền `#F5C4CE` | Quá hạn, Đã khóa, Vắng, Xóa | Nhẹ nhàng hơn đỏ rực |
| **Badge Info / Quiz (Sky & Lavender Pastel)** | Sky `#EAF3FE`/`#245C9E`, Lavender `#F2ECFD`/`#5C3DA8` | Loại câu hỏi MCQ / Đúng-Sai / Trả lời ngắn, Quiz | Phân biệt trực quan 3 loại câu hỏi trên Web |

### 5.3 Nâng cấp UX & Kiến trúc 2 Giao diện Khác biệt (`ADMIN` vs `TEACHER`)
1. **Hệ thống Toast thông báo thống nhất** (thay cho `alert()` đang dùng ở `UserListPage.jsx:91`).
2. **Router/Layout tách 2 cổng trong 1 app Vite (`App.jsx` + `AuthContext.jsx`):**
   - **`ADMIN` Portal (Quản trị trung tâm):** Sidebar đầy đủ 11 mục nghiệp vụ, accent màu riêng (Indigo dịu mắt), focus vào bảng số liệu, quản lý vận hành, tài chính, phân quyền.
   - **`TEACHER` Portal (Cổng Giảng viên):** Khi đăng nhập bằng tài khoản `TEACHER`, giao diện chuyển hẳn sang **Workspace Giảng dạy tinh gọn** (accent màu tách biệt như Sage Teal dịu mắt, badge `"Cổng Giảng viên"` trên Header, Sidebar chỉ 5 mục chuyên môn, loại bỏ toàn bộ menu Tài chính/User/Broadcast của Admin; ưu tiên **Quiz Builder 2 cột: Soạn/Import bên trái ↔ Live Preview KaTeX bên phải**).

### 5.4 Danh mục Đầy đủ Màn hình, Chức năng & Nút bấm Web (2 Role)

#### A. Cổng `ADMIN` (Quản trị Trung tâm)
| Mục Sidebar | Chức năng chính | Các nút bấm & Thao tác trên màn hình | Trạng thái |
|---|---|---|---|
| **1. Tổng quan (Dashboard)** | Thống kê trung tâm, biểu đồ doanh thu 12 tháng, việc cần xử lý | `+ Thêm học viên`, `+ Thêm giảng viên`, link nhanh tới `Học phí quá hạn` / `Đơn xin nghỉ` | Đã có *(sửa bug highlight chart & CreateUser)* |
| **2. Học viên** | Quản lý danh sách, lọc trạng thái, tìm kiếm | `+ Thêm học viên`, `Nhập Excel`, `Tải mẫu .xlsx`, `Sửa [M2 mới]`, `Khóa / Mở khóa`, `Cấp lại MK tạm`, `Xóa` | Đã có *(thiếu Sửa User)* |
| **3. Giảng viên** | Quản lý danh sách GV, lọc trạng thái, tìm kiếm | `+ Thêm giảng viên`, `Nhập Excel`, `Tải mẫu .xlsx`, `Sửa [M2 mới]`, `Khóa / Mở khóa`, `Cấp lại MK tạm`, `Xóa` | Đã có *(thiếu Sửa User)* |
| **4. Lớp học & Chi tiết lớp** | DS lớp, tiến độ buổi dạy, 5 tab chi tiết (Tổng quan / Buổi học / HV / Bài tập / Tài liệu) | `+ Tạo lớp mới`, `Sửa lớp`, `Đổi giảng viên [M2 mới]`, `Xóa lớp [M2 mới - guard]`, `+ Thêm buổi`, `Sinh lịch lặp`, `Sửa buổi`, `Hủy buổi`, `+ Xếp học viên`, `Rút khỏi lớp`, `+ Đăng tài liệu`, `Xóa tài liệu` | Đã có *(thiếu Xóa lớp, nút Đổi GV riêng)* |
| **5. Thời khóa biểu** | Lưới lịch tuần theo phòng & ngày, cảnh báo trùng phòng/GV | `Tuần trước`, `Tuần này`, `Tuần sau`, lọc `Giảng viên`, bấm vào ô buổi học → `Sửa buổi` | Đã có |
| **6. Điểm danh** | Ma trận chuyên cần theo lớp & khoảng ngày, cảnh báo vắng >20% | Chọn `Lớp`, chọn `Từ ngày / Đến ngày`, `Xem ma trận` *(chỉ đọc)* | Đã có |
| **7. Xin nghỉ & Học bù** | Theo dõi đơn xin nghỉ/học bù toàn trung tâm | Lọc trạng thái (`Tất cả / Chờ duyệt / Đã duyệt / Từ chối`) *(chỉ đọc — GV duyệt trên app/Teacher Portal)* | Đã có |
| **8. Bài tập, Quiz & Kho đề** | Theo dõi tiến độ bài tập & phổ điểm Quiz; cấp quyền chia sẻ Kho Quiz | Lọc `Lớp`, tab `Tự luận` (`Xem bài nộp`), tab `Quiz` (`Xem phổ điểm & thống kê`), tab **`Kho Quiz [M4 mới]`** (`Xem trước`, `Cấp quyền GV` / `Thu hồi quyền`) | Đã có phần đọc *(thêm Kho Quiz M4)* |
| **9. Học phí & Tài chính** | Tổng quan tháng, biểu đồ 12 tháng, quản lý bill & đối soát SePay | Tab `Tổng quan` (chọn tháng, bấm lớp xem công nợ HV); Tab `Hóa đơn` (`+ Tạo bill`, `Gửi nhắc tháng`, `Xác nhận tiền mặt`, `Giả lập CK`, `Xóa bill`); Tab **`Giao dịch chưa khớp (Unmatched) [M2 mới]`** (`Đối soát thủ công / Gắn bill`) | Đã có *(thêm Unmatched M2)* |
| **10. Bảng lương GV** | Đặt đơn giá/giờ, tính lương theo buổi đã điểm danh, duyệt kỳ lương | Chọn `Tháng`, `Đặt đơn giá/giờ`, `Tính lương tháng`, `Xem chi tiết ca dạy`, `Duyệt bảng lương` | Đã có |
| **11. Gửi Thông báo** | Gửi thông báo chung kèm ảnh `<=5MB` tới toàn trung tâm / nhóm / 1 lớp | Chọn đối tượng (`ALL / STUDENTS / TEACHERS / COURSE`), `Chọn ảnh`, `Xóa ảnh`, `Gửi thông báo` *(mở rộng sau: Lịch sử đã gửi)* | Đã có |

#### B. Cổng `TEACHER` (Workspace Giảng viên — Giao diện riêng biệt, tinh gọn 5 mục)
| Mục Sidebar | Chức năng chính | Các nút bấm & Thao tác trên màn hình | Trạng thái |
|---|---|---|---|
| **1. Tổng quan Giảng viên** | Ca dạy hôm nay / sắp tới, bài tập chờ chấm, đơn nghỉ chờ duyệt | Nút nhanh `+ Tạo Quiz mới`, `Mở Kho Quiz`, bấm lớp → vào chi tiết lớp | Dự định làm *(M4)* |
| **2. Lớp học của tôi** | DS lớp mình phụ trách, danh sách HV, lịch dạy của lớp, tài liệu | `Xem chi tiết lớp`, `+ Đăng tài liệu`, `Xóa tài liệu`, xem tiến độ chuyên cần lớp | Dự định làm *(M4)* |
| **3. Quản lý Quiz & Bài tập** | Tạo/Sửa Quiz 3 dạng THPT + Live Preview KaTeX; Upload đa định dạng; Xuất bản & Xem kết quả | `+ Tạo Quiz thủ công` (chọn trọng số THPT + thêm câu MCQ/Đúng-Sai/Trả lời ngắn), `Import file` (`.xlsx` / `.tex` / `.docx`) + `Tải file mẫu` + `Upload ảnh/ZIP 2 bước`, màn **Preview / Edit** (`Sửa câu`, `Gắn ảnh`, `Lưu nháp`), `Xuất bản (Publish)`, `Xem kết quả & Phổ điểm`, `Clone sang lớp khác`, `Lưu vào Kho Quiz`, `Xóa Quiz`; xem bài tập tự luận lớp (`Xem bài nộp`) | Dự định làm *(M4)* |
| **4. Kho Quiz dùng chung** | Kho đề mẫu của bản thân và các đề được Admin chia sẻ từ GV khác | Tab `Đề của tôi` \| `Được chia sẻ`, lọc `Khối lớp / Môn học`, `Xem trước đề`, **`Giao cho lớp (Clone-on-assign)`** | Dự định làm *(M4)* |
| **5. Lịch dạy & Bảng lương** | Xem lịch dạy tuần của bản thân và phiếu lương tháng đã được Admin duyệt | Chọn `Tuần / Tháng`, xem chi tiết từng ca dạy & tổng thực nhận tháng | Dự định làm *(M4)* |

---

## Phần 6 — Lộ trình 7 Milestone & Phân chia Công việc

### 6.1 Lộ trình 7 Milestone (Có Gate Review)

| Milestone | Nội dung chính | Điều kiện thông qua (Gate Review) |
|---|---|---|
| **M1** | **Nền tảng Android & Đồng bộ hợp đồng (FCM đã xong):** Hoàn thiện `NotificationFragment` 2 tab (`Chung\|Lớp học`) mở từ **chuông Home & mọi màn**, `NotificationRouter` + `404`, `AuthInterceptor` `403`, fix `MainActivity` `popBackStack` (giữ 4 tab đáy), đồng bộ 3 Model còn thiếu (`AssignmentItem`, `HomeStudentResponse`, `HomeTeacherResponse`) + `ApiService`, Upload Avatar (`Glide`). | Bấm chuông ở bất kỳ màn nào mở Thông báo 2 tab; bấm push/tin lớp nhảy đúng màn; đổi avatar thành công; team test & duyệt OK. |
| **M2** | **Web Admin CRUD + Giao diện dịu mắt + TanStack Query + Vá SePay BE:** Vá 4 lỗi SePay (+ bảng `bank_unmatched_transactions`), thêm `PUT /api/admin/users/{id}` & `DELETE /api/admin/courses/{id}` (có guard chống cascade), cài `@tanstack/react-query`, `UserFormModal` dùng chung, UI đổi GV, sửa 5 bug Web-Admin + áp bảng màu dịu mắt & Toast. | Test webhook trùng & sai nội dung; test sửa user & chặn xóa lớp có dữ liệu; Web Admin đồng bộ màu sắc, không còn bug CreateUser/Chart. |
| **M3** | **Android Điểm danh QR/PIN + Học phí VietQR + Lương GV:** Màn Quét QR/PIN (HV), Chiếu QR/PIN live polling 3s & sửa tay (GV), Màn Học phí + VietQR BottomSheet (Glide, 3 nút copy, Lưu ảnh, Polling) + Biên lai (HV), Màn Lương tháng (GV). | GV chiếu QR → HV check-in realtime; HV mở VietQR → Admin `simulate-payment` → app tự cập nhật Đã đóng. |
| **M4** | **Web Teacher Portal & Quiz v2 (GĐ A: Tay + Excel + LaTeX + Kho Quiz):** `V7__quiz_question_types.sql`, 3 loại câu hỏi + trọng số THPT cấu hình, `QuizFileParser` + Import Excel 14 cột + Upload ảnh/ZIP 2 bước + **Parser LaTeX `.tex` (`ex_test`)** + Chặn publish thiếu ảnh, Kho Quiz (Admin share + GV clone-on-assign), mở đăng nhập `TEACHER` với giao diện riêng trên Web. | GV vào cổng riêng tạo/import đề 3 phần từ Excel & LaTeX có ảnh, test share & clone đề giữa các lớp; chấm điểm đúng chuẩn THPT. |
| **M5** | **Android Quiz Toàn diện (HV Làm bài + GV Tạo/Import/Kho Quiz) & Tab Bài tập gộp:** Đóng gói KaTeX offline `assets/katex/`. **Luồng HV (M5a):** Lobby + Player 3 dạng (Phần III 4 ô) + Review. **Luồng GV (M5b):** Tab Bài tập gộp `/api/teacher/tasks` + `graded`, **Quản lý Quiz đầy đủ trên Android** (`CreateEditQuizFragment` nhập tay 3 dạng, chọn file Import `.xlsx`/`.tex` + Upload ảnh/ZIP 2 bước, Preview KaTeX, Publish, `QuizBankFragment` clone-on-assign, `QuizResultsFragment`). | HV làm Quiz KaTeX mượt, chống thoát >2 lần, chấm đúng 3 phần; **GV tạo, import `.xlsx`/`.tex`, upload ảnh, clone từ Kho Quiz và xuất bản ngay trên app Android**. |
| **M6** | **Android Xin nghỉ/Học bù + Lịch trình lớp + Bảng điểm + Tài liệu tổng hợp:** Hoàn thiện toàn bộ tính năng còn thiếu để xóa sạch mọi nút Toast & `PlaceholderFragment`. | Zero Toast stub trên các tính năng chính; luồng xin nghỉ/duyệt & bảng điểm hoạt động trơn tru. |
| **M7** | **Word `.docx` Parser (GĐ B) + HTTPS Production & Bảo vệ:** Viết `QuizWordParser` (POI XWPF theo mẫu quy ước + đổi WMF/EMF→PNG), nối chọn file `.docx` trên cả Web GV lẫn **Android GV**, cấu hình HTTPS VPS & SePay thật, tắt cleartext Android, E2E test toàn hệ thống. | Import được đề `.docx` mẫu 3 phần có ảnh qua Preview/Edit trên cả Web & Android; app chạy HTTPS hoàn chỉnh sẵn sàng bảo vệ đồ án. |
| **Mở rộng sau** | *(Làm sau khi có thời gian, tạm chưa triển khai)* **Upload đề PDF (`Gemini 2.5 Flash` AI Parser) + Crop hình vẽ từ trang PDF (`PDFBox`)** + Trang Lịch sử Broadcast Web & Dọn ảnh mồ côi `existsByImageUrl`. | Không ảnh hưởng tiến độ bảo vệ đồ án; có thể cắm thêm vào `QuizFileParser` bất cứ lúc nào. |

### 6.2 Gợi ý Phân chia Công việc Android cho 2 Thành viên (Làm song song, ít xung đột Git)

> **Nguyên tắc chia:** Các API Backend cho Điểm danh (`M3a`), Học phí/Lương (`M3b`), Thông báo (`M1`), Xin nghỉ (`M6a`), Bảng điểm (`M6b`) **đều đã có sẵn 100%**. Hai thành viên có thể chạy **song song ngay từ Đợt 1** trên các module tách biệt và đảm bảo **đầy đủ 100% tính năng cho cả HV & GV trên Android** (đẩy tiến độ Android ~45% → 100%).

| Đợt | Thành viên 1 (Nền tảng · Thông báo · Điểm danh · Quiz GV · Nghỉ/Lịch) | Thành viên 2 (Học phí/Lương · Quiz HV & Kết quả · Bài tập GV · Điểm/Tài liệu) | Mức độ độc lập |
|---|---|---|---|
| **Đợt 1 (Song song ngay)** | **M1 — Nền tảng & Thông báo 2 tab:**<br>• Tách `NotificationFragment` 2 tab `Chung\|Lớp học` (giữ 4 tab đáy + `ChildHeader`)<br>• `GeneralNewsAdapter` 2 cột + zoom ảnh, `ClassNotificationAdapter` + vuốt xóa<br>• `NotificationRouter` + xử lý `404`, nối chuông ở `Courses`/`Assignments`/`TeacherAssignments`/`Profile`<br>• Fix `MainActivity` `popBackStack` 4 tab, `AuthInterceptor` `403`, đồng bộ 3 Model + `ApiService`, Upload Avatar (`Glide`) | **M3b — Học phí VietQR & Lương GV (BE đã sẵn sàng):**<br>• Màn Học phí HV (`TuitionFragment`: DS công nợ `UNPAID`/`OVERDUE`/`PAID`)<br>• `VietQrBottomSheet` (Glide QR, 3 nút copy, Lưu ảnh `MediaStore`, Polling 4–5s)<br>• Màn Biên lai thanh toán (`ReceiptDialog`/`Fragment`)<br>• Màn Lương tháng GV (`PayrollFragment`: chọn tháng, tổng nhận, chi tiết ca dạy) | **Độc lập ~95%** (chỉ hẹn nhau khi sửa `ApiService.java` và `HomeFragment.java`) |
| **Đợt 2 (Song song)** | **M3a + M5b — Điểm danh QR/PIN & Quản lý Quiz Giảng viên trên Android:**<br>• **M3a (Đầu đợt):** HV quét QR/nhập PIN + lịch sử; GV chiếu QR xoay 30s + PIN + Live polling 3s + sửa tay<br>• **M5b (Sau M4):** GV tạo/sửa Quiz thủ công 3 dạng (`CreateEditQuizFragment`), chọn file Import `.xlsx`/`.tex`/`.docx` + Upload ảnh/ZIP 2 bước (`OpenDocument`), Preview KaTeX & Publish, Kho Quiz (`QuizBankFragment` clone-on-assign) | **M5a — Android Quiz Player (HV), Kết quả & Tab Bài tập GV gộp:**<br>• Đóng gói KaTeX offline `assets/katex/` + Hybrid `TextView`/`WebView` (tạo helper dùng chung cho cả HV & GV)<br>• HV: `QuizLobbyFragment`, `QuizPlayerFragment` (3 dạng THPT + 4 ô Phần III + đồng hồ server + anti-cheat `exitCount`), `QuizReviewFragment`<br>• GV: Tab Bài tập gộp `/api/teacher/tasks` + `graded` + `QuizResultsFragment` (phổ điểm & thống kê) | **Độc lập ~90%** *(TV2 cung cấp KaTeX WebView helper để TV1 tái dùng cho màn Preview GV)* |
| **Đợt 3 (Song song)** | **M6a — Xin nghỉ/Học bù & Lịch trình lớp:**<br>• Thêm tab Lịch trình trong `CourseDetailFragment` (`GET /api/courses/{id}/lessons`)<br>• HV: Chọn buổi xin nghỉ → gợi ý lớp bù còn chỗ → gửi đơn<br>• GV: Danh sách đơn nghỉ → Duyệt / Từ chối | **M6b — Hồ sơ Bảng điểm & Tài liệu tổng hợp:**<br>• `GradesFragment` (`GET /api/me/grades` — thay `PlaceholderFragment` ở Profile & `tileGrades` ở Home)<br>• `AllMaterialsFragment` (`tileDocs` — gom tài liệu từ các lớp đang học để tìm/mở nhanh) | **Độc lập ~95%** |

**6 File dùng chung cần quy ước hẹn nhau trước khi commit/merge (tránh Git conflict):**
1. `ApiService.java` — mỗi người thêm endpoint mới theo nhóm comment riêng (Thông báo/Điểm danh/Nghỉ vs Tài chính/Quiz/Điểm).
2. `HomeFragment.java` — thống nhất ai mở khóa `tile*` nào thì chỉ sửa đúng dòng `tile*` đó (`tileAttendance` / `tileTuition` / `tileQuiz` / `tileGrades` / `tileDocs`).
3. `MainActivity.java` — TV1 sửa `popBackStack` và `handlePushIntent` ở Đợt 1; xong mới nối thêm route nếu cần.
4. `NotificationRouter.java` — TV1 tạo khung ở Đợt 1 (chừa sẵn case `TUITION`, `PAYROLL`, `QUIZ`, `LEAVE`); TV2 chỉ điền class Fragment của mình vào case tương ứng.
5. `res/values/strings.xml` & `res/values/colors.xml` — đặt prefix rõ theo màn hình (`att_`, `tuition_`, `quiz_`, `leave_`, `grades_`).

---

## Phần 7 — Bản đồ Luồng Code & Các File Ảnh hưởng nhau khi Chỉnh sửa

> Mục đích: Khi bất kỳ thành viên nào sửa 1 chức năng/bảng/API/DTO, tra bảng dưới đây để kiểm tra **toàn bộ các file có liên quan chéo** ở Backend, Web và Android — tránh sửa thiếu gây lệch contract hoặc lỗi âm thầm.

### 7.1 Các Hub lõi có bán kính ảnh hưởng lớn nhất
- **Backend:**
  - `User` / `UserRepository` → gần như **mọi module** (`Auth`, `Course.teacher`, `Enrollment`, `Material`, `Submission`, `QuizAttempt`, `Attendance`, `LeaveRequest`, `Tuition`, `PayrollService`, `HomeService`, `Notification`).
  - `CourseService.requireAccess()` & `requireTeacherOf()` → hàng rào phân quyền trung tâm cho `LessonService`, `MaterialService`, `EnrollmentService`, `AssignmentService`, `QuizService`, `AttendanceService`, `AttendanceReportService`, `LeaveService`, `TuitionService`.
  - `Lesson` / `LessonRepository` → liên kết chéo `CourseService` (đếm buổi đã dạy), `LessonController` (lịch học + gộp học bù), `HomeService` (ca tiếp theo), `ProfileService`, `AttendanceService` (tự nối buổi học & tính đi trễ), `LeaveService` (xin nghỉ/bù), `PayrollService` (raw SQL `JdbcTemplate` tính giờ dạy).
  - `NotificationService` → `PushService` → `DeviceTokenRepository` → hầu hết service nghiệp vụ đều gọi để bắn thông báo + FCM.
  - `StorageService` (`SupabaseStorageService` / `LocalStorageService`) & `UploadValidator` → dùng chung bởi `UserService` (avatars), `MaterialService`, `AssignmentService`, `AdminNotificationController`, `QuizExcelService` / `UserImportService`.
- **Android:** `MainActivity.java` (4 tab + push intent), `SessionManager.java` (token + role), `AuthInterceptor.java` (header + 401/403), `ApiService.java` (tất cả DTO `Model/*`).
- **Web (`web-admin/`):** `src/context/AuthContext.jsx` (guard role + session), `src/api/client.js` (Axios + 401 redirect), `src/App.jsx` (layout + tab routing).

### 7.2 Ma trận Ảnh hưởng theo 8 Luồng Nghiệp vụ Chính

| # | Luồng nghiệp vụ | Backend (`backend/...`) | Web (`web-admin/src/...`) | Android (`android/celehub/...`) | Lưu ý dây chuyền dễ sót khi sửa |
|---|---|---|---|---|---|
| **1** | **Auth, JWT, Role & Đổi MK lần đầu** | `SecurityConfig.java`, `JwtAuthFilter.java`, `AuthController.java`, `AuthService.java`, `PasswordResetService.java`, `User.java`, `V2__password_reset.sql` | `context/AuthContext.jsx`, `pages/LoginPage.jsx`, `api/client.js` | `API/AuthInterceptor.java`, `Data/SessionManager.java`, `Activity/SplashActivity.java`, `LoginActivity.java`, `ResetPasswordActivity.java`, `ForgotPasswordActivity.java`, `OtpActivity.java`, `Fragment/ChangePasswordFragment.java` | `JwtAuthFilter` đọc lại DB mỗi request và trả `403` cho mọi endpoint ngoài `/api/auth/` nếu `must_change_password = true`. Sửa field `UserDto` phải khớp cả `AuthResponse` Web & Android. |
| **2** | **Navigation 4 Tab, Chuông Thông báo & FCM** | `NotificationController.java`, `AdminNotificationController.java`, `DeviceController.java`, `NotificationService.java`, `PushService.java`, `ReminderService.java`, `V5__ui_revision.sql` | `pages/BroadcastPage.jsx`, `components/Header.jsx` *(chuông tĩnh)*, `api/client.js` (`notificationApi`) | `res/menu/bottom_nav_menu.xml`, `Activity/MainActivity.java`, `Service/CeLeHubMessagingService.java`, `Fragment/NotificationFragment.java`, `NotificationDetailFragment.java`, `HomeFragment.java`, `CoursesFragment.java`, `AssignmentsFragment.java`, `TeacherAssignmentsFragment.java`, `ProfileFragment.java`, `Model/NotificationItem.java`, `RegisterDeviceRequest.java`, `API/ApiService.java` | Thêm `refType` mới trên BE bắt buộc cập nhật `NotificationRouter` / `MainActivity.handlePushIntent` / `NotificationDetailFragment`. Đổi API `/api/notifications` phải kiểm tra cả `HomeFragment` (badge chuông), 3 nút chuông tab khác, và `ProfileFragment.logout()` (hủy FCM token). |
| **3** | **Lớp học, Buổi học (`Lesson`), Lịch & Tài liệu** | `AdminCourseController.java`, `CourseController.java`, `LessonController.java`, `MaterialController.java`, `CourseService.java`, `EnrollmentService.java`, `LessonService.java`, `MaterialService.java`, `V1__init_schema.sql` | `pages/CoursesPage.jsx`, `CourseDetailPage.jsx`, `TimetablePage.jsx`, `components/CourseFormModal.jsx`, `LessonFormModal.jsx`, `GenerateLessonsModal.jsx`, `EnrollStudentsModal.jsx`, `MaterialFormModal.jsx` | `Fragment/CoursesFragment.java`, `CourseDetailFragment.java`, `CreateMaterialFragment.java`, `ScheduleFragment.java`, `HomeFragment.java` (`nextLesson`), `Adapter/CourseAdapter.java`, `Model/CourseItem.java`, `LessonItem.java`, `LessonSummary.java`, `MaterialItem.java` | **Cảnh báo `V1`:** `courses` có `ON DELETE CASCADE` xuống nhiều bảng! Sửa `Lesson` (hủy/đổi giờ) ảnh hưởng trực tiếp tới `ScheduleFragment` (có gộp học bù), `AttendanceService` (auto-link buổi), và `PayrollService` (raw SQL tính giờ dạy). |
| **4** | **Bài tập Tự luận & Feed Việc gộp (`ESSAY` + `QUIZ`)** | `AssignmentController.java`, `AssignmentService.java`, `TeacherTaskController.java`, `TeacherTaskService.java`, `HomeService.java`, `GradesService.java`, `ReminderService.java` | `pages/AssignmentsPage.jsx`, `CourseDetailPage.jsx`, `components/SubmissionsModal.jsx` | `Fragment/AssignmentsFragment.java`, `AssignmentDetailFragment.java`, `AssignmentSubmitFragment.java`, `TeacherAssignmentsFragment.java`, `TeacherAssignmentDetailFragment.java`, `CreateAssignmentFragment.java`, `EditAssignmentFragment.java`, `GradeSubmissionFragment.java`, `HomeFragment.java`, `Model/AssignmentItem.java`, `SubmissionItem.java`, `TaskItem.java` | `/api/assignments/mine`, `/api/teacher/tasks`, `/api/home/*` và `/api/me/grades` **đều gộp dữ liệu từ cả `assignments` và `quizzes`**. Sửa `AssignmentDto` hoặc flag `graded` phải rà lại `AssignmentService`, `TeacherTaskService`, `GradesService`, `ReminderService` và `AssignmentItem.java`. |
| **5** | **Quiz v1 → Quiz v2, Upload Đa Định Dạng & Kho Quiz** | `QuizController.java`, `QuizService.java`, `QuizExcelService.java`, *(mới)* `QuizFileParser` / `QuizLatexParser` / `QuizWordParser` *(và `QuizPdfAiParser` mở rộng sau)*, `QuizAutoSubmitJob.java`, `QuizDtos.java`, `Quiz.java`, `Question.java`, `QuestionOption.java`, `QuizAttempt.java`, `StudentAnswer.java`, `StudentAnswerRepository.java`, *(mới)* `V7__quiz_question_types.sql` | `pages/AssignmentsPage.jsx`, `components/QuizResultsModal.jsx`, *(mới)* Quiz Builder, Preview/Edit KaTeX, Kho Quiz, Sidebar/Router `TEACHER` | `HomeFragment.java` (`openTask` + `tileQuiz`), `MainActivity.java` & `NotificationDetailFragment.java` (`refType=QUIZ`), *(mới - HV)* `QuizLobbyFragment`, `QuizPlayerFragment`, `QuizReviewFragment`, *(mới - GV)* `CreateEditQuizFragment`, `QuizBankFragment`, `QuizResultsFragment`, `assets/katex/` | Thay đổi schema `questions`/`question_options`/`student_answers` ảnh hưởng dây chuyền: `QuizService` (`saveQuestions`, `start/running`, `saveAnswer`, `grade`, `review`, `results`), `StudentAnswerRepository.questionStats` (JPQL join), `GradesService` (raw SQL), `QuizResultsModal.jsx`, `AssignmentItem.java` và cả UI Quiz HV & GV trên Android. Parser Excel/LaTeX/Word tách qua `QuizFileParser` thì **không ảnh hưởng** các module ngoài Quiz. |
| **6** | **Điểm danh QR/PIN & Xin nghỉ / Học bù** | `AttendanceController.java`, `AttendanceService.java`, `AttendanceStatsService.java`, `AttendanceReportService.java`, `LeaveController.java`, `LeaveService.java`, `LessonController.java` | `pages/AttendancePage.jsx`, `pages/LeavePage.jsx` | *(mới ở M3/M6)* Check-in QR/PIN, GV chiếu QR live, Xin nghỉ/Duyệt; `HomeStudentResponse` (`attendance`), `HomeTeacherResponse` (`pendingLeaveCount`), `ScheduleFragment` (nhận buổi bù từ `/api/lessons`) | Đổi trạng thái `AttendanceSession`/`AttendanceRecord` ảnh hưởng ngay tới `PayrollService` (chỉ tính công buổi có phiên điểm danh), `HomeService` (tỷ lệ chuyên cần), và `AttendancePage.jsx` (>20% vắng). Duyệt `LeaveRequest` ảnh hưởng `LessonController` & quyền check-in của `AttendanceService`. |
| **7** | **Học phí VietQR, SePay Webhook & Tài chính** | `AdminFinanceController.java`, `BankWebhookController.java`, `TuitionController.java`, `TuitionService.java`, `FinanceQueryService.java`, `TuitionReminderService.java`, `application.yml` (`app.bank.*`) | `pages/FinancePage.jsx`, `DashboardPage.jsx`, `components/CreateBillsModal.jsx`, `BarChart.jsx` | *(mới ở M3)* `TuitionFragment`, `VietQrBottomSheet`; `NotificationItem` (`refType=TUITION`) | Đổi format mã `transferContent` (`HP{sid}C{cid}T{4char}`) phải sửa đồng bộ regex `TOKEN` trong `TuitionService` và test lại webhook SePay (`/api/webhooks/bank`). Đổi cấu trúc `FinanceDtos` ảnh hưởng cả `FinancePage.jsx` lẫn `DashboardPage.jsx`. |
| **8** | **Quản trị User, Hồ sơ cá nhân & Lương GV** | `AdminUserController.java`, `AdminUserImportController.java`, `UserController.java`, `UserService.java`, `UserImportService.java`, `ProfileService.java`, `PayrollController.java`, `PayrollService.java`, `V6__attendance_leave_tuition_payroll.sql` | `pages/UserListPage.jsx`, `DashboardPage.jsx`, `PayrollPage.jsx`, `components/CreateUserModal.jsx`, `ImportUsersModal.jsx`, `ResetPasswordModal.jsx` | `Fragment/ProfileFragment.java`, `EditProfileFragment.java`, `SessionManager.java`, `Model/UserDto.java`, *(mới ở M3)* `PayrollFragment` | `PayrollService` dùng **raw SQL (`JdbcTemplate`)** nối `lessons` + `attendance_sessions` + `teacher_rates` (`V6`), nên không có JPA Entity — sửa tên cột ở migration/Lesson/Attendance phải kiểm tra lại SQL trong `PayrollService.java` & `GradesService.java`. |

### 7.3 Checklist 5 bước kiểm tra nhanh trước khi sửa code
1. **Đổi DB / Migration?** → Kiểm tra không chỉ JPA `@Entity` mà cả **raw SQL (`JdbcTemplate`)** trong `PayrollService`, `GradesService`, `ReminderService`, `TuitionReminderService` và JPQL trong `StudentAnswerRepository`.
2. **Đổi DTO Backend?** → Rà cùng lúc `client.js` + page/modal Web **và** `Model/*.java` + `ApiService.java` trên Android (đặc biệt `AssignmentDto`, `Home*Response`, `UserDto`, `NotificationDto`).
3. **Đổi `refType` / Notification / Push?** → Kiểm tra `NotificationService`, `PushService`, `CeLeHubMessagingService`, `MainActivity.handlePushIntent`, `NotificationDetailFragment` / `NotificationRouter`.
4. **Đổi URL/Config Upload/Bảo mật?** → Kiểm tra `application.yml`, `nginx.conf` (`client_max_body_size 25m`), `UploadValidator.java`, `web-admin/.env`, `ApiClient.java`, `network_security_config.xml`.
5. **Đưa code từ worktree `repo-ai` sang repo chính?** → Đối chiếu theo [WORKFLOW_REPO_AI.md](../../WORKFLOW_REPO_AI.md), chạy `git diff --stat main..huy/work` & `git merge --squash huy/work` tại repo chính và kiểm tra không có file agent-only lọt vào commit.

---

## Phụ lục — Danh sách Tài liệu Chuẩn trong Repo

1. `docs/CELEHUB_MASTER_PLAN_AND_HANDOFF.md` — Tài liệu tổng hợp kiểm toán, thiết kế kỹ thuật (Quiz v2 + Upload 3 định dạng chính, PDF để mở rộng sau, Thông báo qua chuông Home + FCM, SePay, CRUD, Web Dual-Role `ADMIN` vs `TEACHER`), lộ trình M1–M7, phân chia Android 2 thành viên và **Bản đồ Luồng Code & File Ảnh hưởng nhau** (cập nhật 01/12/2026).
2. `docs/CELEHUB_CHECKLIST_AND_ROADMAP.xlsx` — Workbook Excel **7 sheet** (`1_Checklist_TinhNang`, `2_DoiChieu_API`, `3_Android_ManHinh_BoSung`, `4_Quiz_SePay_CRUD_UI`, `5_LoTrinh_Va_BanGiao`, `6_KeHoach_ThongBao_FCM`, `7_PhanChia_Android_Va_Web`) đã đồng bộ ngày **01/12/2026** khớp hoàn toàn với bản `.md` này.
3. `docs/V5_CHANGES.md`, `docs/FIREBASE_GUIDE.md`, `docs/CELEHUB_VIVA_GUIDE.md`, `docs/api-requests.http` — Tài liệu kỹ thuật bổ trợ giữ lại trong `docs/`.
4. Các tài liệu cũ không còn dùng đã được lưu trữ tách riêng ngoài repo chính (trong thư mục `old/` ở máy local).
5. **Cài đặt Firebase Android khi clone mới (`google-services.json`):** File `repo-ai/android/celehub/app/google-services.json` được loại trừ khỏi Git trong `.gitignore` để bảo mật. Thành viên mới clone repo về cần xin file `google-services.json` của dự án qua kênh nội bộ và đặt vào đúng `repo-ai/android/celehub/app/google-services.json` trước khi chạy `./gradlew assembleDebug`.

---

## Phần 8 — Nhật ký Bàn giao Theo Phase (Handoff Log)

### Phase P1 — Backend Tiền đề (`SePay` · `User/Course CRUD` · `Pipeline Ảnh` · `Broadcast Logs` · `Tests`) *(Đã kiểm chứng — 02/12/2026)*
- **Đã xây dựng:**
  - **Flyway & Đối soát SePay (`V7__bank_reconciliation.sql`):** Tạo bảng `bank_unmatched_transactions` (kèm index `idx_unmatched_status` & RLS). Vá 4 lỗi SePay webhook: `BankWebhookController` chuẩn hóa `txnId` (`SEPAY_<id>` / fallback `referenceCode`) và bắt `DataIntegrityViolationException` bên ngoài `@Transactional` để trả `{"success": true, "result": "DUPLICATE"}`; tách bean riêng `UnmatchedLogService` (`@Transactional(propagation = Propagation.REQUIRES_NEW)` + `insertIgnoreDuplicate` `ON CONFLICT (bank_txn_id) DO NOTHING`); `TuitionBillRepository` thêm `PESSIMISTIC_WRITE` (`findByTransferContentForUpdate`, `findByIdForUpdate`); `TuitionService.pay(...)` phát hiện `overpaid` và gửi thông báo cho học viên cùng toàn bộ `ADMIN`. Bổ sung 3 API đối soát tại `AdminFinanceController`: `GET /api/admin/tuition/unmatched`, `POST /api/admin/tuition/unmatched/{id}/resolve`, `POST /api/admin/tuition/unmatched/{id}/ignore`.
  - **User & Course CRUD:** Thêm `PUT /api/admin/users/{id}` (`UpdateUserRequest`: cấm sửa `ADMIN` → `403`, kiểm tra trùng email `existsByEmailIgnoreCaseAndIdNot` → `409`, không đổi `role`) và `DELETE /api/admin/courses/{id}` có guard đếm 8 bảng con (`lessons`, `enrollments`, `materials`, `assignments`, `quizzes`, `tuition_bills`, `attendance_sessions`, `leave_requests`) trả `409 Conflict` kèm chi tiết số lượng dữ liệu nếu chưa rỗng.
  - **Pipeline Xử lý Ảnh (`ImageProcessor`) & Storage:** Thêm `thumbnailator:0.4.20` và `imageio-webp:3.12.0` vào `pom.xml`, bổ sung `StorageService.uploadBytes(...)` ở `LocalStorageService` và `SupabaseStorageService`. Xây dựng `ImageProcessor` kiểm tra metadata `<= 25MP` trước khi decode, xử lý tuần tự, giữ đúng chiều EXIF, không phóng to ảnh nhỏ, xuất JPEG `0.85` cho ảnh không alpha (`NOTIFICATION`, `AVATAR`) và giữ PNG cho `QUIZ` (PNG hoặc WEBP có alpha). Tích hợp vào `AdminNotificationController.broadcastWithImage` và `UserService.updateAvatar`.
  - **Broadcast Logs & Kích thước ảnh thông báo (`V8__media_and_broadcast_logs.sql`):** Thêm `image_width`, `image_height` vào `notifications` & `NotificationDto`; tạo bảng `broadcast_logs` (`BroadcastLog`, `BroadcastLogRepository`, `BroadcastLogDto`), lưu log mỗi lần Admin broadcast và mở `GET /api/admin/notifications/broadcasts?page=0&size=20`.
  - **Bộ Test JUnit5 + Mockito (`src/test/`):** Khởi tạo 4 test suite (`BankWebhookAndTuitionTest`, `ImageProcessorTest`, `CourseDeleteGuardTest`, `UserUpdateTest`) — tổng 18 test cases, cấu hình `maven-dependency-plugin` + `maven-surefire-plugin` `-javaagent:${net.bytebuddy:byte-buddy-agent:jar}` cho Java 21.
- **File chính đã tạo / sửa (`backend/`):**
  - `pom.xml`, `Dockerfile`, `src/main/resources/application.yml`
  - `src/main/resources/db/migration/V7__bank_reconciliation.sql`, `V8__media_and_broadcast_logs.sql` *(giữ nguyên `V1`..`V6`)*
  - `tuition/`: `BankUnmatchedTransaction.java`, `BankUnmatchedTransactionRepository.java`, `UnmatchedStatus.java`, `UnmatchedTxnDto.java`, `UnmatchedLogService.java`, `BankWebhookController.java`, `TuitionBillRepository.java`, `TuitionDtos.java`, `TuitionService.java`, `AdminFinanceController.java`
  - `user/`: `dto/UpdateUserRequest.java`, `UserRepository.java`, `UserService.java`, `AdminUserController.java`
  - `course/`: `CourseService.java`, `AdminCourseController.java`, và thêm `countByCourseId` tại `AssignmentRepository`, `AttendanceSessionRepository`, `EnrollmentRepository`, `LessonRepository`, `MaterialRepository`, `LeaveRequestRepository`, `QuizRepository`, `TuitionBillRepository`
  - `storage/`: `ImageProcessor.java`, `StorageService.java`, `LocalStorageService.java`, `SupabaseStorageService.java`
  - `notification/`: `Notification.java`, `dto/NotificationDto.java`, `BroadcastLog.java`, `BroadcastLogRepository.java`, `dto/BroadcastLogDto.java`, `NotificationService.java`, `AdminNotificationController.java`
  - `src/test/java/com/celehub/backend/`: `tuition/BankWebhookAndTuitionTest.java`, `storage/ImageProcessorTest.java`, `course/CourseDeleteGuardTest.java`, `user/UserUpdateTest.java`
- **Kết quả kiểm tra độc lập:**
  - `mvn -o -q -DskipTests "-Daether.syncContext.named.factory=rwlock-local" package` exit 0.
  - `mvn -o "-Daether.syncContext.named.factory=rwlock-local" test` PASS 18/18 (`CourseDeleteGuardTest` 2, `ImageProcessorTest` 7, `BankWebhookAndTuitionTest` 6, `UserUpdateTest` 3; 0 failures, 0 errors, 0 skipped).
  - Xác nhận `V1`..`V6` không bị sửa đổi và không có file agent lọt vào `repo-ai/`.
- **Ghi chú bàn giao cho P3, P4, P5 & P7:**
  - **Mở khóa P7 (Android fix scale ảnh):** `NotificationDto` đã trả thêm `imageWidth`, `imageHeight` (nullable — Android xử lý `fitCenter` kèm fallback khi null với ảnh cũ).
  - **Mở khóa P4 (Backend Quiz v2):** Flyway kế tiếp bắt buộc là `V9__quiz_v2.sql`; tái sử dụng `ImageProcessor.ImageProfile.QUIZ` và `StorageService.uploadBytes(...)` cho ảnh câu hỏi/đáp án.
  - **Lưu ý hợp đồng DTO cho Web P3 (`web-admin/src/api/types.ts`):** Backend thực tế trả `UnmatchedTxnDto.resolvedById` (không phải `resolvedBy`) và `BroadcastLogDto.sentById` (không phải `sentBy`). Khi port `FinancePage` & `BroadcastPage` ở P3 cần đồng bộ lại 2 tên field này trong `types.ts`.

### Phase P2 — Nền tảng Web Portal Mới (`TypeScript` + `shadcn/ui` + `TanStack Query` + `2 Portal`) *(Đã kiểm chứng — 02/12/2026)*
- **Đã xây dựng:**
  - Bảo tồn mã nguồn cũ tại `web-admin/src_legacy/` (đã exclude khỏi `tsconfig.app.json`) để phục vụ đối chiếu khi port ở P3; xóa bỏ Tailwind CDN & Google Fonts CDN trong `web-admin/index.html`, chuyển sang `@fontsource-variable/inter`, `@fontsource-variable/plus-jakarta-sans`, `@fontsource/be-vietnam-pro`.
  - Dựng nền tảng React 18.3.1 + TypeScript 5.7 + Vite 6 + Tailwind CSS v4 (`@tailwindcss/vite`) + TanStack Query v5 + React Router v7 + React Hook Form + Zod + KaTeX + Recharts + `qrcode.react`.
  - Thiết lập 2 bộ design token tách biệt trong `src/styles/globals.css`: `[data-portal="admin"]` (*Editorial Mono*: nền `#FAFAFA`, primary `#18181B`, font Plus Jakarta Sans / Inter) và `[data-portal="teacher"]` (*Warm Studio*: nền `#F7F5F0`, primary `#0F5F57`, font Be Vietnam Pro) kèm `@media (prefers-reduced-motion: reduce)`.
  - Hoàn thiện tầng API (`src/api/http.ts`, `src/api/types.ts`, `src/api/query-keys.ts`, 10 module trong `src/api/endpoints/`): tự động gắn Bearer token, điều hướng `/login` khi `401`, điều hướng `/change-password?forced=1` khi `403` chứa `"đổi mật khẩu"`.
  - Hoàn thiện xác thực & phân quyền (`src/auth/AuthProvider.tsx`, `RequireRole.tsx`, `LoginPage.tsx`, `ChangePasswordPage.tsx`, `ForgotPasswordPage.tsx`): chặn `STUDENT` đăng nhập web với thông báo tiếng Việt, ép đổi mật khẩu tạm lần đầu, điều hướng đúng portal `ADMIN` (`/admin`) vs `TEACHER` (`/teacher`).
  - Dựng 2 layout riêng biệt (`AdminLayout` + `AdminSidebar` 248px + marquee/popover cảnh báo thật; `TeacherLayout` + `TeacherTopNav` ngang 6 mục + badge thông báo) cùng 28 component `src/components/ui/*`, 12 component dùng chung `src/components/shared/*` (gồm `PhoneImagePreview` khung 360px `object-contain` và `MathText` KaTeX), và các route placeholder sẵn sàng cho P3/P5.
- **File chính đã tạo / sửa (`web-admin/`):**
  - `index.html`, `package.json`, `package-lock.json`, `vite.config.ts`, `tsconfig.json`, `tsconfig.app.json`, `tsconfig.node.json`, `components.json`, `.gitignore`
  - `src_legacy/**` (di chuyển từ `src/**` cũ)
  - `src/main.tsx`, `src/vite-env.d.ts`, `src/styles/globals.css`, `src/lib/{cn,format,month}.ts`
  - `src/app/{providers,query-client,router}.tsx`
  - `src/api/{http,types,query-keys}.ts`, `src/api/endpoints/{auth,users,courses,finance,payroll,attendance,leave,assessments,notifications,teacher}.ts`
  - `src/auth/{AuthProvider,RequireRole,LoginPage,ChangePasswordPage,ForgotPasswordPage}.tsx`
  - `src/components/ui/*` (28 primitives), `src/components/shared/{ConfirmDialog,DataTable,DateText,EmptyState,ErrorState,FileDropzone,MathText,MoneyText,PageHeader,PhoneImagePreview,StatCard,StatusBadge}.tsx`
  - `src/portals/admin/{AdminLayout,AdminSidebar,nav}.ts[x]`, `src/portals/admin/pages/AdminPlaceholderPage.tsx`
  - `src/portals/teacher/{TeacherLayout,TeacherTopNav,nav}.ts[x]`, `src/portals/teacher/pages/TeacherPlaceholderPage.tsx`
- **Kết quả kiểm tra độc lập:**
  - `npm --prefix repo-ai\web-admin run build` (`tsc -b && vite build`) pass 0 lỗi (exit code 0, `dist/` built trong 5.58s).
  - Không có `TODO`, `alert()`, `confirm()` trong `web-admin/src/`, không có file agent nào lọt vào `repo-ai/`.
  - *Lưu ý:* Chưa kiểm thử runtime `npm run dev` với backend live (sẽ kiểm thử end-to-end khi ghép các trang thật ở P3/P5).
- **Ghi chú bàn giao cho P3 & P5:**
  - P3 port toàn bộ trang Admin vào `src/portals/admin/pages/` (tham khảo logic cũ ở `src_legacy/`, xóa `src_legacy/` sau khi hoàn tất P3) và gắn route thật vào `src/app/router.tsx`.
  - P5 dựng Teacher Portal vào `src/portals/teacher/pages/` tái sử dụng `MathText`, `PhoneImagePreview`, `DataTable`, `ConfirmDialog` và các hook/endpoints đã khai báo sẵn trong `src/api/endpoints/teacher.ts` & `assessments.ts`.

### Phase P7 — Fix Scale Ảnh & Zoom trên Android (`android/celehub`) *(Đã kiểm chứng — 02/12/2026)*
- **Đã xây dựng:**
  - Cập nhật `NotificationItem.java` thêm 2 field nullable `imageWidth`, `imageHeight` (+ getters) khớp `NotificationDto` từ P1; cập nhật `NotificationDetailFragment.java` truyền `ARG_IMAGE_W` / `ARG_IMAGE_H` (`-1` nếu null), giới hạn `maxHeight` 70% chiều cao màn hình, gọi `ImageDisplay.bindFit(...)` và gắn sự kiện chạm mở `ImageViewerDialogFragment` (trên cả ảnh và `tvZoomHint`).
  - Sửa `fragment_notification_detail.xml`: đổi `scaleType="centerCrop"` → `scaleType="fitCenter"`, giữ `layout_height="wrap_content"` + `adjustViewBounds="true"`, thêm `tvZoomHint` `"Chạm vào ảnh để phóng to"`.
  - Tạo `Util/ImageDisplay.java`: `bindFit(...)` với ngưỡng `1.0f * density` chống mờ công thức nhỏ, `DecodeFormat.PREFER_ARGB_8888`, placeholder/error drawables, fallback an toàn `MATCH_PARENT` + `WRAP_CONTENT` + `FIT_CENTER` khi thiếu kích thước; `bindThumbnail(...)` dành riêng cho lưới `4:3`/`16:9`; và hằng số/helper chuẩn CSS WebView KaTeX (`KATEX_VIEWPORT_META`, `KATEX_WEBVIEW_CSS`, `katexImgTag` dùng `width: min(${naturalW}px, 100%); height: auto;`).
  - Thêm `com.davemorrissey.labs:subsampling-scale-image-view-androidx:3.10.0` (Maven Central) vào `app/build.gradle.kts`; tạo `Fragment/ImageViewerDialogFragment.java` + `res/layout/dialog_image_viewer.xml` dùng `Glide.downloadOnly()` lấy file local truyền vào `SubsamplingScaleImageView` (`ORIENTATION_USE_EXIF`, hỗ trợ pinch/double-tap zoom, ProgressBar, thông báo lỗi, nút Đóng `X` theo window insets).
- **File chính đã tạo / sửa (`android/celehub/`):**
  - `app/build.gradle.kts`
  - `app/src/main/java/com/example/celehub/Model/NotificationItem.java`
  - `app/src/main/java/com/example/celehub/Fragment/NotificationDetailFragment.java`
  - `app/src/main/java/com/example/celehub/Fragment/ImageViewerDialogFragment.java` *(mới)*
  - `app/src/main/java/com/example/celehub/Util/ImageDisplay.java` *(mới)*
  - `app/src/main/res/layout/fragment_notification_detail.xml`, `res/layout/dialog_image_viewer.xml` *(mới)*
  - `app/src/main/res/drawable/{bg_image_placeholder,bg_image_error,bg_viewer_close,ic_broken_image,ic_close}.xml` *(mới)*
- **Kết quả kiểm tra độc lập:**
  - `.\gradlew.bat assembleDebug` tại `repo-ai/android/celehub` PASS (`BUILD SUCCESSFUL`, 36 tasks, exit code 0).
  - Không có file agent nào lọt vào `repo-ai/`.
  - *Lưu ý:* Kiểm tra hiển thị trực quan 5 mẫu ảnh trên máy ảo/thiết bị `360dp` và `411dp` thực hiện khi test app với backend live.
- **Ghi chú bàn giao cho Milestone Quiz Android & Teammate:**
  - `ImageDisplay.bindFit(...)`, `ImageDisplay.bindThumbnail(...)`, `ImageDisplay.katexImgTag(...)`, và `ImageViewerDialogFragment` đã sẵn sàng để tái sử dụng cho `QuizPlayerFragment`, `QuizReviewFragment`, `AssignmentDetailFragment` và `GeneralNewsAdapter` (tab `Chung` tỷ lệ `4:3`).
  - Khi nối DTO Quiz từ P4, map thêm `imageWidth`/`imageHeight` trên câu hỏi & đáp án để truyền vào `ImageDisplay.bindFit` hoặc `ImageDisplay.katexImgTag`.

### Phase P4 — Backend Quiz v2 Phần Lõi (`3 dạng THPT` · `Ảnh & Kích thước` · `Excel 14 cột`) *(Đã kiểm chứng — 02/12/2026)*
- **Đã xây dựng:**
  - **Flyway & Schema (`V9__quiz_v2.sql`):** Mở rộng `quizzes` (`course_id` nullable, `created_by`, `grade_level`, `subject`, `is_template`, `source_quiz_id`, `scoring_config JSONB`), tạo bảng `quiz_shares` (+ RLS cho P6), mở rộng `questions` (`type`, `points`, `image_url`, `image_width`, `image_height`, `pending_image`, `correct_answer`), `question_options` (`content` nullable, `label`, `image_*`, `pending_image`), `student_answers` (`answer_text`, `bool_value`, `option_id` + 2 partial unique index `uq_sa_question_single` & `uq_sa_question_option`).
  - **Entities, Repositories & Chống lộ Đề mẫu:** Tạo `QuestionType`, `ScoringConfig`; cập nhật `Quiz` (`@JdbcTypeCode(SqlTypes.JSON)` cho `scoringConfig` tương thích `ddl-auto: validate`), `Question`, `QuestionOption`, `StudentAnswer`. Rà soát `QuizRepository`, `QuizAttemptRepository`, `GradesService`, `HomeService`, `TeacherTaskService` đảm bảo filter `is_template = false` và `LEFT JOIN FETCH q.course`.
  - **Pure Scoring & Normalizer:** Tách `ShortAnswerNormalizer` (chuẩn hóa dấu trừ Unicode `−/–/—`, dấu `,` → `.`, khoảng trắng, nhiều đáp án `|`, so khớp `BigDecimal.compareTo == 0`) và `QuizScoring` (3 dạng THPT, hệ số Đúng/Sai `0.1/0.25/0.5/1.0`, bỏ qua ý `null`, `normalizeToTen`).
  - **DTO & `QuizService` / `QuizController`:**
    - `/start` dùng `StudentQuestionDto` & `PublicOptionDto` (không rò rỉ `correct`, `correctAnswer`, `explanation`) và `SavedAnswerDto` (`selectedOptionId`, `tfChoices`, `answerText`).
    - `QuizQuestionInput` & `QuizOptionInput` mang đủ `imageUrl`, `imageWidth`, `imageHeight`, `pendingImage`; `replaceQuestions`/`saveQuestions` bảo toàn metadata ảnh; `delete` chỉ xóa DB, **không** xóa file ảnh trên Storage; `publish` trả `409 Conflict` nếu còn `pendingImage`.
    - Mở `POST /api/quizzes/{id}/image` (upload 1 ảnh lẻ → `UploadedImageDto(url, width, height)`) và `POST /api/quizzes/{id}/images` (batch ảnh hoặc `.zip` tuần tự qua `ImageProcessor.ImageProfile.QUIZ`, chống Zip Bomb `<= 50MB`, `<= 100` ảnh, `<= 2MB/ảnh`, khớp `pendingImage` case-insensitive).
  - **Pipeline Parser & Excel 14 cột:** Tạo `QuizFileParser`, `QuizParseResult`, `QuizExcelParser` (thay `QuizExcelService`): `GET /api/quizzes/template` trả file `.xlsx` 14 cột + sheet `Huong_dan`; `POST /api/courses/{courseId}/quizzes/import` trả `QuizImportResponse(quiz, warnings, missingImages)`.
  - **Unit Tests (`src/test/java/com/celehub/backend/quiz/`):** Bổ sung 4 suite (15 test cases): `ShortAnswerNormalizerTest` (4), `QuizScoringTest` (2), `QuizExcelParserTest` (3), `QuizServiceContractTest` (6).
- **File chính đã tạo / sửa (`backend/`):**
  - `src/main/resources/db/migration/V9__quiz_v2.sql` *(giữ nguyên `V1`..`V8`)*
  - `quiz/`: `QuestionType.java`, `ScoringConfig.java`, `QuizParseResult.java`, `QuizFileParser.java`, `QuizExcelParser.java` *(thay `QuizExcelService.java`)*, `ShortAnswerNormalizer.java`, `QuizScoring.java`, `Quiz.java`, `Question.java`, `QuestionOption.java`, `StudentAnswer.java`, `QuizRepository.java`, `QuestionRepository.java`, `QuizAttemptRepository.java`, `StudentAnswerRepository.java`, `QuizDtos.java`, `QuizService.java`, `QuizController.java`
  - `grades/GradesService.java`
  - `src/test/java/com/celehub/backend/quiz/`: `ShortAnswerNormalizerTest.java`, `QuizScoringTest.java`, `QuizExcelParserTest.java`, `QuizServiceContractTest.java`
- **Kết quả kiểm tra độc lập:**
  - `mvn -o -q -DskipTests "-Daether.syncContext.named.factory=rwlock-local" package` exit 0.
  - `mvn -o "-Daether.syncContext.named.factory=rwlock-local" test` PASS 33/33 (P1 18 + P4 15; 0 failures, 0 errors, 0 skipped).
- **Ghi chú bàn giao cho P5 (Web Teacher), P6 & Android Quiz:**
  - **Hợp đồng DTO Quiz v2 cho Web (P5) & Android:** Chú ý `QuizDtos.QuestionDto` và `StudentQuestionDto` dùng tên field **`type`** (`'MCQ' | 'TRUE_FALSE' | 'SHORT_ANSWER'`), **`correctAnswer`**, **`imageUrl`**, **`imageWidth`**, **`imageHeight`**, **`pendingImage`**; `QuizSessionDto` dùng **`answers: Map<Long, SavedAnswerDto>`** (`selectedOptionId`, `tfChoices`, `answerText`) thay cho `selected` cũ; `QuizDetailDto.quiz` có thêm `scoringConfig`, `gradeLevel`, `subject`, `template`.
  - **P6:** Bổ sung `QuizLatexParser` (`.tex`), `QuizWordParser` (`.docx`), và Kho Quiz (`QuizShare`, `save-to-bank`, `clone`, `shares`) dựa trên bảng `quiz_shares` và interface `QuizFileParser` đã có sẵn từ P4.

### Phase P3 — Toàn bộ Các Trang Web Admin (`ADMIN` · *Editorial Mono*) *(Đã kiểm chứng — 02/12/2026)*
- **Đã xây dựng:**
  - Port & nâng cấp trọn vẹn 11 module nghiệp vụ của Admin Portal trong `src/portals/admin/pages/` và `src/portals/admin/components/`, gắn router thật tại `src/app/router.tsx`:
    - `DashboardPage.tsx`: 4 KPI cards, lịch dạy hôm nay, bảng học viên mới / chưa đổi MK, biểu đồ 12 tháng sửa bug highlight (`entry.rawMonth === fin?.month`), danh sách việc cần xử lý thật (quá hạn, SePay chưa khớp, đơn nghỉ, chưa đổi MK, bị khóa, lớp chưa có lịch/HV), broadcast gần đây và nút thao tác nhanh.
    - `UsersManagementPage.tsx` + `UserFormModal.tsx` + `ImportUsersModal.tsx` + `ResetPasswordModal.tsx`: dùng chung cho `/admin/students` & `/admin/teachers`, sửa bug stale `defaultRole`, giữ dialog mở sau khi tạo user kèm nút tạo/sao chép `tempPassword`, hỗ trợ `PUT /api/admin/users/{id}`, khóa/mở, xóa có xử lý lỗi `409`.
    - `CoursesPage.tsx` + `CourseDetailPage.tsx` + `CourseFormModal.tsx` + `ChangeTeacherDialog.tsx` + `LessonFormModal.tsx` + `GenerateLessonsModal.tsx` + `EnrollStudentsModal.tsx` + `MaterialFormModal.tsx`: đủ 5 tab (`Tổng quan`, `Buổi học`, `Học viên`, `Bài tập & Quiz`, `Tài liệu`), nút `[Đổi giảng viên]` riêng, và `[Xóa lớp]` hiển thị nguyên thông báo `409 Conflict` từ Backend.
    - `TimetablePage.tsx`, `AttendancePage.tsx`, `LeavePage.tsx`: lưới thời khóa biểu tuần theo phòng & cảnh báo trùng lịch, ma trận chuyên cần tô đỏ HV vắng `>20%`, danh sách đơn xin nghỉ.
    - `AssessmentsPage.tsx` + `SubmissionsModal.tsx` + `QuizResultsModal.tsx`: 3 tab `Bài tập tự luận` | `Bài Quiz` | `Kho Quiz` (tab `Kho Quiz` khóa với tooltip `"Sắp có (P6)"`).
    - `FinancePage.tsx` + `CreateBillsModal.tsx` + `ResolveUnmatchedModal.tsx` + `ReceiptModal.tsx`: đủ 3 tab (`Tổng quan` + Drawer lớp, `Hóa đơn` + biên lai + giả lập CK + thu tiền mặt, `Giao dịch chưa khớp` SePay đối soát/bỏ qua).
    - `PayrollPage.tsx`: đặt đơn giá/giờ, tính lương tháng, Drawer chi tiết ca dạy, duyệt bảng lương qua `ConfirmDialog`.
    - `BroadcastsPage.tsx`: 2 tab `Gửi thông báo mới` (kèm `PhoneImagePreview` 360px bên phải) và `Lịch sử đã gửi` phân trang + lightbox xem ảnh.
  - Đồng bộ `types.ts` và `courses.ts` khớp 100% Backend (`LessonStatus = 'SCHEDULED' | 'DONE' | 'CANCELED'`, `UnmatchedTxnDto.resolvedById`, `BroadcastLogDto.sentById`) và xóa hoàn toàn `web-admin/src_legacy/`.
- **Kết quả kiểm tra độc lập:**
  - `web-admin/src_legacy/` đã xóa (`Test-Path` = `False`); quét toàn bộ `web-admin/src/` không còn `TODO`, `FIXME`, `src_legacy`, `alert()`, hay `confirm()`.
  - `npm --prefix repo-ai\web-admin run build` (`tsc -b && vite build`) pass 0 lỗi (exit code 0, `dist/` built trong 10.17s).
  - Không có file agent nào lọt vào `repo-ai/`.
  - *Lưu ý:* Kiểm thử giao diện trực tiếp tại 375/768/1280px trên trình duyệt với backend live thực hiện khi ghép full stack ở cuối P5/P6.
- **Ghi chú bàn giao cho P5 & P6:**
  - `src_legacy/` đã dọn sạch; P5 có thể bắt đầu xây các trang `src/portals/teacher/pages/` ngay và P6 sẽ mở khóa tab `Kho Quiz` trong `AssessmentsPage.tsx` (Admin) cũng như `/teacher/quizzes/bank`.

### Phase P6 (Backend) — Quiz Nâng cao (`.tex` · Kho Quiz · `.docx`) *(Đã kiểm chứng — 02/12/2026)*
- **Đã xây dựng:**
  - **`QuizLatexParser.java` (`.tex` chuẩn `ex_test`):** Implements `QuizFileParser` (`supports("tex")`) bằng state machine / regex thuần; hỗ trợ `\begin{ex}...\end{ex}`, `\choice`, `\choiceTF`, `\shortans`, `\True`, `\loigiai`, `\immini`, `\includegraphics` (cắt tên file ảnh vào `pendingImage` + `missingImages`), chuẩn hóa `\dfrac`/`\hoac`/`\heva` giữ `$...$`/`$$...$$` cho KaTeX.
  - **Kho Quiz Backend (`QuizShare`, `QuizShareRepository`, `QuizBankDtos`, `QuizBankService`, `QuizBankController`):**
    - Teacher: `GET /api/quizzes/bank?scope=mine|shared&gradeLevel=&subject=`, `POST /api/quizzes/{id}/save-to-bank` (`is_template = true`, `course_id = null`), `POST /api/quizzes/{id}/clone` (clone sâu giữ `imageUrl`/`imageWidth`/`imageHeight`, đặt `sourceQuizId`, `published = false`, `template = false`).
    - Admin: `GET /api/admin/quizzes/bank?gradeLevel=&subject=`, `POST /api/admin/quizzes/{id}/shares` (`teacherIds`), `DELETE /api/admin/quizzes/{id}/shares/{teacherId}`.
    - Cập nhật `QuizService.loadReadable` cho phép xem trước đề được share; giữ nguyên chính sách `delete` không xóa ảnh trên Storage.
  - **`QuizWordParser.java` (`.docx` bằng Apache POI XWPF):** Implements `QuizFileParser` (`supports("docx")`), duyệt tuần tự `doc.getBodyElements()` (giữ đúng thứ tự đoạn văn & bảng 2×2/1×4), hỗ trợ 3 phần THPT, nhận diện đáp án qua `Đáp án:` hoặc gạch chân/tô đỏ, trích xuất PNG/JPEG/WEBP tuần tự qua `ImageProcessor.process(..., ImageProfile.QUIZ)` + `StorageService.uploadBytes`, và cảnh báo WMF/EMF (`pendingImage`) + OMML (`oMath`) trong `warnings[]`.
  - **Unit Tests:** Thêm `QuizLatexParserTest` (1), `QuizWordParserTest` (1), `QuizBankServiceTest` (4) — nâng tổng số test Backend lên **39 test cases / 11 test classes**.
- **File chính đã tạo / sửa (`backend/src/.../quiz/`):**
  - `QuizLatexParser.java`, `QuizWordParser.java`, `QuizShare.java`, `QuizShareRepository.java`, `QuizBankDtos.java`, `QuizBankService.java`, `QuizBankController.java`, `QuizRepository.java`, `QuizService.java`
  - `src/test/java/com/celehub/backend/quiz/{QuizLatexParserTest,QuizWordParserTest,QuizBankServiceTest}.java`
- **Kết quả kiểm tra độc lập:**
  - `mvn -o -q -DskipTests "-Daether.syncContext.named.factory=rwlock-local" package` exit 0.
  - `mvn -o "-Daether.syncContext.named.factory=rwlock-local" test` PASS 39/39 (0 failures, 0 errors, 0 skipped).
- **Ghi chú bàn giao cho P6 (Web & Docs cuối):**
  - Backend `.tex`, `.docx` và toàn bộ endpoint Kho Quiz đã sẵn sàng cho `P6 Web` mở khóa `QuizImportWizard` (`.xlsx, .tex, .docx` + hiển thị `warnings`), `TeacherQuizBankPage`, và tab `Kho Quiz` của Admin (`AssessmentsPage`).
  - *Lưu ý hợp đồng DTO Kho Quiz cho Web:* `QuizBankItemDto` dùng `id, title, description, durationMinutes, questionCount, scoringConfig, gradeLevel, subject, createdById, createdByName, sharedWith: SharedTeacherDto[], createdAt` (`SharedTeacherDto`: `teacherId, fullName, email, grantedAt`).
  - Việc kiểm tra `/v3/api-docs` runtime và đồng bộ hoàn chỉnh §0.2/§0.3 + `CELEHUB_CHECKLIST_AND_ROADMAP.xlsx` sẽ thực hiện sau khi hoàn tất P5 & P6 Web.

### Phase P5 — Cổng Giảng viên (`TEACHER` · *Warm Studio*) & Kết quả Quiz Admin *(Đã kiểm chứng — 02/12/2026)*
- **Đã xây dựng:**
  - **Đồng bộ API & DTO Quiz v2 (`src/api/types.ts`, `endpoints/assessments.ts`, `endpoints/attendance.ts`):** Bổ sung `ScoringConfigDto`, `QuizImportResponseDto`, `BatchImagesUploadResponseDto`, `UploadedImageDto`, `OptionStatDto`, `uploadQuizImage` (`/image`), `uploadQuizImages` (`/images`).
  - **6 Màn hình Cổng Giảng viên (`src/portals/teacher/`):**
    - `TeacherHomePage.tsx` (`/teacher`): 3 thẻ số liệu nhanh, lịch dạy hôm nay kèm nút mở nhanh Điểm danh QR/PIN, hộp việc cần xử lý (bài chờ chấm, đơn nghỉ chờ, quiz nháp), danh sách lớp phụ trách.
    - `TeacherCoursesPage.tsx` & `TeacherCourseDetailPage.tsx` (`/teacher/courses`, `/teacher/courses/:id`): chỉ đọc thông tin lớp (không tạo/sửa/xóa lớp), 6 tab (`Buổi học`, `Học viên`, `Điểm danh` + `ProjectorAttendanceDialog` dùng `QRCodeSVG` + PIN 6 số + poll 3s có `clearInterval` cleanup, `Tài liệu`, `Bài tập tự luận` + `AssignmentFormModal`, `Bài Quiz`).
    - `TeacherGradingPage.tsx` (`/teacher/grading`): Master–Detail 2 cột (`Chờ chấm` | `Đã chấm`), xem ảnh `object-contain` + phóng to, nút `[Lưu & Chuyển bài kế tiếp]`.
    - `TeacherQuizzesPage.tsx` + `QuizImportWizard.tsx` + `QuizBuilderPage.tsx` + `QuizResultsDialog.tsx`: danh sách Quiz, import `.xlsx` 14 cột + bước 2 upload batch/ZIP `/images`, Quiz Builder 2 cột (3 dạng THPT, upload ảnh lẻ `/image` giữ `url`/`width`/`height` khi lưu `replaceQuestions`, cấu hình trọng số THPT, Live KaTeX Preview debounce `300ms` với chuyển chế độ `[Máy tính]` | `[Điện thoại 360px]`, chặn Publish `409`), biểu đồ phổ điểm Warm Studio `#0F5F57` + chi tiết từng ý a–d.
    - `TeacherLeavePage.tsx` (`/teacher/leave`): duyệt (`ConfirmDialog`) và từ chối (nhập `rejectReason`) đơn xin nghỉ/học bù.
    - `TeacherSchedulePayrollPage.tsx` (`/teacher/schedule`): lịch dạy tuần và phiếu lương cá nhân theo tháng.
  - **Khóa tính năng P6:** Toàn bộ điểm Kho Quiz (`/teacher/quizzes/bank`, `[Kho Quiz dùng chung]`, `[Lấy từ Kho Quiz]`, `[Lưu vào Kho Quiz]`) và `.tex`/`.docx` hiển thị trạng thái khóa `"Sắp có (P6)"`.
  - **Nâng cấp Admin `QuizResultsModal.tsx`:** Hiển thị thống kê cho đủ 3 dạng THPT kèm `optionStats` cho câu Đúng/Sai.
- **Kết quả kiểm tra độc lập:**
  - `Select-String` toàn bộ `web-admin/src/` xác nhận 0 `alert()`, 0 `confirm()`, 0 `TODO`, 0 `src_legacy`.
  - `npm --prefix repo-ai\web-admin run build` (`tsc -b && vite build`) pass 0 lỗi (exit code 0, `dist/` built trong 10.13s).
  - Không có file agent nào lọt vào `repo-ai/`.
- **Ghi chú bàn giao cho P6 (Web):**
  - Toàn bộ UI Teacher Portal lõi đã sẵn sàng; P6 Web chỉ cần mở khóa `TeacherQuizBankPage.tsx` (thay `TeacherQuizBankPlaceholderPage.tsx`), mở khóa tab `Kho Quiz` bên Admin `AssessmentsPage.tsx` + các nút `[Kho Quiz]`/`[Lưu vào Kho Quiz]`, và mở rộng `QuizImportWizard.tsx` nhận `.xlsx, .tex, .docx` + hiển thị `warnings[]`.

### Phase P6 (Web, OpenAPI/HTTPS & Tài liệu) — Hoàn thiện Kho Quiz, Import đa định dạng & Bàn giao
- **Ngày hoàn thành & kiểm tra:** `02/12/2026`
- **Những gì đã xây dựng (P6 Web & OpenAPI/HTTPS):**
  - **Mở khóa Kho Quiz Web Teacher & Admin:**
    - Tạo `TeacherQuizBankPage.tsx` (`/teacher/quizzes/bank`, thay thế `TeacherQuizBankPlaceholderPage.tsx` đã xóa) và `QuizPreviewDialog.tsx` hỗ trợ xem trước đủ 3 dạng THPT + ảnh + clone trực tiếp vào khóa học qua `POST /api/quizzes/{id}/clone`.
    - Mở khóa `[Lưu vào Kho Quiz]` trên `QuizBuilderPage.tsx` (`POST /api/quizzes/{id}/save-to-bank`), nút `[Kho Quiz]` trên `TeacherQuizzesPage.tsx` và `TeacherCourseDetailPage.tsx`.
    - Mở khóa tab `Kho Quiz` trong Admin `AssessmentsPage.tsx` cho phép xem đề trong kho, gán/thu hồi quyền chia sẻ cho GV (`GET /api/admin/quizzes/bank`, `POST /api/admin/quizzes/{id}/shares`, `DELETE /api/admin/quizzes/{id}/shares/{teacherId}`) và clone sang khóa học bất kỳ.
  - **Import đa định dạng (`.xlsx`, `.tex`, `.docx`) & Cảnh báo:**
    - Nâng cấp `QuizImportWizard.tsx` chấp nhận `.xlsx, .tex, .docx`, truyền danh sách `warnings[]` từ parser về `QuizBuilderPage.tsx` để hiển thị banner cảnh báo (`importWarnings`) cho GV rà soát các mục công thức/ảnh đặc biệt (ví dụ WMF/EMF/OMML trong `.docx`).
  - **OpenAPI / Swagger & Production HTTPS Readiness (Step 5):**
    - Kiểm tra `SecurityConfig.java`, `OpenApiConfig.java`, `application.yml` (`server.forward-headers-strategy: framework`, `CORS_ORIGINS`, public `/v3/api-docs/**`, `/swagger-ui/**`, `/api/webhooks/**`).
    - Bổ sung `OpenApiContractTest.java` xác nhận `GET /v3/api-docs` trả `200`, đủ endpoint P1/P4/P6 và không trùng schema.
    - Checklist cấu hình Production HTTPS khi deploy VPS:
      1. Reverse proxy (Nginx / Caddy / Cloudflare) terminate TLS/SSL và forward `X-Forwarded-Proto` / `X-Forwarded-For` (`forward-headers-strategy: framework` đã bật).
      2. Đặt env `CORS_ORIGINS` đúng domain Web Portal (`https://<domain-web>`).
      3. Cấu hình SePay Webhook URL `https://<domain-api>/api/webhooks/bank` kèm header `Authorization: Apikey <BANK_WEBHOOK_SECRET>`.
      4. Khi build Android release: đổi `BASE_URL` sang `https://<domain-api>/` và tắt `android:usesCleartextTraffic="false"` trong `AndroidManifest.xml`.
  - **Đồng bộ tài liệu:** Cập nhật `CELEHUB_MASTER_PLAN_AND_HANDOFF.md` (§0.1–§0.3 + Phần 8) và `CELEHUB_CHECKLIST_AND_ROADMAP.xlsx` (cập nhật trạng thái BE/Web, thêm 4 cột quản lý, làm sạch tham chiếu dòng ở `2_DoiChieu_API`).
- **Kết quả kiểm tra độc lập:**
  - Backend: `mvn -o -q -DskipTests "-Daether.syncContext.named.factory=rwlock-local" package` exit 0; `mvn -o "-Daether.syncContext.named.factory=rwlock-local" test` PASS **40/40** test cases across 12 test classes (`OpenApiContractTest`, `QuizLatexParserTest`, `QuizWordParserTest`, `QuizServiceV2Test`, v.v.).
  - Web: `Select-String` trên `web-admin/src/` xác nhận 0 `"Sắp có"`, 0 `alert()`, 0 `confirm()`, 0 `TODO`, 0 `src_legacy`; `npm --prefix repo-ai\web-admin run build` (`tsc -b && vite build`) exit 0 (`2230 modules`, `10.41s`).
  - Android (P7): `.\gradlew.bat assembleDebug` pass (`BUILD SUCCESSFUL`, 36 tasks).
  - Không có file agent nào lọt vào `repo-ai/`.

### Đợt Vá Review Code Android/Backend & Cập nhật Lộ trình Figma Mới *(06/12/2026)*
- **Vá toàn bộ 22 vấn đề từ báo cáo Review Code (giữ nguyên switch/Toast stub ở `ProfileFragment` theo yêu cầu):**
  - **Backend (`MaterialService.java`):** Truyền đủ `courseId`, `refType = "MATERIAL"`, `refId = m.getId()` khi gửi thông báo tài liệu mới.
  - **Android Bảo mật, Mạng & Push:** Tách `api.release.base.url` (mặc định dùng chung `apiBaseUrl` VPS `http://129.221.134.7:8080/` do không mua domain/HTTPS) trong `app/build.gradle.kts`, giữ `<base-config cleartextTrafficPermitted="false" />` kèm ngoại lệ `<domain-config cleartextTrafficPermitted="true">` riêng cho `129.221.134.7` trong `src/main/res/xml/network_security_config.xml`; tăng timeout `ApiClient` (`read/write=60s`, `call=90s`); `SessionManager` thử khôi phục `EncryptedSharedPreferences` trước fallback và thống nhất `getInitials()` qua `HomeFormat.initials`; `AuthInterceptor` (401) gọi xóa FCM token cục bộ; `CeLeHubMessagingService` kiểm tra `isLoggedIn()` và mở qua `SplashActivity`; `NotificationRouter` & `NotificationDetailFragment` hỗ trợ `courseId` cho `MATERIAL`.
  - **Android Chấm bài, Lifecycle & UI:** Bỏ `static` state ở `TeacherAssignmentsFragment` & bỏ JSON list khỏi `Bundle` ở `GradeSubmissionFragment` sang `TeacherAssignmentsViewModel`; dùng `GET /api/teacher/tasks` để bỏ N+1 và lọc `graded=false` khỏi `Chờ chấm`/`SubmissionAdapter`/`TeacherAssignmentDetailFragment`; sửa NPE đổi avatar lần đầu + nén ảnh client + regex `^(0|\+84)[0-9]{9}$` ở `EditProfileFragment`; `CourseItem.isFinished()` kiểm tra `CLOSED`; múi giờ `Asia/Ho_Chi_Minh` ở `CreateAssignment`/`EditAssignment`; xử lý 404 + hủy `activeCalls` + check `isStateSaved()` ở `ChildHeader` & các Fragment liên quan; tách cờ `loading` 2 tab `NotificationFragment`; `ImageDisplay.bindAvatar` dùng `RequestListener` fallback; `OtpActivity` thêm gửi lại OTP 60s + dán mã; `ForgotPasswordActivity` dùng `FormErrors.clear`; `MainActivity` dùng `WindowInsetsCompat.Type.ime()`; `ReceiptPdf` dùng `StaticLayout` xuống dòng; `VietQrFragment` hỗ trợ chọn nhiều app ngân hàng/ví VN cài trên máy.
- **Cập nhật thiết kế Figma mới & Phân chia làm việc song song (`plans/A0`–`A4`):**
  - Toàn bộ màn hình Android mới tuân thủ bảng màu `res/values/colors.xml`.
  - **Chờ triển khai ở Đợt 2 (Backend bổ sung trước khi code màn mới):** Flyway `V10` (`users.bank_*` + `leave_requests.attachment_url`), `GET/PUT /api/payroll/bank-account`, `courseId`/`courseName` trong `PayrollService.ItemDto`, nâng cấp `GET /api/me/grades` (3 cột + bài chờ chấm) + thêm `GET /api/courses/{courseId}/grades`, kiểm tra lớp bù cùng môn khác ngày/khác ca.
  - **Phân chia song song Android:**
    - **Teammate (`plans/A3_android_quiz.md`):** Toàn bộ Quiz HV & GV (bấm Quiz từ Home sang tab `Bài tập` mục `Quiz`, Đánh dấu câu + Danh sách câu hỏi lọc, 3 dạng THPT + Review 3 dạng, GV 4 trạng thái + menu 3 chấm + `+ Tạo Quiz` 3 lựa chọn + Soạn thủ công từng bước + Import + Clone-and-edit từ Kho Quiz).
    - **Chính (`plans/A2_android_attendance_tuition.md` + `plans/A4_android_finish.md`):** Điểm danh QR/PIN + Lịch sử, Lương theo lớp + Lịch sử lương + TK nhận lương, Đơn xin nghỉ/Duyệt đơn (2 bước + bộ lọc + minh chứng + lớp bù), Kết quả học tập HV (3 cột) & Bảng điểm lớp học GV (sort Tên/ĐTB).
- **Kết quả kiểm tra độc lập (06/12/2026):**
  - Backend: `mvn -q -DskipTests package && mvn test` PASS **40/40** test cases (12 test classes).
  - Android: `.\gradlew.bat assembleDebug` PASS (`BUILD SUCCESSFUL`).
