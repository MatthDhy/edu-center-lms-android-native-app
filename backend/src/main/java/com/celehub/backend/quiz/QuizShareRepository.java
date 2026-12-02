package com.celehub.backend.quiz;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface QuizShareRepository extends JpaRepository<QuizShare, Long> {

    boolean existsByQuizIdAndTeacherId(Long quizId, Long teacherId);

    Optional<QuizShare> findByQuizIdAndTeacherId(Long quizId, Long teacherId);

    @Query("SELECT s FROM QuizShare s JOIN FETCH s.teacher WHERE s.quiz.id = :quizId ORDER BY s.createdAt DESC, s.id DESC")
    List<QuizShare> findByQuizIdWithTeacher(@Param("quizId") Long quizId);

    @Query("SELECT s FROM QuizShare s JOIN FETCH s.teacher WHERE s.quiz.id IN :quizIds ORDER BY s.createdAt DESC, s.id DESC")
    List<QuizShare> findByQuizIdsWithTeacher(@Param("quizIds") Collection<Long> quizIds);
}
