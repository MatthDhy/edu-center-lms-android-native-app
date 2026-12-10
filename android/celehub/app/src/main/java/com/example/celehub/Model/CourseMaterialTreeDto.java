package com.example.celehub.Model;

import java.util.Collections;
import java.util.List;

public class CourseMaterialTreeDto {
    private Long curriculumRootId;
    private String curriculumLabel;
    private boolean hasCurriculum;
    private List<ChapterNode> chapters;
    private List<MaterialItem> uncategorized;

    public Long getCurriculumRootId() { return curriculumRootId; }
    public String getCurriculumLabel() { return curriculumLabel; }
    public boolean isHasCurriculum() { return hasCurriculum; }
    public List<ChapterNode> getChapters() {
        return chapters != null ? chapters : Collections.emptyList();
    }
    public List<MaterialItem> getUncategorized() {
        return uncategorized != null ? uncategorized : Collections.emptyList();
    }

    public static class ChapterNode {
        private Long chapterId;
        private String chapterName;
        private int orderIndex;
        private List<MaterialItem> materials;
        private List<LessonNode> lessons;

        public Long getChapterId() { return chapterId; }
        public String getChapterName() { return chapterName; }
        public int getOrderIndex() { return orderIndex; }
        public List<MaterialItem> getMaterials() {
            return materials != null ? materials : Collections.emptyList();
        }
        public List<LessonNode> getLessons() {
            return lessons != null ? lessons : Collections.emptyList();
        }
    }

    public static class LessonNode {
        private Long lessonId;
        private String lessonName;
        private String status;
        private int orderIndex;
        private List<MaterialItem> materials;

        public Long getLessonId() { return lessonId; }
        public String getLessonName() { return lessonName; }
        public String getStatus() { return status; }
        public int getOrderIndex() { return orderIndex; }
        public List<MaterialItem> getMaterials() {
            return materials != null ? materials : Collections.emptyList();
        }
    }
}
