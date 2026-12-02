package com.celehub.backend.quiz;

import java.util.List;

import com.celehub.backend.quiz.QuizDtos.QuizQuestionInput;

public record QuizParseResult(
        List<QuizQuestionInput> questions,
        List<String> warnings,
        List<String> missingImages) {}
