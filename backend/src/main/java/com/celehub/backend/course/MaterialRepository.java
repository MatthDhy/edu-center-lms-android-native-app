package com.celehub.backend.course;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.celehub.backend.topic.Topic;

public interface MaterialRepository extends JpaRepository<Material, Long> {

    @Query("""
            SELECT m FROM Material m LEFT JOIN FETCH m.uploadedBy
            LEFT JOIN FETCH m.topic t LEFT JOIN FETCH t.parent LEFT JOIN FETCH t.createdBy
            WHERE m.course.id = :courseId ORDER BY m.createdAt DESC, m.id DESC""")
    List<Material> findByCourse(@Param("courseId") Long courseId);

    @Query("""
            SELECT m FROM Material m LEFT JOIN FETCH m.uploadedBy
            LEFT JOIN FETCH m.topic t LEFT JOIN FETCH t.parent LEFT JOIN FETCH t.createdBy
            WHERE m.course.id = :courseId AND m.topic.id = :topicId
            ORDER BY m.createdAt DESC, m.id DESC""")
    List<Material> findByCourseIdAndTopicId(@Param("courseId") Long courseId, @Param("topicId") Long topicId);

    @Query("""
            SELECT m FROM Material m JOIN FETCH m.course c JOIN FETCH c.teacher
            LEFT JOIN FETCH m.uploadedBy LEFT JOIN FETCH m.topic t LEFT JOIN FETCH t.parent LEFT JOIN FETCH t.createdBy
            WHERE m.id = :id""")
    Optional<Material> findDetail(@Param("id") Long id);

    long countByCourseId(Long courseId);

    long countByTopicId(Long topicId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Material m SET m.topic = :target WHERE m.topic.id = :sourceId")
    int reassignTopic(@Param("sourceId") Long sourceId, @Param("target") Topic target);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Material m SET m.topic = NULL WHERE m.topic.id = :sourceId")
    int clearTopic(@Param("sourceId") Long sourceId);
}