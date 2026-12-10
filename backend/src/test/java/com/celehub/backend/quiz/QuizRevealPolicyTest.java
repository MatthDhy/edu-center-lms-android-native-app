package com.celehub.backend.quiz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import com.celehub.backend.course.Course;
import com.celehub.backend.quiz.QuizService.RevealState;
import com.celehub.backend.user.Role;
import com.celehub.backend.user.User;

class QuizRevealPolicyTest {

    @Test
    void unsubmittedAttempt_alwaysLockedForAnyRole() {
        LocalDateTime now = LocalDateTime.now();
        Quiz q = quiz(QuizMode.PRACTICE, RevealPolicy.AFTER_SUBMIT, null, now.plusDays(1));
        QuizAttempt a = new QuizAttempt(q, mock(User.class), now.minusMinutes(5), null);

        RevealState studentState = QuizService.canReveal(q, a, now, Role.STUDENT);
        RevealState teacherState = QuizService.canReveal(q, a, now, Role.TEACHER);
        assertFalse(studentState.reviewAvailable());
        assertFalse(teacherState.reviewAvailable());
    }

    @Test
    void practiceSubmitted_alwaysRevealedImmediately() {
        LocalDateTime now = LocalDateTime.now();
        Quiz q = quiz(QuizMode.PRACTICE, RevealPolicy.MANUAL, null, now.plusDays(5));
        QuizAttempt a = submittedAttempt(q, now);

        RevealState state = QuizService.canReveal(q, a, now, Role.STUDENT);
        assertTrue(state.reviewAvailable());
        assertNull(state.reviewLockReason());
    }

    @Test
    void examFourRevealPolicies_behaveAsSpecified() {
        LocalDateTime now = LocalDateTime.now();

        // 1. AFTER_SUBMIT
        Quiz afterSubmit = quiz(QuizMode.EXAM, RevealPolicy.AFTER_SUBMIT, null, now.plusHours(3));
        assertTrue(QuizService.canReveal(afterSubmit, submittedAttempt(afterSubmit, now), now, Role.STUDENT).reviewAvailable());

        // 2. AFTER_END
        Quiz afterEndFuture = quiz(QuizMode.EXAM, RevealPolicy.AFTER_END, null, now.plusHours(2));
        RevealState lockedEnd = QuizService.canReveal(afterEndFuture, submittedAttempt(afterEndFuture, now), now, Role.STUDENT);
        assertFalse(lockedEnd.reviewAvailable());
        assertTrue(lockedEnd.reviewLockReason().contains("Đáp án sẽ mở sau"));
        assertTrue(QuizService.canReveal(afterEndFuture, submittedAttempt(afterEndFuture, now), now.plusHours(2), Role.STUDENT).reviewAvailable());

        // 3. AT_TIME
        Quiz atTime = quiz(QuizMode.EXAM, RevealPolicy.AT_TIME, now.plusMinutes(45), now.plusHours(3));
        RevealState lockedAt = QuizService.canReveal(atTime, submittedAttempt(atTime, now), now, Role.STUDENT);
        assertFalse(lockedAt.reviewAvailable());
        assertTrue(lockedAt.reviewLockReason().contains("Đáp án sẽ mở lúc"));
        assertTrue(QuizService.canReveal(atTime, submittedAttempt(atTime, now), now.plusMinutes(45), Role.STUDENT).reviewAvailable());

        // 4. MANUAL
        Quiz manual = quiz(QuizMode.EXAM, RevealPolicy.MANUAL, null, now.minusHours(1));
        RevealState lockedManual = QuizService.canReveal(manual, submittedAttempt(manual, now), now, Role.STUDENT);
        assertFalse(lockedManual.reviewAvailable());
        assertEquals("Chờ giảng viên công bố đáp án", lockedManual.reviewLockReason());

        manual.setAnswersReleased(true);
        manual.setAnswersReleasedAt(now);
        assertTrue(QuizService.canReveal(manual, submittedAttempt(manual, now), now, Role.STUDENT).reviewAvailable());
    }

    @Test
    void teacherAndAdmin_alwaysCanRevealSubmittedAttempt() {
        LocalDateTime now = LocalDateTime.now();
        Quiz manual = quiz(QuizMode.EXAM, RevealPolicy.MANUAL, null, now.plusDays(1));
        QuizAttempt a = submittedAttempt(manual, now);

        assertTrue(QuizService.canReveal(manual, a, now, Role.TEACHER).reviewAvailable());
        assertTrue(QuizService.canReveal(manual, a, now, Role.ADMIN).reviewAvailable());
    }

    private static Quiz quiz(QuizMode mode, RevealPolicy policy, LocalDateTime revealAt, LocalDateTime endTime) {
        Quiz q = new Quiz(mock(Course.class), "Quiz", null, 30, LocalDateTime.now().minusHours(1), endTime);
        q.setMode(mode);
        q.setRevealPolicy(policy);
        q.setRevealAt(revealAt);
        return q;
    }

    private static QuizAttempt submittedAttempt(Quiz q, LocalDateTime now) {
        QuizAttempt a = new QuizAttempt(q, mock(User.class), now.minusMinutes(10), null);
        a.finish(BigDecimal.valueOf(8.0), now, false);
        return a;
    }
}
