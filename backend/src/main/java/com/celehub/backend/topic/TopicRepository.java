package com.celehub.backend.topic;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TopicRepository extends JpaRepository<Topic, Long> {

    @Query("SELECT t FROM Topic t LEFT JOIN FETCH t.parent LEFT JOIN FETCH t.createdBy WHERE t.id = :id")
    Optional<Topic> findDetail(@Param("id") Long id);

    @Query("SELECT t FROM Topic t WHERE t.mergedInto IS NULL ORDER BY t.orderIndex ASC, t.id ASC")
    List<Topic> findAllActive();

    @Query("SELECT t FROM Topic t LEFT JOIN FETCH t.parent WHERE t.level = :level AND t.status = :status AND t.mergedInto IS NULL ORDER BY t.orderIndex ASC, t.id ASC")
    List<Topic> findActiveByLevelAndStatus(@Param("level") TopicLevel level, @Param("status") TopicStatus status);

    @Query("SELECT t FROM Topic t LEFT JOIN FETCH t.createdBy WHERE t.parent.id = :parentId AND t.mergedInto IS NULL ORDER BY t.orderIndex ASC, t.id ASC")
    List<Topic> findActiveByParentId(@Param("parentId") Long parentId);

    @Query("SELECT t FROM Topic t LEFT JOIN FETCH t.createdBy WHERE t.parent.id IN :parentIds AND t.mergedInto IS NULL ORDER BY t.orderIndex ASC, t.id ASC")
    List<Topic> findActiveByParentIds(@Param("parentIds") List<Long> parentIds);

    @Query("""
            SELECT t FROM Topic t
            WHERE (:parentId IS NULL AND t.parent IS NULL OR t.parent.id = :parentId)
              AND t.nameNormalized = :norm
              AND t.status = 'APPROVED'
              AND t.mergedInto IS NULL""")
    Optional<Topic> findApprovedSibling(@Param("parentId") Long parentId, @Param("norm") String norm);

    @Query("""
            SELECT t FROM Topic t
            WHERE t.parent.id = :parentId
              AND t.createdBy.id = :ownerId
              AND t.nameNormalized = :norm
              AND t.status = 'PENDING'
              AND t.mergedInto IS NULL""")
    Optional<Topic> findPendingByOwnerSibling(@Param("parentId") Long parentId,
                                              @Param("ownerId") Long ownerId,
                                              @Param("norm") String norm);

    @Query("SELECT t FROM Topic t LEFT JOIN FETCH t.parent WHERE UPPER(t.code) = UPPER(:code) AND t.mergedInto IS NULL")
    Optional<Topic> findActiveByCode(@Param("code") String code);

    @Query("SELECT COALESCE(MAX(t.orderIndex), 0) FROM Topic t WHERE (:parentId IS NULL AND t.parent IS NULL OR t.parent.id = :parentId) AND t.mergedInto IS NULL")
    int findMaxOrderIndex(@Param("parentId") Long parentId);

    @Query("""
            SELECT t FROM Topic t
            LEFT JOIN FETCH t.parent p
            LEFT JOIN FETCH p.parent g
            LEFT JOIN FETCH g.parent s
            LEFT JOIN FETCH t.createdBy
            WHERE t.status = 'PENDING' AND t.mergedInto IS NULL
            ORDER BY t.createdAt ASC, t.id ASC""")
    List<Topic> findAllPending();

    long countByParentIdAndMergedIntoIsNull(Long parentId);
}
