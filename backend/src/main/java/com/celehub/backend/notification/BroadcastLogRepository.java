package com.celehub.backend.notification;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface BroadcastLogRepository extends JpaRepository<BroadcastLog, Long> {

    @Query(value = """
            SELECT b FROM BroadcastLog b
            LEFT JOIN FETCH b.course
            LEFT JOIN FETCH b.sentBy
            ORDER BY b.createdAt DESC, b.id DESC""",
           countQuery = "SELECT COUNT(b) FROM BroadcastLog b")
    Page<BroadcastLog> findAllWithDetails(Pageable pageable);
}
