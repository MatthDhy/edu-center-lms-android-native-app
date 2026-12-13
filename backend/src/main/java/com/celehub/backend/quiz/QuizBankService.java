package com.celehub.backend.quiz;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.celehub.backend.common.AppException;
import com.celehub.backend.course.Course;
import com.celehub.backend.course.CourseService;
import com.celehub.backend.quiz.QuizBankDtos.CloneQuizRequest;
import com.celehub.backend.quiz.QuizBankDtos.QuizBankItemDto;
import com.celehub.backend.quiz.QuizBankDtos.SaveToBankRequest;
import com.celehub.backend.quiz.QuizBankDtos.SharedTeacherDto;
import com.celehub.backend.quiz.QuizDtos.QuizDto;
import com.celehub.backend.security.AuthUser;
import com.celehub.backend.user.Role;
import com.celehub.backend.user.User;
import com.celehub.backend.user.UserRepository;

@Service
public class QuizBankService {
    private final QuizRepository quizRepository;
    private final QuestionRepository questionRepository;
    private final QuizShareRepository shareRepository;
    private final UserRepository userRepository;
    private final CourseService courseService;

    public QuizBankService(QuizRepository quizRepository, QuestionRepository questionRepository,
                           QuizShareRepository shareRepository, UserRepository userRepository,
                           CourseService courseService) {
        this.quizRepository = quizRepository;
        this.questionRepository = questionRepository;
        this.shareRepository = shareRepository;
        this.userRepository = userRepository;
        this.courseService = courseService;
    }

    @Transactional(readOnly = true)
    public List<QuizBankItemDto> teacherBank(AuthUser me, String scope, String gradeLevel, String subject) {
        String gl = norm(gradeLevel);
        String subj = norm(subject);
        String sc = scope == null ? "mine" : scope.trim().toLowerCase();
        List<Quiz> list = switch (sc) {
            case "shared" -> quizRepository.findSharedTemplates(me.id(), gl, subj);
            case "mine" -> quizRepository.findMyTemplates(me.id(), gl, subj);
            default -> throw new AppException(HttpStatus.BAD_REQUEST, "scope chỉ nhận mine hoặc shared");
        };
        return toBankItems(list, false);
    }

    @Transactional(readOnly = true)
    public List<QuizBankItemDto> adminBank(String gradeLevel, String subject) {
        List<Quiz> list = quizRepository.findAllTemplates(norm(gradeLevel), norm(subject));
        return toBankItems(list, true);
    }

