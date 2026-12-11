package com.celehub.backend.seed;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Profile;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.celehub.backend.assignment.Assignment;
import com.celehub.backend.assignment.AssignmentRepository;
import com.celehub.backend.assignment.Submission;
import com.celehub.backend.assignment.SubmissionRepository;
import com.celehub.backend.attendance.AttendanceMethod;
import com.celehub.backend.attendance.AttendanceRecord;
import com.celehub.backend.attendance.AttendanceRecordRepository;
import com.celehub.backend.attendance.AttendanceSession;
import com.celehub.backend.attendance.AttendanceSessionRepository;
import com.celehub.backend.attendance.AttendanceStatus;
import com.celehub.backend.config.AppProperties;
import com.celehub.backend.course.Course;
import com.celehub.backend.course.CourseRepository;
import com.celehub.backend.course.Enrollment;
import com.celehub.backend.course.EnrollmentRepository;
import com.celehub.backend.course.Lesson;
import com.celehub.backend.course.LessonRepository;
import com.celehub.backend.course.LessonStatus;
import com.celehub.backend.course.Material;
import com.celehub.backend.course.MaterialRepository;
import com.celehub.backend.leave.LeaveRequest;
import com.celehub.backend.leave.LeaveRequestRepository;
import com.celehub.backend.notification.BroadcastLog;
import com.celehub.backend.notification.BroadcastLogRepository;
import com.celehub.backend.notification.Notification;
import com.celehub.backend.notification.NotificationPriority;
import com.celehub.backend.notification.NotificationRepository;
import com.celehub.backend.notification.NotificationType;
import com.celehub.backend.notification.dto.BroadcastRequest;
import com.celehub.backend.quiz.Question;
import com.celehub.backend.quiz.QuestionDifficulty;
import com.celehub.backend.quiz.QuestionOption;
import com.celehub.backend.quiz.QuestionRepository;
import com.celehub.backend.quiz.QuestionType;
import com.celehub.backend.quiz.Quiz;
import com.celehub.backend.quiz.QuizAttempt;
import com.celehub.backend.quiz.QuizAttemptCheck;
import com.celehub.backend.quiz.QuizAttemptCheckRepository;
import com.celehub.backend.quiz.QuizAttemptRepository;
import com.celehub.backend.quiz.QuizBlueprint;
import com.celehub.backend.quiz.QuizBlueprint.TopicBlueprintItem;
import com.celehub.backend.quiz.QuizMode;
import com.celehub.backend.quiz.QuizRepository;
import com.celehub.backend.quiz.QuizScoring;
import com.celehub.backend.quiz.QuizShare;
import com.celehub.backend.quiz.QuizShareRepository;
import com.celehub.backend.quiz.RevealPolicy;
import com.celehub.backend.quiz.ScoringConfig;
import com.celehub.backend.quiz.StudentAnswer;
import com.celehub.backend.quiz.StudentAnswerRepository;
import com.celehub.backend.storage.StorageService;
import com.celehub.backend.topic.Topic;
import com.celehub.backend.topic.TopicImportService;
import com.celehub.backend.topic.TopicLevel;
import com.celehub.backend.topic.TopicNormalizer;
import com.celehub.backend.topic.TopicRepository;
import com.celehub.backend.topic.TopicStatus;
import com.celehub.backend.tuition.BankUnmatchedTransaction;
import com.celehub.backend.tuition.BankUnmatchedTransactionRepository;
import com.celehub.backend.tuition.PaymentMethod;
import com.celehub.backend.tuition.TuitionBill;
import com.celehub.backend.tuition.TuitionBillRepository;
import com.celehub.backend.tuition.TuitionPayment;
import com.celehub.backend.tuition.TuitionPaymentRepository;
import com.celehub.backend.user.Role;
import com.celehub.backend.user.User;
import com.celehub.backend.user.UserRepository;
import com.celehub.backend.user.UserStatus;

/**
 * Nạp bộ dữ liệu demo Toán THPT (GDPT 2018) cho môi trường demo/reset DB.
 * Chỉ kích hoạt khi bật đồng thời profile `seed` và cờ `app.seed.enabled=true`.
 */
