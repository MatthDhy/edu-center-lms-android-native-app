package com.celehub.backend.quiz;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import com.celehub.backend.assignment.dto.AssignmentDto;
import com.celehub.backend.common.AppException;
import com.celehub.backend.course.Course;
import com.celehub.backend.course.CourseService;
import com.celehub.backend.course.Enrollment;
import com.celehub.backend.course.EnrollmentRepository;
import com.celehub.backend.notification.NotificationService;
import com.celehub.backend.quiz.QuizDtos.*;
import com.celehub.backend.security.AuthUser;
import com.celehub.backend.storage.ImageProcessor;
import com.celehub.backend.storage.StorageService;
import com.celehub.backend.storage.UploadValidator;
import com.celehub.backend.user.Role;
import com.celehub.backend.user.UserRepository;

@Service
public class QuizService {
    /** Số lần được quay lại bài đang làm dở; lần thứ 3 trở đi thì tự nộp. */
    public static final int MAX_EXITS = 2;
    private static final long MAX_QUIZ_IMAGE_BYTES = 2L * 1024 * 1024;
    private static final long MAX_ZIP_UNCOMPRESSED_BYTES = 50L * 1024 * 1024;
    private static final int MAX_BATCH_IMAGES = 100;
    private static final String[] TF_LABELS = {"a", "b", "c", "d"};
    private static final String[] MCQ_LABELS = {"A", "B", "C", "D", "E", "F"};
    private static final DateTimeFormatter FULL = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");
    private static final String REF = "QUIZ";

    private final QuizRepository quizRepository;
    private final QuestionRepository questionRepository;
    private final QuestionOptionRepository optionRepository;
    private final QuizAttemptRepository attemptRepository;
    private final StudentAnswerRepository answerRepository;
    private final QuizShareRepository shareRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final UserRepository userRepository;
    private final CourseService courseService;
    private final NotificationService notificationService;
    private final QuizExcelParser excelParser;
    private final List<QuizFileParser> fileParsers;
    private final ImageProcessor imageProcessor;
    private final StorageService storageService;

    public QuizService(QuizRepository quizRepository, QuestionRepository questionRepository,
                       QuestionOptionRepository optionRepository, QuizAttemptRepository attemptRepository,
                       StudentAnswerRepository answerRepository, QuizShareRepository shareRepository,
                       EnrollmentRepository enrollmentRepository,
                       UserRepository userRepository, CourseService courseService,
                       NotificationService notificationService, QuizExcelParser excelParser,
                       List<QuizFileParser> fileParsers, ImageProcessor imageProcessor,
                       StorageService storageService) {
        this.quizRepository = quizRepository;
        this.questionRepository = questionRepository;
        this.optionRepository = optionRepository;
        this.attemptRepository = attemptRepository;
        this.answerRepository = answerRepository;
        this.shareRepository = shareRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.userRepository = userRepository;
        this.courseService = courseService;
        this.notificationService = notificationService;
        this.excelParser = excelParser;
        this.fileParsers = fileParsers;
        this.imageProcessor = imageProcessor;
        this.storageService = storageService;
    }

    // =====================================================================
    //  GIẢNG VIÊN
    // =====================================================================

    @Transactional
    public QuizDto create(AuthUser me, Long courseId, CreateQuizRequest req) {
        Course c = courseService.requireTeacherOf(me, courseId);
        validateWindow(req.startTime(), req.endTime());
        Quiz q = new Quiz(c, req.title().trim(), blankToNull(req.description()),
                req.durationMinutes(), req.startTime(), req.endTime());
        q.setCreatedBy(userRepository.getReferenceById(me.id()));
        q.setScoringConfig(req.scoringConfig());
        q.setGradeLevel(blankToNull(req.gradeLevel()));
        q.setSubject(blankToNull(req.subject()));
        q = quizRepository.save(q);
        int n = saveQuestions(q, req.questions());
        return toDto(q, n);
    }

    /** Nhập quiz từ tệp (.xlsx; mở rộng .tex/.docx ở P6); trả { quiz, warnings, missingImages }. */
    @Transactional
    public QuizImportResponse importFile(AuthUser me, Long courseId, String title, String description,
                                         Integer durationMinutes, LocalDateTime startTime, LocalDateTime endTime,
                                         MultipartFile file) {
        if (title == null || title.isBlank()) throw bad("Tên đề không được để trống");
        if (durationMinutes == null || durationMinutes < 1 || durationMinutes > 600) {
            throw bad("Thời gian làm bài phải từ 1 đến 600 phút");
        }
        if (file == null || file.isEmpty()) {
            throw bad("Vui lòng chọn tệp để nhập đề");
        }
        courseService.requireTeacherOf(me, courseId);

        String filename = file.getOriginalFilename();
        String ext = StringUtils.getFilenameExtension(filename);
        if (ext == null || ext.isBlank()) {
            throw bad("Tệp không có phần mở rộng hợp lệ");
        }
        QuizFileParser parser = fileParsers.stream()
                .filter(p -> p.supports(ext))
                .findFirst()
                .orElseThrow(() -> bad("Định dạng tệp ." + ext.toLowerCase(Locale.ROOT) + " chưa được hỗ trợ"));

        if ("xlsx".equalsIgnoreCase(ext)) {
            UploadValidator.require(file, UploadValidator.EXCEL, 5L * 1024 * 1024, "Excel (.xlsx)");
        } else {
            UploadValidator.require(file, Set.of("tex", "docx"), 10L * 1024 * 1024, "đề thi");
        }

        QuizParseResult parsed;
        try (InputStream in = file.getInputStream()) {
            parsed = parser.parse(in, filename);
        } catch (AppException e) {
            throw e;
        } catch (IOException e) {
            throw bad("Không đọc được tệp tải lên");
        }

        QuizDto quizDto = create(me, courseId, new CreateQuizRequest(
                title, description, durationMinutes, startTime, endTime,
                null, null, null, parsed.questions()));
        return new QuizImportResponse(quizDto, parsed.warnings(), parsed.missingImages());
    }

    public byte[] template() {
        return template("xlsx");
    }

