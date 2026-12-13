package com.celehub.backend.quiz;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Chuẩn hóa các bảng dữ liệu trong đề thi (Word XWPFTable, LaTeX tabular, Excel dạng cột '|')
 * sang Markdown table thống nhất để Web và Android render thành HTML table kèm công thức KaTeX.
 */
public final class QuizTableFormatter {

    private static final Pattern CENTER_TABULAR = Pattern.compile(
            "\\\\begin\\{center\\}\\s*(\\\\begin\\{tabular\\}.*?\\\\end\\{tabular\\})\\s*\\\\end\\{center\\}",
            Pattern.DOTALL);
    private static final Pattern TABULAR_START = Pattern.compile("\\\\begin\\{tabular\\}");
    private static final Pattern CLINE_CMD = Pattern.compile("\\\\cline\\{[^}]*\\}");
    private static final Pattern MD_SEPARATOR = Pattern.compile("^\\|?(?:\\s*:?-{3,}:?\\s*\\|)+\\s*:?-{3,}:?\\s*\\|?$");

    private QuizTableFormatter() {}

    /** Chuyển ma trận hàng×cột sang Markdown table; trả null nếu không đủ >= 2 hàng và >= 2 cột. */
    public static String toMarkdownTable(List<List<String>> rawRows) {
        if (rawRows == null || rawRows.isEmpty()) return "";
        List<List<String>> rows = new ArrayList<>();
        int maxCols = 0;
        for (List<String> r : rawRows) {
            if (r == null) continue;
            List<String> cleaned = new ArrayList<>(r.size());
            boolean anyNonEmpty = false;
            for (String cell : r) {
                String c = cleanCell(cell);
                if (!c.isEmpty()) anyNonEmpty = true;
                cleaned.add(c);
            }
            if (anyNonEmpty) {
                rows.add(cleaned);
                if (cleaned.size() > maxCols) maxCols = cleaned.size();
            }
        }
        if (rows.isEmpty()) return "";
        if (rows.size() < 2 || maxCols < 2) {
            StringBuilder fallback = new StringBuilder();
            for (int i = 0; i < rows.size(); i++) {
                if (i > 0) fallback.append('\n');
                fallback.append(String.join(" | ", rows.get(i)));
            }
            return fallback.toString();
        }

        StringBuilder sb = new StringBuilder();
        appendRow(sb, rows.get(0), maxCols);
        sb.append('\n');
        sb.append('|');
        for (int c = 0; c < maxCols; c++) {
            sb.append(" --- |");
        }
        for (int r = 1; r < rows.size(); r++) {
            sb.append('\n');
            appendRow(sb, rows.get(r), maxCols);
        }
        return sb.toString();
    }

    /** Chuyển mọi khối \begin{tabular}{...}...\end{tabular} trong văn bản sang Markdown table. */
    public static String convertLatexTabulars(String text) {
        if (text == null || !text.contains("\\begin{tabular}")) return text;

        String cur = CENTER_TABULAR.matcher(text).replaceAll("$1");
        StringBuilder out = new StringBuilder(cur.length());
        int pos = 0;
        while (pos < cur.length()) {
            Matcher m = TABULAR_START.matcher(cur);
            if (!m.find(pos)) {
                out.append(cur, pos, cur.length());
                break;
            }
            out.append(cur, pos, m.start());
            int afterBegin = m.end();
            // Bỏ qua optional [pos] và bắt buộc {colspec}
            int specPos = skipWs(cur, afterBegin);
            if (specPos < cur.length() && cur.charAt(specPos) == '[') {
                specPos = skipBracket(cur, specPos);
                specPos = skipWs(cur, specPos);
            }
            if (specPos >= cur.length() || cur.charAt(specPos) != '{') {
                out.append(cur, m.start(), afterBegin);
                pos = afterBegin;
                continue;
            }
            int bodyStart = skipBrace(cur, specPos);
            int endIdx = findMatchingEndTabular(cur, bodyStart);
            if (endIdx < 0) {
                out.append(cur, m.start(), afterBegin);
                pos = afterBegin;
                continue;
            }
            String body = cur.substring(bodyStart, endIdx);
            String md = parseTabularBody(body);
            if (!out.isEmpty() && out.charAt(out.length() - 1) != '\n') {
                out.append('\n');
            }
            out.append(md);
            pos = endIdx + "\\end{tabular}".length();
            if (pos < cur.length() && cur.charAt(pos) != '\n') {
                out.append('\n');
            }
        }
        return out.toString();
    }