    @Transactional
    public QuizBankItemDto saveToBank(AuthUser me, Long quizId, SaveToBankRequest req) {
        Quiz src = quizRepository.findDetail(quizId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy quiz"));
        if (me.role() != Role.ADMIN && !isOwner(me, src)) {
            throw new AppException(HttpStatus.FORBIDDEN, "Chỉ tác giả đề mới được lưu vào Kho Quiz");
        }
        User creator = userRepository.findById(me.id())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng"));

        Quiz tpl = new Quiz(null, src.getTitle(), src.getDescription(),
                src.getDurationMinutes(), null, null);
        tpl.setCreatedBy(creator);
        tpl.setTemplate(true);
        tpl.setPublished(false);
        tpl.setSourceQuizId(src.getId());
        tpl.setScoringConfig(copyScoringConfig(src.getScoringConfig()));
        tpl.setGradeLevel(req != null && blankToNull(req.gradeLevel()) != null
                ? blankToNull(req.gradeLevel()) : src.getGradeLevel());
        tpl.setSubject(req != null && blankToNull(req.subject()) != null
                ? blankToNull(req.subject()) : src.getSubject());
        tpl.setMode(src.getMode());
        tpl.setRevealPolicy(src.getMode() == QuizMode.PRACTICE ? RevealPolicy.AFTER_SUBMIT : src.getRevealPolicy());
        tpl.setRevealAt(src.getRevealAt());
        tpl.setShowDifficultyToStudents(src.isShowDifficultyToStudents());
        tpl.setBlueprint(copyBlueprint(src.getBlueprint()));
        tpl.setShuffleEnabled(src.isShuffleEnabled());
        tpl = quizRepository.save(tpl);

        int count = cloneQuestions(src.getId(), tpl);
        return new QuizBankItemDto(
                tpl.getId(), tpl.getTitle(), tpl.getDescription(), tpl.getDurationMinutes(),
                count, tpl.getScoringConfig(), tpl.getGradeLevel(), tpl.getSubject(),
                creator.getId(), creator.getFullName(), List.of(), tpl.getCreatedAt());
    }

    @Transactional
    public QuizDto cloneToCourse(AuthUser me, Long quizId, CloneQuizRequest req) {
        Quiz src = quizRepository.findDetail(quizId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy đề mẫu"));
        boolean allowed = me.role() == Role.ADMIN
                || isOwner(me, src)
                || (src.isTemplate() && shareRepository.existsByQuizIdAndTeacherId(quizId, me.id()));
        if (!allowed) {
            throw new AppException(HttpStatus.FORBIDDEN, "Bạn không có quyền sử dụng đề mẫu này");
        }

        Course targetCourse = me.role() == Role.ADMIN
                ? courseService.load(req.courseId())
                : courseService.requireTeacherOf(me, req.courseId());
        User creator = userRepository.getReferenceById(me.id());

        String title = blankToNull(req.title()) != null ? blankToNull(req.title()) : src.getTitle();
        Quiz copy = new Quiz(targetCourse, title, src.getDescription(), src.getDurationMinutes(), null, null);
        copy.setCreatedBy(creator);
        copy.setTemplate(false);
        copy.setPublished(false);
        copy.setSourceQuizId(src.getId());
        copy.setScoringConfig(copyScoringConfig(src.getScoringConfig()));
        copy.setGradeLevel(src.getGradeLevel());
        copy.setSubject(src.getSubject());
        copy.setMode(src.getMode());
        copy.setRevealPolicy(src.getMode() == QuizMode.PRACTICE ? RevealPolicy.AFTER_SUBMIT : src.getRevealPolicy());
        copy.setRevealAt(src.getRevealAt());
        copy.setShowDifficultyToStudents(src.isShowDifficultyToStudents());
        copy.setBlueprint(copyBlueprint(src.getBlueprint()));
        copy.setShuffleEnabled(src.isShuffleEnabled());
        copy = quizRepository.save(copy);

        int count = cloneQuestions(src.getId(), copy);
        return new QuizDto(
                copy.getId(),
                targetCourse.getId(),
                targetCourse.getCourseName(),
                copy.getTitle(),
                copy.getDescription(),
                copy.getDurationMinutes(),
                copy.getStartTime(),
                copy.getEndTime(),
                copy.isPublished(),
                count,
                copy.getScoringConfig(),
                copy.getGradeLevel(),
                copy.getSubject(),
                copy.isTemplate(),
                copy.getCreatedAt(),
                copy.getMode(),
                copy.getRevealPolicy(),
                copy.getRevealAt(),
                copy.isAnswersReleased(),
                false,
                null,
                null,
                copy.isShowDifficultyToStudents(),
                copy.getBlueprint(),
                copy.isShuffleEnabled());
    }

    @Transactional
    public List<SharedTeacherDto> shareWithTeachers(AuthUser admin, Long quizId, List<Long> teacherIds) {
        Quiz tpl = quizRepository.findDetail(quizId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy đề trong Kho Quiz"));
        if (!tpl.isTemplate()) {
            throw new AppException(HttpStatus.CONFLICT, "Chỉ có thể chia sẻ đề mẫu trong Kho Quiz");
        }
        User granter = userRepository.getReferenceById(admin.id());
        for (Long tid : teacherIds) {
            User teacher = userRepository.findById(tid)
                    .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy giảng viên #" + tid));
            if (teacher.getRole() != Role.TEACHER) {
                throw new AppException(HttpStatus.BAD_REQUEST, teacher.getFullName() + " không phải giảng viên");
            }
            if (!shareRepository.existsByQuizIdAndTeacherId(quizId, tid)) {
                shareRepository.save(new QuizShare(tpl, teacher, granter));
            }
        }
        return shareRepository.findByQuizIdWithTeacher(quizId).stream()
                .map(s -> new SharedTeacherDto(
                        s.getTeacher().getId(), s.getTeacher().getFullName(),
                        s.getTeacher().getEmail(), s.getCreatedAt()))
                .toList();
    }

    @Transactional
    public void revokeShare(Long quizId, Long teacherId) {
        shareRepository.findByQuizIdAndTeacherId(quizId, teacherId)
                .ifPresent(shareRepository::delete);
    }

    private int cloneQuestions(Long sourceQuizId, Quiz targetQuiz) {
        List<Question> srcQuestions = questionRepository.findByQuizWithOptions(sourceQuizId);
        for (Question sq : srcQuestions) {
            Question nq = new Question(targetQuiz, sq.getType(), sq.getPoints(), sq.getContent(),
                    sq.getExplanation(), sq.getOrderIndex(), sq.getCorrectAnswer());
            nq.setImage(sq.getImageUrl(), sq.getImageWidth(), sq.getImageHeight(), sq.getPendingImage());
            nq.setDifficulty(sq.getDifficulty());
            nq.setTopic(sq.getTopic());
            nq.setKnowledgeNote(sq.getKnowledgeNote());
            for (QuestionOption so : sq.getOptions()) {
                QuestionOption no = new QuestionOption(nq, so.getLabel(), so.getContent(), so.isCorrect());
                no.setImage(so.getImageUrl(), so.getImageWidth(), so.getImageHeight(), so.getPendingImage());
                nq.addOption(no);
            }
            questionRepository.save(nq);
        }
        return srcQuestions.size();
    }

    private List<QuizBankItemDto> toBankItems(List<Quiz> list, boolean includeShares) {
        if (list.isEmpty()) return List.of();
        Map<Long, List<SharedTeacherDto>> sharesByQuiz = new LinkedHashMap<>();
        if (includeShares) {
            List<Long> ids = list.stream().map(Quiz::getId).toList();
            for (QuizShare s : shareRepository.findByQuizIdsWithTeacher(ids)) {
                sharesByQuiz.computeIfAbsent(s.getQuiz().getId(), k -> new ArrayList<>())
                        .add(new SharedTeacherDto(
                                s.getTeacher().getId(), s.getTeacher().getFullName(),
                                s.getTeacher().getEmail(), s.getCreatedAt()));
            }
        }
        List<QuizBankItemDto> out = new ArrayList<>(list.size());
        for (Quiz q : list) {
            long count = questionRepository.countByQuizId(q.getId());
            out.add(new QuizBankItemDto(
                    q.getId(),
                    q.getTitle(),
                    q.getDescription(),
                    q.getDurationMinutes(),
                    count,
                    q.getScoringConfig(),
                    q.getGradeLevel(),
                    q.getSubject(),
                    q.getCreatedBy() == null ? null : q.getCreatedBy().getId(),
                    q.getCreatedBy() == null ? null : q.getCreatedBy().getFullName(),
                    sharesByQuiz.getOrDefault(q.getId(), List.of()),
                    q.getCreatedAt()));
        }
        return out;
    }

    private static ScoringConfig copyScoringConfig(ScoringConfig src) {
        if (src == null) return ScoringConfig.defaults();
        ScoringConfig eff = src.withDefaults();
        return new ScoringConfig(
                eff.mcqPoints(),
                eff.trueFalsePoints(),
                eff.shortAnswerPoints(),
                eff.tfPartial() != null ? new ArrayList<>(eff.tfPartial()) : null,
                eff.normalizeToTen());
    }

    private static QuizBlueprint copyBlueprint(QuizBlueprint src) {
        if (src == null) return null;
        Map<QuestionDifficulty, Integer> counts = src.counts() == null
                ? null : new LinkedHashMap<>(src.counts());
        List<QuizBlueprint.TopicBlueprintItem> byTopic = src.byTopic() == null
                ? null : src.byTopic().stream()
                        .map(item -> new QuizBlueprint.TopicBlueprintItem(item.topicId(), item.count()))
                        .toList();
        return new QuizBlueprint(counts, byTopic);
    }

    private static boolean isOwner(AuthUser me, Quiz q) {
        if (q.getCreatedBy() != null && q.getCreatedBy().getId().equals(me.id())) return true;
        return q.getCourse() != null && q.getCourse().getTeacher().getId().equals(me.id());
    }

    private static String norm(String s) {
        return s == null ? "" : s.trim();
    }

    private static String blankToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }
}
