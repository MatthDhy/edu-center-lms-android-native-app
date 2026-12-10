package com.celehub.backend.topic;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.celehub.backend.common.AppException;
import com.celehub.backend.topic.TopicDtos.CurriculumImportPayload;
import com.celehub.backend.topic.TopicDtos.ImportChapterNode;
import com.celehub.backend.topic.TopicDtos.ImportGradeNode;
import com.celehub.backend.topic.TopicDtos.ImportLessonNode;
import com.celehub.backend.topic.TopicDtos.ImportSubjectNode;
import com.celehub.backend.topic.TopicDtos.TopicImportResultDto;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Import khung chương trình chuẩn 4 cấp (Môn -> Khối -> Chương -> Bài) từ JSON (schema A9 §4) hoặc CSV.
 * Idempotent theo code (UPPERCASE trim) hoặc (parent_id, name_normalized).
 */
@Service
public class TopicImportService {
    private static final String SEED_MATH_PATH = "seed/curriculum-math-gdpt2018.json";

    private final TopicRepository topicRepository;
    private final ObjectMapper objectMapper;

    public TopicImportService(TopicRepository topicRepository, ObjectMapper objectMapper) {
        this.topicRepository = topicRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public TopicImportResultDto importSeedMath() {
        ClassPathResource res = new ClassPathResource(SEED_MATH_PATH);
        if (!res.exists()) {
            throw new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy tệp khung Toán GDPT 2018 mặc định");
        }
        try (InputStream in = res.getInputStream()) {
            return importJson(in);
        } catch (AppException e) {
            throw e;
        } catch (IOException e) {
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Không đọc được tệp khung Toán mặc định");
        }
    }

    @Transactional
    public TopicImportResultDto importJson(InputStream in) {
        CurriculumImportPayload payload;
        try {
            payload = objectMapper.readValue(in, CurriculumImportPayload.class);
        } catch (IOException e) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Tệp JSON khung chương trình không đúng định dạng: " + e.getMessage());
        }
        return importJsonPayload(payload);
    }

    @Transactional
    public TopicImportResultDto importJsonPayload(CurriculumImportPayload payload) {
        if (payload == null || payload.subjects() == null || payload.subjects().isEmpty()) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Danh sách môn học (subjects) không được rỗng");
        }