    public byte[] template(String format) {
        String fmt = format == null || format.isBlank() ? "xlsx" : format.trim().toLowerCase(Locale.ROOT);
        if ("xlsx".equals(fmt)) {
            return excelParser.template();
        }
        if ("docx".equals(fmt) || "tex".equals(fmt)) {
            return fileParsers.stream()
                    .filter(p -> p.supports(fmt))
                    .findFirst()
                    .map(QuizFileParser::template)
                    .filter(bytes -> bytes != null && bytes.length > 0)
                    .orElseThrow(() -> new AppException(HttpStatus.NOT_IMPLEMENTED, "Chưa có file mẫu cho định dạng ." + fmt));
        }
        throw bad("Định dạng file mẫu không hợp lệ (chỉ hỗ trợ xlsx, docx, tex)");
    }

    @Transactional(readOnly = true)
    public List<QuizDto> listByCourse(AuthUser me, Long courseId) {
        if (me.role() == Role.STUDENT) {
            throw new AppException(HttpStatus.FORBIDDEN, "Bạn không có quyền xem danh sách quiz của lớp");
        }
        courseService.requireAccess(me, courseId);
        return quizRepository.findByCourse(courseId).stream()
                .map(q -> toDto(q, questionRepository.countByQuizId(q.getId()))).toList();
    }

    @Transactional(readOnly = true)
    public QuizDetailDto preview(AuthUser me, Long quizId) {
        return detail(loadReadable(me, quizId));
    }

    @Transactional
    public QuizDto update(AuthUser me, Long quizId, UpdateQuizRequest req) {
        Quiz q = loadManage(me, quizId);
        if (req.title() != null || req.durationMinutes() != null || req.startTime() != null
                || req.scoringConfig() != null) {
            requireNoAttempts(q);
        }
        if (req.title() != null) {
            String t = req.title().trim();
            if (t.isEmpty()) throw bad("Tên đề không được để trống");
            q.setTitle(t);
        }
        if (req.description() != null) q.setDescription(blankToNull(req.description()));
        if (req.durationMinutes() != null) q.setDurationMinutes(req.durationMinutes());
        if (req.startTime() != null) q.setStartTime(req.startTime());
        if (req.endTime() != null) q.setEndTime(req.endTime());
        if (req.scoringConfig() != null) q.setScoringConfig(req.scoringConfig());
        if (req.gradeLevel() != null) q.setGradeLevel(blankToNull(req.gradeLevel()));
        if (req.subject() != null) q.setSubject(blankToNull(req.subject()));
        validateWindow(q.getStartTime(), q.getEndTime());
        return toDto(q, questionRepository.countByQuizId(q.getId()));
    }

    /** Thay toàn bộ câu hỏi (chỉ khi chưa có ai làm), bảo toàn imageUrl/imageWidth/imageHeight đã upload. */
    @Transactional
    public QuizDetailDto replaceQuestions(AuthUser me, Long quizId, List<QuizQuestionInput> inputs) {
        Quiz q = loadManage(me, quizId);
        requireNoAttempts(q);
        if (q.isPublished() && (inputs == null || inputs.isEmpty())) {
            throw new AppException(HttpStatus.CONFLICT, "Quiz đã xuất bản phải có ít nhất 1 câu hỏi");
        }
        questionRepository.deleteByQuiz(q.getId());
        Quiz fresh = quizRepository.findDetail(quizId).orElseThrow();
        saveQuestions(fresh, inputs);
        return detail(fresh);
    }

    /** Upload 1 ảnh lẻ cho Quiz Builder; trả { url, width, height }. */
    @Transactional(readOnly = true)
    public UploadedImageDto uploadSingleImage(AuthUser me, Long quizId, MultipartFile file) {
        loadManage(me, quizId);
        UploadValidator.require(file, UploadValidator.IMAGES, MAX_QUIZ_IMAGE_BYTES, "ảnh");
        ImageProcessor.ProcessedImage processed = imageProcessor.process(file, ImageProcessor.ImageProfile.QUIZ);
        String url = storageService.uploadBytes(
                processed.data(), processed.contentType(), processed.ext(),
                "quiz/" + quizId, file.getOriginalFilename());
        return new UploadedImageDto(url, processed.width(), processed.height());
    }

    /** Upload hàng loạt ảnh hoặc ZIP, khớp equalsIgnoreCase với pendingImage và xử lý tuần tự qua ImageProcessor. */
    @Transactional
    public BatchImagesUploadResponse uploadBatchImages(AuthUser me, Long quizId,
                                                         List<MultipartFile> files, MultipartFile zip) {
        loadManage(me, quizId);
        List<UploadEntry> entries = collectUploadEntries(files, zip);

        List<Question> questions = questionRepository.findByQuizWithOptions(quizId);
        Set<String> neededKeys = new HashSet<>();
        for (Question qu : questions) {
            if (qu.getImageUrl() == null && qu.getPendingImage() != null && !qu.getPendingImage().isBlank()) {
                neededKeys.add(qu.getPendingImage().trim().toLowerCase(Locale.ROOT));
            }
            for (QuestionOption opt : qu.getOptions()) {
                if (opt.getImageUrl() == null && opt.getPendingImage() != null && !opt.getPendingImage().isBlank()) {
                    neededKeys.add(opt.getPendingImage().trim().toLowerCase(Locale.ROOT));
                }
            }
        }

        Map<String, UploadedImageDto> resolvedByKey = new HashMap<>();
        List<String> unmatchedUploaded = new ArrayList<>();
        // Xử lý tuần tự từng ảnh để tránh decoder giữ nhiều bitmap lớn cùng lúc trong RAM
        for (UploadEntry entry : entries) {
            String key = entry.basename().toLowerCase(Locale.ROOT);
            if (!neededKeys.contains(key)) {
                unmatchedUploaded.add(entry.basename());
                continue;
            }
            ImageProcessor.ProcessedImage processed = imageProcessor.process(
                    entry.bytes(), ImageProcessor.ImageProfile.QUIZ);
            String url = storageService.uploadBytes(
                    processed.data(), processed.contentType(), processed.ext(),
                    "quiz/" + quizId, entry.basename());
            resolvedByKey.put(key, new UploadedImageDto(url, processed.width(), processed.height()));
        }

        int matchedCount = 0;
        Set<String> stillMissing = new LinkedHashSet<>();
        for (Question qu : questions) {
            if (qu.getImageUrl() == null && qu.getPendingImage() != null && !qu.getPendingImage().isBlank()) {
                String key = qu.getPendingImage().trim().toLowerCase(Locale.ROOT);
                UploadedImageDto up = resolvedByKey.get(key);
                if (up != null) {
                    qu.resolveImage(up.url(), up.width(), up.height());
                    matchedCount++;
                } else {
                    stillMissing.add(qu.getPendingImage().trim());
                }
            }
            for (QuestionOption opt : qu.getOptions()) {
                if (opt.getImageUrl() == null && opt.getPendingImage() != null && !opt.getPendingImage().isBlank()) {
                    String key = opt.getPendingImage().trim().toLowerCase(Locale.ROOT);
                    UploadedImageDto up = resolvedByKey.get(key);
                    if (up != null) {
                        opt.resolveImage(up.url(), up.width(), up.height());
                        matchedCount++;
                    } else {
                        stillMissing.add(opt.getPendingImage().trim());
                    }
                }
            }
        }
        if (matchedCount > 0) {
            questionRepository.saveAll(questions);
        }
        return new BatchImagesUploadResponse(matchedCount, unmatchedUploaded, new ArrayList<>(stillMissing));
    }

