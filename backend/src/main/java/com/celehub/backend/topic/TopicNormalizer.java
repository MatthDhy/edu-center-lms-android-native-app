package com.celehub.backend.topic;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** Chuẩn hóa tên chủ đề để chống trùng không phân biệt dấu, đ/Đ và khoảng trắng. */
public final class TopicNormalizer {
    private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern MULTI_SPACE = Pattern.compile("\\s+");

    private TopicNormalizer() {}

    public static String normalize(String raw) {
        if (raw == null) return "";
        String replaced = raw.replace('đ', 'd').replace('Đ', 'D');
        String decomposed = Normalizer.Form.NFD == null
                ? replaced
                : Normalizer.normalize(replaced, Normalizer.Form.NFD);
        String stripped = COMBINING_MARKS.matcher(decomposed).replaceAll("");
        String lower = stripped.toLowerCase(Locale.ROOT).trim();
        return MULTI_SPACE.matcher(lower).replaceAll(" ");
    }
}
