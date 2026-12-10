package com.celehub.backend.topic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.celehub.backend.topic.TopicDtos.TopicImportResultDto;
import com.fasterxml.jackson.databind.ObjectMapper;

@ExtendWith(MockitoExtension.class)
class TopicImportServiceTest {

    @Mock private TopicRepository topicRepository;

    private TopicImportService importService;
    private Map<String, Topic> byCode;
    private Map<String, Topic> byParentAndNorm;
    private AtomicLong seq;

    @BeforeEach
    void setUp() {
        importService = new TopicImportService(topicRepository, new ObjectMapper());
        byCode = new HashMap<>();
        byParentAndNorm = new HashMap<>();
        seq = new AtomicLong(1);

        lenient().when(topicRepository.findActiveByCode(any())).thenAnswer(inv -> {
            String code = inv.getArgument(0);
            return Optional.ofNullable(byCode.get(code.toUpperCase()));
        });
        lenient().when(topicRepository.findApprovedSibling(any(), any())).thenAnswer(inv -> {
            Long pid = inv.getArgument(0);
            String norm = inv.getArgument(1);
            return Optional.ofNullable(byParentAndNorm.get(key(pid, norm)));
        });
        lenient().when(topicRepository.save(any(Topic.class))).thenAnswer(inv -> {
            Topic t = inv.getArgument(0);
            if (t.getId() == null) {
                setId(t, seq.getAndIncrement());
            }
            if (t.getCode() != null) {
                byCode.put(t.getCode().toUpperCase(), t);
            }
            Long pid = t.getParent() == null ? null : t.getParent().getId();
            byParentAndNorm.put(key(pid, t.getNameNormalized()), t);
            return t;
        });
    }

    @Test
    void importSeedMath_firstRunCreatesAll_secondRunIsIdempotent() {
        TopicImportResultDto first = importService.importSeedMath();
        assertTrue(first.created() > 70, "Phải tạo đủ Toán 10, 11, 12 GDPT 2018");
        assertEquals(0, first.updated());
        assertTrue(first.warnings().isEmpty(), "Seed chuẩn không được có warning");
        assertTrue(byCode.containsKey("TOAN"));
        assertTrue(byCode.containsKey("TOAN_10"));
        assertTrue(byCode.containsKey("TOAN_11"));
        assertTrue(byCode.containsKey("TOAN_12"));
        assertTrue(byCode.containsKey("TOAN_12_C1_B1"));

        TopicImportResultDto second = importService.importSeedMath();
        assertEquals(0, second.created());
        assertEquals(0, second.updated());
        assertEquals(first.created(), second.skipped());
    }

    @Test
    void importCsv_supportsFourColumnsAndIdempotentReplay() {
        String csv = """
                subject,grade,chapter,lesson,order_index
                Vật lí,Lớp 12,Chương I. Vật lí nhiệt,Bài 1. Cấu trúc của chất,1
                Vật lí,Lớp 12,Chương I. Vật lí nhiệt,Bài 2. Nội năng,2
                """;
        TopicImportResultDto r1 = importService.importCsv(new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)));
        assertEquals(5, r1.created()); // 1 môn + 1 khối + 1 chương + 2 bài

        TopicImportResultDto r2 = importService.importCsv(new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)));
        assertEquals(0, r2.created());
        assertEquals(0, r2.updated());
        assertEquals(5, r2.skipped());
    }

    private static String key(Long parentId, String norm) {
        return (parentId == null ? "ROOT" : parentId) + "|" + norm;
    }

    private static void setId(Object entity, Long id) {
        try {
            var f = entity.getClass().getDeclaredField("id");
            f.setAccessible(true);
            f.set(entity, id);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
