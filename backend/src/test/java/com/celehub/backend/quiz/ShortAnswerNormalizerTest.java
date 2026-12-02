package com.celehub.backend.quiz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ShortAnswerNormalizerTest {

    @Test
    void matches_decimalFormatsAndTrailingZeros() {
        assertTrue(ShortAnswerNormalizer.matches("-1,5", "-1.5"));
        assertTrue(ShortAnswerNormalizer.matches("-1.50", "-1,5"));
        assertTrue(ShortAnswerNormalizer.matches(" -1,50 ", "-1.5"));
        assertEquals("-1.5", ShortAnswerNormalizer.normalize(" − 1 , 5 "));
    }

    @Test
    void matches_unicodeMinusSigns() {
        assertTrue(ShortAnswerNormalizer.matches("\u22121,5", "-1.5"));
        assertTrue(ShortAnswerNormalizer.matches("\u20132,25", "-2.25"));
        assertTrue(ShortAnswerNormalizer.matches("\u20143", "-3.0"));
    }

    @Test
    void matches_multipleVariantsSeparatedByPipe() {
        assertTrue(ShortAnswerNormalizer.matches("1,5", "1.5|3/2"));
        assertTrue(ShortAnswerNormalizer.matches("1.50", "1.5|3/2"));
        assertTrue(ShortAnswerNormalizer.matches("3/2", "1.5|3/2"));
        assertFalse(ShortAnswerNormalizer.matches("1,4", "1.5|3/2"));
        assertFalse(ShortAnswerNormalizer.matches("", "1.5|3/2"));
    }

    @Test
    void isValidStudentInput_enforcesMax4CharsGrid() {
        assertTrue(ShortAnswerNormalizer.isValidStudentInput("-1,5"));
        assertTrue(ShortAnswerNormalizer.isValidStudentInput("\u22121,5"));
        assertTrue(ShortAnswerNormalizer.isValidStudentInput("2025"));
        assertFalse(ShortAnswerNormalizer.isValidStudentInput("12345"));
        assertFalse(ShortAnswerNormalizer.isValidStudentInput("abc"));
        assertFalse(ShortAnswerNormalizer.isValidStudentInput("  "));
    }
}
