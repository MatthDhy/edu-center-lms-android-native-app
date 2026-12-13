package com.celehub.backend.quiz;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.celehub.backend.common.AppException;
import com.celehub.backend.quiz.QuizDtos.QuizOptionInput;
import com.celehub.backend.quiz.QuizDtos.QuizQuestionInput;
import com.celehub.backend.storage.UploadValidator;

/**
 * Đọc / tạo file Excel mẫu 16 cột chuẩn 3 dạng THPT:
 * type, question_text, question_image, option_a, option_a_image, option_b, option_b_image,
 * option_c, option_c_image, option_d, option_d_image, correct_answer, points, explanation, difficulty, topic.
 * Vẫn tương thích ngược 100% với file 14 cột cũ.
 */
@Service
public class QuizExcelParser implements QuizFileParser {
    static final String[] HEADER_14 = {
            "type", "question_text", "question_image",
            "option_a", "option_a_image",
            "option_b", "option_b_image",
            "option_c", "option_c_image",
            "option_d", "option_d_image",
            "correct_answer", "points", "explanation"
    };
    static final String[] HEADER_16 = {
            "type", "question_text", "question_image",
            "option_a", "option_a_image",
            "option_b", "option_b_image",
            "option_c", "option_c_image",
            "option_d", "option_d_image",
            "correct_answer", "points", "explanation",
            "difficulty", "topic"
    };
    private static final String[] CORE_COLUMNS = {
            "question_text", "option_a", "option_b", "option_c", "option_d", "correct_answer", "explanation"
    };
    private static final String[] LABELS_UPPER = {"A", "B", "C", "D"};
    private static final String[] LABELS_LOWER = {"a", "b", "c", "d"};
    private static final int MAX_QUESTIONS = 200;
    private static final int MAX_ERRORS = 10;

    private final TikzRenderService tikzRenderService;

    public QuizExcelParser() {
        this.tikzRenderService = null;
    }

    @Autowired
    public QuizExcelParser(TikzRenderService tikzRenderService) {
        this.tikzRenderService = tikzRenderService;
    }

    @Override
    public boolean supports(String ext) {
        return "xlsx".equalsIgnoreCase(ext);
    }