    /**
     * Nhận diện các khối bảng viết bằng dấu '|' trong Excel/text
     * (ví dụ "Quãng đường (km): $a$ | $b$ | $c$\nSố ngày: $1$ | $2$ | $3$")
     * và chuẩn hóa thành Markdown table. Bỏ qua khối đã là Markdown table.
     */
    public static String convertPipeTextTables(String text) {
        if (text == null || !text.contains("|")) return text;
        String[] lines = text.split("\\R", -1);
        List<String> out = new ArrayList<>(lines.length);

        int i = 0;
        while (i < lines.length) {
            if (isCandidatePipeLine(lines[i])) {
                int j = i;
                while (j < lines.length && isCandidatePipeLine(lines[j])) {
                    j++;
                }
                int count = j - i;
                if (count >= 2 && !containsMarkdownSeparator(lines, i, j)) {
                    List<List<String>> parsedRows = new ArrayList<>(count);
                    int expectedCols = -1;
                    boolean uniform = true;
                    for (int k = i; k < j; k++) {
                        List<String> rowCells = parsePipeLine(lines[k]);
                        if (rowCells.size() < 2) {
                            uniform = false;
                            break;
                        }
                        if (expectedCols < 0) {
                            expectedCols = rowCells.size();
                        } else if (expectedCols != rowCells.size()) {
                            uniform = false;
                            break;
                        }
                        parsedRows.add(rowCells);
                    }
                    if (uniform && expectedCols >= 2) {
                        out.add(toMarkdownTable(parsedRows));
                        i = j;
                        continue;
                    }
                }
                for (int k = i; k < j; k++) {
                    out.add(lines[k]);
                }
                i = j;
            } else {
                out.add(lines[i]);
                i++;
            }
        }
        return String.join("\n", out);
    }

    private static String parseTabularBody(String body) {
        String cleaned = CLINE_CMD.matcher(body)
                .replaceAll("")
                .replace("\\hline", "")
                .replace("\\toprule", "")
                .replace("\\midrule", "")
                .replace("\\bottomrule", "")
                .replace("\\centering", "");

        List<String> rawRowStrings = splitTopLevelRows(cleaned);
        List<List<String>> rows = new ArrayList<>();
        for (String rStr : rawRowStrings) {
            String trimmed = rStr.trim();
            if (trimmed.isEmpty()) continue;
            List<String> cells = splitTopLevelAmpersands(trimmed);
            for (int c = 0; c < cells.size(); c++) {
                cells.set(c, stripSimpleFormatting(cells.get(c)));
            }
            rows.add(cells);
        }
        return toMarkdownTable(rows);
    }

    private static List<String> splitTopLevelRows(String s) {
        List<String> rows = new ArrayList<>();
        int envDepth = 0;
        int braceDepth = 0;
        int start = 0;
        for (int i = 0; i < s.length(); i++) {
            if (s.startsWith("\\begin{", i)) {
                envDepth++;
            } else if (s.startsWith("\\end{", i)) {
                if (envDepth > 0) envDepth--;
            } else {
                char c = s.charAt(i);
                if (c == '{' && (i == 0 || s.charAt(i - 1) != '\\')) {
                    braceDepth++;
                } else if (c == '}' && (i == 0 || s.charAt(i - 1) != '\\')) {
                    if (braceDepth > 0) braceDepth--;
                } else if (envDepth == 0 && braceDepth == 0 && c == '\\' && i + 1 < s.length() && s.charAt(i + 1) == '\\') {
                    rows.add(s.substring(start, i));
                    i++; // skip second '\'
                    // bỏ qua optional spacing như [4pt] sau \\
                    int after = skipWs(s, i + 1);
                    if (after < s.length() && s.charAt(after) == '[') {
                        i = skipBracket(s, after) - 1;
                    }
                    start = i + 1;
                }
            }
        }
        if (start < s.length()) {
            rows.add(s.substring(start));
        }
        return rows;
    }

    private static List<String> splitTopLevelAmpersands(String s) {
        List<String> cols = new ArrayList<>();
        int envDepth = 0;
        int braceDepth = 0;
        int start = 0;
        for (int i = 0; i < s.length(); i++) {
            if (s.startsWith("\\begin{", i)) {
                envDepth++;
            } else if (s.startsWith("\\end{", i)) {
                if (envDepth > 0) envDepth--;
            } else {
                char c = s.charAt(i);
                if (c == '{' && (i == 0 || s.charAt(i - 1) != '\\')) {
                    braceDepth++;
                } else if (c == '}' && (i == 0 || s.charAt(i - 1) != '\\')) {
                    if (braceDepth > 0) braceDepth--;
                } else if (envDepth == 0 && braceDepth == 0 && c == '&' && (i == 0 || s.charAt(i - 1) != '\\')) {
                    cols.add(s.substring(start, i).trim());
                    start = i + 1;
                }
            }
        }
        cols.add(s.substring(start).trim());
        return cols;
    }

    private static String stripSimpleFormatting(String cell) {
        String s = cell == null ? "" : cell.trim();
        // Mở \textbf{...} hoặc \textit{...} ngoài math nếu không bọc lồng phức tạp
        while (s.startsWith("\\textbf{") && s.endsWith("}")) {
            s = s.substring("\\textbf{".length(), s.length() - 1).trim();
        }
        while (s.startsWith("\\textit{") && s.endsWith("}")) {
            s = s.substring("\\textit{".length(), s.length() - 1).trim();
        }
        return s.replace("\\&", "&");
    }

