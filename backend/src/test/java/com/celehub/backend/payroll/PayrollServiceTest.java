package com.celehub.backend.payroll;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Timestamp;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import com.celehub.backend.notification.NotificationService;
import com.celehub.backend.user.UserRepository;

@ExtendWith(MockitoExtension.class)
class PayrollServiceTest {

    @Mock private JdbcTemplate jdbc;
    @Mock private UserRepository userRepository;
    @Mock private NotificationService notificationService;

    @Test
    void generate_locksPeriodForUpdateAndPassesJvmTimestamp() {
        PayrollService service = new PayrollService(jdbc, userRepository, notificationService);

        when(jdbc.update(anyString(), eq("2026-12"))).thenReturn(1);
        when(jdbc.queryForMap(anyString(), eq("2026-12")))
                .thenReturn(Map.of("id", 7L, "status", "DRAFT"));
        when(jdbc.update(anyString(), eq(7L))).thenReturn(0);
        when(jdbc.update(anyString(), eq(7L), any(Timestamp.class), eq("2026-12")))
                .thenReturn(3);
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Timestamp.class), eq("2026-12")))
                .thenReturn(3);

        PayrollService.GenerateResult res = service.generate("2026-12");
        assertEquals(7L, res.periodId());
        assertEquals(3, res.items());

        ArgumentCaptor<String> mapSql = ArgumentCaptor.forClass(String.class);
        verify(jdbc).queryForMap(mapSql.capture(), eq("2026-12"));
        assertEquals(true, mapSql.getValue().contains("FOR UPDATE"));

        ArgumentCaptor<String> insertSql = ArgumentCaptor.forClass(String.class);
        verify(jdbc).update(insertSql.capture(), eq(7L), any(Timestamp.class), eq("2026-12"));
        assertFalse(insertSql.getValue().contains("NOW()"));
    }
}
