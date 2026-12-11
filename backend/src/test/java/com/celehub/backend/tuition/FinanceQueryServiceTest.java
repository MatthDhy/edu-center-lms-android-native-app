package com.celehub.backend.tuition;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.sql.Date;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import com.celehub.backend.tuition.FinanceDtos.CourseFinance;
import com.celehub.backend.tuition.FinanceDtos.CourseFinanceDetail;
import com.celehub.backend.tuition.FinanceDtos.StudentFinance;

@ExtendWith(MockitoExtension.class)
class FinanceQueryServiceTest {

    @Mock private JdbcTemplate jdbc;

    @Test
    @SuppressWarnings("unchecked")
    void courseDetail_usesAppliedPaidAndUnpaidBillsSoOverpaidBill1DoesNotHideOverdueBill2() {
        FinanceQueryService service = new FinanceQueryService(jdbc);
        CourseFinance cf = new CourseFinance(1L, "Toán 12", "GV A", 1L, 2_000_000L, 1_000_000L,
                1_000_000L, 1_000_000L, 0L, 1L, 2_000_000L, 50.0);

        when(jdbc.query(anyString(), any(RowMapper.class), any(Date.class), eq("2026-12"), eq(1L), eq(1L)))
                .thenReturn(List.of(cf));
        when(jdbc.query(anyString(), any(RowMapper.class), any(Date.class), eq(1L)))
                .thenAnswer(inv -> List.of(new StudentFinance(
                        10L, "Nguyễn Văn A", "a@test.vn", "0901",
                        2_000_000L, 1_000_000L, 1_000_000L, 2, 1, "OVERDUE")));

        CourseFinanceDetail detail = service.courseDetail(1L, "2026-12");
        assertEquals("OVERDUE", detail.students().get(0).status());
        assertEquals(1_000_000L, detail.students().get(0).debt());

        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        verify(jdbc).query(sqlCaptor.capture(), any(RowMapper.class), any(Date.class), eq(1L));
        String sql = sqlCaptor.getValue();
        assertEquals(true, sql.contains("LEAST(COALESCE(p.paid,0), b.amount)"));
        assertFalse(sql.contains("CURRENT_DATE"));
    }
}