    @Transactional
    public QuizDto publish(AuthUser me, Long quizId) {
        Quiz q = loadManage(me, quizId);
        long n = questionRepository.countByQuizId(q.getId());
        if (q.isPublished()) return toDto(q, n);
        if (n == 0) throw new AppException(HttpStatus.CONFLICT, "Quiz chưa có câu hỏi nào");
        if (q.getDurationMinutes() == null || q.getDurationMinutes() < 1) {
            throw new AppException(HttpStatus.CONFLICT, "Chưa đặt thời gian làm bài");
        }
        if (q.getEndTime() == null) throw new AppException(HttpStatus.CONFLICT, "Chưa đặt thời gian đóng quiz");
        if (!q.getEndTime().isAfter(LocalDateTime.now())) {
            throw new AppException(HttpStatus.CONFLICT, "Thời gian đóng quiz phải ở tương lai");
        }

        List<String> missingImages = collectPendingImages(q.getId());
        if (!missingImages.isEmpty()) {
            throw new AppException(HttpStatus.CONFLICT,
                    "Không thể xuất bản vì còn thiếu ảnh: " + String.join(", ", missingImages));
        }

        q.setPublished(true);
        if (q.getCourse() != null) {
            Long courseId = q.getCourse().getId();
            notificationService.createForUsers(enrollmentRepository.findActiveStudentIds(courseId),
                    "Quiz mới: " + q.getTitle(),
                    q.getCourse().getCourseName() + " - đóng lúc " + q.getEndTime().format(FULL),
                    courseId, REF, q.getId());
        }
        return toDto(q, n);
    }

    /** Chỉ xóa record DB; KHÔNG xóa file ảnh trên Storage vì Kho Quiz clone dùng chung URL ảnh. */
    @Transactional
    public void delete(AuthUser me, Long quizId) {
        Quiz q = loadManage(me, quizId);
        requireNoAttempts(q);
        quizRepository.delete(q);
    }

    @Transactional(readOnly = true)
    public QuizResultsDto results(AuthUser me, Long quizId) {
        Quiz q = loadManage(me, quizId);
        if (q.getCourse() == null) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Đề mẫu chưa gắn lớp học nên chưa có kết quả");
        }
        Long courseId = q.getCourse().getId();
        List<Enrollment> roster = enrollmentRepository.findActiveByCourse(courseId);
        List<QuizAttempt> attempts = attemptRepository.findByQuiz(quizId);
        Map<Long, QuizAttempt> byStudent = attempts.stream()
                .collect(Collectors.toMap(a -> a.getStudent().getId(), Function.identity(), (x, y) -> x));

        List<StudentResultDto> rows = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (Enrollment e : roster) {
            var u = e.getStudent();
            seen.add(u.getId());
            rows.add(row(u.getId(), u.getFullName(), u.getEmail(), byStudent.get(u.getId())));
        }
        for (QuizAttempt a : attempts) {
            if (seen.add(a.getStudent().getId())) {
                rows.add(row(a.getStudent().getId(), a.getStudent().getFullName(), a.getStudent().getEmail(), a));
            }
        }
        rows.sort(Comparator.comparing(StudentResultDto::fullName, String.CASE_INSENSITIVE_ORDER));

        List<BigDecimal> scores = attempts.stream().filter(a -> a.getSubmittedAt() != null && a.getScore() != null)
                .map(QuizAttempt::getScore).toList();
        BigDecimal avg = scores.isEmpty() ? null
                : scores.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                        .divide(BigDecimal.valueOf(scores.size()), 2, RoundingMode.HALF_UP);
        int[] hist = new int[10];
        for (BigDecimal s : scores) hist[Math.max(0, Math.min(9, s.intValue()))]++;
        int inProgress = (int) attempts.stream().filter(a -> a.getSubmittedAt() == null).count();

        List<Question> questions = questionRepository.findByQuizWithOptions(quizId);
        List<StudentAnswer> submittedAnswers = answerRepository.findSubmittedByQuizId(quizId);
        List<QuestionStatDto> qStats = buildQuestionStats(questions, submittedAnswers, q.getScoringConfig(), scores.size());

