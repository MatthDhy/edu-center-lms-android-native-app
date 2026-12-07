package com.celehub.backend.quiz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.celehub.backend.quiz.QuizDtos.QuizQuestionInput;

class QuizLatexParserTest {

    private final QuizLatexParser parser = new QuizLatexParser();

    @Test
    void parse_exTestAll3TypesWithImminiIncludegraphicsAndLoigiai() {
        String tex = """
                % Đề mẫu ex_test
                \\begin{ex}
                  \\immini{
                    Cho hàm số $y = \\dfrac{x+1}{x-1}$ có đồ thị như hình bên. Tiệm cận đứng là:
                  }{
                    \\includegraphics[width=0.4\\linewidth]{images/cau1_dothi.png}
                  }
                  \\choice
                    {\\True $x = 1$}
                    {$x = -1$}
                    {$y = 1$}
                    {$y = -1$}
                  \\loigiai{Mẫu số $x - 1 = 0 \\Leftrightarrow x = 1$.}
                \\end{ex}

                \\begin{ex}
                  Xét tính đúng sai của các mệnh đề sau:
                  \\choiceTF
                    {\\True $2^3 = 8$}
                    {$\\log_2 4 = 3$}
                    {\\True $\\hoac{x=1\\\\x=2}$ là nghiệm của $(x-1)(x-2)=0$}
                    {\\includegraphics{opt_d.jpg}}
                  \\loigiai{Ý b sai vì $\\log_2 4 = 2$.}
                \\end{ex}

                \\begin{ex}
                  Tính tổng các nghiệm của phương trình $x^2 - 5x + 6 = 0$.
                  \\shortans[oly]{5}
                  \\loigiai{Theo Vi-ét tổng nghiệm là $5$.}
                \\end{ex}
                """;

        QuizParseResult res = parser.parse(
                new ByteArrayInputStream(tex.getBytes(StandardCharsets.UTF_8)), "de_mau.tex");

        assertTrue(parser.supports("tex"));
        assertFalse(parser.supports("docx"));
        assertEquals(3, res.questions().size());
        assertEquals(List.of("cau1_dothi.png", "opt_d.jpg"), res.missingImages());

        QuizQuestionInput q1 = res.questions().get(0);
        assertEquals(QuestionType.MCQ, q1.type());
        assertTrue(q1.content().contains("\\frac{x+1}{x-1}"));
        assertFalse(q1.content().contains("\\includegraphics"));
        assertEquals("cau1_dothi.png", q1.pendingImage());
        assertTrue(q1.options().get(0).correct());
        assertEquals("$x = 1$", q1.options().get(0).content());
        assertEquals("Mẫu số $x - 1 = 0 \\Leftrightarrow x = 1$.", q1.explanation());

        QuizQuestionInput q2 = res.questions().get(1);
        assertEquals(QuestionType.TRUE_FALSE, q2.type());
        assertEquals("a", q2.options().get(0).label());
        assertTrue(q2.options().get(0).correct());
        assertFalse(q2.options().get(1).correct());
        assertTrue(q2.options().get(2).correct());
        assertTrue(q2.options().get(2).content().contains("\\left[\\begin{array}{l}"));
        assertEquals("opt_d.jpg", q2.options().get(3).pendingImage());

        QuizQuestionInput q3 = res.questions().get(2);
        assertEquals(QuestionType.SHORT_ANSWER, q3.type());
        assertEquals("5", q3.correctAnswer());
        assertEquals("Theo Vi-ét tổng nghiệm là $5$.", q3.explanation());
    }

    @Test
    void template_generatesValidTexThatParsesCleanlyAcross3Types() {
        byte[] tex = parser.template();
        assertTrue(tex != null && tex.length > 0);

        QuizParseResult res = parser.parse(new ByteArrayInputStream(tex), "quiz_template.tex");
        assertEquals(3, res.questions().size());
        assertEquals(QuestionType.MCQ, res.questions().get(0).type());
        assertEquals(QuestionType.TRUE_FALSE, res.questions().get(1).type());
        assertEquals(QuestionType.SHORT_ANSWER, res.questions().get(2).type());
        assertTrue(res.warnings().isEmpty());
        assertTrue(res.missingImages().isEmpty());
    }
}
