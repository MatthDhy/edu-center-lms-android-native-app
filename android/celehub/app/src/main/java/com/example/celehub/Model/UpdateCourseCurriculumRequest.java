package com.example.celehub.Model;

public class UpdateCourseCurriculumRequest {
    private Long curriculumRootId;

    public UpdateCourseCurriculumRequest(Long curriculumRootId) {
        this.curriculumRootId = curriculumRootId;
    }

    public Long getCurriculumRootId() { return curriculumRootId; }
}
