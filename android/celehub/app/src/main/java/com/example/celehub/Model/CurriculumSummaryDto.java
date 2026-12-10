package com.example.celehub.Model;

public class CurriculumSummaryDto {
    private Long gradeTopicId;
    private Long subjectId;
    private String subjectName;
    private String gradeName;
    private String label;
    private int chapterCount;
    private int lessonCount;

    public Long getGradeTopicId() { return gradeTopicId; }
    public Long getSubjectId() { return subjectId; }
    public String getSubjectName() { return subjectName; }
    public String getGradeName() { return gradeName; }
    public String getLabel() { return label; }
    public int getChapterCount() { return chapterCount; }
    public int getLessonCount() { return lessonCount; }
}
