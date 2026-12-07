package com.example.celehub.Model;

import java.util.Arrays;
import java.util.List;

public class ScoringConfig {
    private Double mcqPoints;
    private Double trueFalsePoints;
    private Double shortAnswerPoints;
    private List<Double> tfPartial;
    private boolean normalizeToTen;

    public ScoringConfig() { }

    public ScoringConfig(Double mcqPoints, Double trueFalsePoints, Double shortAnswerPoints,
                         List<Double> tfPartial, boolean normalizeToTen) {
        this.mcqPoints = mcqPoints;
        this.trueFalsePoints = trueFalsePoints;
        this.shortAnswerPoints = shortAnswerPoints;
        this.tfPartial = tfPartial;
        this.normalizeToTen = normalizeToTen;
    }

    public static ScoringConfig defaults() {
        return new ScoringConfig(0.25, 1.0, 0.5, Arrays.asList(0.1, 0.25, 0.5, 1.0), true);
    }

    public Double getMcqPoints() { return mcqPoints != null ? mcqPoints : 0.25; }
    public Double getTrueFalsePoints() { return trueFalsePoints != null ? trueFalsePoints : 1.0; }
    public Double getShortAnswerPoints() { return shortAnswerPoints != null ? shortAnswerPoints : 0.5; }
    public List<Double> getTfPartial() { return tfPartial; }
    public boolean isNormalizeToTen() { return normalizeToTen; }
}
