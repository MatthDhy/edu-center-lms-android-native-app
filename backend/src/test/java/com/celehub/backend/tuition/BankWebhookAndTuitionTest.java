package com.celehub.backend.tuition;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;

import com.celehub.backend.common.AppException;
import com.celehub.backend.course.Course;
import com.celehub.backend.course.CourseService;
import com.celehub.backend.course.EnrollmentRepository;
import com.celehub.backend.notification.NotificationService;
import com.celehub.backend.security.AuthUser;
import com.celehub.backend.user.Role;
import com.celehub.backend.user.User;
import com.celehub.backend.user.UserRepository;
import com.celehub.backend.user.UserStatus;

@ExtendWith(MockitoExtension.class)
class BankWebhookAndTuitionTest {

    @Mock private TuitionBillRepository billRepository;
    @Mock private TuitionPaymentRepository paymentRepository;
    @Mock private BankUnmatchedTransactionRepository unmatchedRepository;
    @Mock private UnmatchedLogService unmatchedLogService;
    @Mock private UserRepository userRepository;
    @Mock private EnrollmentRepository enrollmentRepository;
    @Mock private CourseService courseService;
    @Mock private NotificationService notificationService;

    private TuitionService tuitionService;

    @BeforeEach
    void setUp() {
        tuitionService = new TuitionService(
                billRepository, paymentRepository, unmatchedRepository, unmatchedLogService,
                userRepository, enrollmentRepository, courseService, notificationService,
                "MB", "MB Bank", "0000000000", "TRUNG TAM CELEHUB");
    }

    @Test
    void webhookController_catchesDataIntegrityViolation_andReturnsDuplicate() {
        TuitionService mockService = mock(TuitionService.class);
        when(mockService.processBank(eq("SEPAY_999"), eq("HP1C2TABCD"), eq(new BigDecimal("500000"))))
                .thenThrow(new DataIntegrityViolationException("duplicate bank_txn_id"));

        BankWebhookController controller = new BankWebhookController(mockService, "secret-key");
        Map<String, Object> body = new HashMap<>();
        body.put("id", 999);
        body.put("transferType", "in");
        body.put("content", "HP1C2TABCD");
        body.put("transferAmount", 500000);

        Map<String, Object> res = controller.bank("Apikey secret-key", null, body);
        assertEquals(true, res.get("success"));
        assertEquals("DUPLICATE", res.get("result"));
    }

    @Test
    void processBank_duplicateBankTxnId_returnsDuplicate() {
        TuitionPayment existing = mock(TuitionPayment.class);
        when(paymentRepository.findByBankTxnId("SEPAY_100")).thenReturn(Optional.of(existing));

        String result = tuitionService.processBank("SEPAY_100", "HP1C2TABCD", BigDecimal.valueOf(500_000));

        assertEquals("DUPLICATE", result);
        verify(unmatchedLogService, never()).logUnmatched(any(), any(), any(), any());
    }

    @Test
    void processBank_invalidPayload_logsUnmatchedInvalidPayload() {
        String result = tuitionService.processBank("SEPAY_101", "HP1C2TABCD", BigDecimal.ZERO);

        assertEquals("UNMATCHED", result);
        verify(unmatchedLogService).logUnmatched("SEPAY_101", BigDecimal.ZERO, "HP1C2TABCD", "INVALID_PAYLOAD");
    }

    @Test
    void processBank_noMatchingBill_logsUnmatchedNoMatchingBill() {
        when(paymentRepository.findByBankTxnId("SEPAY_102")).thenReturn(Optional.empty());
        when(billRepository.findByTransferContentForUpdate("HP1C2TABCD")).thenReturn(Optional.empty());

        String result = tuitionService.processBank("SEPAY_102", "Chuyen tien HP1C2TABCD", BigDecimal.valueOf(500_000));

        assertEquals("UNMATCHED", result);
        verify(unmatchedLogService).logUnmatched(
                "SEPAY_102", BigDecimal.valueOf(500_000), "Chuyen tien HP1C2TABCD", "NO_MATCHING_BILL");
    }

    @Test
    void unmatchedLogService_retryDuplicateBankTxnId_usesInsertIgnoreDuplicateWithoutException() {
        BankUnmatchedTransactionRepository repo = mock(BankUnmatchedTransactionRepository.class);
        doNothing().when(repo).insertIgnoreDuplicate(any(), any(), any(), any());
        UnmatchedLogService realLogService = new UnmatchedLogService(repo);

        realLogService.logUnmatched("SEPAY_RETRY_1", BigDecimal.valueOf(200_000), "no token", "NO_MATCHING_BILL");
        realLogService.logUnmatched("SEPAY_RETRY_1", BigDecimal.valueOf(200_000), "no token", "NO_MATCHING_BILL");

        verify(repo, org.mockito.Mockito.times(2))
                .insertIgnoreDuplicate("SEPAY_RETRY_1", BigDecimal.valueOf(200_000), "no token", "NO_MATCHING_BILL");
        verify(repo, never()).save(any());
    }

