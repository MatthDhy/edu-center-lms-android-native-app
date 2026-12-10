package com.celehub.backend.quiz;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface QuizAttemptCheckRepository extends JpaRepository<QuizAttemptCheck, QuizAttemptCheck.CheckId> {
    List<QuizAttemptCheck> findByAttemptId(Long attemptId);

    boolean existsByAttemptIdAndQuestionId(Long attemptId, Long questionId);
}
