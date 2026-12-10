package com.celehub.backend.quiz;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.celehub.backend.topic.Topic;

public interface QuestionRepository extends JpaRepository<Question, Long> {

    @Query("""
            SELECT DISTINCT q FROM Question q
            LEFT JOIN FETCH q.options
            LEFT JOIN FETCH q.topic t LEFT JOIN FETCH t.parent LEFT JOIN FETCH t.createdBy
            WHERE q.quiz.id = :quizId ORDER BY q.orderIndex ASC, q.id ASC""")
    List<Question> findByQuizWithOptions(@Param("quizId") Long quizId);

    @Query("""
            SELECT DISTINCT q FROM Question q
            LEFT JOIN FETCH q.options
            LEFT JOIN FETCH q.topic t LEFT JOIN FETCH t.parent LEFT JOIN FETCH t.createdBy
            WHERE q.id = :id""")
    java.util.Optional<Question> findByIdWithOptions(@Param("id") Long id);

    @Query("""
            SELECT q FROM Question q
            JOIN FETCH q.quiz qz
            LEFT JOIN FETCH qz.course
            LEFT JOIN FETCH q.topic t LEFT JOIN FETCH t.parent LEFT JOIN FETCH t.createdBy
            WHERE q.id = :id""")
    java.util.Optional<Question> findForKnowledge(@Param("id") Long id);

    long countByQuizId(Long quizId);

    long countByTopicId(Long topicId);

    boolean existsByIdAndQuizId(Long id, Long quizId);

    /** Xóa hàng loạt; đáp án bị xóa theo nhờ ON DELETE CASCADE trong DB. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM Question q WHERE q.quiz.id = :quizId")
    void deleteByQuiz(@Param("quizId") Long quizId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Question q SET q.topic = :target WHERE q.topic.id = :sourceId")
    int reassignTopic(@Param("sourceId") Long sourceId, @Param("target") Topic target);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Question q SET q.topic = NULL WHERE q.topic.id = :sourceId")
    int clearTopic(@Param("sourceId") Long sourceId);
}
