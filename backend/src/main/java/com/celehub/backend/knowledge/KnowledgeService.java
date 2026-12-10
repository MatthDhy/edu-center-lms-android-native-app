package com.celehub.backend.knowledge;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.celehub.backend.common.AppException;
import com.celehub.backend.course.CourseService;
import com.celehub.backend.course.Material;
import com.celehub.backend.course.MaterialRepository;
import com.celehub.backend.knowledge.KnowledgeDtos.KnowledgeMaterialItemDto;
import com.celehub.backend.knowledge.KnowledgeDtos.KnowledgeResolveDto;
import com.celehub.backend.quiz.Question;
import com.celehub.backend.quiz.QuestionRepository;
import com.celehub.backend.quiz.Quiz;
import com.celehub.backend.quiz.QuizAttempt;
import com.celehub.backend.quiz.QuizAttemptCheckRepository;
import com.celehub.backend.quiz.QuizAttemptRepository;
import com.celehub.backend.quiz.QuizMode;
import com.celehub.backend.quiz.QuizService;
import com.celehub.backend.security.AuthUser;
import com.celehub.backend.topic.Topic;
import com.celehub.backend.topic.TopicLevel;
import com.celehub.backend.topic.TopicVisibilityMapper;
import com.celehub.backend.user.Role;

@Service
public class KnowledgeService {
    private final CourseService courseService;
    private final QuestionRepository questionRepository;
    private final QuizAttemptRepository attemptRepository;
    private final QuizAttemptCheckRepository attemptCheckRepository;
    private final MaterialRepository materialRepository;

    public KnowledgeService(CourseService courseService, QuestionRepository questionRepository,
                            QuizAttemptRepository attemptRepository, QuizAttemptCheckRepository attemptCheckRepository,
                            MaterialRepository materialRepository) {
        this.courseService = courseService;
        this.questionRepository = questionRepository;
        this.attemptRepository = attemptRepository;
        this.attemptCheckRepository = attemptCheckRepository;
        this.materialRepository = materialRepository;
    }

    @Transactional(readOnly = true)
    public KnowledgeResolveDto resolve(AuthUser me, Long questionId, Long courseId) {
        courseService.requireAccess(me, courseId);

        Question qu = questionRepository.findForKnowledge(questionId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy câu hỏi"));
        Quiz quiz = qu.getQuiz();
        if (quiz.getCourse() == null || !Objects.equals(quiz.getCourse().getId(), courseId)) {
            throw new AppException(HttpStatus.FORBIDDEN, "Câu hỏi không thuộc khóa học này");
        }

        if (me.role() == Role.STUDENT) {
            List<QuizAttempt> attempts = attemptRepository.findByQuizAndStudentOrderByAttemptNoDesc(quiz.getId(), me.id());
            if (quiz.getMode() == QuizMode.EXAM) {
                QuizAttempt submitted = attempts.stream()
                        .filter(a -> a.getSubmittedAt() != null)
                        .findFirst()
                        .orElse(null);
                QuizService.RevealState rev = QuizService.canReveal(quiz, submitted, LocalDateTime.now(), Role.STUDENT);
                if (!rev.reviewAvailable()) {
                    throw new AppException(HttpStatus.CONFLICT, rev.reviewLockReason());
                }
            } else {
                boolean hasSubmitted = attempts.stream().anyMatch(a -> a.getSubmittedAt() != null);
                boolean checkedInActive = !hasSubmitted && attempts.stream()
                        .filter(a -> a.getSubmittedAt() == null)
                        .anyMatch(a -> attemptCheckRepository.existsByAttemptIdAndQuestionId(a.getId(), qu.getId()));
                if (!hasSubmitted && !checkedInActive) {
                    throw new AppException(HttpStatus.CONFLICT,
                            "Hãy kiểm tra đáp án hoặc nộp bài trước khi xem kiến thức liên quan");
                }
            }
        }

        String knowledgeNote = qu.getKnowledgeNote();
        Topic visible = TopicVisibilityMapper.visibleTopic(qu.getTopic(), me);
        if (visible == null) {
            return new KnowledgeResolveDto(
                    qu.getId(),
                    courseId,
                    knowledgeNote,
                    null,
                    null,
                    null,
                    false,
                    "Câu hỏi chưa được phân loại vào bài học",
                    List.of());
        }

        String topicPath = TopicVisibilityMapper.visibleTopicPath(visible, me);
        List<Material> mats = materialRepository.findByCourseIdAndTopicId(courseId, visible.getId());
        boolean fallbackToChapter = false;
        Topic matchedTopic = visible;

        if (mats.isEmpty() && visible.getLevel() == TopicLevel.LESSON && visible.getParent() != null) {
            List<Material> chapterMats = materialRepository.findByCourseIdAndTopicId(courseId, visible.getParent().getId());
            if (!chapterMats.isEmpty()) {
                mats = chapterMats;
                fallbackToChapter = true;
                matchedTopic = visible.getParent();
            }
        }

        final String matchedLevel = matchedTopic.getLevel().name();
        final String matchedName = matchedTopic.getName();
        List<KnowledgeMaterialItemDto> items = mats.stream()
                .map(m -> new KnowledgeMaterialItemDto(
                        m.getId(),
                        m.getTitle(),
                        m.getDescription(),
                        m.getFileUrl(),
                        m.getPageHint(),
                        matchedLevel,
                        matchedName))
                .toList();

        String emptyReason = items.isEmpty() ? "Lớp chưa có tài liệu cho bài này" : null;
        return new KnowledgeResolveDto(
                qu.getId(),
                courseId,
                knowledgeNote,
                visible.getId(),
                visible.getLevel().name(),
                topicPath,
                fallbackToChapter,
                emptyReason,
                items);
    }
}