        return new QuizResultsDto(toDto(q, qStats.size()), rows.size(), scores.size(), inProgress, avg,
                scores.stream().max(Comparator.naturalOrder()).orElse(null),
                scores.stream().min(Comparator.naturalOrder()).orElse(null),
                Arrays.stream(hist).boxed().toList(), rows, qStats);
    }

    private StudentResultDto row(Long id, String name, String email, QuizAttempt a) {
        if (a == null) return new StudentResultDto(id, null, name, email, "NOT_STARTED", null, 0, false, null, null, null);
        boolean done = a.getSubmittedAt() != null;
        Long dur = done ? Duration.between(a.getStartedAt(), a.getSubmittedAt()).getSeconds() : null;
        return new StudentResultDto(id, a.getId(), name, email, done ? "SUBMITTED" : "IN_PROGRESS",
                done ? a.getScore() : null, a.getExitCount(), a.isAutoSubmitted(),
                a.getStartedAt(), a.getSubmittedAt(), dur);
    }

    // =====================================================================
    //  HỌC VIÊN
    // =====================================================================

    /** Thông tin cho màn Quiz Lobby (số câu, thời gian, quy chế). */
    @Transactional(readOnly = true)
    public QuizDto info(AuthUser me, Long quizId) {
        Quiz q = loadForStudent(me, quizId);
        return toDto(q, questionRepository.countByQuizId(quizId));
    }

    /** Quiz của học viên dưới dạng item của tab Bài tập (gộp với bài tự luận). */
    @Transactional(readOnly = true)
    public List<AssignmentDto> mineAsTasks(AuthUser me, Long courseId) {
        LocalDateTime now = LocalDateTime.now();
        List<Quiz> quizzes = quizRepository.findPublishedForStudent(me.id(), courseId == null ? 0L : courseId, now);
        if (quizzes.isEmpty()) return List.of();
        List<Long> ids = quizzes.stream().map(Quiz::getId).toList();
        Map<Long, QuizAttempt> attempts = attemptRepository.findByStudentAndQuizIds(me.id(), ids).stream()
                .collect(Collectors.toMap(a -> a.getQuiz().getId(), Function.identity(), (x, y) -> x));
        return quizzes.stream().map(q -> quizTask(q, attempts.get(q.getId()), now)).toList();
    }

    private AssignmentDto quizTask(Quiz q, QuizAttempt a, LocalDateTime now) {
        String status;
        String quizStatus;
        BigDecimal score = null;
        if (a != null && a.getSubmittedAt() != null) {
            status = "GRADED";
            quizStatus = "SUBMITTED";
            score = a.getScore();
        } else if (a != null) {
            status = "PENDING";
            quizStatus = "IN_PROGRESS";
        } else if (q.getEndTime() != null && !now.isBefore(q.getEndTime())) {
            status = "OVERDUE";
            quizStatus = "MISSED";
        } else {
            status = "PENDING";
            quizStatus = "NOT_STARTED";
        }
        Course c = q.getCourse();
        Long minutesLeft = q.getEndTime() == null ? null : Duration.between(now, q.getEndTime()).toMinutes();
        return new AssignmentDto(q.getId(), "QUIZ", c.getId(), c.getCourseName(), q.getTitle(), q.getDescription(),
                null, q.getEndTime(), BigDecimal.TEN, q.getCreatedAt(), minutesLeft, status, null,
                null, null, null, true, quizStatus, score, a == null ? 0 : a.getExitCount(),
                q.getDurationMinutes(), a == null ? null : a.getId());
    }

    /**
     * Bắt đầu hoặc TIẾP TỤC quiz. Mỗi lần gọi khi đang có bài làm dở = 1 lần thoát (exitCount++).
     * Hết giờ hoặc exitCount > 2 thì server chấm và trả finished = true.
     */
    @Transactional
    public QuizSessionDto start(AuthUser me, Long quizId) {
        Quiz q = loadForStudent(me, quizId);
        LocalDateTime now = LocalDateTime.now();
        QuizAttempt a = attemptRepository.lockByQuizAndStudent(quizId, me.id()).orElse(null);

        if (a == null) {
            if (q.getStartTime() != null && now.isBefore(q.getStartTime())) throw new AppException(HttpStatus.CONFLICT, "Quiz chưa mở");
            if (q.getEndTime() != null && !now.isBefore(q.getEndTime())) throw new AppException(HttpStatus.CONFLICT, "Quiz đã đóng");
            if (questionRepository.countByQuizId(quizId) == 0) throw new AppException(HttpStatus.CONFLICT, "Quiz chưa có câu hỏi");
            LocalDateTime ends = now.plusMinutes(durationOf(q));
            if (q.getEndTime() != null && q.getEndTime().isBefore(ends)) ends = q.getEndTime();
            a = attemptRepository.save(new QuizAttempt(q, userRepository.getReferenceById(me.id()), now, ends));
            return running(a, q, now);
        }
        if (a.getSubmittedAt() != null) {
            throw new AppException(HttpStatus.CONFLICT, "Bạn đã hoàn thành quiz này. Mỗi quiz chỉ được làm một lần");
        }
        if (a.getEndsAt() != null && !now.isBefore(a.getEndsAt())) {
            return finished(a, q, finalizeAttempt(a, true, now));
        }
        a.incrementExit();
        if (a.getExitCount() > MAX_EXITS) {
            return finished(a, q, finalizeAttempt(a, true, now));
        }
        return running(a, q, now);
    }

    /** Lưu đáp án tự động mỗi lần chọn. Hết giờ thì chấm luôn (noRollbackFor để giữ kết quả tự nộp). */
    @Transactional(noRollbackFor = AppException.class)
    public void saveAnswer(AuthUser me, Long attemptId, AnswerRequest req) {
        QuizAttempt a = ownAttemptForUpdate(me, attemptId);
        if (a.getSubmittedAt() != null) throw new AppException(HttpStatus.CONFLICT, "Bài đã được nộp");
        LocalDateTime now = LocalDateTime.now();
        if (a.getEndsAt() != null && !now.isBefore(a.getEndsAt())) {
            finalizeAttempt(a, true, now);
            throw new AppException(HttpStatus.CONFLICT, "Đã hết giờ, bài đã được nộp tự động");
        }
        Long quizId = a.getQuiz().getId();
        Question qu = questionRepository.findByIdWithOptions(req.questionId())
                .filter(x -> x.getQuiz().getId().equals(quizId))
                .orElseThrow(() -> bad("Câu hỏi không thuộc quiz này"));

        QuestionType type = qu.getType() == null ? QuestionType.MCQ : qu.getType();
        switch (type) {
            case MCQ -> {
                if (req.optionId() != null && !optionRepository.existsByIdAndQuestionId(req.optionId(), req.questionId())) {
                    throw bad("Đáp án không thuộc câu hỏi này");
                }
                StudentAnswer sa = answerRepository
                        .findByAttemptIdAndQuestionIdAndOptionIdIsNull(attemptId, req.questionId()).orElse(null);
                if (req.optionId() == null) {
                    if (sa != null) answerRepository.delete(sa);
                } else if (sa == null) {
                    answerRepository.save(new StudentAnswer(attemptId, req.questionId(), req.optionId()));
                } else {
                    sa.setSelectedOptionId(req.optionId());
                }
            }
            case TRUE_FALSE -> {
                if (req.optionId() == null) {
                    throw bad("Thiếu optionId cho câu hỏi Đúng/Sai");
                }
                if (!optionRepository.existsByIdAndQuestionId(req.optionId(), req.questionId())) {
                    throw bad("Đáp án không thuộc câu hỏi này");
                }
                StudentAnswer sa = answerRepository
                        .findByAttemptIdAndQuestionIdAndOptionId(attemptId, req.questionId(), req.optionId())
                        .orElse(null);
                if (req.boolValue() == null) {
                    if (sa != null) answerRepository.delete(sa);
                } else if (sa == null) {
                    answerRepository.save(StudentAnswer.forTrueFalse(attemptId, req.questionId(), req.optionId(), req.boolValue()));
                } else {
                    sa.setBoolValue(req.boolValue());
                }
            }
            case SHORT_ANSWER -> {
                String raw = req.answerText();
                StudentAnswer sa = answerRepository
                        .findByAttemptIdAndQuestionIdAndOptionIdIsNull(attemptId, req.questionId()).orElse(null);
                if (raw == null || raw.isBlank()) {
                    if (sa != null) answerRepository.delete(sa);
                } else {
                    if (!ShortAnswerNormalizer.isValidStudentInput(raw)) {
                        throw bad("Đáp án trả lời ngắn tối đa 4 ký tự (chỉ gồm số, dấu trừ và dấu phẩy)");
                    }
                    String trimmed = raw.trim();
                    if (sa == null) {
                        answerRepository.save(StudentAnswer.forShortAnswer(attemptId, req.questionId(), trimmed));
                    } else {
                        sa.setAnswerText(trimmed);
                    }
                }
            }
        }
    }

    @Transactional
    public QuizResultDto submit(AuthUser me, Long attemptId) {
        QuizAttempt a = ownAttemptForUpdate(me, attemptId);
        if (a.getSubmittedAt() != null) return resultOf(a, grade(a.getQuiz(), a.getId()));
        return finalizeAttempt(a, false, LocalDateTime.now());
    }

    /** Xem lại từng câu — chỉ sau khi đã nộp. Học viên chỉ xem bài của mình; GV/Admin xem bài của lớp mình. */
    @Transactional(readOnly = true)
    public QuizReviewDto review(AuthUser me, Long attemptId) {
        QuizAttempt a = attemptRepository.findDetail(attemptId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy bài làm"));
        Quiz q = a.getQuiz();
        if (me.role() == Role.STUDENT) {
            if (!a.getStudent().getId().equals(me.id())) {
                throw new AppException(HttpStatus.FORBIDDEN, "Đây không phải bài làm của bạn");
            }
        } else if (me.role() != Role.ADMIN) {
            if (q.getCourse() != null) {
                courseService.requireAccess(me, q.getCourse().getId());
            } else if (q.getCreatedBy() == null || !q.getCreatedBy().getId().equals(me.id())) {
                throw new AppException(HttpStatus.FORBIDDEN, "Bạn không có quyền xem bài làm này");
            }
        }
        if (a.getSubmittedAt() == null) {
            throw new AppException(HttpStatus.CONFLICT, "Chỉ xem lại được sau khi đã nộp bài");
        }
        if (me.role() == Role.STUDENT && q.getEndTime() != null && LocalDateTime.now().isBefore(q.getEndTime())) {
            throw new AppException(HttpStatus.CONFLICT, "Chỉ xem lại đáp án sau khi đề đã đóng");
        }

        List<Question> qs = questionRepository.findByQuizWithOptions(q.getId());
        List<StudentAnswer> rawAnswers = answerRepository.findByAttemptId(a.getId());
        QuizScoring.GradeResult g = QuizScoring.grade(qs, rawAnswers, q.getScoringConfig());
        Map<Long, SavedAnswerDto> savedMap = toSavedAnswersMap(qs, rawAnswers);

        List<ReviewQuestionDto> out = new ArrayList<>();
        for (Question qu : qs) {
            SavedAnswerDto saved = savedMap.get(qu.getId());
            QuizScoring.QuestionOutcome outcome = g.outcomes().get(qu.getId());
            out.add(new ReviewQuestionDto(
                    qu.getId(),
                    qu.getOrderIndex(),
                    qu.getType(),
                    QuizScoring.questionMaxPoints(qu, q.getScoringConfig()),
                    qu.getContent(),
                    qu.getExplanation(),
                    qu.getImageUrl(),
                    qu.getImageWidth(),
                    qu.getImageHeight(),
                    qu.getPendingImage(),
                    qu.getCorrectAnswer(),
                    qu.getOptions().stream().map(QuizService::toOptionDto).toList(),
                    saved == null ? null : saved.selectedOptionId(),
                    saved == null ? null : saved.tfChoices(),
                    saved == null ? null : saved.answerText(),
                    outcome == null ? BigDecimal.ZERO : outcome.earnedPoints().setScale(2, RoundingMode.HALF_UP),
                    outcome == null ? null : outcome.correctFlag()));
        }
        return new QuizReviewDto(resultOf(a, g), q.getTitle(), a.getExitCount(), out);
    }

    // ---------- job tự nộp bài hết giờ ----------

    @Transactional(readOnly = true)
    public List<Long> findExpiredAttemptIds() {
        return attemptRepository.findExpiredIds(LocalDateTime.now());
    }

    @Transactional
    public void autoSubmitOne(Long attemptId) {
        QuizAttempt a = attemptRepository.lockById(attemptId).orElse(null);
        if (a == null || a.getSubmittedAt() != null) return;
        LocalDateTime now = LocalDateTime.now();
        if (a.getEndsAt() == null || now.isBefore(a.getEndsAt())) return;
        finalizeAttempt(a, true, now);
        Quiz q = a.getQuiz();
        Long courseId = q.getCourse() != null ? q.getCourse().getId() : null;
        notificationService.create(a.getStudent().getId(), "Quiz đã được tự nộp",
                q.getTitle() + ": hết giờ làm bài, hệ thống đã nộp và chấm các câu bạn đã chọn.",
                courseId, REF, q.getId());
    }

    // =====================================================================
    //  helpers
    // =====================================================================

    private Quiz loadReadable(AuthUser me, Long quizId) {
        Quiz q = quizRepository.findDetail(quizId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy quiz"));
        if (me.role() == Role.ADMIN) return q;
        if (q.getCourse() != null) {
            courseService.requireTeacherOf(me, q.getCourse().getId());
            return q;
        }
        boolean isCreator = q.getCreatedBy() != null && q.getCreatedBy().getId().equals(me.id());
        boolean isShared = q.isTemplate() && shareRepository.existsByQuizIdAndTeacherId(quizId, me.id());
        if (!isCreator && !isShared) {
            throw new AppException(HttpStatus.FORBIDDEN, "Bạn không có quyền xem đề mẫu này");
        }
        return q;
    }

    private Quiz loadManage(AuthUser me, Long quizId) {
        Quiz q = quizRepository.findDetail(quizId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy quiz"));
        if (me.role() != Role.ADMIN) {
            if (q.getCourse() != null) {
                courseService.requireTeacherOf(me, q.getCourse().getId());
            } else if (q.getCreatedBy() == null || !q.getCreatedBy().getId().equals(me.id())) {
                throw new AppException(HttpStatus.FORBIDDEN, "Chỉ giảng viên sở hữu quiz mới được thao tác");
            }
        }
        return q;
    }

    private Quiz loadForStudent(AuthUser me, Long quizId) {
        Quiz q = quizRepository.findDetail(quizId)
                .filter(x -> x.isPublished() && !x.isTemplate() && x.getCourse() != null)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy quiz"));
        if (!enrollmentRepository.existsByCourseIdAndStudentIdAndStatus(q.getCourse().getId(), me.id(), Enrollment.ACTIVE)) {
            throw new AppException(HttpStatus.FORBIDDEN, "Bạn không thuộc lớp học này");
        }
        return q;
    }

    private QuizAttempt ownAttemptForUpdate(AuthUser me, Long attemptId) {
        QuizAttempt a = attemptRepository.lockById(attemptId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy bài làm"));
        if (!a.getStudent().getId().equals(me.id())) throw new AppException(HttpStatus.FORBIDDEN, "Đây không phải bài làm của bạn");
        return a;
    }

    private void requireNoAttempts(Quiz q) {
        if (attemptRepository.countByQuizId(q.getId()) > 0) {
            throw new AppException(HttpStatus.CONFLICT, "Đã có học viên làm bài, không thể sửa phần này");
        }
    }

    private int saveQuestions(Quiz q, List<QuizQuestionInput> inputs) {
        if (inputs == null) return 0;
        int i = 0;
        for (QuizQuestionInput in : inputs) {
            i++;
            String content = in.content() == null ? "" : in.content().trim();
            if (content.isEmpty()) throw bad("Câu " + i + ": nội dung không được để trống");

            QuestionType type = in.type() == null ? QuestionType.MCQ : in.type();
            if (in.points() != null && in.points().signum() <= 0) {
                throw bad("Câu " + i + ": điểm câu hỏi phải > 0");
            }

            List<QuizOptionInput> opts = in.options() == null ? List.of() : in.options();
            String correctAnswer = blankToNull(in.correctAnswer());

            switch (type) {
                case MCQ -> {
                    if (opts.size() < 2 || opts.size() > 6) throw bad("Câu " + i + ": cần từ 2 đến 6 đáp án");
                    if (opts.stream().filter(QuizOptionInput::correct).count() != 1) {
                        throw bad("Câu " + i + ": phải có đúng 1 đáp án đúng");
                    }
                }
                case TRUE_FALSE -> {
                    if (opts.size() != 4) {
                        throw bad("Câu " + i + ": câu Đúng/Sai phải có đúng 4 ý a, b, c, d");
                    }
                }
                case SHORT_ANSWER -> {
                    if (correctAnswer == null) throw bad("Câu " + i + ": thiếu đáp án trả lời ngắn");
                    if (correctAnswer.length() > 200) throw bad("Câu " + i + ": đáp án trả lời ngắn tối đa 200 ký tự");
                }
            }

            Question question = new Question(q, type, in.points(), content, blankToNull(in.explanation()), i, correctAnswer);
            String qImgUrl = blankToNull(in.imageUrl());
            String qPending = qImgUrl != null ? null : blankToNull(in.pendingImage());
            question.setImage(qImgUrl, qImgUrl == null ? null : in.imageWidth(),
                    qImgUrl == null ? null : in.imageHeight(), qPending);

            if (type != QuestionType.SHORT_ANSWER) {
                for (int idx = 0; idx < opts.size(); idx++) {
                    QuizOptionInput o = opts.get(idx);
                    String oc = blankToNull(o.content());
                    String oImgUrl = blankToNull(o.imageUrl());
                    String oPending = oImgUrl != null ? null : blankToNull(o.pendingImage());
                    if (oc == null && oImgUrl == null && oPending == null) {
                        throw bad("Câu " + i + ": đáp án không được để trống");
                    }
                    if (oc != null && oc.length() > 500) {
                        throw bad("Câu " + i + ": đáp án tối đa 500 ký tự");
                    }
                    String label = blankToNull(o.label());
                    if (label == null) {
                        label = type == QuestionType.TRUE_FALSE
                                ? TF_LABELS[idx]
                                : (idx < MCQ_LABELS.length ? MCQ_LABELS[idx] : String.valueOf(idx + 1));
                    }
                    QuestionOption opt = new QuestionOption(question, label, oc, o.correct());
                    opt.setImage(oImgUrl, oImgUrl == null ? null : o.imageWidth(),
                            oImgUrl == null ? null : o.imageHeight(), oPending);
                    question.addOption(opt);
                }
            }
            questionRepository.save(question);
        }
        return inputs.size();
    }

    private List<String> collectPendingImages(Long quizId) {
        Set<String> missing = new LinkedHashSet<>();
        for (Question qu : questionRepository.findByQuizWithOptions(quizId)) {
            if (qu.getPendingImage() != null && !qu.getPendingImage().isBlank() && qu.getImageUrl() == null) {
                missing.add(qu.getPendingImage().trim());
            }
            for (QuestionOption opt : qu.getOptions()) {
                if (opt.getPendingImage() != null && !opt.getPendingImage().isBlank() && opt.getImageUrl() == null) {
                    missing.add(opt.getPendingImage().trim());
                }
            }
        }
        return new ArrayList<>(missing);
    }

    private List<UploadEntry> collectUploadEntries(List<MultipartFile> files, MultipartFile zip) {
        boolean hasFiles = files != null && files.stream().anyMatch(f -> f != null && !f.isEmpty());
        boolean hasZip = zip != null && !zip.isEmpty();
        if (!hasFiles && !hasZip) {
            throw bad("Vui lòng chọn danh sách ảnh hoặc tệp ZIP");
        }

        List<UploadEntry> entries = new ArrayList<>();
        Set<String> seenNames = new HashSet<>();

        if (hasZip) {
            UploadValidator.require(zip, Set.of("zip"), MAX_ZIP_UNCOMPRESSED_BYTES, "ZIP");
            long totalUncompressed = 0L;
            byte[] buf = new byte[8192];
            try (ZipInputStream zis = new ZipInputStream(zip.getInputStream())) {
                ZipEntry ze;
                while ((ze = zis.getNextEntry()) != null) {
                    if (ze.isDirectory()) continue;
                    String entryName = ze.getName().replace('\\', '/');
                    if (entryName.startsWith("__MACOSX/")) continue;
                    String base = stripPath(entryName);
                    if (base.isEmpty() || base.startsWith("._")) continue;

                    String ext = StringUtils.getFilenameExtension(base);
                    if (ext == null || !UploadValidator.IMAGES.contains(ext.toLowerCase(Locale.ROOT))) {
                        throw bad("Tệp trong ZIP không hợp lệ: " + base + " (chỉ cho phép png, jpg, jpeg, webp)");
                    }
                    if (entries.size() >= MAX_BATCH_IMAGES) {
                        throw bad("Tối đa " + MAX_BATCH_IMAGES + " ảnh mỗi lần tải lên");
                    }

                    ByteArrayOutputStream baos = new ByteArrayOutputStream();
                    long entryBytes = 0L;
                    int read;
                    while ((read = zis.read(buf)) != -1) {
                        entryBytes += read;
                        totalUncompressed += read;
                        if (entryBytes > MAX_QUIZ_IMAGE_BYTES) {
                            throw new AppException(HttpStatus.PAYLOAD_TOO_LARGE, "Ảnh " + base + " vượt quá 2MB");
                        }
                        if (totalUncompressed > MAX_ZIP_UNCOMPRESSED_BYTES) {
                            throw bad("Tổng dung lượng giải nén ZIP vượt quá 50MB");
                        }
                        baos.write(buf, 0, read);
                    }
                    if (!seenNames.add(base.toLowerCase(Locale.ROOT))) {
                        throw bad("Có 2 tệp trùng tên trong gói tải lên: " + base);
                    }
                    entries.add(new UploadEntry(base, baos.toByteArray()));
                }
            } catch (AppException e) {
                throw e;
            } catch (IOException e) {
                throw bad("Không đọc được tệp ZIP");
            }
        }

        if (hasFiles) {
            for (MultipartFile f : files) {
                if (f == null || f.isEmpty()) continue;
                if (entries.size() >= MAX_BATCH_IMAGES) {
                    throw bad("Tối đa " + MAX_BATCH_IMAGES + " ảnh mỗi lần tải lên");
                }
                UploadValidator.require(f, UploadValidator.IMAGES, MAX_QUIZ_IMAGE_BYTES, "ảnh");
                String base = stripPath(f.getOriginalFilename());
                if (base.isEmpty()) {
                    throw bad("Tệp ảnh thiếu tên hợp lệ");
                }
                if (!seenNames.add(base.toLowerCase(Locale.ROOT))) {
                    throw bad("Có 2 tệp trùng tên trong gói tải lên: " + base);
                }
                try {
                    entries.add(new UploadEntry(base, f.getBytes()));
                } catch (IOException e) {
                    throw bad("Không đọc được tệp ảnh " + base);
                }
            }
        }

        if (entries.isEmpty()) {
            throw bad("Không tìm thấy ảnh hợp lệ nào trong gói tải lên");
        }
        return entries;
    }

    private static String stripPath(String raw) {
        if (raw == null) return "";
        String norm = raw.trim().replace('\\', '/');
        int slash = norm.lastIndexOf('/');
        return slash >= 0 ? norm.substring(slash + 1).trim() : norm;
    }

    private QuizDetailDto detail(Quiz q) {
        List<Question> qs = questionRepository.findByQuizWithOptions(q.getId());
        return new QuizDetailDto(toDto(q, qs.size()), qs.stream().map(x -> new QuestionDto(
                x.getId(),
                x.getOrderIndex(),
                x.getType(),
                x.getPoints(),
                x.getContent(),
                x.getExplanation(),
                x.getImageUrl(),
                x.getImageWidth(),
                x.getImageHeight(),
                x.getPendingImage(),
                x.getCorrectAnswer(),
                x.getOptions().stream().map(QuizService::toOptionDto).toList())).toList());
    }

    private static OptionDto toOptionDto(QuestionOption o) {
        return new OptionDto(o.getId(), o.getLabel(), o.getContent(), o.isCorrect(),
                o.getImageUrl(), o.getImageWidth(), o.getImageHeight(), o.getPendingImage());
    }

    private QuizDto toDto(Quiz q, long questionCount) {
        Course c = q.getCourse();
        return new QuizDto(
                q.getId(),
                c == null ? null : c.getId(),
                c == null ? null : c.getCourseName(),
                q.getTitle(),
                q.getDescription(),
                q.getDurationMinutes(),
                q.getStartTime(),
                q.getEndTime(),
                q.isPublished(),
                questionCount,
                q.getScoringConfig(),
                q.getGradeLevel(),
                q.getSubject(),
                q.isTemplate(),
                q.getCreatedAt());
    }

    private QuizSessionDto running(QuizAttempt a, Quiz q, LocalDateTime now) {
        List<Question> qs = questionRepository.findByQuizWithOptions(q.getId());
        long remaining = a.getEndsAt() == null ? 0 : Math.max(0, Duration.between(now, a.getEndsAt()).getSeconds());
        List<StudentQuestionDto> list = qs.stream().map(x -> new StudentQuestionDto(
                x.getId(),
                x.getOrderIndex(),
                x.getType(),
                QuizScoring.questionMaxPoints(x, q.getScoringConfig()),
                x.getContent(),
                x.getImageUrl(),
                x.getImageWidth(),
                x.getImageHeight(),
                x.getOptions().stream().map(o -> new PublicOptionDto(
                        o.getId(), o.getLabel(), o.getContent(),
                        o.getImageUrl(), o.getImageWidth(), o.getImageHeight())).toList())).toList();
        Map<Long, SavedAnswerDto> answers = toSavedAnswersMap(qs, answerRepository.findByAttemptId(a.getId()));
        return new QuizSessionDto(false, false, a.getId(), q.getId(), q.getTitle(), durationOf(q), remaining,
                a.getExitCount(), MAX_EXITS, a.getEndsAt(), list, answers, null, null, null);
    }

    private QuizSessionDto finished(QuizAttempt a, Quiz q, QuizResultDto r) {
        return new QuizSessionDto(true, r.autoSubmitted(), a.getId(), q.getId(), q.getTitle(), durationOf(q), 0,
                a.getExitCount(), MAX_EXITS, a.getEndsAt(), null, null, r.score(), r.correctCount(), r.totalQuestions());
    }

    private QuizResultDto finalizeAttempt(QuizAttempt a, boolean auto, LocalDateTime now) {
        QuizScoring.GradeResult g = grade(a.getQuiz(), a.getId());
        LocalDateTime at = a.getEndsAt() != null && now.isAfter(a.getEndsAt()) ? a.getEndsAt() : now;
        a.finish(g.score(), at, auto);
        return resultOf(a, g);
    }

    private QuizResultDto resultOf(QuizAttempt a, QuizScoring.GradeResult g) {
        return new QuizResultDto(a.getId(), a.getQuiz().getId(), a.getScore(), g.correctCount(), g.totalQuestions(),
                a.isAutoSubmitted(), a.getSubmittedAt());
    }

    private QuizScoring.GradeResult grade(Quiz quiz, Long attemptId) {
        List<Question> qs = questionRepository.findByQuizWithOptions(quiz.getId());
        List<StudentAnswer> answers = answerRepository.findByAttemptId(attemptId);
        return QuizScoring.grade(qs, answers, quiz.getScoringConfig());
    }

    private static Map<Long, SavedAnswerDto> toSavedAnswersMap(List<Question> questions, List<StudentAnswer> answers) {
        Map<Long, List<StudentAnswer>> byQ = new HashMap<>();
        for (StudentAnswer sa : answers) {
            byQ.computeIfAbsent(sa.getQuestionId(), k -> new ArrayList<>()).add(sa);
        }
        Map<Long, SavedAnswerDto> out = new LinkedHashMap<>();
        for (Question qu : questions) {
            List<StudentAnswer> list = byQ.get(qu.getId());
            if (list == null || list.isEmpty()) continue;
            QuestionType type = qu.getType() == null ? QuestionType.MCQ : qu.getType();
            switch (type) {
                case MCQ -> {
                    Long sel = list.stream()
                            .filter(sa -> sa.getOptionId() == null && sa.getSelectedOptionId() != null)
                            .map(StudentAnswer::getSelectedOptionId).findFirst().orElse(null);
                    if (sel != null) out.put(qu.getId(), new SavedAnswerDto(sel, null, null));
                }
                case TRUE_FALSE -> {
                    Map<Long, Boolean> tf = new LinkedHashMap<>();
                    for (StudentAnswer sa : list) {
                        if (sa.getOptionId() != null && sa.getBoolValue() != null) {
                            tf.put(sa.getOptionId(), sa.getBoolValue());
                        }
                    }
                    if (!tf.isEmpty()) out.put(qu.getId(), new SavedAnswerDto(null, tf, null));
                }
                case SHORT_ANSWER -> {
                    String txt = list.stream()
                            .filter(sa -> sa.getOptionId() == null && sa.getAnswerText() != null && !sa.getAnswerText().isBlank())
                            .map(StudentAnswer::getAnswerText).findFirst().orElse(null);
                    if (txt != null) out.put(qu.getId(), new SavedAnswerDto(null, null, txt));
                }
            }
        }
        return out;
    }

    private List<QuestionStatDto> buildQuestionStats(List<Question> questions, List<StudentAnswer> submittedAnswers,
                                                     ScoringConfig scoringConfig, int submittedCount) {
        Map<Long, Map<Long, List<StudentAnswer>>> byQAndAttempt = new HashMap<>();
        for (StudentAnswer sa : submittedAnswers) {
            byQAndAttempt
                    .computeIfAbsent(sa.getQuestionId(), k -> new HashMap<>())
                    .computeIfAbsent(sa.getAttemptId(), k -> new ArrayList<>())
                    .add(sa);
        }
        ScoringConfig cfg = scoringConfig == null ? ScoringConfig.defaults() : scoringConfig.withDefaults();
        List<QuestionStatDto> stats = new ArrayList<>();
        for (Question qu : questions) {
            Map<Long, List<StudentAnswer>> perAttempt = byQAndAttempt.getOrDefault(qu.getId(), Map.of());
            long answeredCount = perAttempt.size();
            long fullCorrectCount = 0;
            BigDecimal qMax = QuizScoring.questionMaxPoints(qu, cfg);
            for (List<StudentAnswer> ans : perAttempt.values()) {
                if (QuizScoring.scoreQuestion(qu, ans, qMax, cfg).fullyCorrect()) {
                    fullCorrectCount++;
                }
            }
            Double rate = submittedCount == 0 ? null : Math.round(fullCorrectCount * 1000.0 / submittedCount) / 10.0;

            List<OptionStatDto> optionStats = List.of();
            if (qu.getType() == QuestionType.TRUE_FALSE) {
                List<OptionStatDto> optList = new ArrayList<>();
                for (QuestionOption opt : qu.getOptions()) {
                    long optAnswered = 0;
                    long optCorrect = 0;
                    for (List<StudentAnswer> ans : perAttempt.values()) {
                        for (StudentAnswer sa : ans) {
                            if (opt.getId().equals(sa.getOptionId()) && sa.getBoolValue() != null) {
                                optAnswered++;
                                if (sa.getBoolValue().equals(opt.isCorrect())) {
                                    optCorrect++;
                                }
                                break;
                            }
                        }
                    }
                    Double optRate = submittedCount == 0 ? null : Math.round(optCorrect * 1000.0 / submittedCount) / 10.0;
                    optList.add(new OptionStatDto(opt.getId(), opt.getLabel(), optAnswered, optCorrect, optRate));
                }
                optionStats = optList;
            }

            stats.add(new QuestionStatDto(qu.getId(), qu.getOrderIndex(), qu.getType(), qu.getContent(),
                    answeredCount, fullCorrectCount, rate, optionStats));
        }
        return stats;
    }

    private static int durationOf(Quiz q) {
        return q.getDurationMinutes() == null ? 30 : q.getDurationMinutes();
    }

    private static void validateWindow(LocalDateTime start, LocalDateTime end) {
        if (start != null && end != null && !end.isAfter(start)) throw bad("Thời gian đóng phải sau thời gian mở");
    }

    private static AppException bad(String msg) {
        return new AppException(HttpStatus.BAD_REQUEST, msg);
    }

    private static String blankToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private record UploadEntry(String basename, byte[] bytes) {}
}
