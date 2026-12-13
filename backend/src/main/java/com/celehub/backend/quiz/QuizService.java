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
import com.celehub.backend.notification.DeadlineUrgency;
import com.celehub.backend.notification.NotificationService;
import com.celehub.backend.quiz.QuizDtos.*;
import com.celehub.backend.security.AuthUser;
import com.celehub.backend.storage.ImageProcessor;
import com.celehub.backend.storage.StorageService;
import com.celehub.backend.storage.UploadValidator;
import com.celehub.backend.topic.Topic;
import com.celehub.backend.topic.TopicService;
import com.celehub.backend.topic.TopicVisibilityMapper;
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
    private final QuizAttemptCheckRepository attemptCheckRepository;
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
    private final TopicService topicService;

    public QuizService(QuizRepository quizRepository, QuestionRepository questionRepository,
                       QuestionOptionRepository optionRepository, QuizAttemptRepository attemptRepository,
                       QuizAttemptCheckRepository attemptCheckRepository,
                       StudentAnswerRepository answerRepository, QuizShareRepository shareRepository,
                       EnrollmentRepository enrollmentRepository,
                       UserRepository userRepository, CourseService courseService,
                       NotificationService notificationService, QuizExcelParser excelParser,
                       List<QuizFileParser> fileParsers, ImageProcessor imageProcessor,
                       StorageService storageService, TopicService topicService) {
        this.quizRepository = quizRepository;
        this.questionRepository = questionRepository;
        this.optionRepository = optionRepository;
        this.attemptRepository = attemptRepository;
        this.attemptCheckRepository = attemptCheckRepository;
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
        this.topicService = topicService;
    }

    // =====================================================================
    //  GIẢNG VIÊN
    // =====================================================================

    @Transactional
    public QuizDto create(AuthUser me, Long courseId, CreateQuizRequest req) {
        Course c = courseService.requireTeacherOf(me, courseId);
        QuizMode mode = req.mode() == null ? QuizMode.EXAM : req.mode();
        if (mode == QuizMode.EXAM && req.durationMinutes() == null) {
            throw bad("Đề kiểm tra bắt buộc đặt thời gian làm bài");
        }
        RevealPolicy policy = resolveRevealPolicy(mode, req.revealPolicy(), req.revealAt());
        LocalDateTime revealAt = policy == RevealPolicy.AT_TIME ? req.revealAt() : null;
        validateWindow(req.startTime(), req.endTime());

        Quiz q = new Quiz(c, req.title().trim(), blankToNull(req.description()),
                req.durationMinutes(), req.startTime(), req.endTime());
        q.setCreatedBy(userRepository.getReferenceById(me.id()));
        q.setScoringConfig(req.scoringConfig());
        q.setGradeLevel(blankToNull(req.gradeLevel()));
        q.setSubject(blankToNull(req.subject()));
        q.setMode(mode);
        q.setRevealPolicy(policy);
        q.setRevealAt(revealAt);
        boolean showDiff = req.showDifficultyToStudents() != null
                ? req.showDifficultyToStudents()
                : (mode == QuizMode.PRACTICE);
        q.setShowDifficultyToStudents(showDiff);
        q.setBlueprint(req.blueprint());
        q.setShuffleEnabled(Boolean.TRUE.equals(req.shuffleEnabled()));
        q = quizRepository.save(q);
        int n = saveQuestions(q, req.questions(), me);
        return toDto(q, n, null, me.role());
    }

    /** Nhập quiz từ tệp (.xlsx/.tex/.docx); trả { quiz, warnings, missingImages }. */
    @Transactional
    public QuizImportResponse importFile(AuthUser me, Long courseId, String title, String description,
                                         Integer durationMinutes, LocalDateTime startTime, LocalDateTime endTime,
                                         QuizMode mode, MultipartFile file) {
        return importFile(me, courseId, title, description, durationMinutes, startTime, endTime,
                mode, null, true, file);
    }

    /** Nhập quiz từ tệp (.xlsx/.tex/.docx) kèm gợi ý chủ đề mức C0 (defaultTopicId + inheritPreviousTopic). */
    @Transactional
    public QuizImportResponse importFile(AuthUser me, Long courseId, String title, String description,
                                         Integer durationMinutes, LocalDateTime startTime, LocalDateTime endTime,
                                         QuizMode mode, Long defaultTopicId, boolean inheritPreviousTopic,
                                         MultipartFile file) {
        if (title == null || title.isBlank()) throw bad("Tên đề không được để trống");
        QuizMode resolvedMode = mode == null ? QuizMode.EXAM : mode;
        if (resolvedMode == QuizMode.EXAM && (durationMinutes == null || durationMinutes < 1 || durationMinutes > 600)) {
            throw bad("Thời gian làm bài phải từ 1 đến 600 phút");
        }
        if (durationMinutes != null && (durationMinutes < 1 || durationMinutes > 600)) {
            throw bad("Thời gian làm bài phải từ 1 đến 600 phút");
        }
        if (file == null || file.isEmpty()) {
            throw bad("Vui lòng chọn tệp để nhập đề");
        }
        Course course = courseService.requireTeacherOf(me, courseId);

        if (defaultTopicId != null) {
            topicService.validateAssignableTopic(me, course, defaultTopicId);
        }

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

        List<QuizQuestionInput> questionsWithTopics = applyTopicFallbackC0(
                me, course, parsed.questions(), defaultTopicId, inheritPreviousTopic);

        QuizDto quizDto = create(me, courseId, new CreateQuizRequest(
                title, description, durationMinutes, startTime, endTime,
                null, null, null, questionsWithTopics, resolvedMode, null, null, null, null));
        return new QuizImportResponse(quizDto, parsed.warnings(), parsed.missingImages());
    }

    private List<QuizQuestionInput> applyTopicFallbackC0(AuthUser me, Course course,
                                                         List<QuizQuestionInput> inputs,
                                                         Long defaultTopicId,
                                                         boolean inheritPreviousTopic) {
        if (inputs == null || inputs.isEmpty()) return inputs;
        List<QuizQuestionInput> out = new ArrayList<>(inputs.size());
        Long lastResolvedTopicId = null;
        for (QuizQuestionInput in : inputs) {
            Long resolvedId = in.topicId();
            if (resolvedId == null && in.topic() != null && !in.topic().isBlank()) {
                Topic found = topicService.resolveForImport(me, course, in.topic());
                if (found != null) {
                    resolvedId = found.getId();
                }
            }
            if (resolvedId != null) {
                lastResolvedTopicId = resolvedId;
            } else if (inheritPreviousTopic && lastResolvedTopicId != null) {
                resolvedId = lastResolvedTopicId;
            } else if (defaultTopicId != null) {
                resolvedId = defaultTopicId;
                lastResolvedTopicId = defaultTopicId;
            }
            out.add(new QuizQuestionInput(
                    in.type(), in.points(), in.content(), in.explanation(),
                    in.imageUrl(), in.imageWidth(), in.imageHeight(), in.pendingImage(),
                    in.correctAnswer(), in.options(), in.difficulty(),
                    resolvedId, in.topic(), in.knowledgeNote()));
        }
        return out;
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
                .map(q -> toDto(q, questionRepository.countByQuizId(q.getId()), null, me.role())).toList();
    }

    @Transactional(readOnly = true)
    public QuizDetailDto preview(AuthUser me, Long quizId) {
        return detail(loadReadable(me, quizId), me);
    }

    @Transactional
    public QuizDto update(AuthUser me, Long quizId, UpdateQuizRequest req) {
        Quiz q = loadManage(me, quizId);
        boolean hasAttempts = attemptRepository.countByQuizId(q.getId()) > 0;
        if (req.mode() != null && req.mode() != q.getMode() && hasAttempts) {
            throw new AppException(HttpStatus.CONFLICT, "Đã có học viên làm bài, không thể đổi chế độ đề");
        }
        if (req.showDifficultyToStudents() != null
                && req.showDifficultyToStudents() != q.isShowDifficultyToStudents()
                && q.getMode() == QuizMode.EXAM
                && hasAttempts) {
            throw new AppException(HttpStatus.CONFLICT,
                    "Đã có học viên làm bài kiểm tra, không thể đổi cấu hình hiển thị độ khó");
        }
        if (req.shuffleEnabled() != null
                && req.shuffleEnabled() != q.isShuffleEnabled()
                && hasAttempts) {
            throw new AppException(HttpStatus.CONFLICT,
                    "Đã có học viên làm bài, không thể đổi cấu hình xáo đề");
        }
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
        if (req.mode() != null) {
            q.setMode(req.mode());
        }
        if (req.durationMinutes() != null) q.setDurationMinutes(req.durationMinutes());
        if (q.getMode() == QuizMode.EXAM && q.getDurationMinutes() == null) {
            throw bad("Đề kiểm tra bắt buộc đặt thời gian làm bài");
        }
        if (req.startTime() != null) q.setStartTime(req.startTime());
        if (req.endTime() != null) q.setEndTime(req.endTime());
        if (req.scoringConfig() != null) q.setScoringConfig(req.scoringConfig());
        if (req.gradeLevel() != null) q.setGradeLevel(blankToNull(req.gradeLevel()));
        if (req.subject() != null) q.setSubject(blankToNull(req.subject()));
        if (req.showDifficultyToStudents() != null) q.setShowDifficultyToStudents(req.showDifficultyToStudents());
        if (req.blueprint() != null) {
            boolean emptyCounts = req.blueprint().counts() == null || req.blueprint().counts().isEmpty();
            boolean emptyTopics = req.blueprint().byTopic() == null || req.blueprint().byTopic().isEmpty();
            q.setBlueprint(emptyCounts && emptyTopics ? null : req.blueprint());
        }
        if (req.shuffleEnabled() != null) q.setShuffleEnabled(req.shuffleEnabled());

        if (q.getMode() == QuizMode.PRACTICE) {
            q.setRevealPolicy(RevealPolicy.AFTER_SUBMIT);
            q.setRevealAt(null);
        } else if (req.revealPolicy() != null || req.revealAt() != null) {
            RevealPolicy nextPolicy = req.revealPolicy() != null ? req.revealPolicy() : q.getRevealPolicy();
            LocalDateTime nextRevealAt = req.revealAt() != null ? req.revealAt() : q.getRevealAt();
            if (q.isAnswersReleased() && nextPolicy != q.getRevealPolicy()) {
                throw new AppException(HttpStatus.CONFLICT, "Đáp án đã được công bố cho học viên, không thể đổi chính sách");
            }
            RevealPolicy validated = resolveRevealPolicy(q.getMode(), nextPolicy, nextRevealAt);
            q.setRevealPolicy(validated);
            q.setRevealAt(validated == RevealPolicy.AT_TIME ? nextRevealAt : null);
        }

        validateWindow(q.getStartTime(), q.getEndTime());
        return toDto(q, questionRepository.countByQuizId(q.getId()), null, me.role());
    }

    /** Cập nhật hạn nộp (endTime) cho cả quiz đã xuất bản hoặc đã có học viên làm bài; truyền null để bỏ hạn nộp. */
    @Transactional
    public QuizDto updateDeadline(AuthUser me, Long quizId, UpdateQuizDeadlineRequest req) {
        Quiz q = loadManage(me, quizId);
        LocalDateTime nextEndTime = req == null ? null : req.endTime();
        validateWindow(q.getStartTime(), nextEndTime);
        q.setEndTime(nextEndTime);
        return toDto(q, questionRepository.countByQuizId(q.getId()), null, me.role());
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
        saveQuestions(fresh, inputs, me);
        return detail(fresh, me);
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
        if (q.isPublished()) return toDto(q, n, null, me.role());
        if (n == 0) throw new AppException(HttpStatus.CONFLICT, "Quiz chưa có câu hỏi nào");
        if (q.getMode() == QuizMode.EXAM) {
            if (q.getDurationMinutes() == null || q.getDurationMinutes() < 1) {
                throw new AppException(HttpStatus.CONFLICT, "Chưa đặt thời gian làm bài");
            }
            if (q.getEndTime() == null) throw new AppException(HttpStatus.CONFLICT, "Chưa đặt thời gian đóng quiz");
            if (!q.getEndTime().isAfter(LocalDateTime.now())) {
                throw new AppException(HttpStatus.CONFLICT, "Thời gian đóng quiz phải ở tương lai");
            }
        } else {
            if (q.getDurationMinutes() != null && q.getDurationMinutes() < 1) {
                throw new AppException(HttpStatus.CONFLICT, "Thời gian làm bài không hợp lệ");
            }
            if (q.getEndTime() != null && !q.getEndTime().isAfter(LocalDateTime.now())) {
                throw new AppException(HttpStatus.CONFLICT, "Thời gian đóng quiz phải ở tương lai");
            }
        }

        List<String> missingImages = collectPendingImages(q.getId());
        if (!missingImages.isEmpty()) {
            throw new AppException(HttpStatus.CONFLICT,
                    "Không thể xuất bản vì còn thiếu ảnh: " + String.join(", ", missingImages));
        }

        q.setPublished(true);
        if (q.getCourse() != null) {
            Long courseId = q.getCourse().getId();
            String notifTitle = q.getMode() == QuizMode.PRACTICE
                    ? "Bài ôn tập mới: " + q.getTitle()
                    : "Quiz mới: " + q.getTitle();
            String endNote = q.getEndTime() != null
                    ? " - đóng lúc " + q.getEndTime().format(FULL)
                    : " - không giới hạn thời gian mở";
            notificationService.createForUsers(enrollmentRepository.findActiveStudentIds(courseId),
                    notifTitle,
                    q.getCourse().getCourseName() + endNote,
                    courseId, REF, q.getId());
        }
        return toDto(q, n, null, me.role());
    }

    @Transactional
    public QuizDto releaseAnswers(AuthUser me, Long quizId) {
        Quiz q = loadManage(me, quizId);
        if (!q.isAnswersReleased()) {
            q.setAnswersReleased(true);
            q.setAnswersReleasedAt(LocalDateTime.now());
        }
        return toDto(q, questionRepository.countByQuizId(q.getId()), null, me.role());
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

        // Gom theo từng học viên: giữ attempt đại diện (lượt nộp mới nhất hoặc đang làm dở) + count + bestScore
        Map<Long, List<QuizAttempt>> attemptsByStudent = attempts.stream()
                .collect(Collectors.groupingBy(a -> a.getStudent().getId()));
        Map<Long, QuizAttempt> representativeByStudent = new HashMap<>();
        Map<Long, Integer> attemptCountByStudent = new HashMap<>();
        Map<Long, BigDecimal> bestScoreByStudent = new HashMap<>();
        List<QuizAttempt> representativeSubmitted = new ArrayList<>();

        for (Map.Entry<Long, List<QuizAttempt>> entry : attemptsByStudent.entrySet()) {
            Long sid = entry.getKey();
            List<QuizAttempt> list = entry.getValue();
            attemptCountByStudent.put(sid, list.size());

            BigDecimal best = list.stream()
                    .filter(a -> a.getSubmittedAt() != null && a.getScore() != null)
                    .map(QuizAttempt::getScore)
                    .max(Comparator.naturalOrder())
                    .orElse(null);
            bestScoreByStudent.put(sid, best);

            QuizAttempt latestSubmitted = list.stream()
                    .filter(a -> a.getSubmittedAt() != null)
                    .max(Comparator.comparingInt(QuizAttempt::getAttemptNo).thenComparing(QuizAttempt::getId))
                    .orElse(null);
            QuizAttempt active = list.stream()
                    .filter(a -> a.getSubmittedAt() == null)
                    .max(Comparator.comparingInt(QuizAttempt::getAttemptNo).thenComparing(QuizAttempt::getId))
                    .orElse(null);

            QuizAttempt rep = latestSubmitted != null ? latestSubmitted : active;
            if (rep != null) {
                representativeByStudent.put(sid, rep);
            }
            if (latestSubmitted != null) {
                representativeSubmitted.add(latestSubmitted);
            }
        }

        List<StudentResultDto> rows = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (Enrollment e : roster) {
            var u = e.getStudent();
            seen.add(u.getId());
            rows.add(row(u.getId(), u.getFullName(), u.getEmail(),
                    representativeByStudent.get(u.getId()),
                    attemptCountByStudent.getOrDefault(u.getId(), 0),
                    bestScoreByStudent.get(u.getId())));
        }
        for (Long sid : attemptsByStudent.keySet()) {
            if (seen.add(sid)) {
                QuizAttempt rep = representativeByStudent.get(sid);
                if (rep != null) {
                    var u = rep.getStudent();
                    rows.add(row(sid, u.getFullName(), u.getEmail(), rep,
                            attemptCountByStudent.getOrDefault(sid, 0), bestScoreByStudent.get(sid)));
                }
            }
        }
        rows.sort(Comparator.comparing(StudentResultDto::fullName, String.CASE_INSENSITIVE_ORDER));

        List<BigDecimal> scores = representativeSubmitted.stream()
                .filter(a -> a.getScore() != null)
                .map(QuizAttempt::getScore)
                .toList();
        BigDecimal avg = scores.isEmpty() ? null
                : scores.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                        .divide(BigDecimal.valueOf(scores.size()), 2, RoundingMode.HALF_UP);
        int[] hist = new int[10];
        for (BigDecimal s : scores) hist[Math.max(0, Math.min(9, s.intValue()))]++;
        int inProgress = (int) attemptsByStudent.values().stream()
                .filter(list -> list.stream().noneMatch(a -> a.getSubmittedAt() != null)
                        && list.stream().anyMatch(a -> a.getSubmittedAt() == null))
                .count();

        List<Question> questions = questionRepository.findByQuizWithOptions(quizId);
        List<Long> repAttemptIds = representativeSubmitted.stream().map(QuizAttempt::getId).toList();
        List<StudentAnswer> submittedAnswers = repAttemptIds.isEmpty() ? List.of() : answerRepository.findByAttemptIdIn(repAttemptIds);
        List<QuestionStatDto> qStats = buildQuestionStats(questions, submittedAnswers, q.getScoringConfig(), representativeSubmitted.size());
        List<DifficultyStatDto> diffStats = buildDifficultyStats(questions, qStats, representativeSubmitted.size());

        return new QuizResultsDto(toDto(q, qStats.size(), null, me.role()), rows.size(), representativeSubmitted.size(), inProgress, avg,
                scores.stream().max(Comparator.naturalOrder()).orElse(null),
                scores.stream().min(Comparator.naturalOrder()).orElse(null),
                Arrays.stream(hist).boxed().toList(), rows, qStats, diffStats);
    }

    private StudentResultDto row(Long id, String name, String email, QuizAttempt a, int attemptCount, BigDecimal bestScore) {
        if (a == null) return new StudentResultDto(id, null, name, email, "NOT_STARTED", null, 0, false, null, null, null, 0, null);
        boolean done = a.getSubmittedAt() != null;
        Long dur = done ? Duration.between(a.getStartedAt(), a.getSubmittedAt()).getSeconds() : null;
        return new StudentResultDto(id, a.getId(), name, email, done ? "SUBMITTED" : "IN_PROGRESS",
                done ? a.getScore() : null, a.getExitCount(), a.isAutoSubmitted(),
                a.getStartedAt(), a.getSubmittedAt(), dur, attemptCount, bestScore);
    }

    // =====================================================================
    //  HỌC VIÊN
    // =====================================================================

    /** Thông tin cho màn Quiz Lobby (số câu, thời gian, quy chế). */
    @Transactional(readOnly = true)
    public QuizDto info(AuthUser me, Long quizId) {
        Quiz q = loadForStudent(me, quizId);
        List<QuizAttempt> mine = attemptRepository.findByQuizAndStudentOrderByAttemptNoDesc(quizId, me.id());
        QuizAttempt latestSubmitted = mine.stream().filter(a -> a.getSubmittedAt() != null).findFirst().orElse(null);
        return toDto(q, questionRepository.countByQuizId(quizId), latestSubmitted, me.role());
    }

    /** Lịch sử các lượt làm của học viên cho 1 quiz (sắp attemptNo DESC). */
    @Transactional(readOnly = true)
    public List<QuizAttemptSummaryDto> myAttempts(AuthUser me, Long quizId) {
        Quiz q = loadForStudent(me, quizId);
        LocalDateTime now = LocalDateTime.now();
        int totalQuestions = (int) questionRepository.countByQuizId(quizId);
        List<QuizAttempt> list = attemptRepository.findByQuizAndStudentOrderByAttemptNoDesc(quizId, me.id());
        List<QuizAttemptSummaryDto> out = new ArrayList<>(list.size());
        for (QuizAttempt a : list) {
            RevealState rev = canReveal(q, a, now, Role.STUDENT);
            int correctCount = 0;
            if (a.getSubmittedAt() != null) {
                QuizScoring.GradeResult g = grade(q, a.getId());
                correctCount = g.correctCount();
            }
            out.add(new QuizAttemptSummaryDto(
                    a.getId(), a.getAttemptNo(), a.getScore(), correctCount, totalQuestions,
                    a.getStartedAt(), a.getSubmittedAt(), a.isAutoSubmitted(),
                    rev.reviewAvailable(), rev.reviewAvailableAt(), rev.reviewLockReason()));
        }
        return out;
    }

    /** Quiz của học viên dưới dạng item của tab Bài tập (gộp với bài tự luận). */
    @Transactional(readOnly = true)
    public List<AssignmentDto> mineAsTasks(AuthUser me, Long courseId) {
        LocalDateTime now = LocalDateTime.now();
        List<Quiz> quizzes = quizRepository.findPublishedForStudent(me.id(), courseId == null ? 0L : courseId, now);
        if (quizzes.isEmpty()) return List.of();
        List<Long> ids = quizzes.stream().map(Quiz::getId).toList();
        Map<Long, List<QuizAttempt>> byQuiz = attemptRepository.findByStudentAndQuizIds(me.id(), ids).stream()
                .collect(Collectors.groupingBy(a -> a.getQuiz().getId()));
        return quizzes.stream().map(q -> quizTask(q, byQuiz.getOrDefault(q.getId(), List.of()), now)).toList();
    }

    private AssignmentDto quizTask(Quiz q, List<QuizAttempt> attempts, LocalDateTime now) {
        QuizAttempt active = attempts.stream().filter(a -> a.getSubmittedAt() == null).findFirst().orElse(null);
        QuizAttempt latestSubmitted = attempts.stream()
                .filter(a -> a.getSubmittedAt() != null)
                .max(Comparator.comparingInt(QuizAttempt::getAttemptNo).thenComparing(QuizAttempt::getId))
                .orElse(null);
        QuizAttempt rep = active != null ? active : latestSubmitted;

        String status;
        String quizStatus;
        BigDecimal score = null;
        if (latestSubmitted != null && active == null) {
            status = "GRADED";
            quizStatus = "SUBMITTED";
            score = latestSubmitted.getScore();
        } else if (active != null) {
            status = "PENDING";
            quizStatus = "IN_PROGRESS";
        } else if (q.getEndTime() != null && !now.isBefore(q.getEndTime())) {
            status = "OVERDUE";
            quizStatus = "MISSED";
        } else {
            status = "PENDING";
            quizStatus = "NOT_STARTED";
        }

        BigDecimal bestScore = attempts.stream()
                .filter(a -> a.getSubmittedAt() != null && a.getScore() != null)
                .map(QuizAttempt::getScore)
                .max(Comparator.naturalOrder())
                .orElse(null);

        boolean closedByWindow = q.getEndTime() != null && !now.isBefore(q.getEndTime());
        boolean canSubmit = q.getMode() == QuizMode.PRACTICE
                ? !closedByWindow
                : (latestSubmitted == null && !closedByWindow);
        String closedReason = canSubmit ? null : (latestSubmitted != null && q.getMode() == QuizMode.EXAM
                ? "Bạn đã hoàn thành bài kiểm tra này" : "Quiz đã đóng");

        Course c = q.getCourse();
        Long minutesLeft = q.getEndTime() == null ? null : Duration.between(now, q.getEndTime()).toMinutes();
        boolean isDone = "GRADED".equals(status) || (q.getMode() == QuizMode.PRACTICE && q.getEndTime() == null);
        DeadlineUrgency urgency = DeadlineUrgency.of(q.getEndTime(), now, false, isDone);
        return new AssignmentDto(q.getId(), "QUIZ", c.getId(), c.getCourseName(), q.getTitle(), q.getDescription(),
                null, q.getEndTime(), BigDecimal.TEN, q.getCreatedAt(), minutesLeft, status, null,
                null, null, null, q.getMode() == QuizMode.EXAM, quizStatus, score,
                rep == null ? 0 : rep.getExitCount(),
                q.getDurationMinutes(), rep == null ? null : rep.getId(),
                false, false, canSubmit, closedReason, q.getMode(), attempts.size(), bestScore, urgency.name());
    }

    /**
     * Bắt đầu hoặc TIẾP TỤC quiz.
     * - EXAM: tối đa 1 lượt; mỗi lần resume khi làm dở cộng exitCount (> 2 tự nộp).
     * - PRACTICE: làm lại không giới hạn (attemptNo = max + 1), không tăng exitCount khi resume, durationMinutes có thể null.
     */
    @Transactional
    public QuizSessionDto start(AuthUser me, Long quizId) {
        Quiz q = loadForStudent(me, quizId);
        // Khóa dòng Enrollment của chính HV để tuần tự hóa start() chống race condition
        enrollmentRepository.lockActive(q.getCourse().getId(), me.id())
                .orElseThrow(() -> new AppException(HttpStatus.FORBIDDEN, "Bạn không thuộc lớp học này"));

        LocalDateTime now = LocalDateTime.now();
        QuizAttempt active = attemptRepository.findActiveByQuizAndStudent(quizId, me.id()).orElse(null);
        if (active != null) {
            if (active.getEndsAt() != null && !now.isBefore(active.getEndsAt())) {
                return finished(active, q, finalizeAttempt(active, true, now));
            }
            if (active.getModeSnapshot() == QuizMode.EXAM) {
                active.incrementExit();
                if (active.getExitCount() > MAX_EXITS) {
                    return finished(active, q, finalizeAttempt(active, true, now));
                }
            }
            return running(active, q, now);
        }

        if (q.getMode() == QuizMode.EXAM) {
            List<QuizAttempt> existing = attemptRepository.findByQuizAndStudentOrderByAttemptNoDesc(quizId, me.id());
            if (!existing.isEmpty()) {
                throw new AppException(HttpStatus.CONFLICT, "Bạn đã hoàn thành quiz này. Mỗi bài kiểm tra chỉ được làm một lần");
            }
        }

        if (q.getStartTime() != null && now.isBefore(q.getStartTime())) {
            throw new AppException(HttpStatus.CONFLICT, "Quiz chưa mở");
        }
        if (q.getEndTime() != null && !now.isBefore(q.getEndTime())) {
            throw new AppException(HttpStatus.CONFLICT, "Quiz đã đóng");
        }
        if (questionRepository.countByQuizId(quizId) == 0) {
            throw new AppException(HttpStatus.CONFLICT, "Quiz chưa có câu hỏi");
        }

        LocalDateTime ends = null;
        if (q.getMode() == QuizMode.EXAM) {
            ends = now.plusMinutes(durationOf(q));
            if (q.getEndTime() != null && q.getEndTime().isBefore(ends)) ends = q.getEndTime();
        } else if (q.getDurationMinutes() != null) {
            ends = now.plusMinutes(q.getDurationMinutes());
            if (q.getEndTime() != null && q.getEndTime().isBefore(ends)) ends = q.getEndTime();
        } else if (q.getEndTime() != null) {
            ends = q.getEndTime();
        }

        int nextNo = attemptRepository.findMaxAttemptNo(quizId, me.id()) + 1;
        QuizAttempt a = attemptRepository.save(new QuizAttempt(
                q, userRepository.getReferenceById(me.id()), now, ends, q.getMode(), nextNo));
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
        if (a.getModeSnapshot() == QuizMode.PRACTICE
                && attemptCheckRepository.existsByAttemptIdAndQuestionId(attemptId, req.questionId())) {
            throw new AppException(HttpStatus.CONFLICT, "Câu hỏi này đã được kiểm tra đáp án và khóa trong lượt làm hiện tại");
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

    @Transactional(noRollbackFor = AppException.class)
    public QuestionCheckDto checkQuestion(AuthUser me, Long attemptId, CheckQuestionRequest req) {
        QuizAttempt a = ownAttemptForUpdate(me, attemptId);
        if (a.getModeSnapshot() != QuizMode.PRACTICE) {
            throw new AppException(HttpStatus.CONFLICT, "Chế độ Kiểm tra không hỗ trợ kiểm tra đáp án từng câu");
        }
        if (a.getSubmittedAt() != null) {
            throw new AppException(HttpStatus.CONFLICT, "Bài đã được nộp");
        }
        LocalDateTime now = LocalDateTime.now();
        if (a.getEndsAt() != null && !now.isBefore(a.getEndsAt())) {
            finalizeAttempt(a, true, now);
            throw new AppException(HttpStatus.CONFLICT, "Đã hết giờ, bài đã được nộp tự động");
        }
        Quiz q = a.getQuiz();
        Question qu = questionRepository.findByIdWithOptions(req.questionId())
                .filter(x -> x.getQuiz().getId().equals(q.getId()))
                .orElseThrow(() -> bad("Câu hỏi không thuộc quiz này"));
        if (!attemptCheckRepository.existsByAttemptIdAndQuestionId(attemptId, qu.getId())) {
            attemptCheckRepository.save(new QuizAttemptCheck(attemptId, qu.getId(), now));
        }
        List<StudentAnswer> rawAnswers = answerRepository.findByAttemptId(attemptId).stream()
                .filter(sa -> sa.getQuestionId().equals(qu.getId()))
                .toList();
        return toQuestionCheckDto(qu, rawAnswers, q, a.getId());
    }

    @Transactional
    public QuizResultDto submit(AuthUser me, Long attemptId) {
        QuizAttempt a = ownAttemptForUpdate(me, attemptId);
        if (a.getSubmittedAt() != null) return resultOf(a, grade(a.getQuiz(), a.getId()));
        return finalizeAttempt(a, false, LocalDateTime.now());
    }

    /** Xem lại từng câu — kiểm tra qua nguồn chân lý duy nhất canReveal(). */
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
        RevealState reveal = canReveal(q, a, LocalDateTime.now(), me.role());
        if (!reveal.reviewAvailable()) {
            throw new AppException(HttpStatus.CONFLICT, reveal.reviewLockReason());
        }

        List<Question> qs = questionRepository.findByQuizWithOptions(q.getId());
        List<StudentAnswer> rawAnswers = answerRepository.findByAttemptId(a.getId());
        QuizScoring.GradeResult g = QuizScoring.grade(qs, rawAnswers, q.getScoringConfig());
        Map<Long, SavedAnswerDto> savedMap = toSavedAnswersMap(qs, rawAnswers);

        List<QuizShuffle.ShuffledQuestion> ordered = QuizShuffle.orderForAttempt(
                qs, q.getId(), a.getId(), q.isShuffleEnabled());
        List<ReviewQuestionDto> out = new ArrayList<>(ordered.size());
        boolean hideDiff = me.role() == Role.STUDENT && !q.isShowDifficultyToStudents();
        for (QuizShuffle.ShuffledQuestion sq : ordered) {
            Question qu = sq.question();
            SavedAnswerDto saved = savedMap.get(qu.getId());
            QuizScoring.QuestionOutcome outcome = g.outcomes().get(qu.getId());
            Topic visibleTopic = TopicVisibilityMapper.visibleTopic(qu.getTopic(), me);
            List<OptionDto> optDtos = sq.options().stream()
                    .map(so -> toOptionDto(so.option(), so.displayLabel()))
                    .toList();
            out.add(new ReviewQuestionDto(
                    qu.getId(),
                    sq.displayOrderIndex(),
                    qu.getType(),
                    QuizScoring.questionMaxPoints(qu, q.getScoringConfig()),
                    qu.getContent(),
                    qu.getExplanation(),
                    qu.getImageUrl(),
                    qu.getImageWidth(),
                    qu.getImageHeight(),
                    qu.getPendingImage(),
                    qu.getCorrectAnswer(),
                    optDtos,
                    saved == null ? null : saved.selectedOptionId(),
                    saved == null ? null : saved.tfChoices(),
                    saved == null ? null : saved.answerText(),
                    outcome == null ? BigDecimal.ZERO : outcome.earnedPoints().setScale(2, RoundingMode.HALF_UP),
                    outcome == null ? null : outcome.correctFlag(),
                    hideDiff ? null : qu.getDifficulty(),
                    visibleTopic == null ? null : visibleTopic.getId(),
                    TopicVisibilityMapper.visibleTopicNameOrPlaceholder(qu.getTopic(), me),
                    TopicVisibilityMapper.visibleTopicPath(qu.getTopic(), me),
                    qu.getKnowledgeNote()));
        }
        Long courseId = q.getCourse() == null ? null : q.getCourse().getId();
        List<DifficultyStatDto> diffStats = buildReviewDifficultyStats(qs, g.outcomes(), hideDiff);
        return new QuizReviewDto(resultOf(a, g), courseId, q.getTitle(), a.getExitCount(), out, diffStats);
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

    private int saveQuestions(Quiz q, List<QuizQuestionInput> inputs, AuthUser me) {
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
            question.setDifficulty(in.difficulty());
            question.setKnowledgeNote(blankToNull(in.knowledgeNote()));
            if (in.topicId() != null) {
                question.setTopic(topicService.validateAssignableTopic(me, q.getCourse(), in.topicId()));
            } else if (in.topic() != null && !in.topic().isBlank()) {
                question.setTopic(topicService.resolveForImport(me, q.getCourse(), in.topic()));
            }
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

    private QuizDetailDto detail(Quiz q, AuthUser viewer) {
        List<Question> qs = questionRepository.findByQuizWithOptions(q.getId());
        return new QuizDetailDto(toDto(q, qs.size(), null, viewer.role()), qs.stream().map(x -> new QuestionDto(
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
                x.getOptions().stream().map(QuizService::toOptionDto).toList(),
                x.getDifficulty(),
                TopicVisibilityMapper.visibleTopicId(x.getTopic(), viewer),
                TopicVisibilityMapper.visibleTopicNameOrPlaceholder(x.getTopic(), viewer),
                TopicVisibilityMapper.visibleTopicPath(x.getTopic(), viewer),
                x.getKnowledgeNote())).toList());
    }

    private static OptionDto toOptionDto(QuestionOption o) {
        return toOptionDto(o, o.getLabel());
    }

    private static OptionDto toOptionDto(QuestionOption o, String labelOverride) {
        return new OptionDto(o.getId(), labelOverride, o.getContent(), o.isCorrect(),
                o.getImageUrl(), o.getImageWidth(), o.getImageHeight(), o.getPendingImage());
    }

    public static RevealState canReveal(Quiz q, QuizAttempt a, LocalDateTime now, Role role) {
        if (a == null || a.getSubmittedAt() == null) {
            return new RevealState(false, null, "Chỉ xem lại được sau khi đã nộp bài");
        }
        if (role == Role.ADMIN || role == Role.TEACHER) {
            return new RevealState(true, null, null);
        }
        if (q.getMode() == QuizMode.PRACTICE) {
            return new RevealState(true, a.getSubmittedAt(), null);
        }
        RevealPolicy policy = q.getRevealPolicy();
        return switch (policy) {
            case AFTER_SUBMIT -> new RevealState(true, a.getSubmittedAt(), null);
            case AFTER_END -> {
                if (q.getEndTime() == null || !now.isBefore(q.getEndTime())) {
                    yield new RevealState(true, q.getEndTime(), null);
                }
                yield new RevealState(false, q.getEndTime(), "Đáp án sẽ mở sau " + q.getEndTime().format(FULL));
            }
            case AT_TIME -> {
                if (q.getRevealAt() != null && !now.isBefore(q.getRevealAt())) {
                    yield new RevealState(true, q.getRevealAt(), null);
                }
                String msg = q.getRevealAt() != null
                        ? "Đáp án sẽ mở lúc " + q.getRevealAt().format(FULL)
                        : "Chưa đến thời điểm mở đáp án";
                yield new RevealState(false, q.getRevealAt(), msg);
            }
            case MANUAL -> {
                if (q.isAnswersReleased()) {
                    yield new RevealState(true, q.getAnswersReleasedAt(), null);
                }
                yield new RevealState(false, null, "Chờ giảng viên công bố đáp án");
            }
        };
    }

    private QuizDto toDto(Quiz q, long questionCount, QuizAttempt latestSubmitted, Role role) {
        Course c = q.getCourse();
        RevealState rev = role == Role.STUDENT
                ? canReveal(q, latestSubmitted, LocalDateTime.now(), role)
                : new RevealState(true, null, null);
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
                q.getCreatedAt(),
                q.getMode(),
                q.getRevealPolicy(),
                q.getRevealAt(),
                q.isAnswersReleased(),
                rev.reviewAvailable(),
                rev.reviewAvailableAt(),
                rev.reviewLockReason(),
                q.isShowDifficultyToStudents(),
                q.getBlueprint(),
                q.isShuffleEnabled());
    }

    private QuizSessionDto running(QuizAttempt a, Quiz q, LocalDateTime now) {
        List<Question> qs = questionRepository.findByQuizWithOptions(q.getId());
        long remaining = a.getEndsAt() == null ? -1L : Math.max(0, Duration.between(now, a.getEndsAt()).getSeconds());
        boolean showDiff = q.isShowDifficultyToStudents();
        List<QuizShuffle.ShuffledQuestion> ordered = QuizShuffle.orderForAttempt(
                qs, q.getId(), a.getId(), q.isShuffleEnabled());
        List<StudentQuestionDto> list = ordered.stream().map(sq -> {
            Question x = sq.question();
            return new StudentQuestionDto(
                    x.getId(),
                    sq.displayOrderIndex(),
                    x.getType(),
                    QuizScoring.questionMaxPoints(x, q.getScoringConfig()),
                    x.getContent(),
                    x.getImageUrl(),
                    x.getImageWidth(),
                    x.getImageHeight(),
                    sq.options().stream().map(so -> {
                        QuestionOption o = so.option();
                        return new PublicOptionDto(
                                o.getId(), so.displayLabel(), o.getContent(),
                                o.getImageUrl(), o.getImageWidth(), o.getImageHeight());
                    }).toList(),
                    showDiff ? x.getDifficulty() : null);
        }).toList();
        List<StudentAnswer> rawAnswers = answerRepository.findByAttemptId(a.getId());
        Map<Long, SavedAnswerDto> answers = toSavedAnswersMap(qs, rawAnswers);

        Map<Long, QuestionCheckDto> checkedQuestions = new LinkedHashMap<>();
        if (a.getModeSnapshot() == QuizMode.PRACTICE) {
            Set<Long> checkedIds = attemptCheckRepository.findByAttemptId(a.getId()).stream()
                    .map(QuizAttemptCheck::getQuestionId)
                    .collect(Collectors.toSet());
            if (!checkedIds.isEmpty()) {
                Map<Long, List<StudentAnswer>> ansByQ = rawAnswers.stream()
                        .collect(Collectors.groupingBy(StudentAnswer::getQuestionId));
                for (QuizShuffle.ShuffledQuestion sq : ordered) {
                    Question qu = sq.question();
                    if (checkedIds.contains(qu.getId())) {
                        checkedQuestions.put(qu.getId(), toQuestionCheckDto(
                                qu, ansByQ.getOrDefault(qu.getId(), List.of()), q, a.getId()));
                    }
                }
            }
        }
        int maxExits = a.getModeSnapshot() == QuizMode.PRACTICE ? 0 : MAX_EXITS;
        Long courseId = q.getCourse() == null ? null : q.getCourse().getId();
        return new QuizSessionDto(false, false, a.getId(), q.getId(), courseId, q.getTitle(), q.getDurationMinutes(), remaining,
                a.getExitCount(), maxExits, a.getEndsAt(), list, answers, null, null, null,
                a.getModeSnapshot(), a.getAttemptNo(), showDiff, checkedQuestions);
    }

    private QuizSessionDto finished(QuizAttempt a, Quiz q, QuizResultDto r) {
        int maxExits = a.getModeSnapshot() == QuizMode.PRACTICE ? 0 : MAX_EXITS;
        Long courseId = q.getCourse() == null ? null : q.getCourse().getId();
        return new QuizSessionDto(true, r.autoSubmitted(), a.getId(), q.getId(), courseId, q.getTitle(), q.getDurationMinutes(), 0,
                a.getExitCount(), maxExits, a.getEndsAt(), null, null, r.score(), r.correctCount(), r.totalQuestions(),
                a.getModeSnapshot(), a.getAttemptNo(), q.isShowDifficultyToStudents(), Map.of());
    }

    private QuizResultDto finalizeAttempt(QuizAttempt a, boolean auto, LocalDateTime now) {
        QuizScoring.GradeResult g = grade(a.getQuiz(), a.getId());
        LocalDateTime at = a.getEndsAt() != null && now.isAfter(a.getEndsAt()) ? a.getEndsAt() : now;
        a.finish(g.score(), at, auto);
        return resultOf(a, g);
    }

    private QuizResultDto resultOf(QuizAttempt a, QuizScoring.GradeResult g) {
        RevealState rev = canReveal(a.getQuiz(), a, LocalDateTime.now(), Role.STUDENT);
        return new QuizResultDto(a.getId(), a.getQuiz().getId(), a.getScore(), g.correctCount(), g.totalQuestions(),
                a.isAutoSubmitted(), a.getSubmittedAt(),
                a.getModeSnapshot(), a.getAttemptNo(),
                rev.reviewAvailable(), rev.reviewAvailableAt(), rev.reviewLockReason());
    }

    private static QuestionCheckDto toQuestionCheckDto(Question qu, List<StudentAnswer> rawAnswers, Quiz q, long attemptId) {
        ScoringConfig cfg = q.getScoringConfig();
        ScoringConfig effective = cfg == null ? ScoringConfig.defaults() : cfg.withDefaults();
        BigDecimal maxPts = QuizScoring.questionMaxPoints(qu, effective);
        QuizScoring.QuestionOutcome outcome = QuizScoring.scoreQuestion(qu, rawAnswers, maxPts, effective);
        List<OptionDto> optDtos = QuizShuffle.optionsForQuestion(qu, q.getId(), attemptId, q.isShuffleEnabled())
                .stream()
                .map(so -> toOptionDto(so.option(), so.displayLabel()))
                .toList();
        return new QuestionCheckDto(
                qu.getId(),
                outcome.earnedPoints().setScale(2, RoundingMode.HALF_UP),
                maxPts.setScale(2, RoundingMode.HALF_UP),
                outcome.correctFlag(),
                qu.getCorrectAnswer(),
                optDtos,
                qu.getExplanation(),
                true);
    }

    private static RevealPolicy resolveRevealPolicy(QuizMode mode, RevealPolicy requested, LocalDateTime revealAt) {
        if (mode == QuizMode.PRACTICE) {
            return RevealPolicy.AFTER_SUBMIT;
        }
        RevealPolicy policy = requested == null ? RevealPolicy.AFTER_END : requested;
        if (policy == RevealPolicy.AT_TIME && revealAt == null) {
            throw bad("Vui lòng chọn thời điểm công bố đáp án");
        }
        return policy;
    }

    public record RevealState(boolean reviewAvailable, LocalDateTime reviewAvailableAt, String reviewLockReason) {}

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

    private static List<DifficultyStatDto> buildDifficultyStats(List<Question> questions,
                                                                List<QuestionStatDto> qStats,
                                                                int submittedCount) {
        if (questions == null || questions.isEmpty()) return List.of();
        Map<Long, QuestionStatDto> statByQId = new HashMap<>();
        for (QuestionStatDto st : qStats) {
            statByQId.put(st.questionId(), st);
        }
        Map<QuestionDifficulty, List<Question>> byDiff = new LinkedHashMap<>();
        for (QuestionDifficulty d : QuestionDifficulty.values()) {
            byDiff.put(d, new ArrayList<>());
        }
        List<Question> unassigned = new ArrayList<>();
        for (Question qu : questions) {
            if (qu.getDifficulty() == null) unassigned.add(qu);
            else byDiff.get(qu.getDifficulty()).add(qu);
        }

        List<DifficultyStatDto> out = new ArrayList<>();
        for (Map.Entry<QuestionDifficulty, List<Question>> e : byDiff.entrySet()) {
            if (!e.getValue().isEmpty()) {
                out.add(aggregateDifficulty(e.getKey(), e.getValue(), statByQId, submittedCount));
            }
        }
        if (!unassigned.isEmpty()) {
            out.add(aggregateDifficulty(null, unassigned, statByQId, submittedCount));
        }
        return out;
    }

    private static DifficultyStatDto aggregateDifficulty(QuestionDifficulty diff, List<Question> group,
                                                         Map<Long, QuestionStatDto> statByQId, int submittedCount) {
        int qCount = group.size();
        long correctSum = 0;
        for (Question qu : group) {
            QuestionStatDto st = statByQId.get(qu.getId());
            if (st != null) correctSum += st.correctCount();
        }
        long totalCount = (long) qCount * submittedCount;
        Double rate = totalCount == 0 ? null : Math.round(correctSum * 1000.0 / totalCount) / 10.0;
        return new DifficultyStatDto(diff, qCount, correctSum, totalCount, rate);
    }

    private static List<DifficultyStatDto> buildReviewDifficultyStats(List<Question> questions,
                                                                      Map<Long, QuizScoring.QuestionOutcome> outcomes,
                                                                      boolean hideDiff) {
        if (hideDiff || questions == null || questions.isEmpty()) return List.of();
        Map<QuestionDifficulty, int[]> counts = new LinkedHashMap<>();
        for (QuestionDifficulty d : QuestionDifficulty.values()) {
            counts.put(d, new int[2]); // [total, correct]
        }
        int[] unassigned = new int[2];
        for (Question qu : questions) {
            int[] bucket = qu.getDifficulty() == null ? unassigned : counts.get(qu.getDifficulty());
            bucket[0]++;
            QuizScoring.QuestionOutcome outcome = outcomes == null ? null : outcomes.get(qu.getId());
            if (outcome != null && Boolean.TRUE.equals(outcome.correctFlag())) {
                bucket[1]++;
            }
        }
        List<DifficultyStatDto> out = new ArrayList<>();
        for (Map.Entry<QuestionDifficulty, int[]> e : counts.entrySet()) {
            int tot = e.getValue()[0];
            if (tot > 0) {
                int corr = e.getValue()[1];
                double rate = Math.round(corr * 1000.0 / tot) / 10.0;
                out.add(new DifficultyStatDto(e.getKey(), tot, corr, tot, rate));
            }
        }
        if (unassigned[0] > 0) {
            double rate = Math.round(unassigned[1] * 1000.0 / unassigned[0]) / 10.0;
            out.add(new DifficultyStatDto(null, unassigned[0], unassigned[1], unassigned[0], rate));
        }
        return out;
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