    @Test
    void processBank_overpaid_notifiesStudentAndAllAdmins() {
        User student = new User();
        student.setId(10L);
        student.setFullName("Nguyen Van A");
        User teacher = new User();
        teacher.setId(2L);
        Course course = new Course(teacher, "Toán 12A", null, BigDecimal.valueOf(1_000_000), 20);
        TuitionBill bill = mock(TuitionBill.class);
        when(bill.getId()).thenReturn(50L);
        when(bill.getStudent()).thenReturn(student);
        when(bill.getCourse()).thenReturn(course);
        when(bill.getTitle()).thenReturn("Đợt 1");
        when(bill.getAmount()).thenReturn(BigDecimal.valueOf(1_000_000));
        when(bill.getStatus()).thenReturn(TuitionStatus.UNPAID);

        when(paymentRepository.findByBankTxnId("SEPAY_200")).thenReturn(Optional.empty());
        when(billRepository.findByTransferContentForUpdate("HP10C5TABCD")).thenReturn(Optional.of(bill));
        when(paymentRepository.save(any(TuitionPayment.class))).thenAnswer(inv -> inv.getArgument(0));
        when(paymentRepository.sumByBill(50L)).thenReturn(BigDecimal.valueOf(1_200_000));
        when(userRepository.findIdsByRolesAndStatus(List.of(Role.ADMIN), UserStatus.ACTIVE))
                .thenReturn(List.of(1L, 99L));

        String result = tuitionService.processBank("SEPAY_200", "HP10C5TABCD", BigDecimal.valueOf(1_200_000));

        assertEquals("MATCHED", result);
        verify(bill).markPaid();
        verify(notificationService).create(
                eq(10L),
                argThat(title -> title.contains("chuyển thừa")),
                argThat(msg -> msg.contains("200.000")),
                any(),
                eq("TUITION"),
                eq(50L));
        verify(notificationService).createForUsers(
                argThat((CollectionMatcher) c -> c.containsAll(List.of(1L, 99L))),
                argThat(title -> title.contains("chuyển thừa")),
                argThat(msg -> msg.contains("200.000")),
                any(),
                eq("TUITION"),
                eq(50L));
    }

    @Test
    void confirmCash_usesPessimisticLockAndRejectsWhenRemainingNonPositive() {
        TuitionBill bill = mock(TuitionBill.class);
        when(bill.getStatus()).thenReturn(TuitionStatus.UNPAID);
        when(bill.getAmount()).thenReturn(BigDecimal.valueOf(1_000_000));
        when(billRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(bill));
        when(paymentRepository.sumByBill(50L)).thenReturn(BigDecimal.valueOf(1_000_000));

        AppException ex = assertThrows(AppException.class,
                () -> tuitionService.confirmCash(new AuthUser(1L, "admin@celehub.vn", Role.ADMIN), 50L));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        verify(billRepository).findByIdForUpdate(50L);
        verify(bill).markPaid();
        verify(paymentRepository, never()).save(any());
    }

    @Test
    void webhookController_catchesUnexpectedRuntimeException_logsAndReturns200ErrorLogged() {
        TuitionService mockService = mock(TuitionService.class);
        UnmatchedLogService mockLog = mock(UnmatchedLogService.class);
        when(mockService.processBank(eq("SEPAY_777"), eq("HP1C2TXYZ"), eq(new BigDecimal("300000"))))
                .thenThrow(new RuntimeException("transient error"));

        BankWebhookController controller = new BankWebhookController(mockService, mockLog, "secret-key");
        Map<String, Object> body = new HashMap<>();
        body.put("id", 777);
        body.put("transferType", "in");
        body.put("content", "HP1C2TXYZ");
        body.put("transferAmount", 300000);

        Map<String, Object> res = controller.bank("Apikey secret-key", null, body);
        assertEquals(true, res.get("success"));
        assertEquals("ERROR_LOGGED", res.get("result"));
        verify(mockLog).logUnmatched("SEPAY_777", new BigDecimal("300000"), "HP1C2TXYZ", "WEBHOOK_ERROR");
    }

    @FunctionalInterface
    private interface CollectionMatcher extends org.mockito.ArgumentMatcher<java.util.Collection<Long>> {}
}
