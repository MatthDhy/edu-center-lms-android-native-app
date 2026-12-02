package com.celehub.backend.quiz;

import java.math.BigDecimal;
import java.util.regex.Pattern;

public final class ShortAnswerNormalizer {
    private static final Pattern STUDENT_GRID_PATTERN = Pattern.compile("^[0-9\\-,.]{1,4}$");
    private static final Pattern DECIMAL_PATTERN = Pattern.compile("^-?(?:\\d+\\.?\\d*|\\.\\d+)$");

    private ShortAnswerNormalizer() {}

    public static String normalize(String input) {
        if (input == null) {
            return "";
        }
        String replaced = input
                .replace('\u2212', '-')
                .replace('\u2013', '-')
                .replace('\u2014', '-')
                .replace(',', '.')
                .replaceAll("\\s+", "");
        return replaced.trim();
    }

    public static boolean isValidStudentInput(String input) {
        if (input == null || input.isBlank()) {
            return false;
        }
        String cleaned = input
                .replace('\u2212', '-')
                .replace('\u2013', '-')
                .replace('\u2014', '-')
                .replaceAll("\\s+", "");
        return STUDENT_GRID_PATTERN.matcher(cleaned).matches();
    }

    public static boolean matches(String studentInput, String correctVariants) {
        String normStudent = normalize(studentInput);
        if (normStudent.isEmpty() || correctVariants == null || correctVariants.isBlank()) {
            return false;
        }
        BigDecimal studentNumber = parseDecimal(normStudent);
        String[] variants = correctVariants.split("\\|");
        for (String rawVariant : variants) {
            String normVariant = normalize(rawVariant);
            if (normVariant.isEmpty()) {
                continue;
            }
            if (studentNumber != null) {
                BigDecimal variantNumber = parseDecimal(normVariant);
                if (variantNumber != null && studentNumber.compareTo(variantNumber) == 0) {
                    return true;
                }
            }
            if (normStudent.equalsIgnoreCase(normVariant)) {
                return true;
            }
        }
        return false;
    }

    private static BigDecimal parseDecimal(String s) {
        if (!DECIMAL_PATTERN.matcher(s).matches()) {
            return null;
        }
        try {
            return new BigDecimal(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
