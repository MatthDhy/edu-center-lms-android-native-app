package com.celehub.backend.quiz;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.poi.common.usermodel.PictureType;
import org.apache.poi.xwpf.usermodel.IBodyElement;
import org.apache.poi.xwpf.usermodel.UnderlinePatterns;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFPicture;
import org.apache.poi.xwpf.usermodel.XWPFPictureData;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.celehub.backend.common.AppException;
import com.celehub.backend.quiz.QuizDtos.QuizOptionInput;
import com.celehub.backend.quiz.QuizDtos.QuizQuestionInput;
import com.celehub.backend.storage.ImageProcessor;
import com.celehub.backend.storage.StorageService;

/**
 * Parser đề thi Word (.docx) bằng Apache POI XWPF:
 * duyệt tuần tự {@code doc.getBodyElements()} để giữ đúng thứ tự đoạn văn & bảng 2×2/1×4,
 * trích xuất ảnh PNG/JPEG/WEBP qua {@link ImageProcessor}, và cảnh báo WMF/EMF/OMML.
 */
@Service
public class QuizWordParser implements QuizFileParser {
    private static final int MAX_QUESTIONS = 200;
    private static final String[] TF_LABELS = {"a", "b", "c", "d"};
    private static final String[] MCQ_LABELS = {"A", "B", "C", "D"};

