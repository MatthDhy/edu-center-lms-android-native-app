package com.celehub.backend.assignment;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SubmissionRepository extends JpaRepository<Submission, Long> {

    /** Bài nộp chưa chấm của các bài CÓ chấm điểm (graded = true) thuộc lớp của giảng viên. */
    @Query("SELECT COUNT(s) FROM Submission s WHERE s.assignment.course.teacher.id = :teacherId AND s.score IS NULL AND s.assignment.graded = true")
    long countPendingGrading(@Param("teacherId") Long teacherId);

    @Query("""
            SELECT s FROM Submission s JOIN FETCH s.student JOIN FETCH s.assignment a JOIN FETCH a.course c
            WHERE c.teacher.id = :teacherId AND s.score IS NULL AND a.graded = true
            ORDER BY s.submittedAt DESC""")
    List<Submission> findPendingGrading(@Param("teacherId") Long teacherId, Pageable pageable);

    Optional<Submission> findByAssignmentIdAndStudentId(Long assignmentId, Long studentId);

    long countByAssignmentId(Long assignmentId);

    @Query("SELECT COUNT(s) FROM Submission s WHERE s.assignment.id = :assignmentId AND s.score IS NOT NULL")
    long countGraded(@Param("assignmentId") Long assignmentId);

    @Query("""
            SELECT s.assignment.id, COUNT(s), COALESCE(SUM(CASE WHEN s.score IS NOT NULL THEN 1L ELSE 0L END), 0L)
            FROM Submission s
            WHERE s.assignment.id IN :ids
            GROUP BY s.assignment.id""")
    List<Object[]> countStatsByAssignmentIds(@Param("ids") Collection<Long> ids);

    @Query("SELECT MAX(s.score) FROM Submission s WHERE s.assignment.id = :assignmentId")
    BigDecimal maxScoreGiven(@Param("assignmentId") Long assignmentId);

    @Query("""
            SELECT s FROM Submission s JOIN FETCH s.student
            WHERE s.assignment.id = :assignmentId
            ORDER BY s.submittedAt DESC""")
    List<Submission> findByAssignment(@Param("assignmentId") Long assignmentId);

    @Query("""
            SELECT s FROM Submission s JOIN FETCH s.student JOIN FETCH s.assignment a JOIN FETCH a.course c JOIN FETCH c.teacher
            WHERE s.id = :id""")
    Optional<Submission> findDetail(@Param("id") Long id);

    @Query("SELECT s FROM Submission s WHERE s.student.id = :studentId AND s.assignment.id IN :ids")
    List<Submission> findByStudentAndAssignmentIds(@Param("studentId") Long studentId,
                                                   @Param("ids") Collection<Long> ids);
}
