package com.example.celehub.Data;

import androidx.lifecycle.ViewModel;

import com.example.celehub.Model.QuizDto;
import com.example.celehub.Model.QuizImportResponse;
import com.example.celehub.Model.QuizQuestionInput;
import com.example.celehub.Model.QuizResultDto;
import com.example.celehub.Model.QuizSessionDto;

import java.util.ArrayList;
import java.util.List;

/** Chia sẻ trạng thái soạn đề & làm bài quiz giữa các màn hình. */
public class QuizFlowViewModel extends ViewModel {

    private Long activeQuizId;
    private Long activeCourseId;
    private Long activeCourseCurriculumRootId;
    private QuizDto activeQuiz;
    private final List<QuizQuestionInput> questions = new ArrayList<>();
    private QuizImportResponse importResult;
    private boolean needRefreshQuizList;

    private QuizSessionDto activeSession;
    private String activeQuizEndTime;
    private QuizResultDto lastResult;

    public Long getActiveQuizId() { return activeQuizId; }
    public void setActiveQuizId(Long activeQuizId) { this.activeQuizId = activeQuizId; }

    public Long getActiveCourseId() { return activeCourseId; }
    public void setActiveCourseId(Long activeCourseId) { this.activeCourseId = activeCourseId; }

    public Long getActiveCourseCurriculumRootId() { return activeCourseCurriculumRootId; }
    public void setActiveCourseCurriculumRootId(Long activeCourseCurriculumRootId) {
        this.activeCourseCurriculumRootId = activeCourseCurriculumRootId;
    }

    public QuizDto getActiveQuiz() { return activeQuiz; }
    public void setActiveQuiz(QuizDto activeQuiz) { this.activeQuiz = activeQuiz; }

    public List<QuizQuestionInput> getQuestions() { return questions; }

    public void setQuestions(List<QuizQuestionInput> list) {
        questions.clear();
        if (list != null) questions.addAll(list);
    }

    public QuizImportResponse getImportResult() { return importResult; }
    public void setImportResult(QuizImportResponse importResult) { this.importResult = importResult; }

    public boolean consumeRefreshQuizList() {
        boolean v = needRefreshQuizList;
        needRefreshQuizList = false;
        return v;
    }

    public void markRefreshQuizList() { this.needRefreshQuizList = true; }

    public QuizSessionDto getActiveSession() { return activeSession; }
    public void setActiveSession(QuizSessionDto activeSession) { this.activeSession = activeSession; }

    public String getActiveQuizEndTime() { return activeQuizEndTime; }
    public void setActiveQuizEndTime(String activeQuizEndTime) { this.activeQuizEndTime = activeQuizEndTime; }

    public QuizResultDto getLastResult() { return lastResult; }
    public void setLastResult(QuizResultDto lastResult) { this.lastResult = lastResult; }
}
