package com.celehub.backend.notification;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Thang khẩn cấp hạn nộp tính tại một nơi duy nhất ở Backend.
 */
public enum DeadlineUrgency {
    NORMAL,
    SOON,
    URGENT,
    OVERDUE,
    CLOSED;

    public static final long URGENT_MINUTES = 3L * 60L;
    public static final long SOON_MINUTES = 24L * 60L;

    public boolean isUrgentFlag() {
        return this == URGENT || this == SOON;
    }

    public static DeadlineUrgency of(LocalDateTime deadline, LocalDateTime now,
                                     boolean locked, boolean submittedOrGraded) {
        if (locked) return CLOSED;
        if (submittedOrGraded || deadline == null) return NORMAL;
        LocalDateTime refNow = now == null ? LocalDateTime.now() : now;
        if (!deadline.isAfter(refNow)) return OVERDUE;
        long secondsLeft = Duration.between(refNow, deadline).getSeconds();
        if (secondsLeft <= URGENT_MINUTES * 60L) return URGENT;
        if (secondsLeft <= SOON_MINUTES * 60L) return SOON;
        return NORMAL;
    }

    public static DeadlineUrgency ofMinutes(Long minutesLeft, boolean locked, boolean submittedOrGraded) {
        if (locked) return CLOSED;
        if (submittedOrGraded || minutesLeft == null) return NORMAL;
        if (minutesLeft <= 0) return OVERDUE;
        if (minutesLeft <= URGENT_MINUTES) return URGENT;
        if (minutesLeft <= SOON_MINUTES) return SOON;
        return NORMAL;
    }
}