@Component
@Profile("seed")
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
@Order(Ordered.LOWEST_PRECEDENCE)
public class DemoDataSeeder implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final String DEMO_PASSWORD = "Demo@123";

    private final ApplicationContext applicationContext;
    private final TransactionTemplate txTemplate;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties appProperties;
    private final TopicImportService topicImportService;
    private final TopicRepository topicRepository;
    private final CourseRepository courseRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final LessonRepository lessonRepository;
    private final MaterialRepository materialRepository;
    private final AssignmentRepository assignmentRepository;
    private final SubmissionRepository submissionRepository;
    private final QuizRepository quizRepository;
    private final QuestionRepository questionRepository;
    private final QuizAttemptRepository quizAttemptRepository;
    private final StudentAnswerRepository studentAnswerRepository;
    private final QuizAttemptCheckRepository quizAttemptCheckRepository;
    private final QuizShareRepository quizShareRepository;
    private final AttendanceSessionRepository attendanceSessionRepository;
    private final AttendanceRecordRepository attendanceRecordRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final TuitionBillRepository tuitionBillRepository;
    private final TuitionPaymentRepository tuitionPaymentRepository;
    private final BankUnmatchedTransactionRepository unmatchedRepository;
    private final NotificationRepository notificationRepository;
    private final BroadcastLogRepository broadcastLogRepository;
    private final JdbcTemplate jdbc;
    private final ObjectProvider<StorageService> storageServiceProvider;
    private final boolean exitAfter;

    public DemoDataSeeder(
            ApplicationContext applicationContext,
            PlatformTransactionManager transactionManager,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AppProperties appProperties,
            TopicImportService topicImportService,
            TopicRepository topicRepository,
            CourseRepository courseRepository,
            EnrollmentRepository enrollmentRepository,
            LessonRepository lessonRepository,
            MaterialRepository materialRepository,
            AssignmentRepository assignmentRepository,
            SubmissionRepository submissionRepository,
            QuizRepository quizRepository,
            QuestionRepository questionRepository,
            QuizAttemptRepository quizAttemptRepository,
            StudentAnswerRepository studentAnswerRepository,
            QuizAttemptCheckRepository quizAttemptCheckRepository,
            QuizShareRepository quizShareRepository,
            AttendanceSessionRepository attendanceSessionRepository,
            AttendanceRecordRepository attendanceRecordRepository,
            LeaveRequestRepository leaveRequestRepository,
            TuitionBillRepository tuitionBillRepository,
            TuitionPaymentRepository tuitionPaymentRepository,
            BankUnmatchedTransactionRepository unmatchedRepository,
            NotificationRepository notificationRepository,
            BroadcastLogRepository broadcastLogRepository,
            JdbcTemplate jdbc,
            ObjectProvider<StorageService> storageServiceProvider,
            @Value("${app.seed.exit-after:false}") boolean exitAfter) {
        this.applicationContext = applicationContext;
        this.txTemplate = new TransactionTemplate(transactionManager);
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.appProperties = appProperties;
        this.topicImportService = topicImportService;
        this.topicRepository = topicRepository;
        this.courseRepository = courseRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.lessonRepository = lessonRepository;
        this.materialRepository = materialRepository;
        this.assignmentRepository = assignmentRepository;
        this.submissionRepository = submissionRepository;
        this.quizRepository = quizRepository;
        this.questionRepository = questionRepository;
        this.quizAttemptRepository = quizAttemptRepository;
        this.studentAnswerRepository = studentAnswerRepository;
        this.quizAttemptCheckRepository = quizAttemptCheckRepository;
        this.quizShareRepository = quizShareRepository;
        this.attendanceSessionRepository = attendanceSessionRepository;
        this.attendanceRecordRepository = attendanceRecordRepository;
        this.leaveRequestRepository = leaveRequestRepository;
        this.tuitionBillRepository = tuitionBillRepository;
        this.tuitionPaymentRepository = tuitionPaymentRepository;
        this.unmatchedRepository = unmatchedRepository;
        this.notificationRepository = notificationRepository;
        this.broadcastLogRepository = broadcastLogRepository;
        this.jdbc = jdbc;
        this.storageServiceProvider = storageServiceProvider;
        this.exitAfter = exitAfter;
    }

    @Override
    public void run(String... args) {
        boolean seeded = Boolean.TRUE.equals(txTemplate.execute(status -> {
            if (courseRepository.count() > 0) {
                log.info("DemoDataSeeder: Đã tồn tại dữ liệu khóa học trong DB, bỏ qua seed để tránh trùng lặp.");
                return false;
            }
            seedAll();
            return true;
        }));
        if (seeded) {
            log.info("DemoDataSeeder: Hoàn tất nạp dữ liệu demo CeLeHub (Toán THPT GDPT 2018).");
        }
        if (exitAfter) {
            log.info("DemoDataSeeder: app.seed.exit-after=true, đang thoát ứng dụng sau khi hoàn tất.");
            int exitCode = SpringApplication.exit(applicationContext, () -> 0);
            System.exit(exitCode);
        }
    }

    void seedAll() {
        LocalDateTime now = LocalDateTime.now(VN_ZONE).truncatedTo(ChronoUnit.MINUTES);
        LocalDate today = now.toLocalDate();

        // 1. Tài khoản & Đơn giá lương
        User admin = ensureAdmin();
        User gvTest = saveTeacher("GV test", "24521358@gm.uit.edu.vn", "123456Phu$", "0902000199",
                "MB Bank", "090200019901", "GV TEST", 250_000L, today);
        User gv12 = saveTeacher("ThS. Nguyễn Minh Tuấn", "gv.toan12@celehub.edu.vn", DEMO_PASSWORD, "0902000101",
                "MB Bank", "090200010188", "NGUYEN MINH TUAN", 250_000L, today);
        User gv11 = saveTeacher("Cô Trần Thị Thu Hà", "gv.toan11@celehub.edu.vn", DEMO_PASSWORD, "0902000102",
                "Vietcombank", "1029384756", "TRAN THI THU HA", 220_000L, today);
        User gv10 = saveTeacher("Thầy Lê Hoàng Nam", "gv.toan10@celehub.edu.vn", DEMO_PASSWORD, "0902000103",
                "ACB", "883920192", "LE HOANG NAM", 200_000L, today);

        User hvTest = saveStudent("Học viên Huy", "dvghuy2911@gmail.com", "123456Huy$", "0903000299", false);
        User hv01 = saveStudent("Phạm Gia Bảo", "hv01@celehub.edu.vn", DEMO_PASSWORD, "0903000201", false);
        User hv02 = saveStudent("Nguyễn Ngọc Khánh Linh", "hv02@celehub.edu.vn", DEMO_PASSWORD, "0903000202", false);
        User hv03 = saveStudent("Trần Đức Anh", "hv03@celehub.edu.vn", DEMO_PASSWORD, "0903000203", false);
        User hv04 = saveStudent("Lê Thảo Vy", "hv04@celehub.edu.vn", DEMO_PASSWORD, "0903000204", false);
        User hv05 = saveStudent("Vũ Hoàng Minh", "hv05@celehub.edu.vn", DEMO_PASSWORD, "0903000205", false);
        User hv06 = saveStudent("Đặng Quỳnh Anh", "hv06@celehub.edu.vn", DEMO_PASSWORD, "0903000206", false);
        User hv07 = saveStudent("Bùi Nhật Quang", "hv07@celehub.edu.vn", DEMO_PASSWORD, "0903000207", false);
        User hv08 = saveStudent("Hoàng Mai Phương", "hv08@celehub.edu.vn", DEMO_PASSWORD, "0903000208", false);
        User hv09 = saveStudent("Đỗ Tiến Đạt", "hv09@celehub.edu.vn", DEMO_PASSWORD, "0903000209", false);
        User hv10 = saveStudent("Ngô Bảo Trâm", "hv10@celehub.edu.vn", DEMO_PASSWORD, "0903000210", false);
        User hv11 = saveStudent("Trương Quang Khải", "hv11@celehub.edu.vn", DEMO_PASSWORD, "0903000211", true);

        List<User> allNonAdmin = List.of(
                gvTest, gv12, gv11, gv10,
                hvTest, hv01, hv02, hv03, hv04, hv05, hv06, hv07, hv08, hv09, hv10, hv11);

        // 2. Khung chương trình chuẩn GDPT 2018 + 1 topic PENDING mẫu
        topicImportService.importSeedMath();
        Topic toan12 = requireTopic("TOAN_12");
        Topic toan11 = requireTopic("TOAN_11");
        Topic toan10 = requireTopic("TOAN_10");
        Topic c1 = requireTopic("TOAN_12_C1");
        Topic c1b1 = requireTopic("TOAN_12_C1_B1");
        Topic c1b2 = requireTopic("TOAN_12_C1_B2");
        Topic c1b3 = requireTopic("TOAN_12_C1_B3");
        Topic c4b1 = requireTopic("TOAN_12_C4_B1");
        Topic c4b2 = requireTopic("TOAN_12_C4_B2");

        String pendingName = "Chuyên đề: Biện luận tham số m cho cực trị hàm hợp";
        topicRepository.save(new Topic(
                c1, TopicLevel.LESSON, null, pendingName,
                TopicNormalizer.normalize(pendingName), 99, TopicStatus.PENDING, gvTest));

        // 3. Khóa học & Ghi danh
        Course c12Adv = saveCourse(gvTest, "Toán 12 - Luyện thi THPT Chuyên sâu",
                "Lộ trình chinh phục 8.5+ kỳ thi tốt nghiệp THPT môn Toán theo cấu trúc đề mới GDPT 2018.",
                2_400_000L, 36, toan12);
        Course c12Base = saveCourse(gv12, "Toán 12 - Nền tảng",
                "Hệ thống hóa kiến thức trọng tâm lớp 12, rèn kỹ năng giải chắc chắn phần nhận biết và thông hiểu.",
                1_800_000L, 36, toan12);
        Course c11 = saveCourse(gv11, "Toán 11 - Nâng cao",
                "Lượng giác, dãy số, giới hạn và hình học không gian nâng cao lớp 11.",
                1_600_000L, 32, toan11);
        Course c10 = saveCourse(gv10, "Toán 10 - Cơ bản",
                "Xây dựng nền tảng đại số, vectơ, tọa độ Oxy và xác suất cổ điển lớp 10.",
                1_400_000L, 32, toan10);

        List<User> advStudents = List.of(hvTest, hv01, hv02, hv03, hv04, hv05, hv06);
        List<User> baseStudents = List.of(hv06, hv07, hv08, hv11);
        enrollAll(c12Adv, advStudents);
        enrollAll(c12Base, baseStudents);
        enrollAll(c11, List.of(hv09));
        enrollAll(c10, List.of(hv10));

        // 4. Thời khóa biểu (quá khứ DONE ở tháng trước + 2 tuần gần đây, hôm nay, tuần tới)
        LocalDate prevMonthRef = today.minusMonths(1).withDayOfMonth(Math.min(today.getDayOfMonth(), 20));
        LocalDateTime prevMonthStart = prevMonthRef.atTime(18, 0);

        List<Lesson> c12AdvDonePrevMonth = List.of(
                saveLesson(c12Adv, "P.301", "Bài 1: Tính đơn điệu của hàm số", prevMonthStart.minusDays(6), 120, LessonStatus.DONE),
                saveLesson(c12Adv, "P.301", "Bài 1 (tt): Cực trị hàm số bậc ba & trùng phương", prevMonthStart.minusDays(2), 120, LessonStatus.DONE),
                saveLesson(c12Adv, "P.301", "Bài 2: Giá trị lớn nhất, nhỏ nhất trên đoạn", prevMonthStart.plusDays(2), 120, LessonStatus.DONE)
        );
        List<Lesson> c12AdvDoneRecent = List.of(
                saveLesson(c12Adv, "P.301", "Bài 3: Đường tiệm cận ngang và đứng", now.minusDays(10).withHour(18).withMinute(0), 120, LessonStatus.DONE),
                saveLesson(c12Adv, "P.301", "Bài 4: Khảo sát & nhận dạng đồ thị hàm số", now.minusDays(6).withHour(18).withMinute(0), 120, LessonStatus.DONE),
                saveLesson(c12Adv, "P.301", "Bài 5: Ứng dụng đạo hàm giải toán thực tiễn", now.minusDays(3).withHour(18).withMinute(0), 120, LessonStatus.DONE)
        );
        List<Lesson> c12AdvDoneAll = new ArrayList<>();
        c12AdvDoneAll.addAll(c12AdvDonePrevMonth);
        c12AdvDoneAll.addAll(c12AdvDoneRecent);

        Lesson c12AdvToday = saveLesson(c12Adv, "P.301", "Bài 11: Nguyên hàm & Các công thức cơ bản",
                now.plusHours(1), 120, LessonStatus.SCHEDULED);
        saveLesson(c12Adv, "P.301", "Bài 12: Tích phân & Phương pháp đổi biến", now.plusDays(3).withHour(18).withMinute(0), 120, LessonStatus.SCHEDULED);
        saveLesson(c12Adv, "P.301", "Bài 13: Ứng dụng hình học của tích phân", now.plusDays(7).withHour(18).withMinute(0), 120, LessonStatus.SCHEDULED);
        saveLesson(c12Adv, "P.301", "Tổng ôn Chương I & IV (Luyện đề)", now.plusDays(10).withHour(18).withMinute(0), 120, LessonStatus.SCHEDULED);

        // Lớp Toán 12 Nền tảng
        saveLesson(c12Base, "P.202", "Ôn tập đạo hàm & Bảng biến thiên", prevMonthStart.minusDays(4), 90, LessonStatus.DONE);
        saveLesson(c12Base, "P.202", "Tính đơn điệu cơ bản", now.minusDays(9).withHour(19).withMinute(30), 90, LessonStatus.DONE);
        saveLesson(c12Base, "P.202", "Nhận biết điểm cực trị", now.minusDays(5).withHour(19).withMinute(30), 90, LessonStatus.DONE);
        saveLesson(c12Base, "P.202", "Tìm GTLN - GTNN trên đoạn", now.minusDays(2).withHour(19).withMinute(30), 90, LessonStatus.DONE);
        Lesson c12BaseTomorrow = saveLesson(c12Base, "P.202", "Tiệm cận đồ thị hàm phân thức",
                now.plusDays(1).withHour(18).withMinute(0), 90, LessonStatus.SCHEDULED);
        saveLesson(c12Base, "P.202", "Khảo sát hàm bậc ba", now.plusDays(4).withHour(18).withMinute(0), 90, LessonStatus.SCHEDULED);
        saveLesson(c12Base, "P.202", "Nguyên hàm cơ bản", now.plusDays(8).withHour(18).withMinute(0), 90, LessonStatus.SCHEDULED);

        // Lớp Toán 11 Nâng cao
        Lesson c11DonePrev = saveLesson(c11, "P.204", "Giá trị lượng giác & Công thức cộng", prevMonthStart.minusDays(3), 90, LessonStatus.DONE);
        Lesson c11DonePast = saveLesson(c11, "P.204", "Phương trình lượng giác cơ bản", now.minusDays(8).withHour(17).withMinute(30), 90, LessonStatus.DONE);
        saveLesson(c11, "P.204", "Cấp số cộng & Cấp số nhân", now.minusDays(4).withHour(17).withMinute(30), 90, LessonStatus.DONE);
        saveLesson(c11, "P.204", "Giới hạn dãy số", now.minusDays(1).withHour(17).withMinute(30), 90, LessonStatus.DONE);
        saveLesson(c11, "P.204", "Hàm số liên tục tại một điểm", now.plusHours(3), 90, LessonStatus.SCHEDULED);
        saveLesson(c11, "P.204", "Đường thẳng và mặt phẳng song song", now.plusDays(5).withHour(17).withMinute(30), 90, LessonStatus.SCHEDULED);

        // Lớp Toán 10 Cơ bản
        saveLesson(c10, "P.105", "Mệnh đề & Tập hợp", prevMonthStart.minusDays(5), 90, LessonStatus.DONE);
        saveLesson(c10, "P.105", "Hệ bất phương trình bậc nhất hai ẩn", now.minusDays(7).withHour(17).withMinute(30), 90, LessonStatus.DONE);
        saveLesson(c10, "P.105", "Hệ thức lượng trong tam giác", now.minusDays(3).withHour(17).withMinute(30), 90, LessonStatus.DONE);
        saveLesson(c10, "P.105", "Vectơ và các phép toán vectơ", now.plusDays(2).withHour(17).withMinute(30), 90, LessonStatus.SCHEDULED);
        saveLesson(c10, "P.105", "Hàm số bậc hai & Parabol", now.plusDays(6).withHour(17).withMinute(30), 90, LessonStatus.SCHEDULED);

        // 5. Tài liệu bài giảng (kèm 1 PDF tối giản hợp lệ để mở xem không lỗi)
        String samplePdfUrl = uploadSamplePdfIfPossible();
        saveMaterial(c12Adv, gvTest, "Tóm tắt lý thuyết & Dạng toán Đơn điệu – Cực trị",
                "Tổng hợp điều kiện cần, điều kiện đủ và bài tập vận dụng cực trị hàm số.",
                samplePdfUrl, c1b1, "Trang 1–6 (Mục I–III)");
        saveMaterial(c12Adv, gvTest, "Chuyên đề GTLN – GTNN trên đoạn và bài toán thực tế",
                "Phương pháp tìm giá trị lớn nhất, nhỏ nhất và tối ưu hóa thực tiễn.",
                samplePdfUrl, c1b2, "Trang 7–12");
        saveMaterial(c12Adv, gvTest, "Sổ tay nhận dạng đồ thị hàm số & Tiệm cận (Tổng hợp Chương I)",
                "Tài liệu dùng chung toàn Chương I giúp tra cứu nhanh đường tiệm cận và bảng biến thiên.",
                samplePdfUrl, c1, "Mục 3.2 – Trang 14–19");
        saveMaterial(c12Adv, gvTest, "Bảng công thức Nguyên hàm cơ bản & Đổi biến số",
                "Bảng nguyên hàm sơ cấp và kỹ thuật đổi biến đặt u.",
                samplePdfUrl, c4b1, "Trang 1–4");
        saveMaterial(c12Adv, gvTest, "Phương pháp tính Tích phân & Ứng dụng diện tích",
                "Tích phân từng phần và công thức tính diện tích hình phẳng giới hạn bởi hai đường cong.",
                samplePdfUrl, c4b2, "Trang 5–11");
        saveMaterial(c12Adv, gvTest, "Đề cương tổng ôn Toán 12 học kỳ I (Tài liệu chung)",
                "Bộ đề luyện tập tổng hợp cuối học kỳ I dành cho cả lớp.",
                samplePdfUrl, null, null);
        saveMaterial(c12Base, gv12, "Phiếu công thức Đạo hàm & Dấu của đạo hàm (Nền tảng)",
                "Phiếu ôn công thức nền tảng dành riêng cho lớp Toán 12 Nền tảng.",
                samplePdfUrl, c1b1, "Trang 1–3");

        // 6. Bài tập tự luận đủ mọi trạng thái
        Assignment aUrgent = saveAssignment(c12Adv, "Khảo sát sự biến thiên và vẽ đồ thị hàm phân thức",
                "Hoàn thành 4 bài toán khảo sát đồ thị hàm bậc nhất/bậc nhất và nộp file PDF hoặc ảnh chụp rõ nét.",
                now.plusMinutes(150), true, false);
        Assignment aSoon = saveAssignment(c12Adv, "Bài tập về nhà: Đường tiệm cận của đồ thị hàm số",
                "Tìm tiệm cận đứng, tiệm cận ngang và tiệm cận xiên của 10 hàm số trong phiếu.",
                now.plusHours(18), true, false);
        Assignment aOpen = saveAssignment(c12Adv, "Chuyên đề Nguyên hàm từng phần & Đổi biến",
                "Giải chi tiết 8 câu nguyên hàm đổi biến và từng phần theo mẫu.",
                now.plusDays(5), true, false);
        Assignment aGraded = saveAssignment(c12Adv, "Tuần 1: Tính đơn điệu và cực trị hàm hợp",
                "Bài tập rèn luyện kỹ năng lập bảng xét dấu f'(u(x)).",
                now.minusDays(6), true, false);
        Assignment aOverdueLateOk = saveAssignment(c12Adv, "Phiếu luyện tập GTLN – GTNN (Cho phép nộp bù)",
                "Hoàn thành 5 bài toán tối ưu hóa hình học; hệ thống vẫn cho nộp bổ sung sau hạn.",
                now.minusDays(2), true, false);
        Assignment aClosedLateNo = saveAssignment(c12Adv, "Kiểm tra tự luận nhanh Chương I (Đã chốt hạn)",
                "Bài kiểm tra ngắn đầu giờ đã hết hạn và không nhận nộp muộn.",
                now.minusDays(3), false, false);
        saveAssignment(c12Base, "Phiếu bài tập nhận biết cực trị qua bảng biến thiên",
                "Bài tập luyện kỹ năng đọc bảng biến thiên (giáo viên đã khóa nộp).",
                now.plusDays(1), false, true);

        submissionRepository.save(new Submission(aSoon, hv01, samplePdfUrl, now.minusHours(2), false));
        submissionRepository.save(new Submission(aOpen, hv05, samplePdfUrl, now.minusHours(3), false));

        saveGradedSubmission(aGraded, hvTest, samplePdfUrl, now.minusDays(7).plusHours(1), false, "9.00", "Trình bày rất tốt, nắm chắc phương pháp xét dấu.");
        saveGradedSubmission(aGraded, hv01, samplePdfUrl, now.minusDays(7), false, "9.25", "Trình bày mạch lạc, xử lý tốt điểm cực trị hàm hợp.");
        saveGradedSubmission(aGraded, hv02, samplePdfUrl, now.minusDays(6).minusHours(1), false, "8.00", "Đúng hướng nhưng câu cuối thiếu xét nghiệm kép.");
        saveGradedSubmission(aGraded, hv05, samplePdfUrl, now.minusDays(6).plusHours(2), true, "8.50", "Bài làm tốt, cần nộp đúng giờ hơn.");
        saveGradedSubmission(aGraded, hv06, samplePdfUrl, now.minusDays(7), false, "8.75", "Lập bảng biến thiên chuẩn xác.");

        submissionRepository.save(new Submission(aOverdueLateOk, hv02, samplePdfUrl, now.minusHours(6), true));
        saveGradedSubmission(aClosedLateNo, hv01, samplePdfUrl, now.minusDays(3).minusHours(2), false, "8.50", "Hoàn thành đúng hạn, kết quả tốt.");

        // 7. Quiz Toán 12 chuẩn 3 phần THPT
        ScoringConfig thptScoring = ScoringConfig.defaults();
        QuizBlueprint blueprint8 = new QuizBlueprint(
                Map.of(
                        QuestionDifficulty.NB, 2,
                        QuestionDifficulty.TH, 3,
                        QuestionDifficulty.VD, 2,
                        QuestionDifficulty.VDC, 1),
                List.of(
                        new TopicBlueprintItem(c1b1.getId(), 2),
                        new TopicBlueprintItem(c1b2.getId(), 2),
                        new TopicBlueprintItem(c1b3.getId(), 1),
                        new TopicBlueprintItem(c4b1.getId(), 2),
                        new TopicBlueprintItem(c4b2.getId(), 1)));

        Quiz qPractice = new Quiz(c12Adv, "Ôn tập Chương I — Ứng dụng đạo hàm (Toán 12)",
                "Đề tự luyện không giới hạn lượt làm; có thể bấm Kiểm tra đáp án và xem Kiến thức liên quan ngay từng câu.",
                null, now.minusDays(7), null);
        qPractice.setCreatedBy(gvTest);
        qPractice.setSubject("Toán học");
        qPractice.setGradeLevel("Lớp 12");
        qPractice.setPublished(true);
        qPractice.setMode(QuizMode.PRACTICE);
        qPractice.setRevealPolicy(RevealPolicy.AFTER_SUBMIT);
        qPractice.setShowDifficultyToStudents(true);
        qPractice.setScoringConfig(thptScoring);
        qPractice.setBlueprint(blueprint8);
        quizRepository.save(qPractice);
        List<Question> q1Questions = saveStandard8Questions(qPractice, c1b1, c1b2, c1b3, c4b1, c4b2);

        // hv01 & hvTest: có lịch sử lượt nộp + 1 lượt đang làm dở có 2 câu đã bấm "Kiểm tra đáp án"
        createScoredAttempt(qPractice, q1Questions, hv01, 1, now.minusDays(4), now.minusDays(4).plusMinutes(18), null, true, 6);
        createScoredAttempt(qPractice, q1Questions, hv01, 2, now.minusDays(2), now.minusDays(2).plusMinutes(14), null, true, 7);
        QuizAttempt hv01ActivePractice = quizAttemptRepository.saveAndFlush(
                new QuizAttempt(qPractice, hv01, now.minusMinutes(25), null, QuizMode.PRACTICE, 3));
        saveCorrectAnswerForQuestion(hv01ActivePractice.getId(), q1Questions.get(0));
        saveCorrectAnswerForQuestion(hv01ActivePractice.getId(), q1Questions.get(1));
        quizAttemptCheckRepository.save(new QuizAttemptCheck(hv01ActivePractice.getId(), q1Questions.get(0).getId(), now.minusMinutes(20)));
        quizAttemptCheckRepository.save(new QuizAttemptCheck(hv01ActivePractice.getId(), q1Questions.get(1).getId(), now.minusMinutes(18)));

        createScoredAttempt(qPractice, q1Questions, hvTest, 1, now.minusDays(3), now.minusDays(3).plusMinutes(15), null, true, 7);
        QuizAttempt hvTestActivePractice = quizAttemptRepository.saveAndFlush(
                new QuizAttempt(qPractice, hvTest, now.minusMinutes(20), null, QuizMode.PRACTICE, 2));
        saveCorrectAnswerForQuestion(hvTestActivePractice.getId(), q1Questions.get(0));
        saveCorrectAnswerForQuestion(hvTestActivePractice.getId(), q1Questions.get(1));
        quizAttemptCheckRepository.save(new QuizAttemptCheck(hvTestActivePractice.getId(), q1Questions.get(0).getId(), now.minusMinutes(15)));
        quizAttemptCheckRepository.save(new QuizAttemptCheck(hvTestActivePractice.getId(), q1Questions.get(1).getId(), now.minusMinutes(14)));

        Quiz qOpenExam = new Quiz(c12Adv, "Kiểm tra 45 phút — Khảo sát hàm số & Nguyên hàm",
                "Bài kiểm tra chính thức cấu trúc 3 phần THPT 2025. Đáp án mở tự động sau khi kết thúc thời gian làm bài.",
                45, now.minusHours(4), now.plusHours(20));
        qOpenExam.setCreatedBy(gvTest);
        qOpenExam.setSubject("Toán học");
        qOpenExam.setGradeLevel("Lớp 12");
        qOpenExam.setPublished(true);
        qOpenExam.setMode(QuizMode.EXAM);
        qOpenExam.setRevealPolicy(RevealPolicy.AFTER_END);
        qOpenExam.setShowDifficultyToStudents(false);
        qOpenExam.setScoringConfig(thptScoring);
        qOpenExam.setBlueprint(blueprint8);
        quizRepository.save(qOpenExam);
        List<Question> q2Questions = saveStandard8Questions(qOpenExam, c1b1, c1b2, c1b3, c4b1, c4b2);
        createScoredAttempt(qOpenExam, q2Questions, hv02, 1, now.minusHours(2), now.minusHours(1).minusMinutes(20), now.plusHours(20), false, 7);

        Quiz qFinishedExam = new Quiz(c12Adv, "Thi thử Giữa kỳ I — Toán 12 (Cấu trúc THPT 2025)",
                "Đề thi thử chuẩn 3 phần (MCQ, Đúng/Sai 4 ý, Trả lời ngắn) đã công bố đáp án và lời giải.",
                45, now.minusDays(5), now.minusDays(3));
        qFinishedExam.setCreatedBy(gvTest);
        qFinishedExam.setSubject("Toán học");
        qFinishedExam.setGradeLevel("Lớp 12");
        qFinishedExam.setPublished(true);
        qFinishedExam.setMode(QuizMode.EXAM);
        qFinishedExam.setRevealPolicy(RevealPolicy.MANUAL);
        qFinishedExam.setAnswersReleased(true);
        qFinishedExam.setAnswersReleasedAt(now.minusDays(2));
        qFinishedExam.setShowDifficultyToStudents(true);
        qFinishedExam.setScoringConfig(thptScoring);
        qFinishedExam.setBlueprint(blueprint8);
        quizRepository.save(qFinishedExam);
        List<Question> q3Questions = saveStandard8Questions(qFinishedExam, c1b1, c1b2, c1b3, c4b1, c4b2);

        // Phổ điểm thực tế cho 7 HV ở đề Q3
        createScoredAttempt(qFinishedExam, q3Questions, hvTest, 1, now.minusDays(4).minusHours(4), now.minusDays(4).minusHours(3).minusMinutes(20), now.minusDays(3), false, 7);
        createScoredAttempt(qFinishedExam, q3Questions, hv01, 1, now.minusDays(4).minusHours(3), now.minusDays(4).minusHours(2).minusMinutes(22), now.minusDays(3), false, 8);
        createScoredAttempt(qFinishedExam, q3Questions, hv06, 1, now.minusDays(4).minusHours(2), now.minusDays(4).minusHours(1).minusMinutes(25), now.minusDays(3), false, 7);
        createScoredAttempt(qFinishedExam, q3Questions, hv02, 1, now.minusDays(4).minusHours(1), now.minusDays(4).minusMinutes(20), now.minusDays(3), false, 6);
        createScoredAttempt(qFinishedExam, q3Questions, hv05, 1, now.minusDays(3).minusHours(10), now.minusDays(3).minusHours(9).minusMinutes(18), now.minusDays(3), false, 5);
        createScoredAttempt(qFinishedExam, q3Questions, hv04, 1, now.minusDays(3).minusHours(8), now.minusDays(3).minusHours(7).minusMinutes(16), now.minusDays(3), false, 4);
        createScoredAttempt(qFinishedExam, q3Questions, hv03, 1, now.minusDays(3).minusHours(5), now.minusDays(3).minusHours(4).minusMinutes(15), now.minusDays(3), false, 3);

        // 2 Đề mẫu trong Kho Quiz + chia sẻ cho gv12 & gv11
        Quiz qTemplate1 = new Quiz(null, "[Kho mẫu] Đề ôn Chương I: Khảo sát & Vẽ đồ thị hàm số",
                "Bộ đề mẫu chuẩn cấu trúc 3 phần THPT sẵn sàng nhân bản cho các lớp 12.",
                null, null, null);
        qTemplate1.setCreatedBy(gvTest);
        qTemplate1.setSubject("Toán học");
        qTemplate1.setGradeLevel("Lớp 12");
        qTemplate1.setTemplate(true);
        qTemplate1.setPublished(false);
        qTemplate1.setMode(QuizMode.PRACTICE);
        qTemplate1.setRevealPolicy(RevealPolicy.AFTER_SUBMIT);
        qTemplate1.setShowDifficultyToStudents(true);
        qTemplate1.setScoringConfig(thptScoring);
        qTemplate1.setBlueprint(blueprint8);
        quizRepository.save(qTemplate1);
        saveStandard8Questions(qTemplate1, c1b1, c1b2, c1b3, c4b1, c4b2);
        quizShareRepository.save(new QuizShare(qTemplate1, gv11, gvTest));
        quizShareRepository.save(new QuizShare(qTemplate1, gv12, gvTest));

        Quiz qTemplate2 = new Quiz(null, "[Kho mẫu] Đề kiểm tra 15 phút: Nguyên hàm & Tích phân",
                "Đề kiểm tra nhanh Chương IV chuẩn GDPT 2018 dành cho giảng viên Toán 12.",
                15, null, null);
        qTemplate2.setCreatedBy(gvTest);
        qTemplate2.setSubject("Toán học");
        qTemplate2.setGradeLevel("Lớp 12");
        qTemplate2.setTemplate(true);
        qTemplate2.setPublished(false);
        qTemplate2.setMode(QuizMode.EXAM);
        qTemplate2.setRevealPolicy(RevealPolicy.AFTER_END);
        qTemplate2.setShowDifficultyToStudents(false);
        qTemplate2.setScoringConfig(thptScoring);
        qTemplate2.setBlueprint(blueprint8);
        quizRepository.save(qTemplate2);
        saveStandard8Questions(qTemplate2, c1b1, c1b2, c1b3, c4b1, c4b2);

        // 8. Điểm danh (6 phiên đã đóng có hv03 vắng 2/6 = 33.3% > 20% + 1 phiên mở hôm nay + 1 phiên tháng trước của gv11)
        for (int i = 0; i < c12AdvDoneAll.size(); i++) {
            Lesson ls = c12AdvDoneAll.get(i);
            AttendanceSession s = attendanceSessionRepository.save(new AttendanceSession(
                    c12Adv, ls, gvTest,
                    String.format("10%04d", i + 1),
                    "CELEHUB-DEMO-CLOSED-12CS-" + (i + 1),
                    ls.getStartTime(),
                    ls.getStartTime().plusMinutes(45)));
            attendanceRecordRepository.save(new AttendanceRecord(s, hvTest, AttendanceStatus.PRESENT, AttendanceMethod.QR));
            attendanceRecordRepository.save(new AttendanceRecord(s, hv01, AttendanceStatus.PRESENT, AttendanceMethod.QR));
            attendanceRecordRepository.save(new AttendanceRecord(s, hv02, i == 3 ? AttendanceStatus.LATE : AttendanceStatus.PRESENT, AttendanceMethod.PIN));
            attendanceRecordRepository.save(new AttendanceRecord(s, hv03, (i == 4 || i == 5) ? AttendanceStatus.ABSENT : AttendanceStatus.PRESENT, AttendanceMethod.MANUAL));
            attendanceRecordRepository.save(new AttendanceRecord(s, hv04, i == 2 ? AttendanceStatus.EXCUSED : AttendanceStatus.PRESENT, AttendanceMethod.MANUAL));
            attendanceRecordRepository.save(new AttendanceRecord(s, hv05, AttendanceStatus.PRESENT, AttendanceMethod.QR));
            attendanceRecordRepository.save(new AttendanceRecord(s, hv06, AttendanceStatus.PRESENT, AttendanceMethod.QR));
        }

        // Phiên điểm danh lớp Toán 11 tháng trước để bảng lương tháng trước của Cô Thu Hà có dữ liệu thực
        AttendanceSession c11PrevSession = attendanceSessionRepository.save(new AttendanceSession(
                c11, c11DonePrev, gv11, "220101", "CELEHUB-DEMO-CLOSED-11-1",
                c11DonePrev.getStartTime(), c11DonePrev.getStartTime().plusMinutes(45)));
        attendanceRecordRepository.save(new AttendanceRecord(c11PrevSession, hv09, AttendanceStatus.PRESENT, AttendanceMethod.QR));

        // Phiên điểm danh đang mở hôm nay
        attendanceSessionRepository.save(new AttendanceSession(
                c12Adv, c12AdvToday, gvTest, "482916", "CELEHUB-DEMO-TODAY-12CS",
                now.minusMinutes(5), now.plusMinutes(45)));

        // 9. Đơn xin nghỉ / học bù
        leaveRequestRepository.save(new LeaveRequest(
                hv04, c12AdvToday, c12BaseTomorrow,
                "Tham gia kỳ thi học sinh giỏi Toán cấp trường", null));
        LeaveRequest approvedLeave = new LeaveRequest(
                hv09, c11DonePast, null,
                "Khám sức khỏe định kỳ có giấy hẹn bệnh viện", null);
        approvedLeave.approve(gv11);
        leaveRequestRepository.save(approvedLeave);

        // 10. Học phí & Giao dịch SePay chưa khớp
        TuitionBill billHv01 = tuitionBillRepository.save(new TuitionBill(
                hv01, c12Adv, "Toán 12 Chuyên sâu - Học phí đợt 1",
                BigDecimal.valueOf(2_400_000L), today.minusDays(5),
                formatTransferContent(hv01.getId(), c12Adv.getId(), "A1B2")));
        billHv01.markPaid();
        tuitionBillRepository.save(billHv01);
        tuitionPaymentRepository.save(new TuitionPayment(
                billHv01, BigDecimal.valueOf(2_400_000L), PaymentMethod.VIETQR, "SEPAY_DEMO_001", null));

        TuitionBill billHv06 = tuitionBillRepository.save(new TuitionBill(
                hv06, c12Adv, "Toán 12 Chuyên sâu - Học phí đợt 1",
                BigDecimal.valueOf(2_400_000L), today.minusDays(5),
                formatTransferContent(hv06.getId(), c12Adv.getId(), "C3D4")));
        billHv06.markPaid();
        tuitionBillRepository.save(billHv06);
        tuitionPaymentRepository.save(new TuitionPayment(
                billHv06, BigDecimal.valueOf(2_400_000L), PaymentMethod.CASH, null, admin));

        tuitionBillRepository.save(new TuitionBill(
                hvTest, c12Adv, "Toán 12 Chuyên sâu - Học phí đợt 1",
                BigDecimal.valueOf(2_400_000L), today.plusDays(10),
                formatTransferContent(hvTest.getId(), c12Adv.getId(), "K8M9")));

        tuitionBillRepository.save(new TuitionBill(
                hv02, c12Adv, "Toán 12 Chuyên sâu - Học phí đợt 1",
                BigDecimal.valueOf(2_400_000L), today.plusDays(10),
                formatTransferContent(hv02.getId(), c12Adv.getId(), "E5F6")));

        tuitionBillRepository.save(new TuitionBill(
                hv04, c12Adv, "Toán 12 Chuyên sâu - Học phí đợt 1",
                BigDecimal.valueOf(2_400_000L), today.minusDays(7),
                formatTransferContent(hv04.getId(), c12Adv.getId(), "G7H8")));

        unmatchedRepository.save(new BankUnmatchedTransaction(
                "SEPAY_UNMATCHED_901",
                BigDecimal.valueOf(2_400_000L),
                "CHUYEN KHOAN HOC PHI LE THAO VY TOAN 12",
                "NO_MATCHING_BILL"));

        // 11. Bảng lương tháng trước (APPROVED)
        String prevMonthStr = YearMonth.from(today).minusMonths(1).toString();
        Long periodId = jdbc.queryForObject(
                "INSERT INTO payroll_periods(month, status, approved_at) VALUES (?, 'APPROVED', NOW()) RETURNING id",
                Long.class, prevMonthStr);
        for (Lesson ls : c12AdvDonePrevMonth) {
            jdbc.update("""
                    INSERT INTO payroll_items(period_id, teacher_id, lesson_id, description, work_date, hours, rate, amount)
                    VALUES (?, ?, ?, ?, ?, 2.00, 250000.00, 500000.00)""",
                    periodId, gvTest.getId(), ls.getId(),
                    c12Adv.getCourseName() + " - " + ls.getTopic(),
                    java.sql.Date.valueOf(ls.getStartTime().toLocalDate()));
        }
        jdbc.update("""
                INSERT INTO payroll_items(period_id, teacher_id, lesson_id, description, work_date, hours, rate, amount)
                VALUES (?, ?, ?, ?, ?, 1.50, 220000.00, 330000.00)""",
                periodId, gv11.getId(), c11DonePrev.getId(),
                c11.getCourseName() + " - " + c11DonePrev.getTopic(),
                java.sql.Date.valueOf(c11DonePrev.getStartTime().toLocalDate()));

        // 12. Thông báo & Broadcast log
        String broadcastTitle = "Lịch thi thử THPT Quốc gia đợt 1 tại trung tâm CeLeHub";
        String broadcastContent = "Trung tâm tổ chức thi thử môn Toán theo cấu trúc đề mới GDPT 2018 vào Chủ nhật tuần tới. Các em theo dõi lịch trên app.";
        for (User recipient : allNonAdmin) {
            notificationRepository.save(new Notification(
                    recipient, broadcastTitle, broadcastContent, NotificationType.GENERAL,
                    null, null, null, null, null, null, NotificationPriority.INFO));
        }
        broadcastLogRepository.save(new BroadcastLog(
                broadcastTitle, broadcastContent, null, null, null,
                BroadcastRequest.Target.ALL, null, allNonAdmin.size(), admin));

        for (User st : advStudents) {
            if (!st.getId().equals(hv01.getId())) {
                notificationRepository.save(new Notification(
                        st, "Nhắc hạn nộp bài: Bài tập về nhà Đường tiệm cận",
                        "Còn khoảng 18 giờ để hoàn thành bài tập về nhà Chương I.",
                        NotificationType.CLASS, c12Adv.getId(), null, null, null,
                        "ASSIGNMENT", aSoon.getId(), NotificationPriority.WARNING));
            }
            if (!st.getId().equals(hv02.getId())) {
                notificationRepository.save(new Notification(
                        st, "Bài kiểm tra 45 phút đang mở — Hạn hoàn thành trong 24 giờ",
                        "Vào mục Bài tập -> Quiz để làm bài Kiểm tra 45 phút — Khảo sát hàm số & Nguyên hàm.",
                        NotificationType.CLASS, c12Adv.getId(), null, null, null,
                        "QUIZ", qOpenExam.getId(), NotificationPriority.URGENT));
            }
        }
    }

    /** Trả về bộ 8 câu hỏi Toán 12 chuẩn 3 phần THPT (4 MCQ, 2 TRUE_FALSE, 2 SHORT_ANSWER) để test/seed tái sử dụng. */
    static List<SeedQuestionSpec> buildStandardMath12QuestionSpecs() {
        return List.of(
                new SeedQuestionSpec(
                        QuestionType.MCQ, QuestionDifficulty.NB, "TOAN_12_C1_B1",
                        "Cho hàm số $y = x^3 - 3x^2 + 2$. Hàm số nghịch biến trên khoảng nào dưới đây?",
                        "Ta có $y' = 3x^2 - 6x = 3x(x - 2)$. Cho $y' < 0 \\Leftrightarrow 0 < x < 2$.",
                        "Hàm số $y = f(x)$ khả vi trên khoảng $K$: nếu $f'(x) < 0$ với mọi $x \\in K$ thì hàm số nghịch biến trên $K$.",
                        null,
                        List.of(
                                new SeedOptionSpec("A", "$(-\\infty; 0)$", false),
                                new SeedOptionSpec("B", "$(0; 2)$", true),
                                new SeedOptionSpec("C", "$(2; +\\infty)$", false),
                                new SeedOptionSpec("D", "$(0; +\\infty)$", false))),
                new SeedQuestionSpec(
                        QuestionType.MCQ, QuestionDifficulty.TH, "TOAN_12_C1_B3",
                        "Đường tiệm cận ngang của đồ thị hàm số $y = \\dfrac{2x - 1}{x + 3}$ là đường thẳng có phương trình:",
                        "Vì $\\lim_{x \\to \\pm\\infty} \\dfrac{2x - 1}{x + 3} = 2$ nên đồ thị có tiệm cận ngang là $y = 2$.",
                        "Với hàm phân thức bậc nhất trên bậc nhất $y = \\dfrac{ax+b}{cx+d}$ ($c \\neq 0, ad - bc \\neq 0$): TCN là $y = \\dfrac{a}{c}$, TCĐ là $x = -\\dfrac{d}{c}$.",
                        null,
                        List.of(
                                new SeedOptionSpec("A", "$x = -3$", false),
                                new SeedOptionSpec("B", "$y = -\\dfrac{1}{3}$", false),
                                new SeedOptionSpec("C", "$y = 2$", true),
                                new SeedOptionSpec("D", "$y = -3$", false))),
                new SeedQuestionSpec(
                        QuestionType.MCQ, QuestionDifficulty.NB, "TOAN_12_C4_B1",
                        "Họ nguyên hàm của hàm số $f(x) = 3x^2 + \\cos x$ là:",
                        "$\\int (3x^2 + \\cos x)\\,dx = x^3 + \\sin x + C$.",
                        "Ghi nhớ $\\int x^n\\,dx = \\dfrac{x^{n+1}}{n+1} + C$ ($n \\neq -1$) và $\\int \\cos x\\,dx = \\sin x + C$.",
                        null,
                        List.of(
                                new SeedOptionSpec("A", "$x^3 + \\sin x + C$", true),
                                new SeedOptionSpec("B", "$x^3 - \\sin x + C$", false),
                                new SeedOptionSpec("C", "$6x - \\sin x + C$", false),
                                new SeedOptionSpec("D", "$3x^3 + \\sin x + C$", false))),
                new SeedQuestionSpec(
                        QuestionType.MCQ, QuestionDifficulty.VD, "TOAN_12_C1_B2",
                        "Giá trị lớn nhất của hàm số $y = x + \\dfrac{4}{x}$ trên đoạn $[1; 3]$ bằng:",
                        "$y' = 1 - \\dfrac{4}{x^2} = 0 \\Rightarrow x = 2 \\in [1;3]$. Ta có $y(1) = 5$, $y(2) = 4$, $y(3) = \\dfrac{13}{3}$. Vậy $\\max_{[1;3]} y = 5$.",
                        "Tìm GTLN/GTNN của hàm liên tục trên $[a;b]$: tính giá trị tại hai đầu mút $a, b$ và các điểm tới hạn $x_0 \\in (a;b)$ thỏa $f'(x_0) = 0$ hoặc không xác định.",
                        null,
                        List.of(
                                new SeedOptionSpec("A", "$4$", false),
                                new SeedOptionSpec("B", "$5$", true),
                                new SeedOptionSpec("C", "$\\dfrac{13}{3}$", false),
                                new SeedOptionSpec("D", "$2$", false))),
                new SeedQuestionSpec(
                        QuestionType.TRUE_FALSE, QuestionDifficulty.TH, "TOAN_12_C1_B1",
                        "Cho hàm số $y = f(x) = x^3 - 3x + 1$. Xét tính đúng sai của các khẳng định sau:",
                        "$f'(x) = 3(x^2 - 1) = 0 \\Leftrightarrow x = \\pm 1$. Qua $x=-1$, $f'$ đổi dấu từ $+$ sang $-$ nên $x_{CĐ}=-1$; qua $x=1$, $f'$ đổi dấu từ $-$ sang $+$ nên $x_{CT}=1, y_{CT} = -1$.",
                        "Dấu hiệu II / Bảng biến thiên: $f'$ đổi dấu từ dương sang âm tại $x_0$ là cực đại; từ âm sang dương là cực tiểu.",
                        null,
                        List.of(
                                new SeedOptionSpec("a", "Đạo hàm của hàm số là $f'(x) = 3x^2 - 3$.", true),
                                new SeedOptionSpec("b", "Hàm số đạt cực đại tại điểm $x = 1$.", false),
                                new SeedOptionSpec("c", "Giá trị cực tiểu của hàm số bằng $-1$.", true),
                                new SeedOptionSpec("d", "Đồ thị hàm số cắt trục tung tại điểm $(0; 1)$.", true))),
                new SeedQuestionSpec(
                        QuestionType.TRUE_FALSE, QuestionDifficulty.VD, "TOAN_12_C4_B2",
                        "Cho tích phân $I = \\int_{0}^{2} (2x + 1)\\,dx$ và hàm số $g(x) = e^x$. Xét các khẳng định sau:",
                        "$I = \\left.(x^2 + x)\\right|_0^2 = 6$; $\\int_{0}^{1} e^x\\,dx = e - 1$; vì $2x + 1 > 0$ trên $[0; 2]$ nên diện tích hình phẳng bằng đúng $I = 6$.",
                        "Công thức Newton–Leibniz: $\\int_a^b f(x)\\,dx = F(b) - F(a)$; diện tích hình phẳng là $\\int_a^b |f(x)|\\,dx$.",
                        null,
                        List.of(
                                new SeedOptionSpec("a", "Một nguyên hàm của $2x + 1$ là $F(x) = x^2 + x$.", true),
                                new SeedOptionSpec("b", "Giá trị của tích phân $I = 6$.", true),
                                new SeedOptionSpec("c", "$\\int_{0}^{1} e^x\\,dx = e$.", false),
                                new SeedOptionSpec("d", "Diện tích hình phẳng giới hạn bởi $y = 2x + 1$, trục $Ox$, $x = 0$ và $x = 2$ bằng $6$.", true))),
                new SeedQuestionSpec(
                        QuestionType.SHORT_ANSWER, QuestionDifficulty.TH, "TOAN_12_C1_B2",
                        "Một vật chuyển động theo quy luật $s(t) = -t^3 + 9t^2 + 12t$ (mét), với $t$ (giây) tính từ lúc bắt đầu chuyển động. Trong khoảng thời gian $10$ giây đầu tiên, vận tốc lớn nhất của vật đạt được bằng bao nhiêu $\\text{m/s}$?",
                        "$v(t) = s'(t) = -3t^2 + 18t + 12 = -3(t-3)^2 + 39 \\le 39$, đạt được tại $t = 3 \\in [0; 10]$.",
                        "Vận tốc tức thời $v(t) = s'(t)$; đưa tam thức bậc hai về dạng $-a(t-t_0)^2 + M$ để tìm giá trị lớn nhất.",
                        "39",
                        List.of()),
                new SeedQuestionSpec(
                        QuestionType.SHORT_ANSWER, QuestionDifficulty.VDC, "TOAN_12_C4_B1",
                        "Cho $F(x)$ là một nguyên hàm của $f(x) = 4x^3 - 2x + 1$ thỏa mãn $F(1) = 5$. Tính giá trị $F(2)$ (nhập kết quả nguyên).",
                        "$F(x) = x^4 - x^2 + x + C$. Từ $F(1) = 1 - 1 + 1 + C = 5 \\Rightarrow C = 4$. Suy ra $F(2) = 16 - 4 + 2 + 4 = 18$.",
                        "Tìm hằng số $C$ bằng điều kiện ban đầu $F(x_0) = y_0$ trước khi tính $F(x_1)$.",
                        "18",
                        List.of())
        );
    }

    private List<Question> saveStandard8Questions(Quiz quiz, Topic c1b1, Topic c1b2, Topic c1b3, Topic c4b1, Topic c4b2) {
        Map<String, Topic> topicByCode = new LinkedHashMap<>();
        topicByCode.put("TOAN_12_C1_B1", c1b1);
        topicByCode.put("TOAN_12_C1_B2", c1b2);
        topicByCode.put("TOAN_12_C1_B3", c1b3);
        topicByCode.put("TOAN_12_C4_B1", c4b1);
        topicByCode.put("TOAN_12_C4_B2", c4b2);

        List<SeedQuestionSpec> specs = buildStandardMath12QuestionSpecs();
        List<Question> saved = new ArrayList<>();
        for (int i = 0; i < specs.size(); i++) {
            SeedQuestionSpec spec = specs.get(i);
            Question q = new Question(quiz, spec.type(), null, spec.content(), spec.explanation(), i + 1, spec.correctAnswer());
            q.setDifficulty(spec.difficulty());
            q.setTopic(topicByCode.get(spec.topicCode()));
            q.setKnowledgeNote(spec.knowledgeNote());
            for (SeedOptionSpec optSpec : spec.options()) {
                q.addOption(new QuestionOption(q, optSpec.label(), optSpec.content(), optSpec.correct()));
            }
            saved.add(questionRepository.save(q));
        }
        return saved;
    }

    void createScoredAttempt(Quiz quiz, List<Question> questions, User student, int attemptNo,
                             LocalDateTime startedAt, LocalDateTime submittedAt, LocalDateTime endsAt,
                             boolean autoSubmitted, int correctQuestionsCount) {
        java.util.Objects.requireNonNull(submittedAt, "submittedAt bắt buộc khác null cho lượt đã nộp");
        List<StudentAnswer> draftAnswers = buildDraftAnswers(questions, correctQuestionsCount);
        QuizScoring.GradeResult result = QuizScoring.grade(questions, draftAnswers, quiz.getScoringConfig());

        QuizAttempt attempt = new QuizAttempt(quiz, student, startedAt, endsAt, quiz.getMode(), attemptNo);
        attempt.finish(result.score(), submittedAt, autoSubmitted);
        attempt = quizAttemptRepository.saveAndFlush(attempt);

        Long attemptId = attempt.getId();
        for (StudentAnswer draft : draftAnswers) {
            if (draft.getOptionId() != null) {
                studentAnswerRepository.save(StudentAnswer.forTrueFalse(
                        attemptId, draft.getQuestionId(), draft.getOptionId(), draft.getBoolValue()));
            } else if (draft.getSelectedOptionId() != null) {
                studentAnswerRepository.save(new StudentAnswer(
                        attemptId, draft.getQuestionId(), draft.getSelectedOptionId()));
            } else {
                studentAnswerRepository.save(StudentAnswer.forShortAnswer(
                        attemptId, draft.getQuestionId(), draft.getAnswerText()));
            }
        }
    }

    private static List<StudentAnswer> buildDraftAnswers(List<Question> questions, int correctQuestionsCount) {
        List<StudentAnswer> answers = new ArrayList<>();
        for (int i = 0; i < questions.size(); i++) {
            Question q = questions.get(i);
            boolean answerCorrect = i < correctQuestionsCount;
            if (q.getType() == QuestionType.MCQ) {
                QuestionOption picked = q.getOptions().stream()
                        .filter(o -> o.isCorrect() == answerCorrect)
                        .findFirst()
                        .orElse(q.getOptions().get(0));
                answers.add(new StudentAnswer(0L, q.getId(), picked.getId()));
            } else if (q.getType() == QuestionType.TRUE_FALSE) {
                for (int idx = 0; idx < q.getOptions().size(); idx++) {
                    QuestionOption opt = q.getOptions().get(idx);
                    boolean val = answerCorrect ? opt.isCorrect() : (idx < 2 ? opt.isCorrect() : !opt.isCorrect());
                    answers.add(StudentAnswer.forTrueFalse(0L, q.getId(), opt.getId(), val));
                }
            } else {
                String ans = answerCorrect ? q.getCorrectAnswer() : "0";
                answers.add(StudentAnswer.forShortAnswer(0L, q.getId(), ans));
            }
        }
        return answers;
    }

    private void saveCorrectAnswerForQuestion(Long attemptId, Question q) {
        if (q.getType() == QuestionType.MCQ) {
            QuestionOption picked = q.getOptions().stream()
                    .filter(QuestionOption::isCorrect)
                    .findFirst()
                    .orElse(q.getOptions().get(0));
            studentAnswerRepository.save(new StudentAnswer(attemptId, q.getId(), picked.getId()));
        } else if (q.getType() == QuestionType.TRUE_FALSE) {
            for (QuestionOption opt : q.getOptions()) {
                studentAnswerRepository.save(StudentAnswer.forTrueFalse(attemptId, q.getId(), opt.getId(), opt.isCorrect()));
            }
        } else {
            studentAnswerRepository.save(StudentAnswer.forShortAnswer(attemptId, q.getId(), q.getCorrectAnswer()));
        }
    }

    private User ensureAdmin() {
        String email = appProperties.bootstrap().adminEmail().toLowerCase();
        return userRepository.findByEmailIgnoreCase(email).orElseGet(() -> {
            User admin = new User();
            admin.setFullName("Quản trị viên CeLeHub");
            admin.setEmail(email);
            admin.setPhone("0901000001");
            admin.setPasswordHash(passwordEncoder.encode(DEMO_PASSWORD));
            admin.setRole(Role.ADMIN);
            admin.setStatus(UserStatus.ACTIVE);
            admin.setMustChangePassword(false);
            return userRepository.save(admin);
        });
    }

    private User saveTeacher(String fullName, String email, String rawPassword, String phone,
                             String bankName, String bankAcc, String bankHolder,
                             long hourlyRate, LocalDate today) {
        User u = new User();
        u.setFullName(fullName);
        u.setEmail(email);
        u.setPhone(phone);
        u.setPasswordHash(passwordEncoder.encode(rawPassword));
        u.setRole(Role.TEACHER);
        u.setStatus(UserStatus.ACTIVE);
        u.setMustChangePassword(false);
        u.setBankName(bankName);
        u.setBankAccountNumber(bankAcc);
        u.setBankAccountHolder(bankHolder);
        User saved = userRepository.save(u);
        LocalDate effectiveFrom = today.minusMonths(1).withDayOfMonth(1);
        jdbc.update("""
                INSERT INTO teacher_rates(teacher_id, hourly_rate, effective_from) VALUES (?, ?, ?)
                ON CONFLICT (teacher_id, effective_from) DO UPDATE SET hourly_rate = EXCLUDED.hourly_rate""",
                saved.getId(), BigDecimal.valueOf(hourlyRate), java.sql.Date.valueOf(effectiveFrom));
        return saved;
    }

    private User saveStudent(String fullName, String email, String rawPassword, String phone, boolean mustChangePassword) {
        User u = new User();
        u.setFullName(fullName);
        u.setEmail(email);
        u.setPhone(phone);
        u.setPasswordHash(passwordEncoder.encode(rawPassword));
        u.setRole(Role.STUDENT);
        u.setStatus(UserStatus.ACTIVE);
        u.setMustChangePassword(mustChangePassword);
        return userRepository.save(u);
    }

    private Topic requireTopic(String code) {
        return topicRepository.findActiveByCode(code)
                .orElseThrow(() -> new IllegalStateException("Không tìm thấy topic khung GDPT 2018 với mã: " + code));
    }

    private Course saveCourse(User teacher, String name, String desc, long tuitionFee, int totalSessions, Topic root) {
        Course c = new Course(teacher, name, desc, BigDecimal.valueOf(tuitionFee), totalSessions);
        c.setCurriculumRoot(root);
        return courseRepository.save(c);
    }

    private void enrollAll(Course course, List<User> students) {
        for (User st : students) {
            enrollmentRepository.save(new Enrollment(course, st));
        }
    }

    private Lesson saveLesson(Course course, String room, String topic, LocalDateTime start, int durationMinutes, LessonStatus status) {
        Lesson ls = new Lesson(course, room, topic, start, start.plusMinutes(durationMinutes));
        ls.setStatus(status);
        return lessonRepository.save(ls);
    }

    private void saveMaterial(Course course, User uploader, String title, String desc,
                              String fileUrl, Topic topic, String pageHint) {
        Material m = new Material(course, uploader, title, desc, fileUrl);
        m.setTopic(topic);
        m.setPageHint(pageHint);
        materialRepository.save(m);
    }

    private Assignment saveAssignment(Course course, String title, String desc,
                                      LocalDateTime deadline, boolean allowLate, boolean locked) {
        Assignment a = new Assignment(course, title, desc, deadline, BigDecimal.TEN, true);
        a.setAllowLate(allowLate);
        a.setLocked(locked);
        return assignmentRepository.save(a);
    }

    private void saveGradedSubmission(Assignment a, User student, String fileUrl, LocalDateTime submittedAt,
                                      boolean late, String score, String feedback) {
        Submission s = new Submission(a, student, fileUrl, submittedAt, late);
        s.grade(new BigDecimal(score), feedback, submittedAt.plusHours(4));
        submissionRepository.save(s);
    }

    private String uploadSamplePdfIfPossible() {
        StorageService storage = storageServiceProvider.getIfAvailable();
        if (storage == null) return null;
        try {
            byte[] pdf = minimalSamplePdfBytes();
            return storage.uploadBytes(pdf, "application/pdf", "pdf", "materials", "tai-lieu-toan-12-mau.pdf");
        } catch (Exception ex) {
            log.warn("DemoDataSeeder: Không upload được PDF mẫu lên storage ({}), lưu materials.file_url = null.", ex.getMessage());
            return null;
        }
    }

    private static byte[] minimalSamplePdfBytes() {
        String content = "%PDF-1.4\n"
                + "1 0 obj<< /Type /Catalog /Pages 2 0 R >>endobj\n"
                + "2 0 obj<< /Type /Pages /Kids [3 0 R] /Count 1 >>endobj\n"
                + "3 0 obj<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >>endobj\n"
                + "4 0 obj<< /Length 55 >>stream\n"
                + "BT /F1 14 Tf 72 760 Td (CeLeHub Demo Material PDF) Tj ET\n"
                + "endstream\nendobj\n"
                + "5 0 obj<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>endobj\n"
                + "xref\n0 6\n0000000000 65535 f \n0000000009 00000 n \n0000000058 00000 n \n0000000115 00000 n \n0000000241 00000 n \n0000000346 00000 n \n"
                + "trailer<< /Size 6 /Root 1 0 R >>\nstartxref\n414\n%%EOF\n";
        return content.getBytes(StandardCharsets.US_ASCII);
    }

    private static String formatTransferContent(Long studentId, Long courseId, String suffix4) {
        return "HP" + studentId + "C" + courseId + "T" + suffix4;
    }

    record SeedOptionSpec(String label, String content, boolean correct) {}

    record SeedQuestionSpec(
            QuestionType type,
            QuestionDifficulty difficulty,
            String topicCode,
            String content,
            String explanation,
            String knowledgeNote,
            String correctAnswer,
            List<SeedOptionSpec> options) {}
}
