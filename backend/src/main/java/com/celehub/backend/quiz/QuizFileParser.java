package com.celehub.backend.quiz;

import java.io.InputStream;

public interface QuizFileParser {
    boolean supports(String ext);

    QuizParseResult parse(InputStream in, String filename);

    default byte[] template() {
        return null;
    }
}