    private static boolean isCandidatePipeLine(String line) {
        if (line == null) return false;
        String trimmed = line.trim();
        if (trimmed.isEmpty()) return false;
        return indexOfPipeOutsideMath(trimmed, 0) >= 0;
    }

    private static boolean containsMarkdownSeparator(String[] lines, int start, int end) {
        for (int k = start; k < end; k++) {
            if (MD_SEPARATOR.matcher(lines[k].trim()).matches()) {
                return true;
            }
        }
        return false;
    }

    private static List<String> parsePipeLine(String line) {
        String trimmed = line.trim();
        int firstPipe = indexOfPipeOutsideMath(trimmed, 0);
        if (firstPipe < 0) return List.of();

        // Hỗ trợ mẫu "Nhãn: col1 | col2 | col3"
        int colonIdx = indexOfColonOutsideMathBefore(trimmed, firstPipe);
        List<String> cells = new ArrayList<>();
        String rest = trimmed;
        if (colonIdx > 0) {
            String label = trimmed.substring(0, colonIdx).trim();
            String afterColon = trimmed.substring(colonIdx + 1).trim();
            if (!label.isEmpty() && !afterColon.isEmpty()) {
                cells.add(label);
                rest = afterColon;
            }
        }

        List<String> parts = splitByPipeOutsideMath(rest);
        if (cells.isEmpty()) {
            // Bỏ phần rỗng ở đầu/cuối nếu dòng viết dạng "| a | b |"
            int s = 0;
            int e = parts.size();
            if (e > 0 && parts.get(0).isEmpty()) s = 1;
            if (e > s && parts.get(e - 1).isEmpty()) e--;
            for (int k = s; k < e; k++) {
                cells.add(parts.get(k));
            }
        } else {
            cells.addAll(parts);
        }
        return cells;
    }

    private static int indexOfPipeOutsideMath(String s, int from) {
        boolean inMath = false;
        for (int i = from; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\') {
                i++;
                continue;
            }
            if (c == '$') {
                inMath = !inMath;
            } else if (c == '|' && !inMath) {
                return i;
            }
        }
        return -1;
    }

    private static int indexOfColonOutsideMathBefore(String s, int limit) {
        boolean inMath = false;
        for (int i = 0; i < limit; i++) {
            char c = s.charAt(i);
            if (c == '\\') {
                i++;
                continue;
            }
            if (c == '$') {
                inMath = !inMath;
            } else if (c == ':' && !inMath) {
                return i;
            }
        }
        return -1;
    }

    private static List<String> splitByPipeOutsideMath(String s) {
        List<String> out = new ArrayList<>();
        boolean inMath = false;
        int start = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\') {
                i++;
                continue;
            }
            if (c == '$') {
                inMath = !inMath;
            } else if (c == '|' && !inMath) {
                out.add(s.substring(start, i).trim());
                start = i + 1;
            }
        }
        out.add(s.substring(start).trim());
        return out;
    }

    private static void appendRow(StringBuilder sb, List<String> row, int cols) {
        sb.append('|');
        for (int c = 0; c < cols; c++) {
            String val = c < row.size() ? row.get(c) : "";
            sb.append(' ').append(val).append(" |");
        }
    }

    private static String cleanCell(String cell) {
        if (cell == null) return "";
        String s = cell.replaceAll("\\s*\\R\\s*", " ").trim();
        // Escape '|' chưa được escape để không phá vỡ cú pháp Markdown table (vd $|x|$)
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '|' && (i == 0 || s.charAt(i - 1) != '\\')) {
                out.append("\\|");
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    private static int findMatchingEndTabular(String s, int from) {
        int depth = 1;
        int pos = from;
        while (pos < s.length()) {
            int nextBegin = s.indexOf("\\begin{tabular}", pos);
            int nextEnd = s.indexOf("\\end{tabular}", pos);
            if (nextEnd < 0) return -1;
            if (nextBegin >= 0 && nextBegin < nextEnd) {
                depth++;
                pos = nextBegin + "\\begin{tabular}".length();
            } else {
                depth--;
                if (depth == 0) return nextEnd;
                pos = nextEnd + "\\end{tabular}".length();
            }
        }
        return -1;
    }

    private static int skipWs(String s, int i) {
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
        return i;
    }

    private static int skipBracket(String s, int i) {
        if (i >= s.length() || s.charAt(i) != '[') return i;
        int d = 1;
        i++;
        while (i < s.length() && d > 0) {
            char c = s.charAt(i++);
            if (c == '[') d++;
            else if (c == ']') d--;
        }
        return i;
    }

    private static int skipBrace(String s, int i) {
        if (i >= s.length() || s.charAt(i) != '{') return i;
        int d = 1;
        i++;
        boolean escaped = false;
        while (i < s.length() && d > 0) {
            char c = s.charAt(i++);
            if (c == '\\') {
                escaped = !escaped;
            } else {
                if (!escaped) {
                    if (c == '{') d++;
                    else if (c == '}') d--;
                }
                escaped = false;
            }
        }
        return i;
    }
}
