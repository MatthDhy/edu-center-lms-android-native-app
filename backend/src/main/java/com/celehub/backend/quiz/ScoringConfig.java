package com.celehub.backend.quiz;

import java.math.BigDecimal;
import java.util.List;

public record ScoringConfig(
        BigDecimal mcqPoints,
        BigDecimal trueFalsePoints,
        BigDecimal shortAnswerPoints,
        List<BigDecimal> tfPartial,
        boolean normalizeToTen) {

    public static ScoringConfig defaults() {
        return new ScoringConfig(
                new BigDecimal("0.25"),
                new BigDecimal("1.0"),
                new BigDecimal("0.5"),
                List.of(
                        new BigDecimal("0.1"),
                        new BigDecimal("0.25"),
                        new BigDecimal("0.5"),
                        new BigDecimal("1.0")),
                true);
    }

    public ScoringConfig withDefaults() {
        ScoringConfig d = defaults();
        return new ScoringConfig(
                mcqPoints != null && mcqPoints.signum() > 0 ? mcqPoints : d.mcqPoints(),
                trueFalsePoints != null && trueFalsePoints.signum() > 0 ? trueFalsePoints : d.trueFalsePoints(),
                shortAnswerPoints != null && shortAnswerPoints.signum() > 0 ? shortAnswerPoints : d.shortAnswerPoints(),
                tfPartial != null && tfPartial.size() == 4 ? tfPartial : d.tfPartial(),
                normalizeToTen);
    }
}
