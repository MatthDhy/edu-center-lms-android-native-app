package com.celehub.backend.quiz;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StudentAnswerRepository extends JpaRepository<StudentAnswer, Long> {

    List<StudentAnswer> findByAttemptId(Long attemptId);

    List<StudentAnswer> findByAttemptIdIn(Collection<Long> attemptIds);

    Optional<StudentAnswer> findByAttemptIdAndQuestionIdAndOptionIdIsNull(Long attemptId, Long questionId);

    Optional<StudentAnswer> findByAttemptIdAndQuestionIdAndOptionId(Long attemptId, Long questionId, Long optionId);

    @Query("""
            SELECT sa FROM StudentAnswer sa, QuizAttempt a
            WHERE a.id = sa.attemptId AND a.quiz.id = :quizId AND a.submittedAt IS NOT NULL""")
    List<StudentAnswer> findSubmittedByQuizId(@Param("quizId") Long quizId);
}