        ImportCounter counter = new ImportCounter();
        int subjSeq = 0;
        for (ImportSubjectNode subjNode : payload.subjects()) {
            subjSeq++;
            if (subjNode == null || isBlank(subjNode.name())) {
                counter.warnings.add("Bỏ qua môn học thứ " + subjSeq + " vì thiếu tên");
                continue;
            }
            int sOrder = subjNode.orderIndex() != null ? subjNode.orderIndex() : subjSeq;
            Topic subj = upsertNode(null, TopicLevel.SUBJECT, subjNode.code(), subjNode.name(), sOrder, counter);

            if (subjNode.grades() == null) continue;
            int gradeSeq = 0;
            for (ImportGradeNode gradeNode : subjNode.grades()) {
                gradeSeq++;
                if (gradeNode == null || isBlank(gradeNode.name())) {
                    counter.warnings.add("Bỏ qua khối lớp thứ " + gradeSeq + " trong '" + subj.getName() + "' vì thiếu tên");
                    continue;
                }
                int gOrder = gradeNode.orderIndex() != null ? gradeNode.orderIndex() : gradeSeq;
                Topic grade = upsertNode(subj, TopicLevel.GRADE, gradeNode.code(), gradeNode.name(), gOrder, counter);

                if (gradeNode.chapters() == null) continue;
                int chapSeq = 0;
                for (ImportChapterNode chapNode : gradeNode.chapters()) {
                    chapSeq++;
                    if (chapNode == null || isBlank(chapNode.name())) {
                        counter.warnings.add("Bỏ qua chương thứ " + chapSeq + " trong '" + grade.getName() + "' vì thiếu tên");
                        continue;
                    }
                    int cOrder = chapNode.orderIndex() != null ? chapNode.orderIndex() : chapSeq;
                    Topic chapter = upsertNode(grade, TopicLevel.CHAPTER, chapNode.code(), chapNode.name(), cOrder, counter);

                    if (chapNode.lessons() == null) continue;
                    int lessonSeq = 0;
                    for (ImportLessonNode lessonNode : chapNode.lessons()) {
                        lessonSeq++;
                        if (lessonNode == null || isBlank(lessonNode.name())) {
                            counter.warnings.add("Bỏ qua bài học thứ " + lessonSeq + " trong '" + chapter.getName() + "' vì thiếu tên");
                            continue;
                        }
                        int lOrder = lessonNode.orderIndex() != null ? lessonNode.orderIndex() : lessonSeq;
                        upsertNode(chapter, TopicLevel.LESSON, lessonNode.code(), lessonNode.name(), lOrder, counter);
                    }
                }
            }
        }
        return counter.toResult();
    }

    /**
     * CSV phẳng 4–5 cột: subject,grade,chapter,lesson[,order_index].
     * Bỏ qua dòng tiêu đề nếu khớp subject/môn.
     */
    @Transactional
    public TopicImportResultDto importCsv(InputStream in) {
        ImportCounter counter = new ImportCounter();
        Map<String, Integer> nextOrderByParent = new LinkedHashMap<>();
        Map<String, Topic> seenInCsv = new LinkedHashMap<>();

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String raw;
            int lineNo = 0;
            while ((raw = reader.readLine()) != null) {
                lineNo++;
                if (lineNo == 1 && !raw.isEmpty() && raw.charAt(0) == '\uFEFF') {
                    raw = raw.substring(1);
                }
                String line = raw.trim();
                if (line.isEmpty()) continue;

                List<String> cols = parseCsvLine(line);
                if (lineNo == 1 && isCsvHeader(cols)) continue;

                if (cols.size() < 4) {
                    counter.warnings.add("Dòng " + lineNo + ": cần đủ 4 cột subject,grade,chapter,lesson");
                    continue;
                }
                String subjectName = cols.get(0).trim();
                String gradeName = cols.get(1).trim();
                String chapterName = cols.get(2).trim();
                String lessonName = cols.get(3).trim();
                if (subjectName.isEmpty() || gradeName.isEmpty() || chapterName.isEmpty() || lessonName.isEmpty()) {
                    counter.warnings.add("Dòng " + lineNo + ": thiếu tên môn, khối, chương hoặc bài");
                    continue;
                }

                Integer explicitLessonOrder = null;
                if (cols.size() >= 5 && !cols.get(4).trim().isEmpty()) {
                    try {
                        explicitLessonOrder = Integer.parseInt(cols.get(4).trim());
                    } catch (NumberFormatException ex) {
                        counter.warnings.add("Dòng " + lineNo + ": order_index không hợp lệ, tự động đánh số");
                    }
                }

                String subjKey = "S|" + TopicNormalizer.normalize(subjectName);
                Topic subj = seenInCsv.get(subjKey);
                if (subj == null) {
                    subj = upsertNode(null, TopicLevel.SUBJECT, null, subjectName,
                            nextOrder(nextOrderByParent, "ROOT"), counter);
                    seenInCsv.put(subjKey, subj);
                }

                String gradeKey = "G|" + subj.getId() + "|" + TopicNormalizer.normalize(gradeName);
                Topic grade = seenInCsv.get(gradeKey);
                if (grade == null) {
                    grade = upsertNode(subj, TopicLevel.GRADE, null, gradeName,
                            nextOrder(nextOrderByParent, "S:" + subj.getId()), counter);
                    seenInCsv.put(gradeKey, grade);
                }

                String chapKey = "C|" + grade.getId() + "|" + TopicNormalizer.normalize(chapterName);
                Topic chapter = seenInCsv.get(chapKey);
                if (chapter == null) {
                    chapter = upsertNode(grade, TopicLevel.CHAPTER, null, chapterName,
                            nextOrder(nextOrderByParent, "G:" + grade.getId()), counter);
                    seenInCsv.put(chapKey, chapter);
                }

                int lOrder = explicitLessonOrder != null ? explicitLessonOrder
                        : nextOrder(nextOrderByParent, "C:" + chapter.getId());
                upsertNode(chapter, TopicLevel.LESSON, null, lessonName, lOrder, counter);
            }
        } catch (IOException e) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Không đọc được tệp CSV");
        }

        if (counter.created == 0 && counter.updated == 0 && counter.skipped == 0) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Tệp CSV không có dòng dữ liệu hợp lệ nào");
        }
        return counter.toResult();
    }

    private Topic upsertNode(Topic parent, TopicLevel level, String rawCode, String rawName,
                             int orderIndex, ImportCounter counter) {
        String name = cleanName(rawName);
        String norm = TopicNormalizer.normalize(name);
        String code = normalizeCode(rawCode, counter.warnings, name);
        Long parentId = parent == null ? null : parent.getId();
        int safeOrder = Math.max(0, orderIndex);

        Topic existing = null;
        if (code != null) {
            existing = topicRepository.findActiveByCode(code).orElse(null);
            if (existing != null) {
                Long existingParentId = existing.getParent() == null ? null : existing.getParent().getId();
                if (existing.getLevel() != level || !Objects.equals(existingParentId, parentId)) {
                    counter.warnings.add("Mã '" + code + "' đang thuộc nhánh/cấp khác, bỏ qua cập nhật cho '" + name + "'");
                    counter.skipped++;
                    return existing;
                }
            }
        }
        if (existing == null) {
            existing = topicRepository.findApprovedSibling(parentId, norm).orElse(null);
        }

        if (existing != null) {
            boolean changed = false;
            if (!Objects.equals(existing.getName(), name)) {
                existing.setName(name);
                existing.setNameNormalized(norm);
                changed = true;
            }
            if (existing.getOrderIndex() != safeOrder) {
                existing.setOrderIndex(safeOrder);
                changed = true;
            }
            if (code != null && !Objects.equals(existing.getCode(), code)) {
                if (topicRepository.findActiveByCode(code).isEmpty()) {
                    existing.setCode(code);
                    changed = true;
                }
            }
            if (changed) {
                topicRepository.save(existing);
                counter.updated++;
            } else {
                counter.skipped++;
            }
            return existing;
        }

        Topic created = topicRepository.save(new Topic(
                parent, level, code, name, norm, safeOrder, TopicStatus.APPROVED, null));
        counter.created++;
        return created;
    }

    private static int nextOrder(Map<String, Integer> map, String key) {
        int val = map.getOrDefault(key, 0) + 1;
        map.put(key, val);
        return val;
    }

    private static boolean isCsvHeader(List<String> cols) {
        if (cols.isEmpty()) return false;
        String c0 = cols.get(0).trim().toLowerCase(Locale.ROOT);
        return c0.equals("subject") || c0.equals("môn") || c0.equals("môn học");
    }

    private static List<String> parseCsvLine(String line) {
        List<String> result = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    sb.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if ((ch == ',' || ch == ';') && !inQuotes) {
                result.add(sb.toString());
                sb.setLength(0);
            } else {
                sb.append(ch);
            }
        }
        result.add(sb.toString());
        return result;
    }

    private static String cleanName(String raw) {
        String s = raw == null ? "" : raw.trim();
        if (s.length() > 200) s = s.substring(0, 200);
        return s;
    }

    private static String normalizeCode(String raw, List<String> warnings, String name) {
        if (raw == null) return null;
        String t = raw.trim().toUpperCase(Locale.ROOT);
        if (t.isEmpty()) return null;
        if (t.length() > 40) {
            warnings.add("Mã '" + t + "' của '" + name + "' vượt quá 40 ký tự, đã rút gọn");
            t = t.substring(0, 40);
        }
        return t;
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    private static final class ImportCounter {
        int created;
        int updated;
        int skipped;
        final List<String> warnings = new ArrayList<>();

        TopicImportResultDto toResult() {
            return new TopicImportResultDto(created, updated, skipped, warnings);
        }
    }
}
