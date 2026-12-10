package com.celehub.backend.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

class DeadlineUrgencyTest {

    @Test
    void ofMinutes_coversAllBoundariesAndStatuses() {
        assertEquals(DeadlineUrgency.CLOSED, DeadlineUrgency.ofMinutes(120L, true, false));
        assertEquals(DeadlineUrgency.NORMAL, DeadlineUrgency.ofMinutes(60L, false, true));
        assertEquals(DeadlineUrgency.NORMAL, DeadlineUrgency.ofMinutes(null, false, false));

        assertEquals(DeadlineUrgency.OVERDUE, DeadlineUrgency.ofMinutes(0L, false, false));
        assertEquals(DeadlineUrgency.OVERDUE, DeadlineUrgency.ofMinutes(-15L, false, false));

        assertEquals(DeadlineUrgency.URGENT, DeadlineUrgency.ofMinutes(1L, false, false));
        assertEquals(DeadlineUrgency.URGENT, DeadlineUrgency.ofMinutes(180L, false, false));

        assertEquals(DeadlineUrgency.SOON, DeadlineUrgency.ofMinutes(181L, false, false));
        assertEquals(DeadlineUrgency.SOON, DeadlineUrgency.ofMinutes(1440L, false, false));

        assertEquals(DeadlineUrgency.NORMAL, DeadlineUrgency.ofMinutes(1441L, false, false));
    }

    @Test
    void ofLocalDateTime_matchesBoundariesAndUrgentFlag() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 10, 12, 0, 0);

        DeadlineUrgency urgent = DeadlineUrgency.of(now.plusMinutes(180), now, false, false);
        assertEquals(DeadlineUrgency.URGENT, urgent);
        assertTrue(urgent.isUrgentFlag());

        DeadlineUrgency soon = DeadlineUrgency.of(now.plusMinutes(181), now, false, false);
        assertEquals(DeadlineUrgency.SOON, soon);
        assertTrue(soon.isUrgentFlag());

        DeadlineUrgency normal = DeadlineUrgency.of(now.plusMinutes(1441), now, false, false);
        assertEquals(DeadlineUrgency.NORMAL, normal);
        assertFalse(normal.isUrgentFlag());

        DeadlineUrgency overdue = DeadlineUrgency.of(now, now, false, false);
        assertEquals(DeadlineUrgency.OVERDUE, overdue);
        assertFalse(overdue.isUrgentFlag());
    }
}