    public byte[] template() {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sh = wb.createSheet("quiz");
            Row h = sh.createRow(0);
            for (int i = 0; i < HEADER_16.length; i++) {
                h.createCell(i).setCellValue(HEADER_16[i]);
            }

            String[][] examples = {
                    {"MCQ", "Nghiệm của phương trình $x^2 - 4x + 3 = 0$ là", "",
                            "$x = 1$ hoặc $x = 3$", "", "$x = -1$ hoặc $x = -3$", "",
                            "$x = 2$", "", "Vô nghiệm", "", "A", "0.25", "Phân tích $(x-1)(x-3)=0$",
                            "NB", ""},
                    {"TRUE_FALSE", "Cho hàm số $f(x) = x^2 - 4$. Xét tính đúng/sai của các mệnh đề sau:", "",
                            "$f(2) = 0$", "", "$f(0) = 4$", "",
                            "Hàm số đồng biến trên $(0; +\\infty)$", "", "Đồ thị đối xứng qua trục $Oy$", "",
                            "Đ,S,Đ,Đ", "1.0", "$f(0) = -4$ nên ý b sai",
                            "TH", ""},
                    {"SHORT_ANSWER", "Tính tổng các nghiệm của phương trình $x^2 - 3x - 4 = 0$.", "",
                            "", "", "", "", "", "", "", "", "3", "0.5", "Theo Vi-et: $x_1 + x_2 = 3$",
                            "VD", ""}
            };
            for (int r = 0; r < examples.length; r++) {
                Row row = sh.createRow(r + 1);
                for (int c = 0; c < HEADER_16.length; c++) {
                    row.createCell(c).setCellValue(examples[r][c]);
                }
            }
            for (int i = 0; i < HEADER_16.length; i++) {
                sh.setColumnWidth(i, (i == 1 || i == 13 || i == 15) ? 12000 : 5200);
            }

            Sheet guide = wb.createSheet("Huong_dan");
            String[][] guideRows = {
                    {"Cột / Dạng", "Quy ước nhập liệu", "Ví dụ"},
                    {"type", "MCQ (Phần I), TRUE_FALSE (Phần II, 4 ý a-d), SHORT_ANSWER (Phần III, trả lời ngắn <= 4 ký tự)", "MCQ | TRUE_FALSE | SHORT_ANSWER"},
                    {"question_image / option_*_image", "Tên tệp ảnh (.png/.jpg/.jpeg/.webp), sau khi import dùng API upload ảnh/ZIP khớp đúng tên", "hinh1.png"},
                    {"correct_answer (MCQ)", "A, B, C hoặc D", "A"},
                    {"correct_answer (TRUE_FALSE)", "4 giá trị cách nhau bởi dấu phẩy cho ý a, b, c, d (Đ/S hoặc T/F hoặc 1/0)", "Đ,S,Đ,S"},
                    {"correct_answer (SHORT_ANSWER)", "Giá trị số (tối đa 4 ký tự trên phiếu), có thể nhiều phương án cách bởi |", "-1,5|-1.5"},
                    {"points", "Điểm câu hỏi (để trống sẽ lấy theo cấu hình chấm điểm của đề)", "0.25 | 1.0 | 0.5"},
                    {"difficulty (tùy chọn)", "Mức độ nhận thức: NB, TH, VD hoặc VDC", "NB | TH | VD | VDC"},
                    {"topic (tùy chọn)", "Mã hoặc tên Bài học trong khung chương trình (có thể để trống)", "TOAN_12_C1_B1"},
                    {"Ví dụ Phần I (MCQ)", "Câu hỏi $x^2-1=0$ có nghiệm là:", "type=MCQ | option_a=x=1,-1 | option_b=x=0 | correct_answer=A"},
                    {"Ví dụ Phần II (TRUE_FALSE)", "Đủ 4 ý option_a..option_d và correct_answer gồm 4 chữ Đ/S", "type=TRUE_FALSE | correct_answer=Đ,S,Đ,Đ"},
                    {"Ví dụ Phần III (SHORT_ANSWER)", "Không cần điền option_a..d, chỉ điền correct_answer", "type=SHORT_ANSWER | correct_answer=-1,5"}
            };
            for (int r = 0; r < guideRows.length; r++) {
                Row row = guide.createRow(r);
                for (int c = 0; c < guideRows[r].length; c++) {
                    row.createCell(c).setCellValue(guideRows[r][c]);
                }
            }
            guide.setColumnWidth(0, 7500);
            guide.setColumnWidth(1, 18000);
            guide.setColumnWidth(2, 12000);

            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Không tạo được file mẫu");
        }
    }

    @Override
    public QuizParseResult parse(InputStream in, String filename) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        Set<String> missingImages = new LinkedHashSet<>();
        List<QuizQuestionInput> result = new ArrayList<>();

        try (Workbook wb = new XSSFWorkbook(in)) {
            Sheet sheet = wb.getSheetAt(0);
            DataFormatter fmt = new DataFormatter();
            Row header = sheet.getRow(sheet.getFirstRowNum());
            if (header == null) {
                throw new AppException(HttpStatus.BAD_REQUEST, "File Excel trống");
            }
            Map<String, Integer> col = new HashMap<>();
            for (Cell c : header) {
                col.put(fmt.formatCellValue(c).trim().toLowerCase(Locale.ROOT), c.getColumnIndex());
            }
            for (String need : CORE_COLUMNS) {
                if (!col.containsKey(need)) {
                    throw new AppException(HttpStatus.BAD_REQUEST, "File thiếu cột \"" + need + "\". Hãy dùng file mẫu.");
                }
            }
            if (!col.containsKey("type")) {
                warnings.add("File thiếu cột \"type\", mặc định tất cả câu hỏi là MCQ.");
            }

            for (int r = sheet.getFirstRowNum() + 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (row == null) continue;

                String rawType = cell(row, col, "type", fmt);
                String text = cell(row, col, "question_text", fmt);
                String qImg = normalizeImageName(cell(row, col, "question_image", fmt));
                String[] opt = {
                        cell(row, col, "option_a", fmt),
                        cell(row, col, "option_b", fmt),
                        cell(row, col, "option_c", fmt),
                        cell(row, col, "option_d", fmt)
                };
                String[] optImg = {
                        normalizeImageName(cell(row, col, "option_a_image", fmt)),
                        normalizeImageName(cell(row, col, "option_b_image", fmt)),
                        normalizeImageName(cell(row, col, "option_c_image", fmt)),
                        normalizeImageName(cell(row, col, "option_d_image", fmt))
                };
                String ans = cell(row, col, "correct_answer", fmt);
                String rawPoints = cell(row, col, "points", fmt);
                String exp = cell(row, col, "explanation", fmt);
                String rawDiff = cell(row, col, "difficulty", fmt);
                String rawTopic = cell(row, col, "topic", fmt);

                if (rawType.isEmpty() && text.isEmpty() && qImg == null && ans.isEmpty()
                        && opt[0].isEmpty() && opt[1].isEmpty() && opt[2].isEmpty() && opt[3].isEmpty()
                        && optImg[0] == null && optImg[1] == null && optImg[2] == null && optImg[3] == null) {
                    continue;
                }

                int line = r + 1;
                if (result.size() + errors.size() >= MAX_QUESTIONS) {
                    throw new AppException(HttpStatus.BAD_REQUEST, "Tối đa " + MAX_QUESTIONS + " câu mỗi đề");
                }

                int qIndex = result.size() + 1;
                RowValidation rv = validateAndBuild(qIndex, rawType, text, qImg, opt, optImg, ans, rawPoints, exp, rawDiff, rawTopic, warnings);
                if (rv.error() != null) {
                    if (errors.size() < MAX_ERRORS) errors.add("Dòng " + line + ": " + rv.error());
                    else if (errors.size() == MAX_ERRORS) errors.add("...");
                    continue;
                }
                result.add(rv.question());
                missingImages.addAll(rv.pendingImages());
            }
        } catch (AppException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Không đọc được file Excel (.xlsx)");
        }

        if (!errors.isEmpty()) {
            throw new AppException(HttpStatus.BAD_REQUEST, "File có lỗi — " + String.join("; ", errors));
        }
        if (result.isEmpty()) {
            throw new AppException(HttpStatus.BAD_REQUEST, "File không có câu hỏi nào");
        }
        return new QuizParseResult(result, warnings, new ArrayList<>(missingImages));
    }

    private RowValidation validateAndBuild(int qIndex, String rawType, String text, String qImg, String[] opt, String[] optImg,
                                           String ans, String rawPoints, String exp, String rawDiff, String rawTopic,
                                           List<String> warnings) {
        if (text.isEmpty()) {
            return RowValidation.err("thiếu nội dung câu hỏi");
        }

        String formattedText = QuizTableFormatter.convertPipeTextTables(
                QuizTableFormatter.convertLatexTabulars(text));
        String formattedExp = exp == null || exp.isEmpty() ? "" : QuizTableFormatter.convertPipeTextTables(
                QuizTableFormatter.convertLatexTabulars(TikzRenderService.stripTikzBlocks(exp)));

        String qImageUrl = null;
        Integer qImageWidth = null;
        Integer qImageHeight = null;
        String resolvedQImg = qImg;

        if (formattedText.contains("\\begin{tikzpicture}")) {
            if (tikzRenderService != null) {
                TikzRenderService.TikzExtractionResult tikzRes = tikzRenderService.extractAndRender(
                        formattedText, qIndex, warnings, null, qImg != null);
                formattedText = tikzRes.cleanedText();
                if (qImg == null) {
                    qImageUrl = tikzRes.imageUrl();
                    qImageWidth = tikzRes.imageWidth();
                    qImageHeight = tikzRes.imageHeight();
                    if (qImageUrl == null && tikzRes.pendingImage() != null) {
                        resolvedQImg = tikzRes.pendingImage();
                    }
                }
            } else {
                formattedText = TikzRenderService.stripTikzBlocks(formattedText);
                if (qImg == null) {
                    resolvedQImg = "tikz_cau_" + qIndex + ".png";
                    warnings.add("Câu " + qIndex + ": mã TikZ đã được tách và chờ ảnh thay thế \"" + resolvedQImg + "\".");
                }
            }
        }
        if (formattedText.isEmpty() && (qImageUrl != null || resolvedQImg != null)) {
            formattedText = "Quan sát hình bên dưới:";
        }
        if (formattedText.isEmpty()) {
            return RowValidation.err("thiếu nội dung câu hỏi");
        }

        QuestionDifficulty difficulty = null;
        if (rawDiff != null && !rawDiff.isEmpty()) {
            try {
                difficulty = QuestionDifficulty.valueOf(rawDiff.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                return RowValidation.err("difficulty phải là NB, TH, VD hoặc VDC");
            }
        }
        String topic = rawTopic == null || rawTopic.isBlank() ? null : rawTopic.trim();

        QuestionType type;
        if (rawType.isEmpty()) {
            type = QuestionType.MCQ;
        } else {
            try {
                type = QuestionType.valueOf(rawType.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                return RowValidation.err("type phải là MCQ, TRUE_FALSE hoặc SHORT_ANSWER");
            }
        }

        BigDecimal points = null;
        if (!rawPoints.isEmpty()) {
            try {
                points = new BigDecimal(rawPoints.replace(',', '.'));
                if (points.signum() <= 0 || points.compareTo(new BigDecimal("100")) > 0) {
                    return RowValidation.err("points phải > 0 và <= 100");
                }
            } catch (NumberFormatException e) {
                return RowValidation.err("points không hợp lệ");
            }
        }

        List<String> pendingImgs = new ArrayList<>();
        String imgErr = validateImageName(resolvedQImg);
        if (imgErr != null) return RowValidation.err("question_image " + imgErr);
        if (qImageUrl == null && resolvedQImg != null) pendingImgs.add(resolvedQImg);

        for (int i = 0; i < 4; i++) {
            if (opt[i].length() > 500) {
                return RowValidation.err("đáp án " + LABELS_UPPER[i] + " dài quá 500 ký tự");
            }
            String oImgErr = validateImageName(optImg[i]);
            if (oImgErr != null) return RowValidation.err("option_" + LABELS_LOWER[i] + "_image " + oImgErr);
            if (optImg[i] != null) pendingImgs.add(optImg[i]);
        }

        List<QuizOptionInput> optionInputs = new ArrayList<>();
        String normalizedCorrectAnswer = null;

        switch (type) {
            case MCQ -> {
                boolean hasA = hasOptionContent(opt[0], optImg[0]);
                boolean hasB = hasOptionContent(opt[1], optImg[1]);
                boolean hasC = hasOptionContent(opt[2], optImg[2]);
                boolean hasD = hasOptionContent(opt[3], optImg[3]);
                if (!hasA || !hasB) return RowValidation.err("phải có ít nhất đáp án A và B");
                if (!hasC && hasD) return RowValidation.err("có đáp án D nhưng thiếu đáp án C");

                String ansUpper = ans.toUpperCase(Locale.ROOT);
                if (!ansUpper.matches("[A-D]")) {
                    return RowValidation.err("correct_answer của MCQ phải là A, B, C hoặc D");
                }
                int idx = ansUpper.charAt(0) - 'A';
                if (!hasOptionContent(opt[idx], optImg[idx])) {
                    return RowValidation.err("đáp án đúng " + ansUpper + " đang để trống");
                }
                for (int i = 0; i < 4; i++) {
                    if (hasOptionContent(opt[i], optImg[i])) {
                        optionInputs.add(new QuizOptionInput(
                                LABELS_UPPER[i],
                                opt[i].isEmpty() ? null : opt[i],
                                i == idx,
                                null, null, null,
                                optImg[i]));
                    }
                }
            }
            case TRUE_FALSE -> {
                for (int i = 0; i < 4; i++) {
                    if (!hasOptionContent(opt[i], optImg[i])) {
                        return RowValidation.err("câu TRUE_FALSE phải có đủ 4 ý a, b, c, d");
                    }
                }
                boolean[] tfFlags = parseTrueFalseAnswer(ans);
                if (tfFlags == null) {
                    return RowValidation.err("correct_answer của TRUE_FALSE phải gồm 4 giá trị Đ/S hoặc T/F (vd: Đ,S,Đ,S)");
                }
                for (int i = 0; i < 4; i++) {
                    optionInputs.add(new QuizOptionInput(
                            LABELS_LOWER[i],
                            opt[i].isEmpty() ? null : opt[i],
                            tfFlags[i],
                            null, null, null,
                            optImg[i]));
                }
            }
            case SHORT_ANSWER -> {
                if (ans.isEmpty()) {
                    return RowValidation.err("câu SHORT_ANSWER thiếu correct_answer");
                }
                if (ans.length() > 200) {
                    return RowValidation.err("correct_answer tối đa 200 ký tự");
                }
                normalizedCorrectAnswer = ans;
            }
        }

        QuizQuestionInput qInput = new QuizQuestionInput(
                type,
                points,
                formattedText,
                formattedExp.isEmpty() ? null : formattedExp,
                qImageUrl, qImageWidth, qImageHeight,
                qImageUrl != null ? null : resolvedQImg,
                normalizedCorrectAnswer,
                optionInputs,
                difficulty,
                null,
                topic,
                null);
        return RowValidation.ok(qInput, pendingImgs);
    }

    private static boolean hasOptionContent(String text, String img) {
        return !text.isEmpty() || img != null;
    }

    private static boolean[] parseTrueFalseAnswer(String ans) {
        if (ans == null || ans.isBlank()) return null;
        String upper = ans.trim().toUpperCase(Locale.ROOT);
        String[] parts = upper.split("[,;|\\s]+");
        if (parts.length == 1 && upper.length() == 4) {
            parts = new String[]{
                    upper.substring(0, 1),
                    upper.substring(1, 2),
                    upper.substring(2, 3),
                    upper.substring(3, 4)
            };
        }
        if (parts.length != 4) return null;
        boolean[] flags = new boolean[4];
        for (int i = 0; i < 4; i++) {
            String p = parts[i].trim();
            switch (p) {
                case "Đ", "D", "T", "TRUE", "1" -> flags[i] = true;
                case "S", "F", "FALSE", "0" -> flags[i] = false;
                default -> { return null; }
            }
        }
        return flags;
    }

    private static String normalizeImageName(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String normalized = raw.trim().replace('\\', '/');
        int slash = normalized.lastIndexOf('/');
        String base = slash >= 0 ? normalized.substring(slash + 1).trim() : normalized;
        return base.isEmpty() ? null : base;
    }

    private static String validateImageName(String name) {
        if (name == null) return null;
        if (name.length() > 255) return "tên tệp tối đa 255 ký tự";
        String ext = StringUtils.getFilenameExtension(name);
        if (ext == null || !UploadValidator.IMAGES.contains(ext.toLowerCase(Locale.ROOT))) {
            return "phải có đuôi ảnh png, jpg, jpeg hoặc webp";
        }
        return null;
    }

    private static String cell(Row row, Map<String, Integer> col, String name, DataFormatter fmt) {
        Integer idx = col.get(name);
        if (idx == null) return "";
        Cell c = row.getCell(idx);
        return c == null ? "" : fmt.formatCellValue(c).trim();
    }

    private record RowValidation(QuizQuestionInput question, List<String> pendingImages, String error) {
        static RowValidation ok(QuizQuestionInput q, List<String> imgs) { return new RowValidation(q, imgs, null); }
        static RowValidation err(String msg) { return new RowValidation(null, List.of(), msg); }
    }
}