    private static final Pattern SECTION_III = Pattern.compile("^(?:PHẦN|PHAN)\\s+III\\b", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern SECTION_II = Pattern.compile("^(?:PHẦN|PHAN)\\s+II\\b", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern SECTION_I = Pattern.compile("^(?:PHẦN|PHAN)\\s+I\\b", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern QUESTION_START = Pattern.compile("^(?:Câu|Cau)\\s+(\\d+)\\s*[:.]\\s*(.*)$", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern DIFFICULTY_PREFIX = Pattern.compile("^\\[(NB|TH|VD|VDC)\\]\\s*(.*)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern TOPIC_LINE = Pattern.compile("^(?:Chủ đề|Chu de)\\s*[:.]\\s*(.+)$", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern EXPLANATION_START = Pattern.compile("^(?:Lời giải|Hướng dẫn|Loi giai|Huong dan)\\s*[:.]?\\s*(.*)$", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern ANSWER_LINE = Pattern.compile("^(?:Đáp án|Dap an)\\s*[:.]\\s*(.+)$", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern OPTION_MCQ = Pattern.compile("^([A-D])\\s*[.)]\\s*(.*)$");
    private static final Pattern OPTION_TF = Pattern.compile("^([a-dA-D])\\s*[.)]\\s*(.*)$");
    private static final Pattern INLINE_OPTION_SPLIT = Pattern.compile("(?<=\\s)(?=[A-D]\\s*[.)]\\s)");

    private final ImageProcessor imageProcessor;
    private final StorageService storageService;

    public QuizWordParser(ImageProcessor imageProcessor, StorageService storageService) {
        this.imageProcessor = imageProcessor;
        this.storageService = storageService;
    }

    @Override
    public boolean supports(String ext) {
        return "docx".equalsIgnoreCase(ext);
    }

    @Override
    public byte[] template() {
        try (XWPFDocument doc = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            XWPFRun titleRun = doc.createParagraph().createRun();
            titleRun.setBold(true);
            titleRun.setFontSize(13);
            titleRun.setText("MẪU ĐỀ QUIZ WORD (.docx) — CELEHUB (3 PHẦN THPT)");

            doc.createParagraph().createRun().setText(
                    "Quy ước: Chia theo PHẦN I (Trắc nghiệm), PHẦN II (Đúng/Sai 4 ý a,b,c,d), PHẦN III (Trả lời ngắn). "
                            + "Mỗi câu bắt đầu bằng \"Câu 1: ...\" (có thể gắn mức độ [NB]/[TH]/[VD]/[VDC] ngay sau dấu hai chấm và dòng \"Chủ đề: ...\"). "
                            + "Đánh dấu đáp án đúng bằng gạch chân/tô đỏ hoặc ghi dòng \"Đáp án: ...\"; "
                            + "có thể kèm dòng \"Lời giải: ...\" và chèn ảnh PNG/JPEG trực tiếp.");

            XWPFRun s1 = doc.createParagraph().createRun();
            s1.setBold(true);
            s1.setText("PHẦN I. Câu trắc nghiệm nhiều phương án lựa chọn");
            doc.createParagraph().createRun().setText(
                    "Câu 1: Trong không gian Oxyz, vectơ nào sau đây là một vectơ pháp tuyến của mặt phẳng (P): 2x - y + 3z - 1 = 0?");
            doc.createParagraph().createRun().setText("A. (2; 1; 3)");
            XWPFRun bRun = doc.createParagraph().createRun();
            bRun.setText("B. (2; -1; 3)");
            bRun.setUnderline(UnderlinePatterns.SINGLE);
            bRun.setColor("D32F2F");
            doc.createParagraph().createRun().setText("C. (-2; -1; 3)");
            doc.createParagraph().createRun().setText("D. (2; -1; -3)");
            doc.createParagraph().createRun().setText("Đáp án: B");
            doc.createParagraph().createRun().setText(
                    "Lời giải: Mặt phẳng Ax + By + Cz + D = 0 có một vectơ pháp tuyến là n = (A; B; C) = (2; -1; 3).");

            XWPFRun s2 = doc.createParagraph().createRun();
            s2.setBold(true);
            s2.setText("PHẦN II. Câu trắc nghiệm đúng sai");
            doc.createParagraph().createRun().setText(
                    "Câu 2: Cho hàm số f(x) = x^2 - 4x + 3. Xét tính đúng sai của các mệnh đề sau:");
            doc.createParagraph().createRun().setText("a) Tập xác định của hàm số là R.");
            doc.createParagraph().createRun().setText("b) Đạo hàm của hàm số là f'(x) = 2x + 4.");
            doc.createParagraph().createRun().setText("c) Hàm số đạt cực tiểu tại x = 2.");
            doc.createParagraph().createRun().setText("d) Phương trình f(x) = 0 có 3 nghiệm phân biệt.");
            doc.createParagraph().createRun().setText("Đáp án: Đ,S,Đ,S");
            doc.createParagraph().createRun().setText(
                    "Lời giải: f'(x) = 2x - 4 = 0 tại x = 2; phương trình x^2 - 4x + 3 = 0 có 2 nghiệm x = 1 và x = 3.");

            XWPFRun s3 = doc.createParagraph().createRun();
            s3.setBold(true);
            s3.setText("PHẦN III. Câu trắc nghiệm trả lời ngắn");
            doc.createParagraph().createRun().setText(
                    "Câu 3: Giá trị lớn nhất của biểu thức P = 2,5 - (x - 1)^2 bằng bao nhiêu?");
            doc.createParagraph().createRun().setText("Đáp án: 2,5");
            doc.createParagraph().createRun().setText(
                    "Lời giải: Vì (x - 1)^2 >= 0 với mọi x nên P <= 2,5. Dấu bằng xảy ra khi x = 1.");

            doc.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Không tạo được file mẫu Word", e);
        }
    }

    @Override
    public QuizParseResult parse(InputStream in, String filename) {
        ParseState state = new ParseState();
        try (XWPFDocument doc = new XWPFDocument(in)) {
            for (IBodyElement el : doc.getBodyElements()) {
                processElement(el, state);
            }
        } catch (AppException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Không đọc được tệp Word (.docx)");
        }

        if (state.questions.isEmpty()) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Không tìm thấy câu hỏi nào (dạng \"Câu 1: ...\") trong tệp Word");
        }

        List<QuizQuestionInput> out = new ArrayList<>(state.questions.size());
        for (MutableQuestion mq : state.questions) {
            out.add(toQuestionInput(mq, state));
        }
        return new QuizParseResult(out, state.warnings, new ArrayList<>(state.missingImages));
    }

    private void processElement(IBodyElement el, ParseState state) {
        if (el instanceof XWPFParagraph p) {
            processParagraph(p, state);
        } else if (el instanceof XWPFTable table) {
            if (state.current != null && !isOptionLayoutTable(table)) {
                processDataTable(table, state);
                return;
            }
            for (XWPFTableRow row : table.getRows()) {
                for (XWPFTableCell cell : row.getTableCells()) {
                    for (IBodyElement cellEl : cell.getBodyElements()) {
                        processElement(cellEl, state);
                    }
                }
            }
        }
    }

    private boolean isOptionLayoutTable(XWPFTable table) {
        int optionCells = 0;
        for (XWPFTableRow row : table.getRows()) {
            for (XWPFTableCell cell : row.getTableCells()) {
                String t = cell.getText();
                if (t == null) continue;
                String trimmed = t.trim();
                if (trimmed.isEmpty()) continue;
                if (QUESTION_START.matcher(trimmed).find()) {
                    return true;
                }
                if (OPTION_MCQ.matcher(trimmed).matches()
                        || OPTION_TF.matcher(trimmed).matches()
                        || ANSWER_LINE.matcher(trimmed).matches()) {
                    optionCells++;
                }
            }
        }
        return optionCells >= 2;
    }

    private void processDataTable(XWPFTable table, ParseState state) {
        List<List<String>> rows = new ArrayList<>();
        List<XWPFPictureData> pictures = new ArrayList<>();
        for (XWPFTableRow row : table.getRows()) {
            List<String> rowCells = new ArrayList<>();
            for (XWPFTableCell cell : row.getTableCells()) {
                StringBuilder cellText = new StringBuilder();
                for (XWPFParagraph p : cell.getParagraphs()) {
                    String xml = p.getCTP() == null ? "" : p.getCTP().xmlText();
                    if (xml.contains("oMath")) {
                        state.current.hasOmml = true;
                    }
                    StringBuilder pText = new StringBuilder();
                    for (XWPFRun run : p.getRuns()) {
                        String rt = run.text();
                        if (rt != null) pText.append(rt);
                        for (XWPFPicture pic : run.getEmbeddedPictures()) {
                            if (pic.getPictureData() != null) {
                                pictures.add(pic.getPictureData());
                            }
                        }
                    }
                    String pt = pText.toString().trim();
                    if (!pt.isEmpty()) {
                        if (!cellText.isEmpty()) cellText.append(' ');
                        cellText.append(pt);
                    }
                }
                rowCells.add(cellText.toString().trim());
            }
            rows.add(rowCells);
        }
        String mdTable = QuizTableFormatter.toMarkdownTable(rows);
        if (!mdTable.isEmpty()) {
            StringBuilder target = state.inExplanation
                    ? state.current.explanation
                    : (state.currentOption != null ? state.currentOption.content : state.current.content);
            if (!target.isEmpty()) target.append('\n');
            target.append(mdTable);
        }
        if (!pictures.isEmpty()) {
            attachPictures(pictures, state);
        }
    }

    private void processParagraph(XWPFParagraph p, ParseState state) {
        String xml = p.getCTP() == null ? "" : p.getCTP().xmlText();
        boolean hasOmml = xml.contains("oMath");

        StringBuilder fullText = new StringBuilder();
        boolean anyMarkedCorrect = false;
        boolean prefixMarkedCorrect = false;
        List<XWPFPictureData> pictures = new ArrayList<>();

        for (XWPFRun run : p.getRuns()) {
            String rt = run.text();
            if (rt != null && !rt.isEmpty()) {
                boolean marked = isCorrectHighlight(run);
                if (marked) {
                    anyMarkedCorrect = true;
                    if (fullText.toString().trim().isEmpty()) {
                        prefixMarkedCorrect = true;
                    }
                }
                fullText.append(rt);
            }
            for (XWPFPicture pic : run.getEmbeddedPictures()) {
                if (pic.getPictureData() != null) {
                    pictures.add(pic.getPictureData());
                }
            }
        }

        String text = fullText.toString().trim();
        if (!text.isEmpty()) {
            if (SECTION_III.matcher(text).find()) {
                state.sectionType = QuestionType.SHORT_ANSWER;
                state.currentOption = null;
                state.inExplanation = false;
                return;
            }
            if (SECTION_II.matcher(text).find()) {
                state.sectionType = QuestionType.TRUE_FALSE;
                state.currentOption = null;
                state.inExplanation = false;
                return;
            }
            if (SECTION_I.matcher(text).find()) {
                state.sectionType = QuestionType.MCQ;
                state.currentOption = null;
                state.inExplanation = false;
                return;
            }

            Matcher qm = QUESTION_START.matcher(text);
            if (qm.matches()) {
                if (state.questions.size() >= MAX_QUESTIONS) {
                    throw new AppException(HttpStatus.BAD_REQUEST, "Tối đa " + MAX_QUESTIONS + " câu mỗi đề");
                }
                MutableQuestion mq = new MutableQuestion(state.questions.size() + 1, state.sectionType);
                String stem = qm.group(2).trim();
                Matcher dm = DIFFICULTY_PREFIX.matcher(stem);
                if (dm.matches()) {
                    mq.difficulty = QuestionDifficulty.valueOf(dm.group(1).toUpperCase(Locale.ROOT));
                    stem = dm.group(2).trim();
                }
                if (!stem.isEmpty()) mq.content.append(stem);
                if (hasOmml) mq.hasOmml = true;
                state.questions.add(mq);
                state.current = mq;
                state.currentOption = null;
                state.inExplanation = false;
                attachPictures(pictures, state);
                return;
            }

            if (state.current != null) {
                if (hasOmml) state.current.hasOmml = true;

                Matcher em = EXPLANATION_START.matcher(text);
                if (em.matches()) {
                    state.inExplanation = true;
                    state.currentOption = null;
                    String expRest = em.group(1).trim();
                    if (!expRest.isEmpty()) {
                        if (!state.current.explanation.isEmpty()) state.current.explanation.append('\n');
                        state.current.explanation.append(expRest);
                    }
                    attachPictures(pictures, state);
                    return;
                }

                Matcher tm = TOPIC_LINE.matcher(text);
                if (!state.inExplanation && tm.matches()) {
                    String tp = tm.group(1).trim();
                    if (!tp.isEmpty()) state.current.topic = tp;
                    state.currentOption = null;
                    return;
                }

                Matcher am = ANSWER_LINE.matcher(text);
                if (am.matches()) {
                    state.current.explicitAnswer = am.group(1).trim();
                    state.currentOption = null;
                    return;
                }

                if (!state.inExplanation && state.current.type != QuestionType.SHORT_ANSWER) {
                    if (tryParseOptions(text, prefixMarkedCorrect || anyMarkedCorrect, state)) {
                        attachPictures(pictures, state);
                        return;
                    }
                }

                if (state.inExplanation) {
                    if (!state.current.explanation.isEmpty()) state.current.explanation.append('\n');
                    state.current.explanation.append(text);
                } else if (state.currentOption != null) {
                    if (!state.currentOption.content.isEmpty()) state.currentOption.content.append('\n');
                    state.currentOption.content.append(text);
                } else {
                    if (!state.current.content.isEmpty()) state.current.content.append('\n');
                    state.current.content.append(text);
                }
            }
        } else if (state.current != null && hasOmml) {
            state.current.hasOmml = true;
        }

        if (state.current != null && !pictures.isEmpty()) {
            attachPictures(pictures, state);
        }
    }

    private boolean tryParseOptions(String text, boolean markedCorrect, ParseState state) {
        if (state.current.type == QuestionType.MCQ) {
            String[] segments = INLINE_OPTION_SPLIT.split(text);
            if (segments.length > 1 && OPTION_MCQ.matcher(segments[0].trim()).matches()) {
                for (String seg : segments) {
                    Matcher om = OPTION_MCQ.matcher(seg.trim());
                    if (om.matches()) {
                        MutableOption opt = new MutableOption(om.group(1), om.group(2).trim(), false);
                        state.current.options.add(opt);
                        state.currentOption = opt;
                    }
                }
                return true;
            }
            Matcher om = OPTION_MCQ.matcher(text);
            if (om.matches()) {
                MutableOption opt = new MutableOption(om.group(1), om.group(2).trim(), markedCorrect);
                state.current.options.add(opt);
                state.currentOption = opt;
                return true;
            }
        } else if (state.current.type == QuestionType.TRUE_FALSE) {
            Matcher om = OPTION_TF.matcher(text);
            if (om.matches()) {
                MutableOption opt = new MutableOption(om.group(1).toLowerCase(Locale.ROOT), om.group(2).trim(), markedCorrect);
                state.current.options.add(opt);
                state.currentOption = opt;
                return true;
            }
        }
        return false;
    }

    private void attachPictures(List<XWPFPictureData> pictures, ParseState state) {
        if (pictures.isEmpty() || state.current == null || state.inExplanation) return;
        for (XWPFPictureData pic : pictures) {
            PictureType pType = pic.getPictureTypeEnum();
            String ext = pic.suggestFileExtension();
            boolean supportedRaster = pType == PictureType.PNG || pType == PictureType.JPEG
                    || "png".equalsIgnoreCase(ext) || "jpg".equalsIgnoreCase(ext)
                    || "jpeg".equalsIgnoreCase(ext) || "webp".equalsIgnoreCase(ext);

            if (supportedRaster) {
                ImageProcessor.ProcessedImage processed = imageProcessor.process(
                        pic.getData(), ImageProcessor.ImageProfile.QUIZ);
                String url = storageService.uploadBytes(
                        processed.data(), processed.contentType(), processed.ext(),
                        "quiz/word-import", "word_q" + state.current.index + "." + processed.ext());
                if (state.currentOption != null) {
                    if (state.currentOption.imageUrl == null) {
                        state.currentOption.imageUrl = url;
                        state.currentOption.imageWidth = processed.width();
                        state.currentOption.imageHeight = processed.height();
                    }
                } else if (state.current.imageUrl == null) {
                    state.current.imageUrl = url;
                    state.current.imageWidth = processed.width();
                    state.current.imageHeight = processed.height();
                }
            } else {
                state.wmfCounter++;
                String placeholder = "word_q" + state.current.index + "_eq" + state.wmfCounter + ".png";
                state.warnings.add("Câu " + state.current.index
                        + " có ảnh WMF/EMF chưa tự đọc được — vui lòng kiểm tra và gắn ảnh PNG ("
                        + placeholder + ") trên màn Preview.");
                if (state.currentOption != null) {
                    if (state.currentOption.pendingImage == null && state.currentOption.imageUrl == null) {
                        state.currentOption.pendingImage = placeholder;
                        state.missingImages.add(placeholder);
                    }
                } else if (state.current.pendingImage == null && state.current.imageUrl == null) {
                    state.current.pendingImage = placeholder;
                    state.missingImages.add(placeholder);
                }
            }
        }
    }

    private QuizQuestionInput toQuestionInput(MutableQuestion mq, ParseState state) {
        if (mq.hasOmml) {
            state.warnings.add("Câu " + mq.index
                    + " có công thức Word (OMML) chưa tự chuyển sang LaTeX — vui lòng kiểm tra và gắn ảnh PNG trên màn Preview.");
        }

        String stem = mq.content.toString().trim();
        if (stem.isEmpty()) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Câu " + mq.index + ": nội dung câu hỏi bị trống");
        }
        String exp = mq.explanation.toString().trim();
        if (exp.isEmpty()) exp = null;

        List<QuizOptionInput> optionInputs = new ArrayList<>();
        String shortAnswer = null;

        switch (mq.type) {
            case MCQ -> {
                if (mq.options.size() < 2 || mq.options.size() > 6) {
                    throw new AppException(HttpStatus.BAD_REQUEST,
                            "Câu " + mq.index + ": trắc nghiệm cần từ 2 đến 6 phương án");
                }
                int explicitIdx = -1;
                if (mq.explicitAnswer != null && !mq.explicitAnswer.isBlank()) {
                    String letter = mq.explicitAnswer.trim().toUpperCase(Locale.ROOT);
                    if (letter.matches("[A-F]")) {
                        explicitIdx = letter.charAt(0) - 'A';
                    }
                }
                int correctCount = 0;
                for (int i = 0; i < mq.options.size(); i++) {
                    MutableOption mo = mq.options.get(i);
                    boolean isCorrect = explicitIdx >= 0 ? (i == explicitIdx) : mo.correct;
                    if (isCorrect) correctCount++;
                    String oc = mo.content.toString().trim();
                    if (oc.isEmpty() && mo.imageUrl == null && mo.pendingImage == null) {
                        throw new AppException(HttpStatus.BAD_REQUEST, "Câu " + mq.index + ": có phương án bị trống");
                    }
                    String label = mo.label != null ? mo.label : (i < MCQ_LABELS.length ? MCQ_LABELS[i] : String.valueOf(i + 1));
                    optionInputs.add(new QuizOptionInput(
                            label, oc.isEmpty() ? null : oc, isCorrect,
                            mo.imageUrl, mo.imageWidth, mo.imageHeight, mo.pendingImage));
                }
                if (correctCount != 1) {
                    throw new AppException(HttpStatus.BAD_REQUEST,
                            "Câu " + mq.index + ": chưa xác định được đúng 1 đáp án đúng (hãy tô đỏ/gạch chân hoặc ghi \"Đáp án: A\")");
                }
            }
            case TRUE_FALSE -> {
                if (mq.options.size() != 4) {
                    throw new AppException(HttpStatus.BAD_REQUEST,
                            "Câu " + mq.index + ": câu Đúng/Sai phải có đủ 4 ý a, b, c, d");
                }
                boolean[] flags = parseTrueFalseAnswer(mq.explicitAnswer);
                if (flags == null) {
                    throw new AppException(HttpStatus.BAD_REQUEST,
                            "Câu " + mq.index + ": thiếu dòng \"Đáp án: Đ,S,Đ,S\" cho câu Đúng/Sai");
                }
                for (int i = 0; i < 4; i++) {
                    MutableOption mo = mq.options.get(i);
                    String oc = mo.content.toString().trim();
                    if (oc.isEmpty() && mo.imageUrl == null && mo.pendingImage == null) {
                        throw new AppException(HttpStatus.BAD_REQUEST, "Câu " + mq.index + ": có ý Đúng/Sai bị trống");
                    }
                    optionInputs.add(new QuizOptionInput(
                            TF_LABELS[i], oc.isEmpty() ? null : oc, flags[i],
                            mo.imageUrl, mo.imageWidth, mo.imageHeight, mo.pendingImage));
                }
            }
            case SHORT_ANSWER -> {
                if (mq.explicitAnswer == null || mq.explicitAnswer.isBlank()) {
                    throw new AppException(HttpStatus.BAD_REQUEST,
                            "Câu " + mq.index + ": câu trả lời ngắn thiếu dòng \"Đáp án: ...\"");
                }
                shortAnswer = mq.explicitAnswer.trim();
            }
        }

        return new QuizQuestionInput(
                mq.type,
                null,
                stem,
                exp,
                mq.imageUrl,
                mq.imageWidth,
                mq.imageHeight,
                mq.pendingImage,
                shortAnswer,
                optionInputs,
                mq.difficulty,
                null,
                mq.topic,
                null);
    }

    private static boolean[] parseTrueFalseAnswer(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String upper = raw.trim().toUpperCase(Locale.ROOT);
        // Hỗ trợ "Đ,S,Đ,S" hoặc "a) Đ, b) S, c) Đ, d) S"
        String cleaned = upper.replaceAll("[A-D]\\s*[.):]\\s*", " ");
        String[] parts = cleaned.trim().split("[,;|\\-\\s]+");
        if (parts.length == 1 && parts[0].length() == 4) {
            parts = new String[]{
                    parts[0].substring(0, 1),
                    parts[0].substring(1, 2),
                    parts[0].substring(2, 3),
                    parts[0].substring(3, 4)
            };
        }
        if (parts.length != 4) return null;
        boolean[] flags = new boolean[4];
        for (int i = 0; i < 4; i++) {
            switch (parts[i].trim()) {
                case "Đ", "D", "T", "TRUE", "1" -> flags[i] = true;
                case "S", "F", "FALSE", "0" -> flags[i] = false;
                default -> { return null; }
            }
        }
        return flags;
    }

    private static boolean isCorrectHighlight(XWPFRun run) {
        if (run.getUnderline() != null && run.getUnderline() != UnderlinePatterns.NONE) {
            return true;
        }
        String color = run.getColor();
        if (color != null && color.length() == 6) {
            try {
                int r = Integer.parseInt(color.substring(0, 2), 16);
                int g = Integer.parseInt(color.substring(2, 4), 16);
                int b = Integer.parseInt(color.substring(4, 6), 16);
                if (r >= 0xB0 && g <= 0x45 && b <= 0x45) {
                    return true;
                }
            } catch (NumberFormatException ignored) { }
        }
        return false;
    }

    private static class ParseState {
        QuestionType sectionType = QuestionType.MCQ;
        final List<MutableQuestion> questions = new ArrayList<>();
        MutableQuestion current;
        MutableOption currentOption;
        boolean inExplanation;
        int wmfCounter;
        final List<String> warnings = new ArrayList<>();
        final Set<String> missingImages = new LinkedHashSet<>();
    }

    private static class MutableQuestion {
        final int index;
        final QuestionType type;
        final StringBuilder content = new StringBuilder();
        final StringBuilder explanation = new StringBuilder();
        final List<MutableOption> options = new ArrayList<>();
        String imageUrl;
        Integer imageWidth;
        Integer imageHeight;
        String pendingImage;
        String explicitAnswer;
        QuestionDifficulty difficulty;
        String topic;
        boolean hasOmml;

        MutableQuestion(int index, QuestionType type) {
            this.index = index;
            this.type = type;
        }
    }

    private static class MutableOption {
        final String label;
        final StringBuilder content = new StringBuilder();
        final boolean correct;
        String imageUrl;
        Integer imageWidth;
        Integer imageHeight;
        String pendingImage;

        MutableOption(String label, String initialText, boolean correct) {
            this.label = label;
            if (initialText != null && !initialText.isEmpty()) {
                this.content.append(initialText);
            }
            this.correct = correct;
        }
    }
}
